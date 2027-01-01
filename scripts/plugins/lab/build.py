"""用已缓存的 Android CPython 和 NDK 生成单个实验扩展，无下载动作。"""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile

HERE = Path(__file__).resolve().parent
ARCH = {"arm64-v8a": "aarch64", "x86_64": "x86_64"}
LIB = "libpyext_infinity_stats.so"
GRADLE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
SDK = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or Path.home() / "Library/Android/sdk")
NDK = Path(os.environ.get("ANDROID_NDK_HOME") or SDK / "ndk/28.2.13676358")


def properties_path():
    for parent in HERE.parents:
        path = parent / "native-ui/app/python/python-android.properties"
        if path.is_file():
            return path
    raise SystemExit("请用 --properties 指定项目中的 python-android.properties")


def unpack(archive, expected, prefix):
    with archive.open("rb") as raw:
        digest = hashlib.sha256()
        for block in iter(lambda: raw.read(1024 * 1024), b""):
            digest.update(block)
        if digest.hexdigest() != expected:
            raise SystemExit("官方归档摘要不匹配，停止构建")
        raw.seek(0)
        with tarfile.open(fileobj=raw, mode="r:gz") as bundle:
            for member in bundle:
                path = Path(member.name)
                if not member.isfile() or ".." in path.parts:
                    continue
                if not (path.parts[:3] == ("prefix", "include", "python3.14")
                        or path == Path("prefix/lib/libpython3.14.so")):
                    continue
                target = prefix.parent / path
                target.parent.mkdir(parents=True, exist_ok=True)
                with bundle.extractfile(member) as src, target.open("xb") as dest:
                    shutil.copyfileobj(src, dest)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", required=True, type=Path, help="独立实验包的 jniLibs 根目录")
    parser.add_argument("--abi", choices=ARCH, default="arm64-v8a")
    parser.add_argument("--ndk", type=Path, default=NDK)
    parser.add_argument("--cache", type=Path, default=GRADLE / "caches/infinity-python-android")
    parser.add_argument("--properties", type=Path)
    args = parser.parse_args()
    config = (args.properties or properties_path()).read_text(encoding="utf-8")
    props = dict(line.strip().split("=", 1) for line in config.splitlines()
                 if "=" in line and not line.lstrip().startswith("#"))
    if props["version"] != "3.14.8":
        raise SystemExit("实验仅适配 3.14.8，请先复核解释器版本")
    arch = ARCH[args.abi]
    archive = args.cache / f"python-3.14.8-{arch}-linux-android.tar.gz"
    compilers = list(args.ndk.glob("toolchains/llvm/prebuilt/*/bin/clang"))
    if len(compilers) != 1:
        raise SystemExit("请用 --ndk 指定包含唯一 clang 工具链的 NDK")
    target = args.out / args.abi / LIB
    if target.exists():
        raise SystemExit("输出文件已存在，请指定新的实验目录")
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=target.parent) as stage:
        prefix = Path(stage) / "prefix"
        unpack(archive, props[f"sha256.{arch}"], prefix)
        binary = Path(stage) / LIB
        subprocess.run([
            str(compilers[0]), f"--target={arch}-linux-android31", "-std=c11",
            "-O2", "-fPIC", "-shared", "-Wall", "-Wextra", "-Werror",
            "-I" + str(prefix / "include/python3.14"), str(HERE / "infinity_stats.c"),
            "-L" + str(prefix / "lib"), "-lpython3.14", "-lm", "-Wl,--no-undefined",
            "-Wl,-z,max-page-size=16384", "-Wl,-rpath,$ORIGIN", "-Wl,-soname," + LIB,
            "-o", str(binary),
        ], check=True)
        os.link(binary, target)
    print(f"{hashlib.sha256(target.read_bytes()).hexdigest()}  {target}")


if __name__ == "__main__":
    main()
