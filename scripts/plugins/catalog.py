#!/usr/bin/env python3
"""只在本地建立或复核插件目录。证书指纹须从目录之外的可信渠道给出。"""

from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile


ROOT = Path(__file__).resolve().parents[2]
DOWNLOAD = "https://github.com/Promenar/Infinity-Deck/releases/download/"
OBJECTS = "https://infinityware.work/plugins/objects/"
MIB = 1024 * 1024
# 旧版分发保持已发布客户端的限制。新版以签名目录的 Long 字节数为准。
LEGACY_APK = 4 * MIB
PAYLOAD = re.compile(r"assets/infinity/[a-z][a-z0-9_]{0,60}[.]whl|"
                     r"lib/arm64-v8a/lib(?:pyext_[a-z][a-z0-9_]{0,60}|deck[a-z0-9_]{1,60})[.]so")
MODULE = re.compile(r"lib/arm64-v8a/libpymod_([a-zA-Z_][a-zA-Z0-9_]{0,60}"
                    r"(?:[.][a-zA-Z_][a-zA-Z0-9_]{0,60}){1,6})[.]so")
DEPENDENCY = re.compile(r"lib/arm64-v8a/lib[a-zA-Z][a-zA-Z0-9_+]{0,60}-[0-9a-f]{8}[.]so")
DESCRIPTOR = "assets/infinity/plugin.json"
SEGMENT = r"[A-Za-z0-9][A-Za-z0-9._-]{0,127}"
DIGEST = r"[0-9a-f]{64}"


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def protocol_of(data):
    minimum, maximum = data.get("minHostProtocol"), data.get("maxHostProtocol")
    require(type(minimum) is int and type(maximum) is int and
            ((minimum == 1 and 1 <= maximum <= 2147483647) or (minimum == maximum == 2)),
            "主程序协议不兼容")
    return minimum


def valid_payload(name, protocol):
    if protocol == 2:
        tool = re.fullmatch(r"lib/arm64-v8a/libdeck(cmd|priv|dep)_([a-z0-9_]*)[.]so", name)
        if tool:
            kind, value = tool.groups()
            if not value or len(name.split("/")[-1]) > 255:
                return False
            if kind == "dep":
                if not re.fullmatch(r"(?:[0-9a-f]{2})+", value):
                    return False
                lib = bytes.fromhex(value)
                return b".." not in lib and bool(re.fullmatch(rb"lib[A-Za-z0-9_+.-]+[.]so(?:[.][0-9]+)*", lib))
            return kind == "priv" or "a" <= value[0] <= "z"
    return PAYLOAD.fullmatch(name) or (protocol == 2 and len(name.split("/")[-1]) <= 255 and
                                       (MODULE.fullmatch(name) or DEPENDENCY.fullmatch(name)))


def unique_object(pairs):
    obj = dict(pairs)
    require(len(obj) == len(pairs), "JSON 有重复字段")
    return obj


def sdk(directory, tool, *args):
    command = str(directory.resolve() / tool) if directory else tool
    result = subprocess.run([command, *args], capture_output=True, text=True, timeout=120)
    require(result.returncode == 0, f"{tool} 校验失败")
    return result.stdout


def signer(output, lab):
    counts = re.findall(r"^Number of signers:[ \t]*(\d+)[ \t]*$", output, re.M)
    require(counts == ["1"], "APK 必须只有一个签名者")
    if not lab:
        require("android debug" not in output.lower(), "正式插件禁止调试证书")
    # 同一证书可由多个签名方案分别报告，每个方案只能出现一次。
    schemes = set()
    digests = set()
    for line in output.splitlines():
        if "certificate SHA-256 digest:" not in line or "Signer" not in line:
            continue
        match = re.fullmatch(
            r"(Signer #1|V\d+(?:\.\d+)? Signer(?: #1)?:) certificate SHA-256 digest:\s*"
            r"([a-fA-F0-9]{64})\s*", line,
        )
        require(match, "签名者身份或摘要格式不明")
        scheme = match[1].split()[0]
        require(scheme not in schemes, "同一方案有多个签名者")
        schemes.add(scheme)
        digests.add(match[2].lower())
    require(len(digests) == 1, "未能确认唯一签名证书")
    return digests.pop()


def badging(output, lab):
    packages = re.findall(r"^package: (.*)$", output, re.M)
    require(len(packages) == 1, "缺少唯一包身份")
    matches = re.findall(r"\b(name|versionCode|versionName)='([^']+)'", packages[0])
    fields = dict(matches)
    require(len(matches) == len(fields) == 3, "APK 身份字段不完整或重复")
    require(re.fullmatch(r"[1-9][0-9]{0,9}", fields["versionCode"]), "版本号无效")
    require("split=" not in packages[0], "只接受独立 APK")
    require(lab or "application-debuggable" not in output, "禁止发布可调试插件")
    minimum = re.findall(r"^(?:sdkVersion|minSdkVersion):\s*'([0-9]+)'$", output, re.M)
    require(minimum == ["31"], "插件最低系统版本应为 API 31")
    lines = [line for line in output.splitlines() if line.startswith("native-code:")]
    require(len(lines) <= 1, "ABI 重复")
    abis = []
    if lines:
        require(re.fullmatch(r"native-code:(?:\s*'[\w-]+')+\s*", lines[0]), "ABI 格式无效")
        abis = sorted(re.findall(r"'([\w-]+)'", lines[0]))
    return dict(packageName=fields["name"], versionCode=int(fields["versionCode"]),
                versionName=fields["versionName"], abis=abis, minSdk=31)


def check_native_modules(archive, paths):
    commands = set()
    for path in paths:
        match = re.fullmatch(r"lib/arm64-v8a/lib(deck[a-z0-9_]+)[.]so", path)
        if not match or match[1].startswith(("deckpriv_", "deckdep_")):
            continue
        names = [match[1]]
        if match[1].startswith("deckcmd_"):
            names.append(match[1][len("deckcmd_"):])
        for name in names:
            require(name not in commands, "插件命令与短名冲突")
            commands.add(name)
    modules = [match[1] for name in paths if (match := MODULE.fullmatch(name))]
    require(modules or not any(DEPENDENCY.fullmatch(name) for name in paths), "原生依赖须与嵌套模块一同提供")
    packages = set()
    for path in paths:
        if not path.endswith(".whl"):
            continue
        with archive.open(path) as stream, zipfile.ZipFile(stream) as wheel:
            require(wheel.filelist, "wheel 为空")
            for member in wheel.namelist():
                require(not member.endswith(".so"), "原生库须单独放在 APK 原生目录")
                if member.endswith(("/__init__.py", "/__init__.pyc")):
                    packages.add(member.rsplit("/", 1)[0])
    for module in modules:
        require(module.rsplit(".", 1)[0].replace(".", "/") in packages, "原生模块缺少对应的 wheel 父包")


def signed_descriptor(apk, plugin, abis):
    try:
        with zipfile.ZipFile(apk) as archive:
            names = archive.namelist()
            require(len(set(names)) == len(names), "APK 内存在重复路径")
            native = set()
            for name in names:
                require("\\" not in name and all(part not in {"", ".", ".."}
                        for part in name.rstrip("/").split("/")), "APK 内存在非法路径")
                require(not re.fullmatch(r"classes\d*\.dex", name), "资源插件禁止包含 DEX")
                if name.startswith("lib/") and not name.endswith("/"):
                    match = re.fullmatch(r"lib/([\w-]+)/[^/]+\.so", name)
                    require(match, "原生库路径错误")
                    native.add(match[1])
            require(sorted(native) == abis, "SDK 与 APK 中的 ABI 不符")
            require(DESCRIPTOR in names and archive.getinfo(DESCRIPTOR).file_size <= 4096,
                    "缺少有效插件声明")
            data = json.loads(archive.read(DESCRIPTOR), object_pairs_hook=unique_object)
            require(isinstance(data, dict) and set(data) == {"id", "minHostProtocol", "maxHostProtocol"}
                    and data["id"] == plugin, "签名内插件身份与候选不一致")
            protocol = protocol_of(data)
            require(protocol != 1 or apk.stat().st_size <= LEGACY_APK, "APK 超出旧协议体积限制")
            payload = "assets/infinity/payload.json"
            paths = {name for name in names if name.startswith(("assets/", "lib/"))
                     and not name.endswith("/") and name not in {DESCRIPTOR, payload}}
            maximum = 65536 if protocol == 1 else 2 + sum(len(name) + 64 + 8 for name in paths)
            require(payload in names and archive.getinfo(payload).file_size <= maximum, "载荷清单无效")
            checks = json.loads(archive.read(payload), object_pairs_hook=unique_object)
            require(isinstance(checks, dict) and checks and set(checks) == paths,
                    "载荷清单必须完整覆盖资源与原生库")
            require(protocol != 1 or len(paths) <= 16, "载荷数量超出旧协议限制")
            if protocol == 2:
                resources = [archive.getinfo(name) for name in paths]
                require(all(item.compress_type == zipfile.ZIP_STORED and item.compress_size == item.file_size
                            for item in resources) and sum(item.file_size for item in resources) <= apk.stat().st_size,
                        "协议 2 须使用未压缩载荷且总量不超过 APK 实际大小")
            for name, expected in checks.items():
                size = archive.getinfo(name).file_size
                require(valid_payload(name, protocol) and size > 0 and (protocol != 1 or size <= MIB),
                        "超出当前宿主的载荷契约")
                require(isinstance(expected, str) and re.fullmatch(DIGEST, expected), "载荷摘要无效")
                digest = hashlib.sha256()
                with archive.open(name) as stream:
                    for block in iter(lambda: stream.read(1048576), b""):
                        digest.update(block)
                require(expected == digest.hexdigest(), "插件内文件摘要不符")
            if protocol == 2:
                check_native_modules(archive, paths)
    except zipfile.BadZipFile as exc:
        raise ValueError("APK 格式无效") from exc
    return data


def website_url(item):
    require(re.fullmatch(DIGEST, item["sha256"]), "官网分块摘要不合规")
    return f'{OBJECTS}{item["sha256"]}/0.bin'


def check_item(item, lab, cert):
    keys = {"id", "packageName", "versionCode", "versionName", "minSdk", "abis",
            "minHostProtocol", "maxHostProtocol", "certSha256", "sha256", "sizeBytes", "filename"}
    if not lab:
        keys.add("url")
    if isinstance(item, dict) and "title" in item and not lab:
        keys.update({"title", "summary"})
        for key, limit in (("title", 32), ("summary", 96)):
            value = item.get(key)
            require(isinstance(value, str) and value.strip() == value and 0 < len(value) <= limit
                    and value.isprintable(), "插件名称或简介不合规")
    require(isinstance(item, dict) and set(item) == keys, "插件字段不完整或未知")
    for key in keys - {"abis", "versionCode", "minSdk", "minHostProtocol", "maxHostProtocol", "sizeBytes"}:
        require(type(item[key]) is str, "插件文本字段格式有误")
    for key in ("versionCode", "minSdk", "minHostProtocol", "maxHostProtocol", "sizeBytes"):
        require(type(item[key]) is int and item[key] > 0, "插件数值字段格式有误")
    plugin = item["id"]
    prefix = "com.promenar.infinity.pluginlab." if lab else "com.promenar.infinity.plugin."
    require(re.fullmatch(r"[a-z][a-z0-9_]{0,62}", plugin)
            and item["packageName"] == prefix + plugin, "插件 ID 或包名不匹配")
    require(item["sizeBytes"] <= (LEGACY_APK if protocol_of(item) == 1 else 2**63 - 1), "插件体积超过协议上限")
    require(item["minSdk"] == 31 and item["versionCode"] <= 2100000000, "系统或版本号不符")
    require(re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", item["versionName"]), "版本名不符")
    require(item["certSha256"] == cert and re.fullmatch(DIGEST, item["sha256"]), "证书或内容摘要不符")
    abis = item["abis"]
    require(abis in ([], ["arm64-v8a"]) and (plugin != "office" or not abis)
            and (plugin != "runtime" or abis), "插件 ABI 不合规")
    filename = item["filename"]
    require(re.fullmatch(SEGMENT + r"\.apk", filename), "APK 文件名不合规")
    if not lab:
        require(not re.search(r"debug|pluginlab", filename, re.I), "实验包不得发布")
        require(re.fullmatch(re.escape(DOWNLOAD) + SEGMENT + "/" + re.escape(filename), item["url"])
                or item["url"] == website_url(item), "仅允许指定 GitHub Release 或绑定整包摘要的官网首块地址")


def inspect_apk(plugin, apk, args, tag):
    protocol = getattr(args, "protocol", 1)
    require(apk.is_file() and not apk.is_symlink() and (protocol != 1 or apk.stat().st_size <= LEGACY_APK),
            "当前候选 APK 须为协议大小限制内的普通文件")
    original = apk.stat()
    path = str(apk.resolve())
    cert = signer(sdk(args.build_tools, "apksigner", "verify", "--verbose", "--print-certs", path), args.lab)
    require(cert == args.cert_sha256, "签名与本机信任输入不符")
    info = badging(sdk(args.build_tools, "aapt2", "dump", "badging", path), args.lab)
    permissions = sdk(args.build_tools, "aapt2", "dump", "permissions", path)
    require(re.fullmatch(r"package: [A-Za-z0-9._]+", permissions.strip()),
            "资源型插件不能声明或请求权限")
    tree = sdk(args.build_tools, "aapt2", "dump", "xmltree", "--file", "AndroidManifest.xml", path)
    elements = re.findall(r"^\s*E: (\S+)", tree, re.M)
    require(elements.count("application") == 1 and elements.count("activity") <= 1 and
            set(elements) <= {"manifest", "uses-sdk", "application", "activity", "intent-filter", "action"} and
            re.findall(r":hasCode\(0x0101000c\)=(\S+)", tree) == ["false"],
            "只接受无 DEX 的资源插件")
    if "activity" in elements:
        # 跨应用查询需要可发现的标记。仅允许系统权限保护的空 Activity，宿主不启动它。
        marker = tree.split("E: activity ", 1)[-1]
        action = "com.promenar.infinity." + ("pluginlab" if args.lab else "plugin") + ".DISCOVER"
        require(elements.count("intent-filter") == elements.count("action") == 1 and
                re.findall(r':name\(0x01010003\)="([^"]+)"', marker) == ["android.app.Activity", action] and
                re.findall(r':permission\(0x01010006\)="([^"]+)"', marker) == ["android.permission.DUMP"] and
                re.findall(r":exported\(0x01010010\)=(\S+)", marker) == ["true"],
                "发现标记不合规")
    descriptor = signed_descriptor(apk, plugin, info["abis"])
    require(protocol_of(descriptor) <= protocol, "此目录不支持该插件协议")
    digest = hashlib.sha256()
    with apk.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    current = apk.stat()
    require(original.st_ino == current.st_ino and original.st_size == current.st_size
            and original.st_ctime_ns == current.st_ctime_ns, "核验时 APK 已改变")
    item = dict(**descriptor, **info, certSha256=cert, filename=apk.name,
                sha256=digest.hexdigest(), sizeBytes=current.st_size)
    if not args.lab:
        item["url"] = website_url(item) if tag is None else f"{DOWNLOAD}{tag}/{apk.name}"
    check_item(item, args.lab, args.cert_sha256)
    return item


def load_index(path, lab, cert, protocol=1):
    doc = json.loads(path.read_text("utf-8"), object_pairs_hook=unique_object)
    require(isinstance(doc, dict) and set(doc) == {"schemaVersion", "channel", "plugins"}
            and type(doc["schemaVersion"]) is int and doc["schemaVersion"] == 1
            and doc["channel"] == ("lab" if lab else "release") and isinstance(doc["plugins"], list),
            "目录格式或渠道不符")
    records = {}
    for entry in doc["plugins"]:
        check_item(entry, lab, cert)
        require(lab or protocol == 2 or entry["url"] != website_url(entry), "官网分块须使用新版目录")
        require(protocol_of(entry) <= protocol, "此目录不支持该插件协议")
        require(entry["id"] not in records, "目录包含重复插件")
        records[entry["id"]] = entry
    return records


def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    commands = cli.add_subparsers(dest="mode", required=True)
    build = commands.add_parser("build", help="生成本地目录，不上传 APK")
    build.add_argument("--listing", action="append", nargs=3, metavar=("ID", "TITLE", "SUMMARY"),
                       default=[], help="可选的官方目录名称与单行简介")
    build.add_argument("--output", type=Path, required=True)
    hosting = build.add_mutually_exclusive_group()
    hosting.add_argument("--tag", help="GitHub Release 标签，仅正式目录使用")
    hosting.add_argument("--website", action="store_true", help="新版正式目录使用官网分块地址")
    verify = commands.add_parser("verify", help="按目录和本机信任输入复核已下载 APK")
    verify.add_argument("--index", type=Path, required=True)
    for sub in (build, verify):
        sub.add_argument("--protocol", type=int, choices=(1, 2), default=1)
        sub.add_argument("--apk", action="append", required=True, metavar="ID=PATH")
        sub.add_argument("--cert-sha256", required=True, type=str.lower)
        sub.add_argument("--build-tools", type=Path, help="Android SDK Build Tools 目录，默认从 PATH 查找")
        sub.add_argument("--lab", action="store_true", help="仅用于本地演练")
    args = cli.parse_args(argv)
    require(re.fullmatch(DIGEST, args.cert_sha256), "本机信任输入须为 64 位十六进制证书摘要")
    writing = args.mode == "build"
    path = (args.output if writing else args.index).resolve()
    baseline = path
    if writing:
        if args.lab:
            require(not args.tag and not args.website and path.name == "index.json" and ROOT / "artifacts" in path.parents,
                    "实验目录只允许写入项目 artifacts 下的 index.json，禁止使用发布标签")
        else:
            legacy = ROOT / "website/public/plugins/index.json"
            target = legacy if args.protocol == 1 else legacy.with_name("index-v2.json")
            require(path == target, "正式目录须使用协议对应的路径")
            if args.protocol == 2 and not path.exists():
                baseline = legacy
            require(baseline.is_file(), "正式目录须保留仓库既有基线")
            if args.website:
                require(args.protocol == 2, "官网分块须使用新版目录")
            else:
                require(args.tag and re.fullmatch(SEGMENT, args.tag), "发布标签不合规")
    records = {} if writing and args.lab and not path.exists() else load_index(
        baseline, args.lab, args.cert_sha256, args.protocol if baseline == path else 1)
    listings = {}
    for identifier, title, summary in getattr(args, "listing", []):
        require(not args.lab and identifier not in listings, "目录文案重复或渠道错误")
        listings[identifier] = dict(title=title, summary=summary)
    seen = set()
    for spec in args.apk:
        plugin, delimiter, filename = spec.partition("=")
        require(delimiter and filename and plugin not in seen, "候选应为不重复的 ID=PATH")
        seen.add(plugin)
        old = records.get(plugin)
        if writing:
            tag = args.tag
        else:
            require(old, "插件未收录")
            tag = None if args.lab or old["url"] == website_url(old) else old["url"].split("/")[-2]
        item = inspect_apk(plugin, Path(filename), args, tag)
        if plugin in listings:
            item.update(listings[plugin])
        elif old and "title" in old:
            item.update(title=old["title"], summary=old["summary"])
        check_item(item, args.lab, args.cert_sha256)
        if not writing:
            require(item == old, "本地 APK 与目录不符")
        elif old:
            baseline_item = dict(old, url=website_url(old)) if args.website else old
            require(item["versionCode"] > old["versionCode"] or item == baseline_item, "禁止版本回退或同版本替换")
        records[plugin] = item
    if writing:
        require(listings.keys() <= seen, "目录文案缺少对应 APK")
        entries = [records[key] for key in sorted(records)]
        if not args.lab:
            require(len({item["url"] for item in entries}) == len(entries), "重复的发布资产地址")
        doc = dict(schemaVersion=1, channel="lab" if args.lab else "release", plugins=entries)
        path.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile("w", dir=path.parent, encoding="utf-8", delete=False) as tmp:
            json.dump(doc, tmp, indent=2, ensure_ascii=False)
            tmp.write("\n")
        Path(tmp.name).replace(path)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.TimeoutExpired) as exc:
        sys.exit(f"插件目录校验失败：{exc}")
