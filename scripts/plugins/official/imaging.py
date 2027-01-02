"""离线构建 Android arm64 的 Pillow 载荷，PNG 使用系统 zlib。"""
import base64
import csv
import hashlib
import io
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
import zipfile

VERSION = "13.0.0"
DIST = "pillow-" + VERSION
SHA256 = "cdcd1ba258178f7356d74170c9a81ba4eab6a5d55748bc402a5a2a6fe6be3510"
SOURCE = re.compile(r"LICENSE|PKG-INFO|src/(?:\w+\.c|libImaging/\w+\.[ch]|thirdparty/pythoncapi_compat\.h"
                    r"|PIL/(?:\w+\.pyi?|py\.typed))")


def _prepare(src: Path, root: Path) -> None:
    """仅从已校验的归档读取必要文件，避免旁边已解包目录中的改动影响构建。"""
    archive = src / (DIST + ".tar.gz")
    if archive.is_symlink() or not archive.is_file():
        raise ValueError("缺少 Pillow 源码包")
    with archive.open("rb") as stream:
        digest = hashlib.sha256()
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
        if digest.hexdigest() != SHA256:
            raise ValueError("Pillow 源码包摘要不符")
        stream.seek(0)
        with tarfile.open(fileobj=stream, mode="r|gz") as tar:
            for item in tar:
                package, _, name = item.name.partition("/")
                if package != DIST or not item.isfile() or not SOURCE.fullmatch(name):
                    continue
                path = root / name
                path.parent.mkdir(exist_ok=True, parents=True)
                with tar.extractfile(item) as source, path.open("xb") as out:
                    shutil.copyfileobj(source, out)


def _wheel(root: Path, wheel: Path, notices=()) -> None:
    info = DIST + ".dist-info/"
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(wheel, "x") as dest:
        def add(name, data):
            digest = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([name, "sha256=" + digest, len(data)])
            dest.writestr(zipfile.ZipInfo(name), data, compress_type=zipfile.ZIP_DEFLATED)

        for path in sorted((root / "src/PIL").iterdir()):
            add("PIL/" + path.name, path.read_bytes())
        add(info + "METADATA", (root / "PKG-INFO").read_bytes())
        add(info + "licenses/LICENSE", (root / "LICENSE").read_bytes())
        for name, data in notices:
            add(info + "licenses/" + name, data)
        add(info + "WHEEL", b"Wheel-Version: 1.0\nGenerator: Infinity Deck\nRoot-Is-Purelib: false\n"
                            b"Tag: cp314-cp314-android_31_arm64_v8a\n")
        record = info + "RECORD"
        writer.writerow([record, "", ""])
        dest.writestr(zipfile.ZipInfo(record), rows.getvalue())


def assemble(src: Path, prefix: Path, ndk: Path, work: Path, *, dependencies=None) -> dict[str, Path]:
    """以 CPython 3.14 Android 前缀、NDK 和独立工作目录生成协议 2 的 APK 文件映射。"""
    work.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=work) as tmp:
        root = Path(tmp)
        _prepare(src, root)
        compiler, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/aarch64-linux-android31-clang")
        # 仅在 Pillow 校验完成后才构建可选的静态依赖。
        jpeg, freetype, notices = dependencies(root) if dependencies else ((), (), ())
        source = root / "src"
        # 锁定版本的 libImaging/*.c 覆盖上游核心清单与独立的 Mode.c。
        core = [source / (name + ".c") for name in ("decode", "encode", "map", "display", "outline", "path")]
        core.extend(sorted((source / "libImaging").glob("*.c")))
        files = {}
        modules = {"_imaging": jpeg, "_imagingmath": (), "_imagingmorph": ()}
        if freetype:
            modules["_imagingft"] = freetype
        for module, flags in modules.items():
            output = work / ("libpymod_PIL." + module + ".so")
            if output.exists() or output.is_symlink():
                raise FileExistsError(output)
            inputs = [source / (module + ".c")]
            if module == "_imaging":
                inputs.extend(core)
            else:
                inputs.append(source / "libImaging/Mode.c")
            subprocess.run([
                compiler, "-shared", "-fPIC", "-O2", "-DNDEBUG", "-fno-strict-aliasing",
                f"-ffile-prefix-map={root}=.", "-DHAVE_LIBZ", f'-DPILLOW_VERSION="{VERSION}"',
                "-I", prefix / "include/python3.14", *inputs, *flags, "-L", prefix / "lib",
                "-lpython3.14", "-lz", "-lm", "-Wl,--no-undefined", "-Wl,-z,max-page-size=16384",
                "-Wl,-soname," + output.name, "-Wl,--strip-all", "-o", output,
            ], check=True)
            files["lib/arm64-v8a/" + output.name] = output
        wheel = work / "pillow.whl"
        _wheel(root, wheel, notices)
        files["assets/infinity/" + wheel.name] = wheel
        return files
