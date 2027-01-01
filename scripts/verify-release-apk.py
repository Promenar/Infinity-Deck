#!/usr/bin/env python3
"""验证 Infinity Deck 发行 APK 的渠道制品、完整性、版本、签名与常见秘密泄漏。"""

from __future__ import annotations

import argparse
import hashlib
import io
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import zipfile


# 为多 ABI ONNX Runtime、侧载 llama.cpp 与 Linux 运行时保留有界空间。
MAX_APK_BYTES = 160 * 1024 * 1024
READ_CHUNK_BYTES = 1024 * 1024
SCAN_OVERLAP_BYTES = 512
MAX_ZIP_ENTRIES = 100_000
MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES = 512 * 1024 * 1024
MAX_ZIP_TOTAL_UNCOMPRESSED_BYTES = 1024 * 1024 * 1024
MAX_SUSPICIOUS_COMPRESSION_RATIO = 1_000
MIN_RATIO_CHECK_BYTES = 1024 * 1024

SENSITIVE_PATTERNS: tuple[tuple[str, re.Pattern[bytes]], ...] = (
    ("macOS 用户绝对路径", re.compile(rb"/Users/[A-Za-z0-9._-]+/")),
    # /home/session 是 Linux 会话在 Alpine 内的固定会话目录，不是构建机或用户路径。
    ("Linux 用户绝对路径", re.compile(rb"/home/(?!session/)[A-Za-z0-9._-]+/")),
    ("Windows 本机绝对路径", re.compile(rb"(?i)[A-Z]:[\\/](?:Users|Infinity Deck)[\\/]")),
    ("本机 secure_env 路径", re.compile(rb"(?i)(?:secure_env|promenar\.keystore|secure\.properties)")),
    (
        "Authorization Bearer 凭证",
        re.compile(rb"(?i)Authorization\s*[:=]\s*Bearer\s+[A-Za-z0-9._~+/=-]{8,}"),
    ),
    (
        "完整私钥 PEM 材料",
        re.compile(
            rb"-----BEGIN (?:RSA |EC |DSA |OPENSSH |ENCRYPTED )?PRIVATE KEY-----"
            rb"[\r\n ]+[A-Za-z0-9+/=\r\n ]{64,}"
            rb"-----END (?:RSA |EC |DSA |OPENSSH |ENCRYPTED )?PRIVATE KEY-----"
        ),
    ),
    ("疑似 OpenAI 兼容密钥", re.compile(rb"sk-[A-Za-z0-9_-]{20,}")),
    ("疑似 Google API 密钥", re.compile(rb"AIza[A-Za-z0-9_-]{35}")),
    ("疑似 Groq API 密钥", re.compile(rb"gsk_[A-Za-z0-9_-]{20,}")),
    ("疑似 xAI API 密钥", re.compile(rb"xai-[A-Za-z0-9_-]{20,}")),
    ("Prompt 测试 fixture", re.compile(rb"(?i)INFINITY_PROMPT_FIXTURE\s*[:=]")),
    ("响应测试 fixture", re.compile(rb"(?i)INFINITY_RESPONSE_FIXTURE\s*[:=]")),
    ("WebDAV 明文口令 fixture", re.compile(rb"(?i)WEBDAV_PASSWORD_FIXTURE\s*[:=]")),
    (
        "WebDAV 明文口令",
        re.compile(rb'''(?i)webdav[_-]?password["']?\s*[:=]\s*["'][^"'\s]{8,}["']'''),
    ),
    ("WebDAV 测试 URL fixture", re.compile(rb"(?i)INFINITY_WEBDAV_TEST_URL\s*[:=]")),
    (
        "URL 内嵌明文口令",
        re.compile(rb"(?i)https?://[^\s/:@]{1,64}:[^\s/@]{4,128}@"),
    ),
    (
        "私网或 CGNAT 测试地址",
        re.compile(
            rb"(?<!\d)(?:10(?:\.\d{1,3}){3}|192\.168(?:\.\d{1,3}){2}|"
            rb"172\.(?:1[6-9]|2\d|3[01])(?:\.\d{1,3}){2}|"
            rb"100\.(?:6[4-9]|[7-9]\d|1[01]\d|12[0-7])(?:\.\d{1,3}){2})(?!\d)"
        ),
    ),
)

# 打包的官方 CPython（构建时按 SHA-256 校验）自带上游内容：python.org 构建机 runner 用户的路径、
# ipaddress/random/urllib 中的保留地址常量与文档示例、venv 的 PowerShell 激活脚本。
# 只对这些条目放行这些具体值；凭据类模式与其它用户路径照常报警，自编译的 libnxpython.so 不在豁免内。
UPSTREAM_BUILD_PATHS: dict[str, re.Pattern[bytes]] = {
    "macOS 用户绝对路径": re.compile(rb"/Users/runner/"),
    "Linux 用户绝对路径": re.compile(rb"/home/runner/"),
}
PACKAGED_PYTHON_LIBRARY_PATTERN = re.compile(
    r"lib/[^/]+/(?:libpyext_[A-Za-z0-9_]+|libpython3\.\d+|lib[a-z0-9]+_python)\.so\Z"
)
PACKAGED_PYTHON_STDLIB_PATTERN = re.compile(r"lib/[^/]+/libpystdlib\.so\Z")
STDLIB_ALLOWANCES: dict[str, re.Pattern[bytes]] = {
    **UPSTREAM_BUILD_PATHS,
    "Windows 本机绝对路径": re.compile(rb"(?i)C:[\\/]Users[\\/]"),
    "私网或 CGNAT 测试地址": re.compile(rb".+", re.DOTALL),
}

# 内置 git 的纯 Python 依赖（PyPI wheel，构建时按 SHA-256 校验）：urllib3 文档示例中的占位口令 URL。
PACKAGED_PYTHON_SITE_PATTERN = re.compile(r"lib/[^/]+/libpysite\.so\Z")
SITE_ALLOWANCES: dict[str, re.Pattern[bytes]] = {
    "URL 内嵌明文口令": re.compile(rb"https?://username:password@"),
}

# 内置 Tailscale 节点（app/tailnet 的 Go 程序，依赖由 go.sum 固定）：Go 符号表中相邻的小写标识符会拼出 sk- 前缀，
# Tailscale 与 Go 标准库中的保留地址段常量（含 MagicDNS 解析地址 100.100.100.100 与 ChromeOS ARC 网段）。
# 只对 libnxtailnet.so 放行这些具体值；真实 API 密钥含大写或数字，口令 URL、用户路径等其它模式照常报警。
PROXY_BINARY_PATTERN = re.compile(r"lib/([^/]+)/libnxproxy\.so\Z")
TAILNET_BINARY_PATTERN = re.compile(r"lib/([^/]+)/libnxtailnet\.so\Z")
TAILNET_ALLOWANCES: dict[str, re.Pattern[bytes]] = {
    # Go 链接器合并的静态串中，available-version 紧邻 html 实体名 DiacriticalAcute；真实 API 密钥含数字或随机大小写混合，仍照常拦截。
    "疑似 OpenAI 兼容密钥": re.compile(rb"sk-[a-z-]+(?:DiacriticalAcute)?"),
    "私网或 CGNAT 测试地址": re.compile(
        rb"10\.0\.0\.0|100\.64\.0\.0|172\.16\.0\.0|192\.168\.0\.0|100\.115\.92\.0|100\.100\.100\.100|10\.[02]76\.76\.10"
    ),
}
# 由固定 Go 版本交叉构建两个 ABI 后核对。只允许具体公开静态字串的指纹，
# 两段分别来自 Go 合并的产品标识字符串，另外两段来自 OpenSSH 算法名。
PROXY_GO_IDENTIFIER_HASHES = {
    "7c037569ef0a6dc319fdd63a34e92c9927173c7e9b84b9ce4ee5227e90061da2",
    "36d591ec0a4d5a689c615a87c5f555d9b9a14c1ad2a5a72d6c89e6cca119432e",
    "b12c7307b55a67d1701d94890611bf9605785942351afe051978e0a23888ab47",
    "3ba30ddc57c5e012f28276fa224e3485067a139cd220da03b730060afb01b2b9",
}
# Tailnet 旁路基址，以及上游 TLS User-Agent 中的浏览器版本号。
PROXY_GO_ADDRESS_ALLOWANCES = re.compile(rb"100\.64\.0\.0|10\.0\.649\.0")
# DEX 中的专用 NO_PROXY 值只豁免这段完整的固定 CIDR 列表。
APP_PROXY_BYPASS_SETTING = b"localhost,127.0.0.1,::1,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,100.64.0.0/10"

# 应用 dex：
# 1. 视觉实验室的虚构 Tailscale 设备使用固定的 100.101.7.0/24 地址（ui/lab/tailnet/LabTailnet.kt）；
# 2. 跨设备同步遗留远端占位路径识别使用固定的 /home/.infinity-unbound-remote/ 哨兵前缀（WorkspaceDomainApplier.kt）。
# 只对 classes*.dex 放行这两个精确字面模式；其它私网/CGNAT 地址与用户目录路径照常报警。
# DEX 的 TYPE_LIST 段仅存连续 uint16 类型索引（不含任何字符串或字节数组常量），在大型 DEX 中可能巧合编码出
# 如 "10.0.0.0" 的 ASCII 字节；仅在完整校验 DEX 头、map_list 与每条 type_list 结构合法后才跳过该纯索引段。
APP_DEX_PATTERN = re.compile(r"classes\d*\.dex\Z")
APP_DEX_ALLOWANCES: dict[str, re.Pattern[bytes]] = {
    "私网或 CGNAT 测试地址": re.compile(rb"100\.101\.7\.\d{1,3}"),
    "Linux 用户绝对路径": re.compile(rb"/home/\.infinity-unbound-remote/"),
}
DEX_MAGIC_PATTERN = re.compile(rb"dex\n0[34]\d\x00")
DEX_HEADER_SIZE = 0x70
DEX_ENDIAN_CONSTANT = 0x12345678
DEX_TYPE_HEADER_ITEM = 0x0000
DEX_TYPE_MAP_LIST = 0x1000
DEX_TYPE_TYPE_LIST = 0x1001
# ELF e_machine：每个带打包 Python 的 ABI 都须有对应架构的 Go 可执行文件。
ANDROID_ELF_MACHINES = {"arm64-v8a": 183, "x86_64": 62}

# 精简内置 FFmpeg/ffprobe 共享库清单（随 arm64-v8a 发行）。
PACKAGED_FFMPEG_LIBRARIES: tuple[str, ...] = (
    "libnxffmpeg.so",
    "libnxffprobe.so",
    "libavcodec_nxff.so",
    "libavfilter_nxff.so",
    "libavformat_nxff.so",
    "libavutil_nxff.so",
    "libswresample_nxff.so",
    "libswscale_nxff.so",
)

PACKAGED_HOST_TOOL_LIBRARIES = (
    "libnxgit.so", "libnxgit-remote-https.so", "libnxgitssh.so", "libnxrg.so",
    "libnxfd.so", "libnxjq.so", "libnxsqlite3.so", "libnxzstd.so",
    "libnxbsdtar.so", "libnxrsync.so", "libnxtoolshim.so",
)
HOST_TOOL_ABI_DIRECTORY = "lib/arm64-v8a/"

# 打包 Python 须带构建期预编译的哈希 pyc：缺少时每次启动解释器都重新编译，内置 git 与 Git 面板在真机上慢约十倍。
PYTHON_BYTECODE_MODULES: dict[str, tuple[str, ...]] = {
    "libpystdlib.so": ("os.pyc", "encodings/__init__.pyc", "sitecustomize.pyc"),
    "libpysite.so": ("infinity_git.pyc", "dulwich/__init__.pyc", "dulwich/repo.pyc"),
}
PYTHON_BYTECODE_ENTRY_PATTERN = re.compile(r"lib/([^/]+)/(libpystdlib\.so|libpysite\.so)\Z")
# PEP 552 标志位：bit0 为哈希 pyc、bit1 为需要核对源码；打包 zip 只读安装，使用不核对源码的哈希 pyc。
UNCHECKED_HASH_PYC_FLAGS = 0b01

LOCAL_INFERENCE_LIBRARY_PATTERN = re.compile(
    r"(?:libinfinity_llama|libllama.*|libggml.*)\.so\Z",
    re.IGNORECASE,
)
BASELINE_PROFILE_ASSET = "assets/dexopt/baseline.prof"


class VerificationError(RuntimeError):
    pass


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--expected-package", required=True)
    parser.add_argument("--expected-version-code", required=True)
    parser.add_argument("--expected-version-name", required=True)
    parser.add_argument("--expected-cert-sha256", required=True)
    parser.add_argument("--checksum-output", type=Path)
    parser.add_argument("--max-size-bytes", type=int, default=MAX_APK_BYTES)
    parser.add_argument("--distribution", choices=("sideload", "play"), default="sideload")
    return parser.parse_args()


def normalize_digest(value: str) -> str:
    return re.sub(r"[^0-9a-fA-F]", "", value).lower()


def android_build_tools_version(path: Path) -> tuple[int, ...]:
    numbers = re.findall(r"\d+", path.parent.name)
    return tuple(int(number) for number in numbers) if numbers else (0,)


def find_android_tool(name: str) -> Path:
    direct = shutil.which(name)
    if direct:
        return Path(direct)

    roots = [os.environ.get("ANDROID_SDK_ROOT"), os.environ.get("ANDROID_HOME")]
    candidates: list[Path] = []
    for raw_root in roots:
        if not raw_root:
            continue
        build_tools = Path(raw_root) / "build-tools"
        if build_tools.is_dir():
            candidates.extend(build_tools.glob(f"*/{name}"))
            candidates.extend(build_tools.glob(f"*/{name}.bat"))
            candidates.extend(build_tools.glob(f"*/{name}.exe"))
    if not candidates:
        raise VerificationError(f"找不到 Android SDK 工具：{name}")
    return max(candidates, key=android_build_tools_version)


def run_tool(command: list[str]) -> str:
    effective_command = command
    if os.name == "nt" and Path(command[0]).suffix.lower() in {".bat", ".cmd"}:
        effective_command = ["cmd.exe", "/d", "/s", "/c", subprocess.list2cmdline(command)]
    completed = subprocess.run(
        effective_command,
        check=False,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )
    if completed.returncode != 0:
        raise VerificationError(f"工具执行失败：{Path(command[0]).name}（退出码 {completed.returncode}）")
    return completed.stdout


def verify_file_size(apk: Path, max_size_bytes: int) -> int:
    size = apk.stat().st_size
    if size <= 0 or size > max_size_bytes:
        raise VerificationError(f"APK 大小不合规：{size} bytes，上限 {max_size_bytes} bytes")
    return size


def verify_zip_entries(entries) -> None:
    entries = list(entries)
    if len(entries) > MAX_ZIP_ENTRIES:
        raise VerificationError(f"APK ZIP 条目过多：{len(entries)}")

    total_uncompressed = 0
    for info in entries:
        if info.is_dir():
            continue
        if info.file_size < 0 or info.compress_size < 0:
            raise VerificationError(f"APK ZIP 条目大小无效：{info.filename}")
        total_uncompressed += info.file_size
        if info.file_size > MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES:
            raise VerificationError(f"APK ZIP 条目解压规模异常：{info.filename}")
        if (
            info.file_size >= MIN_RATIO_CHECK_BYTES
            and info.file_size > max(info.compress_size, 1) * MAX_SUSPICIOUS_COMPRESSION_RATIO
        ):
            raise VerificationError(f"APK ZIP 条目压缩率异常：{info.filename}")
    if total_uncompressed > MAX_ZIP_TOTAL_UNCOMPRESSED_BYTES:
        raise VerificationError(f"APK ZIP 总解压规模异常：{total_uncompressed} bytes")


def verify_zip(apk: Path) -> None:
    try:
        with zipfile.ZipFile(apk) as archive:
            verify_zip_entries(archive.infolist())
            corrupt = archive.testzip()
    except (OSError, zipfile.BadZipFile) as error:
        raise VerificationError("APK 不是有效 ZIP 文件") from error
    if corrupt is not None:
        raise VerificationError(f"APK ZIP 条目损坏：{corrupt}")


def verify_baseline_profile(apk: Path) -> None:
    """确认 Release APK 包含非空 ART 基线配置文件 assets/dexopt/baseline.prof。"""
    with zipfile.ZipFile(apk) as archive:
        entries = {
            info.filename.replace("\\", "/"): info
            for info in archive.infolist()
            if not info.is_dir()
        }
    info = entries.get(BASELINE_PROFILE_ASSET)
    if info is None:
        raise VerificationError(f"APK 缺少 ART 基线配置文件：{BASELINE_PROFILE_ASSET}")
    if info.file_size <= 0:
        raise VerificationError(f"APK 中的 ART 基线配置文件为空：{BASELINE_PROFILE_ASSET}")


def verify_local_inference_artifacts(apk: Path, distribution: str) -> None:
    """两渠道禁止捆绑 GGUF，仅侧载的 64 位 ABI 含 llama.cpp JNI。"""
    with zipfile.ZipFile(apk) as archive:
        names = {info.filename.replace("\\", "/") for info in archive.infolist()}
    supported_abis = {"arm64-v8a", "x86_64"}
    allowed_bridges = {f"lib/{abi}/libinfinity_llama.so" for abi in supported_abis} if distribution == "sideload" else set()
    forbidden = []
    for name in names:
        basename = name.rsplit("/", 1)[-1]
        if basename.lower().endswith(".gguf") or (LOCAL_INFERENCE_LIBRARY_PATTERN.fullmatch(basename) and name not in allowed_bridges):
            forbidden.append(name)
    if forbidden:
        raise VerificationError(f"APK 包含禁用的本地推理制品：{', '.join(sorted(forbidden))}")
    if distribution == "sideload":
        abis = {"arm64-v8a"} | {abi for abi in supported_abis if f"lib/{abi}/libinfinity_workspace_fs.so" in names}
        missing = {f"lib/{abi}/libinfinity_llama.so" for abi in abis} - names
        if missing:
            raise VerificationError(f"侧载 APK 缺少本地推理制品：{', '.join(sorted(missing))}")


def verify_recording_artifacts(apk: Path) -> None:
    """确认听写词表、语音活动检测及原生运行时完整，X-ASR 权重由应用按需下载。"""
    assets = {
        "bpe.vocab": "28fc94d67aae53d8c58010fcfb16fc8c2f8dd263e03f3490c98210e354e8f914",
        "silero_vad.onnx": "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6",
    }
    with zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        forbidden = {name for name in names if name.rsplit("/", 1)[-1] in {
            "encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt",
        }}
        if forbidden:
            raise VerificationError(f"APK 包含听写模型权重：{', '.join(sorted(forbidden))}")
        abis = {"arm64-v8a"} | {name.split("/")[1] for name in names if name.endswith("/libinfinity_workspace_fs.so")}
        libraries = ("libonnxruntime.so", "libsherpa-onnx-jni.so", "libsherpa-onnx-c-api.so", "libsherpa-onnx-cxx-api.so")
        required = {f"lib/{abi}/{lib}" for abi in abis for lib in libraries}
        required.update(f"assets/asr/{name}" for name in assets)
        if missing := required - names:
            raise VerificationError(f"APK 缺少离线听写制品：{', '.join(sorted(missing))}")
        for name, expected in assets.items():
            digest = hashlib.sha256()
            with archive.open(f"assets/asr/{name}") as stream:
                for chunk in iter(lambda: stream.read(READ_CHUNK_BYTES), b""):
                    digest.update(chunk)
            if digest.hexdigest() != expected:
                raise VerificationError(f"离线听写模型摘要不符：{name}")


def verify_linux_runtime(apk: Path, distribution: str, properties: Path | None = None) -> None:
    """侧载要求完整 Linux 制品与固定摘要；Play 禁止携带 Linux 资产或原生程序。"""
    properties = properties or Path(__file__).resolve().parents[1] / "native-ui/app/linux/linux-runtime.properties"
    with zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        linux_entries = {name for name in names if name.startswith("assets/linux/") or
                         re.fullmatch(r"lib/[^/]+/libnxproot(?:-loader)?\.so", name)}
        if distribution == "play":
            if linux_entries:
                raise VerificationError("Play APK 包含 Linux 运行时制品")
            return
        if distribution != "sideload":
            raise VerificationError("未知发行渠道")
        values = dict(line.split("=", 1) for line in properties.read_text(encoding="utf-8").splitlines()
                      if line.strip() and not line.lstrip().startswith("#"))
        asset = "assets/" + values["alpine.asset"]
        required = {"lib/arm64-v8a/libnxproot.so", "lib/arm64-v8a/libnxproot-loader.so", asset}
        missing = required - names
        if missing:
            raise VerificationError(f"侧载 APK 缺少 Linux 制品：{', '.join(sorted(missing))}")
        digest = hashlib.sha256()
        with archive.open(asset) as stream:
            for chunk in iter(lambda: stream.read(READ_CHUNK_BYTES), b""):
                digest.update(chunk)
        if digest.hexdigest() != values["alpine.sha256"].strip().lower():
            raise VerificationError("Linux rootfs asset SHA-256 不符")


def verify_packaged_python_bytecode(apk: Path) -> None:
    """确认每个 ABI 的打包 Python zip 带有关键模块的不核对源码哈希 pyc，且同一 ABI 内 magic 一致。"""
    abis: dict[str, dict[str, bytes]] = {}
    libraries: dict[str, set[str]] = {}
    problems: list[str] = []
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            match = PYTHON_BYTECODE_ENTRY_PATTERN.fullmatch(info.filename.replace("\\", "/"))
            if match is None:
                continue
            abi, library = match.groups()
            libraries.setdefault(abi, set()).add(library)
            try:
                with zipfile.ZipFile(io.BytesIO(archive.read(info))) as packaged:
                    names = set(packaged.namelist())
                    for module in PYTHON_BYTECODE_MODULES[library]:
                        if module not in names:
                            problems.append(f"{abi}/{library} 缺少 {module}")
                            continue
                        header = packaged.read(module)[:8]
                        if len(header) < 8 or int.from_bytes(header[4:8], "little") != UNCHECKED_HASH_PYC_FLAGS:
                            problems.append(f"{abi}/{library} 的 {module} 不是不核对源码的哈希 pyc")
                            continue
                        abis.setdefault(abi, {})[f"{library}:{module}"] = header[:4]
            except zipfile.BadZipFile:
                problems.append(f"{abi}/{library} 不是有效 zip")
    if not libraries:
        problems.append("APK 未包含打包 Python")
    for abi, present in sorted(libraries.items()):
        for library in sorted(set(PYTHON_BYTECODE_MODULES) - present):
            problems.append(f"{abi} 缺少 {library}")
    for abi, headers in sorted(abis.items()):
        if len(set(headers.values())) > 1:
            problems.append(f"{abi} 打包 Python 的 pyc magic 不一致")
    if problems:
        raise VerificationError("打包 Python 字节码校验失败：" + "；".join(sorted(problems)))


def verify_tailnet_binary(apk: Path) -> None:
    """确认每个带打包 Python 的 ABI 都有内置 Tailscale 可执行文件，且是对应架构的 ELF。"""
    verify_go_binary(apk, TAILNET_BINARY_PATTERN, "libnxtailnet.so", "内置 Tailscale")


def verify_proxy_binary(apk: Path) -> None:
    """确认每个带打包 Python 的 ABI 都有对应架构的内置代理。"""
    verify_go_binary(apk, PROXY_BINARY_PATTERN, "libnxproxy.so", "内置代理")


def verify_go_binary(apk: Path, pattern: re.Pattern[str], filename: str, component: str) -> None:
    python_abis: set[str] = set()
    binaries: dict[str, bytes] = {}
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            name = info.filename.replace("\\", "/")
            python = PYTHON_BYTECODE_ENTRY_PATTERN.fullmatch(name)
            if python is not None:
                python_abis.add(python.group(1))
            binary = pattern.fullmatch(name)
            if binary is not None:
                with archive.open(info) as stream:
                    binaries[binary.group(1)] = stream.read(20)
    problems: list[str] = []
    if not binaries:
        problems.append(f"APK 未包含 {filename}")
    for abi in sorted(python_abis - set(binaries)):
        problems.append(f"{abi} 缺少 {filename}")
    for abi, header in sorted(binaries.items()):
        expected = ANDROID_ELF_MACHINES.get(abi)
        if len(header) < 20 or header[:4] != b"\x7fELF":
            problems.append(f"{abi}/{filename} 不是 ELF 可执行文件")
        elif expected is None or int.from_bytes(header[18:20], "little") != expected:
            problems.append(f"{abi}/{filename} 的架构与 ABI 不符")
    if problems:
        raise VerificationError(f"{component}校验失败：" + "；".join(problems))


def verify_packaged_ffmpeg(apk: Path) -> None:
    """确认 arm64-v8a 发行包带有完整的内置精简 FFmpeg/ffprobe 共享库，且均为 AArch64 ELF。"""
    has_arm64_python = False
    headers: dict[str, bytes] = {}
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            name = info.filename.replace("\\", "/")
            if name in {"lib/arm64-v8a/libpystdlib.so", "lib/arm64-v8a/libpysite.so"}:
                has_arm64_python = True
            if name.startswith("lib/arm64-v8a/"):
                basename = name.rsplit("/", 1)[-1]
                if basename in PACKAGED_FFMPEG_LIBRARIES:
                    with archive.open(info) as stream:
                        headers[basename] = stream.read(20)
    if not has_arm64_python and not headers:
        return
    problems: list[str] = []
    for lib in PACKAGED_FFMPEG_LIBRARIES:
        header = headers.get(lib)
        if header is None:
            problems.append(f"arm64-v8a 缺少 {lib}")
        elif len(header) < 20 or header[:4] != b"\x7fELF":
            problems.append(f"arm64-v8a/{lib} 不是 ELF 二进制文件")
        elif int.from_bytes(header[18:20], "little") != ANDROID_ELF_MACHINES["arm64-v8a"]:
            problems.append(f"arm64-v8a/{lib} 的架构不是 arm64-v8a")
    if problems:
        raise VerificationError("内置 FFmpeg 校验失败：" + "；".join(problems))


def verify_host_tool_elf(stream, size: int, library: str) -> None:
    """检查 AArch64 可执行 ELF、入口、内存段与解释器。"""
    header = stream.read(64)
    if len(header) != 64 or header[:7] != b"\x7fELF\x02\x01\x01":
        raise VerificationError("不是 64 位小端 ELF64")
    elf_type, machine, version, entry, phoff = struct.unpack_from("<HHIQQ", header, 16)
    ehsize, phentsize, phnum = struct.unpack_from("<HHH", header, 52)
    is_shim = library == "libnxtoolshim.so"
    if machine != ANDROID_ELF_MACHINES["arm64-v8a"]:
        raise VerificationError("架构不是 arm64-v8a")
    if (elf_type != 3 and (not is_shim or elf_type != 2)) or version != 1 or not entry:
        raise VerificationError("ELF 类型或执行入口无效")
    if ehsize != 64 or phentsize != 56 or not phnum or phoff < ehsize or phoff + phnum * phentsize > size:
        raise VerificationError("ELF 程序头无效")

    stream.seek(phoff)
    interpreter = None
    entry_is_executable = False
    for _ in range(phnum):
        program = stream.read(phentsize)
        if len(program) != phentsize:
            raise VerificationError("ELF 程序头截断")
        kind, flags, offset, address, _, filesz, memsz, align = struct.unpack("<IIQQQQQQ", program)
        if offset + filesz > size:
            raise VerificationError("ELF 段超出文件")
        if kind == 1:  # PT_LOAD
            if align < 16384 or align & (align - 1) or (address - offset) % align:
                raise VerificationError("PT_LOAD 未按至少 16 KiB 对齐")
            if flags & 3 == 3:
                raise VerificationError("PT_LOAD 为 W+X")
            if filesz > memsz:
                raise VerificationError("PT_LOAD 文件大小超过内存大小")
            entry_is_executable |= (flags & 1) != 0 and address <= entry < address + filesz
        elif kind == 3:  # PT_INTERP
            if is_shim or interpreter is not None or filesz != len(b"/system/bin/linker64\0"):
                raise VerificationError("ELF 解释器不符合运行环境")
            interpreter = offset
        elif kind == 0x6474E551 and flags & 1:  # PT_GNU_STACK
            raise VerificationError("ELF 要求可执行栈")

    if not entry_is_executable:
        raise VerificationError("ELF 执行入口不在可执行段内")
    if not is_shim:
        if interpreter is None:
            raise VerificationError("缺少 Android ELF 解释器")
        stream.seek(interpreter)
        if stream.read(len(b"/system/bin/linker64\0")) != b"/system/bin/linker64\0":
            raise VerificationError("ELF 解释器不是 Android linker64")


def verify_packaged_host_tools(apk: Path, distribution: str) -> None:
    """侧载 arm64 APK 必须带完整工具集，Play APK 禁止所有新增工具。"""
    problems: list[str] = []
    seen: set[str] = set()
    has_arm64 = False
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            name = info.filename.replace("\\", "/")
            has_arm64 |= name.startswith(HOST_TOOL_ABI_DIRECTORY) and name.endswith(".so")
            library = name.rsplit("/", 1)[-1].lower()
            if library not in PACKAGED_HOST_TOOL_LIBRARIES:
                continue
            if distribution == "play":
                problems.append(f"play 不得包含 {name}")
                continue
            if info.filename != HOST_TOOL_ABI_DIRECTORY + library or library in seen:
                problems.append(f"工具路径无效或重复：{name}")
                continue
            seen.add(library)
            if info.compress_type != zipfile.ZIP_DEFLATED:
                problems.append(f"{name} 须压缩存放以便安装时解压")
                continue
            try:
                with archive.open(info) as stream:
                    verify_host_tool_elf(stream, info.file_size, library)
            except VerificationError as error:
                problems.append(f"{name}：{error}")
    if distribution == "sideload" and has_arm64:
        problems.extend(f"arm64-v8a 缺少 {lib}" for lib in PACKAGED_HOST_TOOL_LIBRARIES if lib not in seen)
    if problems:
        raise VerificationError("内置宿主工具校验失败：" + "；".join(problems))


def parse_badging(output: str) -> dict[str, str]:
    package_lines = [line for line in output.splitlines() if line.startswith("package: ")]
    if len(package_lines) != 1:
        raise VerificationError("aapt badging 缺少唯一且完整的包身份字段")
    package_line = package_lines[0]
    matches = re.findall(
        r"(?:^|\s)(name|versionCode|versionName)='([^']*)'",
        package_line,
    )
    fields = dict(matches)
    if len(matches) != 3 or len(fields) != 3 or any(not value for value in fields.values()):
        raise VerificationError("aapt badging 缺少唯一且完整的包身份字段")
    return fields


def verify_badging(apk: Path, expected_package: str, version_code: str, version_name: str) -> None:
    output = run_tool([str(find_android_tool("aapt")), "dump", "badging", str(apk)])
    fields = parse_badging(output)
    expected = {
        "name": expected_package,
        "versionCode": version_code,
        "versionName": version_name,
    }
    if fields != expected:
        raise VerificationError(f"APK 包版本不匹配：实际 {fields!r}，预期 {expected!r}")


def verify_signature(apk: Path, expected_digest: str) -> None:
    expected = normalize_digest(expected_digest)
    if len(expected) != 64 or not re.fullmatch(r"[0-9a-f]{64}", expected):
        raise VerificationError("预期签名证书 SHA-256 格式无效")
    output = run_tool(
        [str(find_android_tool("apksigner")), "verify", "--verbose", "--print-certs", str(apk)]
    )
    legacy_matches = re.findall(
        r"Signer #(\d+) certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)",
        output,
    )
    scheme_matches = re.findall(
        r"^V\d+(?:\.\d+)? Signer(?: #(\d+))?: certificate SHA-256 digest:\s*"
        r"([0-9A-Fa-f:]+)$",
        output,
        flags=re.MULTILINE,
    )
    declared_signers = re.findall(r"^Number of signers:\s*(\d+)\s*$", output, flags=re.MULTILINE)
    if len(declared_signers) > 1 or (declared_signers and declared_signers[0] != "1"):
        raise VerificationError("发行 APK 必须且只能包含单一 signer")
    if scheme_matches and not legacy_matches and len(declared_signers) != 1:
        raise VerificationError("发行 APK 必须提供明确的单一 signer 计数")
    if not legacy_matches and not scheme_matches:
        raise VerificationError("apksigner 未返回签名证书 SHA-256")
    legacy_signer_numbers = [number for number, _ in legacy_matches]
    if legacy_signer_numbers and legacy_signer_numbers != ["1"]:
        raise VerificationError("发行 APK 必须且只能包含单一 signer")
    digests = {
        normalize_digest(digest)
        for _, digest in [*legacy_matches, *scheme_matches]
    }
    if len(digests) != 1:
        raise VerificationError("发行 APK 必须且只能包含单一 signer")
    actual = next(iter(digests))
    if len(actual) != 64:
        raise VerificationError("apksigner 返回的证书 SHA-256 格式无效")
    if actual != expected:
        raise VerificationError("APK 签名证书与登记的发行证书不一致")


SHERPA_NATIVE_PATTERN = re.compile(r"lib/[^/]+/(?:libonnxruntime|libsherpa-onnx-(?:c-api|cxx-api|jni))\.so\Z")


def upstream_allowances(entry_name: str) -> dict[str, re.Pattern[bytes]]:
    if SHERPA_NATIVE_PATTERN.fullmatch(entry_name):
        return {"Linux 用户绝对路径": re.compile(rb"/home/runner/")}
    if TAILNET_BINARY_PATTERN.fullmatch(entry_name):
        return TAILNET_ALLOWANCES
    if PACKAGED_PYTHON_STDLIB_PATTERN.fullmatch(entry_name):
        return STDLIB_ALLOWANCES
    if PACKAGED_PYTHON_SITE_PATTERN.fullmatch(entry_name):
        return SITE_ALLOWANCES
    if PACKAGED_PYTHON_LIBRARY_PATTERN.fullmatch(entry_name):
        return UPSTREAM_BUILD_PATHS
    if APP_DEX_PATTERN.fullmatch(entry_name):
        return APP_DEX_ALLOWANCES
    return {}


def scan_proxy_binary(stream, entry_name: str) -> list[tuple[str, str]]:
    # Go 链接器合并后的静态串可跨越普通扫描边界，按完整字串匹配固定指纹。
    data = stream.read(MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES + 1)
    if len(data) > MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES:
        raise VerificationError("内置代理可执行文件超过 APK 单条目限制")
    findings = []
    for label, pattern in SENSITIVE_PATTERNS:
        for match in pattern.finditer(data):
            value = match.group()
            if label == "疑似 OpenAI 兼容密钥" and hashlib.sha256(value).hexdigest() in PROXY_GO_IDENTIFIER_HASHES:
                continue
            if label == "私网或 CGNAT 测试地址" and PROXY_GO_ADDRESS_ALLOWANCES.fullmatch(value):
                continue
            findings.append((entry_name, label))
            break
    return findings


class _PrefixedStream:
    def __init__(self, prefix: bytes, remainder) -> None:
        self._prefix = prefix
        self._remainder = remainder

    def read(self, size: int = -1) -> bytes:
        if size < 0:
            prefix, self._prefix = self._prefix, b""
            return prefix + self._remainder.read()
        if not self._prefix:
            return self._remainder.read(size)
        if size <= len(self._prefix):
            chunk, self._prefix = self._prefix[:size], self._prefix[size:]
            return chunk
        prefix, self._prefix = self._prefix, b""
        return prefix + self._remainder.read(size - len(prefix))


def find_validated_dex_type_list_span(data: bytes) -> tuple[int, int] | None:
    """仅当 DEX 头部、map_list 与每条 type_list 均通过结构校验时，返回 TYPE_LIST 字节区间；否则返回 None 走全量扫描。"""
    if len(data) < DEX_HEADER_SIZE or DEX_MAGIC_PATTERN.fullmatch(data[:8]) is None:
        return None
    (
        file_size,
        header_size,
        endian_tag,
        _link_size,
        _link_off,
        map_off,
        _string_ids_size,
        _string_ids_off,
        type_ids_size,
        _type_ids_off,
        _proto_ids_size,
        _proto_ids_off,
        _field_ids_size,
        _field_ids_off,
        _method_ids_size,
        _method_ids_off,
        _class_defs_size,
        _class_defs_off,
        data_size,
        data_off,
    ) = struct.unpack_from("<20I", data, 32)
    if (
        file_size != len(data)
        or header_size != DEX_HEADER_SIZE
        or endian_tag != DEX_ENDIAN_CONSTANT
        or type_ids_size == 0
        or data_off < DEX_HEADER_SIZE
        or data_off + data_size > file_size
        or map_off < DEX_HEADER_SIZE
        or map_off % 4 != 0
        or map_off + 4 > file_size
    ):
        return None
    map_count = struct.unpack_from("<I", data, map_off)[0]
    if map_count == 0 or map_count > 64 or map_off + 4 + map_count * 12 > file_size:
        return None
    items: list[tuple[int, int, int]] = []
    seen_types: set[int] = set()
    has_header = False
    has_map = False
    for index in range(map_count):
        item_type, unused, item_size, item_off = struct.unpack_from("<HHII", data, map_off + 4 + index * 12)
        if unused != 0 or item_size == 0 or item_off >= file_size or item_type in seen_types:
            return None
        seen_types.add(item_type)
        if item_type == DEX_TYPE_HEADER_ITEM and item_size == 1 and item_off == 0:
            has_header = True
        if item_type == DEX_TYPE_MAP_LIST and item_size == 1 and item_off == map_off:
            has_map = True
        items.append((item_off, item_type, item_size))
    if not has_header or not has_map:
        return None
    items.sort()
    for index in range(1, len(items)):
        if items[index][0] <= items[index - 1][0]:
            return None
    for index, (start, item_type, item_size) in enumerate(items):
        if item_type != DEX_TYPE_TYPE_LIST:
            continue
        section_end = items[index + 1][0] if index + 1 < len(items) else file_size
        if start % 4 != 0 or start < data_off or section_end > data_off + data_size:
            return None
        pos = start
        for entry_index in range(item_size):
            if pos % 4 != 0 or pos + 4 > section_end:
                return None
            list_size = struct.unpack_from("<I", data, pos)[0]
            pos += 4
            if list_size == 0 or pos + list_size * 2 > section_end:
                return None
            if any(tid >= type_ids_size for tid in struct.unpack_from(f"<{list_size}H", data, pos)):
                return None
            pos += list_size * 2
            if list_size & 1:
                if entry_index + 1 < item_size:
                    if pos + 2 > section_end or data[pos : pos + 2] != b"\x00\x00":
                        return None
                    pos += 2
                elif pos + 2 <= section_end and data[pos : pos + 2] == b"\x00\x00":
                    pos += 2
        if pos > section_end or section_end - pos >= 4 or any(data[pos:section_end]):
            return None
        return (start, section_end)
    return None


def _scan_bytes_stream(
    stream,
    entry_name: str,
    *,
    allowances: dict[str, re.Pattern[bytes]],
    app_dex: bool,
    chunk_bytes: int,
) -> list[tuple[str, str]]:
    findings: list[tuple[str, str]] = []
    tail = b""
    while True:
        chunk = stream.read(chunk_bytes)
        if not chunk:
            break
        raw_candidate = tail + chunk
        candidate = raw_candidate.replace(APP_PROXY_BYPASS_SETTING, b"") if app_dex else raw_candidate
        for label, pattern in SENSITIVE_PATTERNS:
            allowed = allowances.get(label)
            if allowed is None:
                if pattern.search(candidate):
                    findings.append((entry_name, label))
            elif any(not allowed.fullmatch(match.group()) for match in pattern.finditer(candidate)):
                findings.append((entry_name, label))
        tail = raw_candidate[-SCAN_OVERLAP_BYTES:]
    return findings


def scan_stream(
    stream,
    entry_name: str,
    *,
    chunk_bytes: int = READ_CHUNK_BYTES,
) -> list[tuple[str, str]]:
    if PROXY_BINARY_PATTERN.fullmatch(entry_name):
        return scan_proxy_binary(stream, entry_name)
    allowances = upstream_allowances(entry_name)
    app_dex = APP_DEX_PATTERN.fullmatch(entry_name) is not None
    if app_dex:
        prefix = stream.read(8)
        if DEX_MAGIC_PATTERN.fullmatch(prefix):
            rest = stream.read(MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES + 1 - len(prefix))
            data = prefix + rest
            if len(data) > MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES:
                raise VerificationError("应用 DEX 条目超过 APK 单条目限制")
            span = find_validated_dex_type_list_span(data)
            if span is not None:
                start, end = span
                return _scan_bytes_stream(
                    io.BytesIO(data[:start]),
                    entry_name,
                    allowances=allowances,
                    app_dex=True,
                    chunk_bytes=chunk_bytes,
                ) + _scan_bytes_stream(
                    io.BytesIO(data[end:]),
                    entry_name,
                    allowances=allowances,
                    app_dex=True,
                    chunk_bytes=chunk_bytes,
                )
            return _scan_bytes_stream(
                io.BytesIO(data),
                entry_name,
                allowances=allowances,
                app_dex=True,
                chunk_bytes=chunk_bytes,
            )
        return _scan_bytes_stream(
            _PrefixedStream(prefix, stream),
            entry_name,
            allowances=allowances,
            app_dex=True,
            chunk_bytes=chunk_bytes,
        )
    return _scan_bytes_stream(
        stream,
        entry_name,
        allowances=allowances,
        app_dex=False,
        chunk_bytes=chunk_bytes,
    )


def scan_sensitive_content(apk: Path) -> None:
    findings: set[tuple[str, str]] = set()
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            normalized_name = info.filename.replace("\\", "/")
            encoded_name = normalized_name.encode("utf-8", errors="ignore")
            for label, pattern in SENSITIVE_PATTERNS:
                if pattern.search(encoded_name):
                    findings.add((normalized_name, label))
            if info.is_dir():
                continue
            with archive.open(info) as stream:
                findings.update(scan_stream(stream, normalized_name))
    if findings:
        summary = ", ".join(f"{entry} [{label}]" for entry, label in sorted(findings))
        raise VerificationError(f"APK 敏感信息扫描失败：{summary}")


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(READ_CHUNK_BYTES), b""):
            digest.update(chunk)
    return digest.hexdigest()


def write_checksum(apk: Path, checksum_output: Path) -> str:
    digest = sha256_file(apk)
    checksum_output.parent.mkdir(parents=True, exist_ok=True)
    checksum_output.write_text(f"{digest}  {apk.name}\n", encoding="utf-8")
    return digest


def main() -> int:
    args = parse_args()
    apk = args.apk.resolve()
    if not apk.is_file():
        raise VerificationError(f"APK 不存在：{apk}")
    size = verify_file_size(apk, args.max_size_bytes)

    verify_zip(apk)
    verify_baseline_profile(apk)
    verify_local_inference_artifacts(apk, args.distribution)
    verify_recording_artifacts(apk)
    verify_packaged_python_bytecode(apk)
    verify_tailnet_binary(apk)
    verify_proxy_binary(apk)
    verify_packaged_ffmpeg(apk)
    verify_packaged_host_tools(apk, args.distribution)
    verify_linux_runtime(apk, args.distribution)
    verify_badging(apk, args.expected_package, args.expected_version_code, args.expected_version_name)
    verify_signature(apk, args.expected_cert_sha256)
    scan_sensitive_content(apk)

    checksum_output = args.checksum_output or apk.with_suffix(apk.suffix + ".sha256")
    digest = write_checksum(apk, checksum_output)
    print(f"APK 验证通过：{apk.name}，{size} bytes，SHA-256 {digest}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except VerificationError as error:
        print(f"APK 验证失败：{error}", file=sys.stderr)
        raise SystemExit(1)
