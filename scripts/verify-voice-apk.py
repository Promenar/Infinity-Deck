#!/usr/bin/env python3
"""独立 Infinity Voice APK 的七项静态门禁，仅依赖 Python 标准库。"""

import argparse
import hashlib
import json
import math
import re
import struct
import sys
import zipfile
import zlib
from pathlib import Path

PAGE = 16384
MIB = 1024 * 1024
ANDROID_NS = "http://schemas.android.com/apk/res/android"
NONE = 0xFFFFFFFF
LLAMA = "lib/arm64-v8a/libinfinity_llama.so"
BRAND = Path(__file__).resolve().parents[1] / "native-ui/voice-brand.properties"
FORBIDDEN_LIBS = {
    "libtermux.so", "libpystdlib.so", "libpysite.so", "libnxtailnet.so",
    "libnxproxy.so", "libinfinity_workspace_fs.so",
}
FORBIDDEN_PREFIXES = ("libpython", "libffmpeg", "libffprobe", "libmtmd", "libclip")
FORBIDDEN_PERMISSIONS = {
    "android.permission.CAMERA",
    "android.permission.NEARBY_WIFI_DEVICES",
    "android.permission.CHANGE_WIFI_MULTICAST_STATE",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    "android.permission.SCHEDULE_EXACT_ALARM",
    "com.termux.permission.RUN_COMMAND",
}
PERMISSION_TAGS = {"uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"}
DEX_NAME = re.compile(r"classes[^/]*\.dex\Z")
VISION_SYMBOL = re.compile(rb"mtmd_[A-Za-z0-9_]+|clip_model_load[A-Za-z0-9_]*")
ZIP_ERRORS = (OSError, zipfile.BadZipFile, RuntimeError, ValueError, EOFError,
              NotImplementedError, zlib.error, struct.error)


def properties(path):
    """读取本项目使用的简单键值品牌配置。"""
    result = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith(("#", "!")) and "=" in line:
            key, value = line.split("=", 1)
            result[key.strip()] = value.strip()
    return result


def read_chunk(data, offset, limit):
    if offset + 8 > limit:
        raise ValueError("AXML 块头不完整")
    kind, header_size, size = struct.unpack_from("<HHI", data, offset)
    end = offset + size
    if header_size < 8 or size < header_size or end > limit:
        raise ValueError("AXML 块长度非法")
    return kind, header_size, end


def read_length(data, offset, end, utf8):
    # UTF-8 使用 1/2 字节编码长度，UTF-16 使用 1/2 个 uint16。
    width = 1 if utf8 else 2
    high_bit = 0x80 if utf8 else 0x8000
    if offset + width > end:
        raise ValueError("AXML 字符串长度截断")
    value = int.from_bytes(data[offset:offset + width], "little")
    offset += width
    if value & high_bit:
        if offset + width > end:
            raise ValueError("AXML 字符串扩展长度截断")
        value = ((value & (high_bit - 1)) << (width * 8)) | int.from_bytes(
            data[offset:offset + width], "little"
        )
        offset += width
    return value, offset


def string_pool(data, start, header_size, end):
    if header_size < 28:
        raise ValueError("AXML 字符串池头不完整")
    count, styles, flags, strings_start, styles_start = struct.unpack_from("<IIIII", data, start + 8)
    table = start + header_size
    strings_base = start + strings_start
    strings_end = start + styles_start if styles_start else end
    if not table + 4 * (count + styles) <= strings_base <= strings_end <= end:
        raise ValueError("AXML 字符串池偏移非法")
    utf8 = bool(flags & 0x100)
    strings = []
    for index in range(count):
        relative = struct.unpack_from("<I", data, table + 4 * index)[0]
        offset = strings_base + relative
        units, offset = read_length(data, offset, strings_end, utf8)
        if utf8:
            length, offset = read_length(data, offset, strings_end, True)
            encoding, terminator = "utf-8", b"\0"
        else:
            length = units * 2
            encoding, terminator = "utf-16le", b"\0\0"
        value_end = offset + length
        if (value_end + len(terminator) > strings_end
                or data[value_end:value_end + len(terminator)] != terminator):
            raise ValueError("AXML 字符串内容截断")
        value = data[offset:value_end].decode(encoding, errors="surrogatepass")
        if len(value.encode("utf-16le", errors="surrogatepass")) != units * 2:
            raise ValueError("AXML 字符串字符数非法")
        strings.append(value)
    return strings


def parse_manifest(data):
    """解析 APK 中 ResXMLTree 的字符串池和元素属性，兼容 UTF-8/UTF-16。"""
    kind, header, end = read_chunk(data, 0, len(data))
    if kind != 3 or end != len(data):
        raise ValueError("不是完整的二进制 AXML 文档")
    strings = None
    stack = []
    namespaces = []
    package = None
    permissions = set()

    def lookup(index):
        if index == NONE:
            return None
        if strings is None or index >= len(strings):
            raise ValueError("AXML 字符串索引非法")
        return strings[index]

    offset = header
    while offset < end:
        kind, header_size, chunk_end = read_chunk(data, offset, end)
        body = offset + header_size
        if kind == 1:
            if strings is not None:
                raise ValueError("AXML 存在多个字符串池")
            strings = string_pool(data, offset, header_size, chunk_end)
        elif kind == 0x180:
            if strings is None or (chunk_end - body) % 4:
                raise ValueError("AXML 资源映射非法")
        elif kind in (0x100, 0x101, 0x102, 0x103, 0x104):
            if strings is None or header_size < 16 or body + 8 > chunk_end:
                raise ValueError("AXML 节点头不完整")
            pair = tuple(lookup(index) for index in struct.unpack_from("<II", data, body)) if kind != 0x104 else None
            if kind == 0x100:
                namespaces.append(pair)
            elif kind == 0x101:
                if not namespaces or namespaces.pop() != pair:
                    raise ValueError("AXML 命名空间不匹配")
            elif kind == 0x102:
                if body + 20 > chunk_end:
                    raise ValueError("AXML 元素头不完整")
                namespace, name = pair
                if not name:
                    raise ValueError("AXML 元素名称缺失")
                first, stride, count = struct.unpack_from("<HHH", data, body + 8)
                attrs_start = body + first
                if first < 20 or stride < 20 or attrs_start + count * stride > chunk_end:
                    raise ValueError("AXML 属性表越界")
                attrs = {}
                for i in range(count):
                    attr = attrs_start + i * stride
                    ns, key, raw, value_size, reserved, value_type, value_data = struct.unpack_from(
                        "<IIIHBBI", data, attr
                    )
                    if value_size != 8 or reserved != 0:
                        raise ValueError("AXML 属性值头非法")
                    key = (lookup(ns), lookup(key))
                    if not key[1] or key in attrs:
                        raise ValueError("AXML 属性名称缺失或重复")
                    raw_value = lookup(raw)
                    # Android 使用 typed value；检查显式字符串属性时也核对 raw value。
                    value = lookup(value_data) if value_type == 3 else None
                    attrs[key] = (value, raw_value)
                if not stack:
                    if package is not None or pair != (None, "manifest"):
                        raise ValueError("AXML 根元素必须唯一且为 manifest")
                    package = manifest_attribute(attrs, (None, "package"))
                if name in PERMISSION_TAGS:
                    if namespace is not None:
                        raise ValueError("AXML 权限元素命名空间非法")
                    permissions.add(manifest_attribute(attrs, (ANDROID_NS, "name")))
                stack.append(pair)
            elif kind == 0x103:
                if not stack or stack.pop() != pair:
                    raise ValueError("AXML 元素结束标签不匹配")
            else:
                if not stack or body + 12 > chunk_end:
                    raise ValueError("AXML 文本节点非法")
                lookup(struct.unpack_from("<I", data, body)[0])
        else:
            raise ValueError(f"AXML 未知块类型 {kind:#x}")
        offset = chunk_end
    if not package or stack or namespaces:
        raise ValueError("AXML 根元素缺失或文档未闭合")
    return package, sorted(permissions)


def manifest_attribute(attrs, key):
    value, raw = attrs.get(key, (None, None))
    if not value or (raw is not None and raw != value):
        raise ValueError(f"AXML {key[1]} 属性缺失或字符串值非法")
    return value


def load_alignments(data):
    """返回 ARM64 ELF64 小端共享库所有 PT_LOAD 段的 p_align。"""
    if len(data) < 64 or data[:7] != b"\x7fELF\x02\x01\x01":
        raise ValueError("不是完整的 ELF64 小端文件")
    elf_type, machine, version = struct.unpack_from("<HHI", data, 16)
    if (elf_type, machine, version) != (3, 183, 1):
        raise ValueError("ELF 不是 ARM64 共享库")
    phoff = struct.unpack_from("<Q", data, 32)[0]
    ehsize, entsize, count = struct.unpack_from("<HHH", data, 52)
    if ehsize != 64 or phoff < ehsize or entsize != 56 or not count or phoff + entsize * count > len(data):
        raise ValueError("ELF Program Headers 越界或非法")
    alignments = []
    for index in range(count):
        p_type, _, offset, vaddr, _, filesz, memsz, align = struct.unpack_from(
            "<IIQQQQQQ", data, phoff + entsize * index
        )
        if p_type == 1:
            if filesz > memsz or offset + filesz > len(data):
                raise ValueError("ELF PT_LOAD 段越界")
            if align >= PAGE and (align & (align - 1) or (vaddr - offset) % align):
                raise ValueError(f"ELF PT_LOAD 对齐 {align:#x} 与段偏移不一致")
            alignments.append(align)
    if not alignments:
        raise ValueError("ELF 没有 PT_LOAD 段")
    return alignments


def zip_data_offset(apk, info):
    apk.fp.seek(info.header_offset)
    header = apk.fp.read(30)
    if len(header) != 30 or header[:4] != b"PK\x03\x04":
        raise ValueError("ZIP 本地文件头非法")
    name_len, extra_len = struct.unpack_from("<HH", header, 26)
    return info.header_offset + 30 + name_len + extra_len


def category(name):
    if name.startswith("lib/") and name.endswith(".so"):
        return "native_libs"
    if DEX_NAME.fullmatch(name):
        return "dex"
    if name.startswith("assets/"):
        return "assets"
    if name.startswith("res/"):
        return "res"
    return "other"


def verify_apk(path, expected_package, max_mib, allow_debug=False):
    report = {
        "path": str(path), "ok": False, "package": None,
        "expected_package": expected_package, "permissions": [], "abis": [],
        "size_bytes": None, "size_mib": None, "max_mib": max_mib, "sha256": None,
        # 分项采用 ZIP 中的压缩后载荷字节数，整包体积还包括 ZIP 元数据与 APK 签名块。
        "breakdown_bytes": dict.fromkeys(("native_libs", "dex", "assets", "res", "other"), 0),
        "problems": [],
    }
    problems = report["problems"]
    seen = set()
    abis = set()
    allowed_packages = {expected_package}
    if allow_debug:
        allowed_packages.add(expected_package + ".debug")
    try:
        with path.open("rb") as file:
            digest = hashlib.sha256()
            size = 0
            for block in iter(lambda: file.read(MIB), b""):
                digest.update(block)
                size += len(block)
            report.update(size_bytes=size, size_mib=size / MIB, sha256=digest.hexdigest())
            if size > max_mib * MIB:
                problems.append(f"APK 体积 {size / MIB:.3f} MiB 超过预算 {max_mib:g} MiB")
            file.seek(0)
            with zipfile.ZipFile(file) as apk:
                for info in apk.infolist():
                    name = info.filename
                    if name in seen:
                        problems.append(f"ZIP 重复条目：{name}")
                    seen.add(name)
                    group = category(name)
                    report["breakdown_bytes"][group] += info.compress_size
                    parts = name.split("/")
                    if len(parts) >= 2 and parts[0] == "lib" and parts[1]:
                        abis.add(parts[1])
                    if "org/apache/poi/" in name:
                        problems.append(f"ZIP 含 Apache POI：{name}")
                    if group == "native_libs":
                        lib = parts[-1].lower()
                        if lib in FORBIDDEN_LIBS or lib.startswith(FORBIDDEN_PREFIXES):
                            problems.append(f"发现 Deck 冗余原生库：{name}")
                        if len(parts) != 3:
                            problems.append(f"原生库 ZIP 路径非法：{name}")
                    if name.endswith(".so") and info.compress_type == zipfile.ZIP_STORED:
                        try:
                            if zip_data_offset(apk, info) % PAGE:
                                problems.append(f"{name}：ZIP 数据偏移未按 16KB 对齐")
                        except ZIP_ERRORS as error:
                            problems.append(f"{name}：ZIP 本地头校验失败：{error}")
                    try:
                        if name == "AndroidManifest.xml" or group in ("native_libs", "dex"):
                            data = apk.read(info)
                        else:
                            # 完整读取所有条目，校验解压与 CRC，避免将大资源全部载入内存。
                            with apk.open(info) as entry:
                                while entry.read(MIB):
                                    pass
                            continue
                    except ZIP_ERRORS as error:
                        problems.append(f"{name}：ZIP 条目读取或 CRC 校验失败：{error}")
                        continue
                    if name == "AndroidManifest.xml":
                        try:
                            package, permissions = parse_manifest(data)
                            report.update(package=package, permissions=permissions)
                            if package not in allowed_packages:
                                problems.append(f"包名 {package} 与预期 {', '.join(sorted(allowed_packages))} 不一致")
                            for permission in sorted(FORBIDDEN_PERMISSIONS.intersection(permissions)):
                                problems.append(f"AndroidManifest.xml 含越界权限：{permission}")
                        except (ValueError, struct.error) as error:
                            problems.append(f"AndroidManifest.xml 解析失败：{error}")
                    elif group == "dex":
                        if b"Lorg/apache/poi/" in data:
                            problems.append(f"{name} 含 Apache POI DEX 类描述符")
                    elif group == "native_libs":
                        if len(parts) >= 3 and parts[1] == "arm64-v8a":
                            try:
                                bad = sorted({align for align in load_alignments(data) if align < PAGE})
                                if bad:
                                    problems.append(f"{name}：PT_LOAD 对齐 {', '.join(hex(a) for a in bad)} 小于 16KB")
                            except (ValueError, struct.error) as error:
                                problems.append(f"{name}：{error}")
                        if name == LLAMA:
                            symbols = sorted({match.group().decode("ascii") for match in VISION_SYMBOL.finditer(data)})
                            if symbols:
                                problems.append(f"{name} 含视觉投影符号：{', '.join(symbols)}")
    except ZIP_ERRORS as error:
        problems.append(f"APK ZIP 完整性校验失败：{error}")

    if "AndroidManifest.xml" not in seen:
        problems.append("ZIP 缺少 AndroidManifest.xml")
    if LLAMA not in seen:
        problems.append(f"ZIP 缺少必需原生库：{LLAMA}")
    if not any(DEX_NAME.fullmatch(name) for name in seen):
        problems.append("ZIP 缺少 classes DEX")
    for abi in sorted(abis - {"arm64-v8a"}):
        problems.append(f"发现不支持的 ABI：{abi}")
    report["abis"] = sorted(abis)
    report["ok"] = not problems
    return report


def positive_mib(value):
    try:
        number = float(value)
    except ValueError as error:
        raise argparse.ArgumentTypeError("体积预算必须是正数") from error
    if not math.isfinite(number) or number <= 0:
        raise argparse.ArgumentTypeError("体积预算必须为有限正数")
    return number


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk_path", type=Path)
    parser.add_argument("--max-mb", type=positive_mib, help="MiB 预算，Release 默认 70，Debug 默认 200")
    parser.add_argument("--allow-debug", action="store_true", help="允许 .debug 包名及更大的默认体积预算")
    parser.add_argument("--expected-package", help="覆盖 voice-brand.properties 中的包名")
    parser.add_argument("--json", action="store_true", help="输出结构化验收报告")
    args = parser.parse_args()
    max_mib = args.max_mb if args.max_mb is not None else (200.0 if args.allow_debug else 70.0)
    try:
        package = args.expected_package if args.expected_package is not None else properties(BRAND)["voice.applicationId"]
        if not package.strip():
            raise ValueError("预期包名为空")
    except (OSError, KeyError, ValueError) as error:
        problem = f"无法读取预期包名：{error}"
        if args.json:
            print(json.dumps({"ok": False, "problems": [problem]}, ensure_ascii=True))
        else:
            print(problem, file=sys.stderr)
        return 1
    report = verify_apk(args.apk_path, package, max_mib, args.allow_debug)
    if args.json:
        print(json.dumps(report, ensure_ascii=True, indent=2))
    else:
        print(f"Voice APK 校验{'通过' if report['ok'] else '失败'}：{args.apk_path}")
        print(f"包名：{report['package']} · ABI：{', '.join(report['abis'])}")
        if report["size_mib"] is not None:
            print(f"体积：{report['size_mib']:.3f} MiB / {max_mib:g} MiB · SHA-256：{report['sha256']}")
        for group, size in report["breakdown_bytes"].items():
            print(f"  {group}：{size / MIB:.3f} MiB")
        for problem in report["problems"]:
            print(f"  {problem}", file=sys.stderr)
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
