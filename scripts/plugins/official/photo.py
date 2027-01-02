"""为 Android arm64 的 Pillow 静态链接 JPEG 与 FreeType，离线构建协议 2 载荷。"""
import hashlib
import io
from pathlib import Path
import subprocess
import tarfile

import imaging


JPEG = "libjpeg-turbo-3.2.2"
FREETYPE = "freetype-2.14.3"
SOURCES = {
    JPEG + ".tar.gz": (
        "https://github.com/libjpeg-turbo/libjpeg-turbo/releases/download/3.2.2/" + JPEG + ".tar.gz",
        "6d47c2b56790451c118a7a5d6a905c7a0f0ca51ba7adeaf5321f576d95ed385a",
    ),
    FREETYPE + ".tar.xz": (
        "https://download.savannah.gnu.org/releases/freetype/" + FREETYPE + ".tar.xz",
        "36bc4f1cc413335368ee656c42afca65c5a3987e8768cc28cf11ba775e785a5f",
    ),
}
NOTICE = (
    "This software is based in part on the work of the Independent JPEG Group.\n"
    "Portions of this software are copyright © 2026 The FreeType Project "
    "(https://freetype.org). All rights reserved.\n"
).encode()


def _unpack(src, root):
    for name, (_, expected) in SOURCES.items():
        path = src / name
        if path.is_symlink() or not path.is_file():
            raise ValueError("图像依赖缺失或为符号链接：" + name)
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != expected:
            raise ValueError("图像依赖摘要不符：" + name)
        with tarfile.open(fileobj=io.BytesIO(data)) as archive:
            archive.extractall(root, filter="data")


def _static(ndk, source, target, *options):
    tools = ndk.parents[1] / "cmake/3.22.1/bin"
    build = source.parent / ("build-" + target)
    subprocess.run([
        tools / "cmake", "-S", source, "-B", build, "-G", "Ninja",
        f"-DCMAKE_MAKE_PROGRAM={tools / 'ninja'}",
        f"-DCMAKE_TOOLCHAIN_FILE={ndk / 'build/cmake/android.toolchain.cmake'}",
        "-DANDROID_ABI=arm64-v8a", "-DANDROID_PLATFORM=android-31", "-DANDROID_STL=none",
        "-DCMAKE_BUILD_TYPE=Release", "-DCMAKE_POSITION_INDEPENDENT_CODE=ON",
        f"-DCMAKE_C_FLAGS=-ffile-prefix-map={source.parent}=.", *options,
    ], check=True)
    subprocess.run([tools / "cmake", "--build", build, "--target", target, "--parallel", "4"], check=True)
    return build


def _notices(jpeg, ft):
    return (
        ("NOTICE.txt", NOTICE),
        ("libjpeg-turbo-LICENSE.md", (jpeg / "LICENSE.md").read_bytes()),
        ("README.ijg", (jpeg / "README.ijg").read_bytes()),
        ("FreeType-LICENSE.txt", (ft / "LICENSE.TXT").read_bytes()),
        ("FTL.TXT", (ft / "docs/FTL.TXT").read_bytes()),
        ("FreeType-PCF.txt", (ft / "src/pcf/README").read_bytes()),
        ("FreeType-BDF.txt", (ft / "src/bdf/README").read_bytes()),
        ("FreeType-fthash.txt", b"*/".join((ft / "src/base/fthash.c").read_bytes().split(b"*/")[:2]) + b"*/"),
    )


def assemble(src: Path, prefix: Path, ndk: Path, work: Path) -> dict[str, Path]:
    def dependencies(root):
        root = root.resolve()
        _unpack(src, root)
        jpeg, ft = root / JPEG, root / FREETYPE
        # libjpeg-turbo 要求独立顶层 CMake 工程。FreeType 与 PNG 共用 Android 的 zlib。
        jb = _static(ndk.resolve(), jpeg, "jpeg-static", "-DENABLE_SHARED=OFF", "-DENABLE_STATIC=ON",
                     "-DWITH_TURBOJPEG=OFF", "-DWITH_TOOLS=OFF", "-DWITH_TESTS=OFF")
        fb = _static(ndk.resolve(), ft, "freetype", "-DBUILD_SHARED_LIBS=OFF", "-DFT_REQUIRE_ZLIB=ON",
                     "-DFT_DISABLE_BZIP2=ON", "-DFT_DISABLE_BROTLI=ON", "-DFT_DISABLE_HARFBUZZ=ON",
                     "-DFT_DISABLE_PNG=ON")
        hidden = "-Wl,--exclude-libs,ALL"
        return (
            ("-DHAVE_LIBJPEG", "-I", jb, "-I", jpeg / "src", jb / "libjpeg.a", hidden),
            ("-I", fb / "include", "-I", ft / "include", fb / "libfreetype.a", hidden),
            _notices(jpeg, ft),
        )

    return imaging.assemble(src, prefix, ndk, work, dependencies=dependencies)
