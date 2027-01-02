"""离线构建 Android arm64 的 Matplotlib Agg、ContourPy 和 KiwiSolver。"""
import base64
from concurrent.futures import ThreadPoolExecutor
import csv
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import tarfile
import tempfile
import zipfile

from frame_native import check_elf, verified


MPL = "matplotlib-3.10.9"
CONTOUR = "contourpy-1.4.0"
KIWI = "kiwisolver-1.5.1"
FT = "freetype-2.14.3"
QHULL = "qhull-8.0.2"
PYPI = "https://files.pythonhosted.org/packages/"
SOURCES = {
    "matplotlib-3.10.9.tar.gz": (
        PYPI + "63/1b/4be5be87d43d327a0cf4de1a56e86f7f84c89312452406cf122efe2839e6/"
        "matplotlib-3.10.9.tar.gz",
        "fd66508e8c6877d98e586654b608a0456db8d7e8a546eb1e2600efd957302358",
    ),
    "pybind11-3.1.0-py3-none-any.whl": (
        PYPI + "33/fd/8762f7ee3e4e4be6d1d846cffb4916dd9bb02b2f800d3603718a0efe494c/"
        "pybind11-3.1.0-py3-none-any.whl",
        "b8488090f8acffbcb6b5d6a85571a6827a0a2981ffb75e5a0b27b87c4a6b7dd0",
    ),
    "contourpy-1.4.0.tar.gz": (
        PYPI + "83/5a/a55177dd22553a277388e8a1b3220e92de91bacb28356cdc73caa240121d/"
        "contourpy-1.4.0.tar.gz",
        "20156f5a1ac4f8ce02656e39a61e82164a3d359796dc8026f75b062783d500e1",
    ),
    "kiwisolver-1.5.1.tar.gz": (
        PYPI + "ba/07/bd78e6a8fae171ea041ef5bba3ed21a003522fa088834b069b1909981f30/"
        "kiwisolver-1.5.1.tar.gz",
        "f1303ef2eec81262a4b708c3e858afe58d7c75ad91c1c05266eda7673369859a",
    ),
    "cycler-0.12.1-py3-none-any.whl": (
        PYPI + "e7/05/c19819d5e3d95294a6f5947fb9b9629efb316b96de511b418c53d245aae6/"
        "cycler-0.12.1-py3-none-any.whl",
        "85cef7cff222d8644161529808465972e51340599459b8ac3ccbac5a854e0d30",
    ),
    "fonttools-4.69.1-py3-none-any.whl": (
        PYPI + "43/ef/3575cacafe63d7d78b639e815bb3637cd0a66c6365efc5aed636a92cdb12/"
        "fonttools-4.69.1-py3-none-any.whl",
        "20e9dfac71694d9eeae48bb53c877bdf43b914794d69a769940728a1929cc835",
    ),
    "packaging-26.4-py3-none-any.whl": (
        PYPI + "ba/7b/5504f91c9c2733f693d7759e50ede5d27119d4da7e5836c46d3b5ff81d56/"
        "packaging-26.4-py3-none-any.whl",
        "81383611a09c1bc0b08b76e0fd5829d7c6824c65b27a6aee339da133f4233ea2",
    ),
    "pyparsing-3.3.4-py3-none-any.whl": (
        PYPI + "ec/8b/ce4d6756098c77d74e9a6d7c9c3f705d72c66f9e05f4af7a0305c6a2dbb3/"
        "pyparsing-3.3.4-py3-none-any.whl",
        "908d480b884e4c8418067f47abf4c4a90ac920b2b4e9436d6ca18080337b2dac",
    ),
    "cppy-1.3.1-py3-none-any.whl": (
        PYPI + "8b/3c/823fda3f226d84f983e48005527a6dd2dc365220ac4f098b770779d9f4a1/"
        "cppy-1.3.1-py3-none-any.whl",
        "7ca132b6ef6187384738804bd3a453d4eab7e3274df6dcd35e5d92aae3404717",
    ),
    "qhull-8.0.2.tar.gz": (
        "https://codeload.github.com/qhull/qhull/tar.gz/refs/tags/v8.0.2",
        "8774e9a12c70b0180b95d6b0b563c5aa4bea8d5960c15e18ae3b6d2521d64f8b",
    ),
    "freetype-2.14.3.tar.xz": (
        "https://download.savannah.nongnu.org/releases/freetype/freetype-2.14.3.tar.xz",
        "36bc4f1cc413335368ee656c42afca65c5a3987e8768cc28cf11ba775e785a5f",
    ),
}

# 与 Matplotlib 的 src/meson.build 一致，只省去 Tk 和 macOS 图形后端。
MODULES = {
    "matplotlib.backends._backend_agg": ("_backend_agg.cpp", "_backend_agg_wrapper.cpp"),
    "matplotlib._c_internal_utils": ("_c_internal_utils.cpp",),
    "matplotlib.ft2font": ("ft2font.cpp", "ft2font_wrapper.cpp"),
    "matplotlib._image": ("_image_wrapper.cpp", "py_converters.cpp"),
    "matplotlib._path": ("_path_wrapper.cpp",),
    "matplotlib._qhull": ("_qhull_wrapper.cpp",),
    "matplotlib._tri": ("tri/_tri.cpp", "tri/_tri_wrapper.cpp"),
}

# zipimport 下 __file__ 不是磁盘路径。保留父包路径，按上游缓存周期只展开数据目录。
DATA_PATH = b"""import atexit
    from contextlib import ExitStack
    from importlib.resources import as_file, files
    stack = ExitStack()
    path = stack.enter_context(as_file(files(__name__).joinpath("mpl-data")))
    atexit.register(stack.close)
    return str(path)"""


def adapt(name, data):
    if name == "matplotlib/__init__.py":
        old, new = b'return str(Path(__file__).with_name("mpl-data"))', DATA_PATH
    elif name == "matplotlib/mpl-data/matplotlibrc":
        old, new = b"##backend: Agg", b"#backend: Agg"
    else:
        return data
    if data.count(old) != 1:
        raise ValueError(f"上游适配位置变化 {name}")
    return data.replace(old, new)


def write_wheel(output, source, packages, notices):
    """原生文件独立安装，wheel 仅保留模块、数据、版本和授权说明。"""
    info = source.name + ".dist-info/"
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(output, "x") as wheel:
        def add(name, data):
            digest = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([name, "sha256=" + digest, len(data)])
            wheel.writestr(zipfile.ZipInfo(name), data, compress_type=zipfile.ZIP_DEFLATED)

        if source.name == MPL:
            # zipimport 需要显式目录项才能找到不含 __init__.py 的命名空间。
            wheel.writestr(zipfile.ZipInfo("mpl_toolkits/"), b"")
            version = (packages / "matplotlib/_version.py.in").read_bytes()
            add("matplotlib/_version.py", version.replace(b"@VCS_TAG@", json.dumps(MPL.split("-")[1]).encode()))
        for path in sorted(packages.rglob("*")):
            rel = path.relative_to(packages)
            if not path.is_file() or "tests" in rel.parts or path.name in {"meson.build", "conftest.py"}:
                continue
            if (path.suffix in {".py", ".pyi"} or path.name == "py.typed"
                    or rel.parts[:2] == ("matplotlib", "mpl-data")):
                add(rel.as_posix(), adapt(rel.as_posix(), path.read_bytes()))
        add(info + "METADATA", (source / "PKG-INFO").read_bytes())
        add(info + "WHEEL", b"Wheel-Version: 1.0\nGenerator: infinity\nRoot-Is-Purelib: false\n"
                            b"Tag: cp314-cp314-android_31_arm64_v8a\n")
        license_path = source / "LICENSE"
        licenses = sorted(license_path.glob("LICENSE*")) if license_path.is_dir() else [license_path]
        for path in licenses:
            add(info + "licenses/" + path.relative_to(source).as_posix(), path.read_bytes())
        for name, data in sorted(notices.items()):
            add(info + "licenses/" + name, data)
        writer.writerow([info + "RECORD", "", ""])
        wheel.writestr(zipfile.ZipInfo(info + "RECORD"), rows.getvalue())


def prepare(src, root, numpy_wheel):
    files = {}
    for name, (_, digest) in SOURCES.items():
        data = verified(src / name, digest)
        if name.endswith(".whl"):
            package = name.split("-")[0]
            if package in {"cppy", "pybind11"}:
                with zipfile.ZipFile(data) as wheel:
                    wheel.extractall(root)
            else:
                dest = root / (package + ".whl")
                dest.write_bytes(data.getvalue())
                files["assets/infinity/" + dest.name] = dest
        else:
            with tarfile.open(fileobj=data) as archive:
                archive.extractall(root, filter="data")
    numpy = json.loads(Path(__file__).with_name("sources.json").read_text())["numpy"]
    with zipfile.ZipFile(verified(numpy_wheel, numpy["sha256"])) as archive:
        for name in archive.namelist():
            if name.startswith("numpy/_core/include/"):
                archive.extract(name, root)
    return files


def extensions(root):
    """取固定版本上游的编译单元清单，静态库对象只编译一次。"""
    mpl = root / MPL
    agg = mpl / "extern/agg24-svn"
    agg_sources = [agg / name for name in re.findall(r"'(src/agg_\w+\.cpp)'", (agg / "meson.build").read_text())]
    ft = root / FT
    base = re.findall(r"^  (src/\w+/\w+\.c)$", (ft / "CMakeLists.txt").read_text(), re.MULTILINE)
    if len(agg_sources) != 8 or "src/base/ftbase.c" not in base:
        raise ValueError("上游 Agg 或 FreeType 源文件清单有变")
    freetype = [ft / name for name in (*base, "src/base/ftsystem.c", "src/base/ftdebug.c")]
    units = {module: [mpl / "src" / name for name in names] for module, names in MODULES.items()}
    for module in ("matplotlib.backends._backend_agg", "matplotlib._image", "matplotlib._path"):
        units[module].extend(agg_sources)
    units["matplotlib.ft2font"].extend(freetype)
    units["matplotlib._qhull"].extend(sorted((root / QHULL / "src/libqhull_r").glob("*.c")))
    units["contourpy._contourpy"] = sorted((root / CONTOUR / "src").glob("*.cpp"))
    units["kiwisolver._cext"] = sorted((root / KIWI / "py/src").glob("*.cpp"))
    return units


def assemble(src: Path, prefix: Path, ndk: Path, work: Path, numpy_wheel: Path) -> dict[str, Path]:
    work.mkdir(parents=True, exist_ok=True)
    root = Path(tempfile.mkdtemp(prefix="plot-native-", dir=work)).resolve()
    files = prepare(src, root, numpy_wheel)
    cc, = (ndk.resolve() / "toolchains/llvm/prebuilt").glob("*/bin/aarch64-linux-android31-clang")
    cxx = cc.with_name(cc.name + "++")
    includes = (prefix / "include/python3.14", root / "numpy/_core/include", root / "pybind11/include",
                root / "cppy/include", root / KIWI, root / MPL / "extern/agg24-svn/include",
                root / FT / "include", root / QHULL / "src")
    units = extensions(root)

    def compile_source(path):
        out = path.with_suffix(path.suffix + ".o")
        args = [cxx, "-std=c++17", "-DMPL_DEVNULL=/dev/null", '-DFREETYPE_BUILD_TYPE="local"',
                "-DCONTOURPY_VERSION=" + CONTOUR.split("-")[1]] if path.suffix == ".cpp" else [cc, "-std=gnu17"]
        if path.is_relative_to(root / FT):
            args.append("-DFT2_BUILD_LIBRARY")
        subprocess.run([*args, "-Os", "-DNDEBUG", "-fPIC", "-fvisibility=hidden", "-fno-strict-aliasing",
                        "-ffunction-sections", "-fdata-sections", f"-ffile-prefix-map={root}=.",
                        *(f"-I{d}" for d in includes), "-c", path, "-o", out], check=True)
        return out

    def link(module):
        out = root / f"libpymod_{module}.so"
        subprocess.run([cxx, "-static-libstdc++", "-shared", "-s", "-Wl,--no-undefined,--gc-sections,--exclude-libs,ALL",
                        "-Wl,-z,max-page-size=16384,-z,relro,-z,now", f"-Wl,-soname,{out.name}",
                        *(objects[p] for p in units[module]), f"-L{prefix}/lib", "-lpython3.14", "-lm", "-ldl",
                        "-o", out], check=True)
        check_elf(subprocess.check_output([cc.with_name("llvm-readelf"), "-Whld", "--dyn-syms", out],
                                          text=True), module)
        return "lib/arm64-v8a/" + out.name, out

    inputs = list(dict.fromkeys(path for paths in units.values() for path in paths))
    with ThreadPoolExecutor(max_workers=6) as pool:
        objects = dict(zip(inputs, pool.map(compile_source, inputs)))
        files.update(pool.map(link, units))

    for dist, subdir in ((MPL, "lib"), (CONTOUR, "lib"), (KIWI, "py")):
        wheel = root / (dist.split("-")[0] + ".whl")
        notices = {"NOTICE.toolchain": (ndk / "NOTICE.toolchain").read_bytes()}
        if dist == KIWI:
            notices["cppy/LICENSE"] = (root / "cppy-1.3.1.dist-info/LICENSE").read_bytes()
        else:
            notices["pybind11/LICENSE"] = (root / "pybind11-3.1.0.dist-info/licenses/LICENSE").read_bytes()
        if dist == MPL:
            notices["agg/copying"] = (root / MPL / "extern/agg24-svn/src/copying").read_bytes()
            notices["qhull/COPYING.txt"] = (root / QHULL / "COPYING.txt").read_bytes()
            for name in ("LICENSE.TXT", "docs/FTL.TXT", "src/bdf/README", "src/pcf/README", "src/gzip/zlib.h"):
                notices["freetype/" + name] = (root / FT / name).read_bytes()
            for name in ("ft-hb-ft.c", "ft-hb-decls.h", "ft-hb-types.h", "hb-script-list.h"):
                header = (root / FT / "src/autofit" / name).read_bytes().split(b"*/", 1)[0]
                notices["freetype/" + name + ".NOTICE"] = header + b"*/\n"
            notices["NOTICE.infinity"] = (
                "Infinity Deck 使用 FreeType 字体引擎。部分代码版权归 FreeType 项目所有，"
                "© 2026 The FreeType Project (https://freetype.org). All rights reserved.\n"
                "Matplotlib 调整了 get_data_path，按进程临时展开 wheel 内的数据目录，"
                "并以 Agg 为默认后端，未构建 Tk 和 macOS 扩展。\n"
            ).encode()
        write_wheel(wheel, root / dist, root / dist / subdir, notices)
        files["assets/infinity/" + wheel.name] = wheel
    return files
