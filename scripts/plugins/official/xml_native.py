"""用锁定的上游源码构建 Android ARM64 的 lxml.etree 和配套 Python 包。"""
import base64
import csv
import hashlib
import io
from pathlib import Path
import re
import subprocess
import tarfile
import tempfile
import zipfile


LXML = "lxml-6.2.1"
LIBXML = "libxml2-2.15.4"
XSLT = "libxslt-1.1.45"
INFO = LXML + ".dist-info/"
SOURCES = {
    LXML + ".tar.gz": (
        "https://files.pythonhosted.org/packages/7c/b6/bf9f4746ced527642368ca56a9afe7f8c640fbf672c0f3d64d90f3d4a11f/"
        + LXML + ".tar.gz",
        "6cb01e7459e7a99d0e446ef323ec4e2c50549407d606756d1ed5f3e0dc82b8c6",
    ),
    LIBXML + ".tar.xz": (
        "https://download.gnome.org/sources/libxml2/2.15/" + LIBXML + ".tar.xz",
        "98087fd181d9070724f3fbc65c7377db03038eb92bd882374daff44940138821",
    ),
    XSLT + ".tar.xz": (
        "https://download.gnome.org/sources/libxslt/1.1/" + XSLT + ".tar.xz",
        "9acfe68419c4d06a45c550321b3212762d92f41465062ca4ea19e632ee5d216e",
    ),
}

# 由上游 CMake 生成与目标平台匹配的配置头；只导出 Python 扩展，避免与宿主 XML 库互相绑定。
CMAKE = """cmake_minimum_required(VERSION 3.22)
project(DeckEtree LANGUAGES C)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "")
foreach(lib LIBXML2 LIBXSLT)
    foreach(feature MODULES PROGRAMS PYTHON TESTS)
        set(${lib}_WITH_${feature} OFF CACHE BOOL "")
    endforeach()
endforeach()
set(LIBXML2_WITH_ICONV OFF CACHE BOOL "")
set(LIBXML2_WITH_SCHEMATRON ON CACHE BOOL "")
add_compile_options("-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=.")
add_subdirectory("${XML_SRC}" EXCLUDE_FROM_ALL)
add_subdirectory("${XSLT_SRC}" EXCLUDE_FROM_ALL)
add_library(pymod_lxml.etree SHARED "${LXML_SRC}/src/lxml/etree.c")
target_include_directories(pymod_lxml.etree PRIVATE "${LXML_SRC}/src/lxml/includes" "${PY_PREFIX}/include/python3.14")
target_compile_definitions(pymod_lxml.etree PRIVATE CYTHON_CLINE_IN_TRACEBACK=0)
target_compile_options(pymod_lxml.etree PRIVATE -Os -fvisibility=hidden -fno-strict-aliasing)
target_link_directories(pymod_lxml.etree PRIVATE "${PY_PREFIX}/lib")
target_link_libraries(pymod_lxml.etree PRIVATE LibExslt python3.14)
target_link_options(pymod_lxml.etree PRIVATE -s -Wl,--exclude-libs,ALL -Wl,--no-undefined
    -Wl,-z,max-page-size=16384 -Wl,-z,relro,-z,now)
"""


def check_elf(report):
    loads = [int(line.split()[-1], 16) for line in report.splitlines() if line.strip().startswith("LOAD ")]
    deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", report))
    if (not re.search(r"Machine:\s+AArch64\b", report) or not loads or min(loads) < 16384
            or "libpython3.14.so" not in deps or deps - {"libc.so", "libdl.so", "libm.so", "libpython3.14.so"}
            or not re.search(r"FUNC\s+GLOBAL\s+DEFAULT\s+\d+\s+PyInit_etree\b", report)):
        raise ValueError("lxml.etree 的架构、对齐、依赖或导出符号不匹配")


def write_wheel(output, lxml, libxml, xslt, prefix):
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(output, "x") as wheel:
        def add(name, data):
            checksum = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([name, "sha256=" + checksum, len(data)])
            wheel.writestr(zipfile.ZipInfo(name), data, compress_type=zipfile.ZIP_DEFLATED)

        package = lxml / "src/lxml"
        for folder in (package, package / "html"):
            for path in sorted(folder.glob("*.py")):
                add(path.relative_to(package.parent).as_posix(), path.read_bytes())
        add(INFO + "METADATA", (lxml / "PKG-INFO").read_bytes())
        add(INFO + "WHEEL", b"Wheel-Version: 1.0\nGenerator: infinity\nRoot-Is-Purelib: false\n"
                            b"Tag: cp314-cp314-android_31_arm64_v8a\n")
        licenses = INFO + "licenses/"
        for name in ("LICENSE.txt", "LICENSES.txt"):
            add(licenses + name, (lxml / name).read_bytes())
        add(licenses + "elementtree.txt", (lxml / "doc/licenses/elementtree.txt").read_bytes())
        add(licenses + "PSF.txt", (prefix / "lib/python3.14/LICENSE.txt").read_bytes())
        add(licenses + "libxslt.txt", (xslt / "Copyright").read_bytes())
        # libxml2 主许可单列了两份采用独立版权声明的源文件。
        notices = (libxml / "Copyright").read_bytes()
        for source in ("dict.c", "list.c"):
            notices += b"\n" + (libxml / source).read_bytes().split(b"*/", 1)[0] + b"*/\n"
        add(licenses + "libxml2.txt", notices)
        writer.writerow([INFO + "RECORD", "", ""])
        wheel.writestr(zipfile.ZipInfo(INFO + "RECORD"), rows.getvalue())


def assemble(src: Path, prefix: Path, ndk: Path, work: Path) -> dict[str, Path]:
    work.mkdir(parents=True, exist_ok=True)
    root = Path(tempfile.mkdtemp(prefix="lxml-native-", dir=work)).resolve()
    for name, (_, expected) in SOURCES.items():
        path = src / name
        if path.is_symlink() or not path.is_file():
            raise ValueError("lxml 依赖缺失或为符号链接：" + name)
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != expected:
            raise ValueError("lxml 依赖摘要不符：" + name)
        with tarfile.open(fileobj=io.BytesIO(data)) as archive:
            archive.extractall(root, filter="data")

    ndk = ndk.resolve()
    tools = ndk.parents[1] / "cmake/3.22.1/bin"
    readelf, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-readelf")
    build = root / "build"
    (root / "CMakeLists.txt").write_text(CMAKE)
    subprocess.run([tools / "cmake", "-S", root, "-B", build, "-G", "Ninja",
                    f"-DCMAKE_MAKE_PROGRAM={tools / 'ninja'}",
                    f"-DCMAKE_TOOLCHAIN_FILE={ndk / 'build/cmake/android.toolchain.cmake'}",
                    "-DANDROID_ABI=arm64-v8a", "-DANDROID_PLATFORM=android-31", "-DANDROID_STL=none",
                    "-DCMAKE_BUILD_TYPE=Release", f"-DPY_PREFIX={prefix.resolve()}",
                    f"-DXML_SRC={LIBXML}", f"-DXSLT_SRC={XSLT}", f"-DLXML_SRC={LXML}"], check=True)
    subprocess.run([tools / "cmake", "--build", build, "--target", "pymod_lxml.etree", "--parallel", "4"],
                   check=True)
    module = build / "libpymod_lxml.etree.so"
    check_elf(subprocess.check_output([readelf, "-Whld", "--dyn-syms", module], text=True))
    wheel = root / "lxml.whl"
    write_wheel(wheel, root / LXML, root / LIBXML, root / XSLT, prefix)
    return {"assets/infinity/lxml.whl": wheel, "lib/arm64-v8a/" + module.name: module}
