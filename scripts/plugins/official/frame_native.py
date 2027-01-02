"""用 pandas 官方源码与目标 NumPy 头文件构建 Android ARM64 扩展。"""
import base64
from concurrent.futures import ThreadPoolExecutor
import csv
from email.parser import BytesHeaderParser
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import tarfile
import tempfile
import zipfile


PANDAS = "pandas-3.1.2"
ARCHIVE = PANDAS + ".tar.gz"
INFO = PANDAS + ".dist-info/"
SOURCES = {
    ARCHIVE: (
        "https://files.pythonhosted.org/packages/8e/1c/c72c50f6da0283a55096f004c67ecf8f4523eae4dc97fe2b124332ba58f6/"
        + ARCHIVE,
        "66c6613dbc2b5e47c1e716d8b74e78849e19ec8ef61b60d4752e725bf61e758b",
    ),
}

# 对照 pandas/_libs/meson.build。复用 tokenizer 对象，按目标架构选取 NEON 分支。
TOKENIZER = ("src/parser/tokenizer.cpp", "src/parser/fast_float_wrappers.cpp")
NATIVE = {
    "pandas_parser": ("src/parser/io.c", "src/parser/pd_parser.c", *TOKENIZER),
    "pandas_datetime": ("src/vendored/numpy/datetime/np_datetime.c",
                        "src/vendored/numpy/datetime/np_datetime_strings.c",
                        "src/datetime/date_conversions.c", "src/datetime/pd_datetime.c"),
    "_ujson": ("src/vendored/ujson/python/ujson.c", "src/vendored/ujson/python/objToJSON.c",
               "src/vendored/ujson/python/JSONtoObj.c", "src/vendored/ujson/lib/ultrajsonenc.c",
               "src/vendored/ujson/lib/ultrajsondec.c"),
}
EXTRA = {
    "algos": ("simd/moments_neon.cpp",),
    "parsers": ("src/parser/io.c", *TOKENIZER),
    "lib": TOKENIZER,
    "tslibs.parsing": TOKENIZER,
}


def check_elf(report, module):
    loads = [int(line.split()[-1], 16) for line in report.splitlines() if line.strip().startswith("LOAD ")]
    deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", report))
    allowed = {"libc.so", "libdl.so", "libm.so", "libpython3.14.so"}
    if module.startswith("PIL."):
        allowed.add("libz.so")
    symbol = "PyInit_" + module.rsplit(".", 1)[-1]
    if (not re.search(r"Machine:\s+AArch64\b", report) or not loads or min(loads) < 16384
            or "libpython3.14.so" not in deps or deps - allowed
            or not re.search(r"FUNC\s+GLOBAL\s+DEFAULT\s+\d+\s+" + re.escape(symbol) + r"\b", report)):
        raise ValueError(f"{module} 架构、对齐、依赖或初始化符号不匹配")


def write_wheel(output, source, ndk):
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(output, "x") as wheel:
        def add(name, data):
            checksum = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([name, "sha256=" + checksum, len(data)])
            wheel.writestr(zipfile.ZipInfo(name), data, compress_type=zipfile.ZIP_DEFLATED)

        for path in sorted((source / "pandas").rglob("*")):
            rel = path.relative_to(source)
            if path.suffix in {".py", ".pyi", ".tpl"} and "tests" not in rel.parts and path.name != "conftest.py":
                add(rel.as_posix(), path.read_bytes())
        add("pandas/_version_meson.py", (source / "_version_meson.py").read_bytes())
        metadata = (source / "PKG-INFO").read_bytes()
        add(INFO + "METADATA", metadata)
        add(INFO + "WHEEL", b"Wheel-Version: 1.0\nGenerator: infinity\nRoot-Is-Purelib: false\n"
                            b"Tag: cp314-cp314-android_31_arm64_v8a\n")
        for name in BytesHeaderParser().parsebytes(metadata).get_all("License-File"):
            add(INFO + "licenses/" + name, (source / name).read_bytes())
        add(INFO + "licenses/NOTICE.toolchain", (ndk / "NOTICE.toolchain").read_bytes())
        writer.writerow([INFO + "RECORD", "", ""])
        wheel.writestr(zipfile.ZipInfo(INFO + "RECORD"), rows.getvalue())


def verified(path, digest):
    if path.is_symlink() or not path.is_file():
        raise ValueError(f"缺少构建依赖或文件为符号链接 {path.name}")
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(f"依赖摘要不符 {path.name}")
    return io.BytesIO(data)


def assemble(src: Path, prefix: Path, ndk: Path, work: Path, numpy_whl: Path) -> dict[str, Path]:
    """src 存放锁定的源码归档，work 存放本次独立构建与分离的插件载荷。"""
    work.mkdir(parents=True, exist_ok=True)
    root = Path(tempfile.mkdtemp(prefix="pandas-native-", dir=work)).resolve()
    with tarfile.open(fileobj=verified(src / ARCHIVE, SOURCES[ARCHIVE][1])) as archive:
        archive.extractall(root, filter="data")
    source = root / PANDAS
    libs = source / "pandas/_libs"
    numpy = json.loads(Path(__file__).with_name("sources.json").read_text())["numpy"]
    with zipfile.ZipFile(verified(numpy_whl, numpy["sha256"])) as archive:
        for name in archive.namelist():
            if name.startswith("numpy/_core/include/") or name.endswith(".pxd"):
                archive.extract(name, root)

    cc, = (ndk.resolve() / "toolchains/llvm/prebuilt").glob("*/bin/aarch64-linux-android31-clang")
    cxx = cc.with_name(cc.name + "++")
    readelf = cc.with_name("llvm-readelf")
    prefix = prefix.resolve()
    include = (prefix / "include/python3.14", root / "numpy/_core/include", libs / "include", root,
               source / "subprojects/fast_float-8.2.10/include", source / "subprojects/xsimd-14.2.0/include")
    (root / "pandas_simd_config.h").write_text("#define PANDAS_HAVE_NEON 1\n")
    for template in sorted(libs.glob("*.pxi.in")):
        subprocess.run([sys.executable, "-I", "generate_pxi.py", template, "-o", root], cwd=source, check=True)

    def compile_source(path):
        cpp = path.suffix == ".cpp"
        out = root / (path.name + ".o")
        mode = [cxx, "-std=c++20"] if cpp else [cc, "-std=c17", "-DCYTHON_USE_TYPE_SPECS=1"]
        subprocess.run([*mode, "-Os", "-DNDEBUG", "-fPIC", "-fvisibility=hidden", "-fno-strict-aliasing",
                        "-ffunction-sections", "-fdata-sections", "-DNPY_NO_DEPRECATED_API=0",
                        "-DNPY_TARGET_VERSION=NPY_1_21_API_VERSION", f"-ffile-prefix-map={root}=.",
                        *(f"-I{d}" for d in include), "-c", path, "-o", out], check=True)
        return out

    def link(module, objects):
        out = root / f"libpymod_pandas._libs.{module}.so"
        driver = [cxx, "-static-libstdc++"] if any(p.name.endswith(".cpp.o") for p in objects) else [cc]
        subprocess.run([*driver, "-shared", "-s", "-Wl,--no-undefined,--gc-sections,--exclude-libs,ALL",
                        "-Wl,-z,max-page-size=16384,-z,relro,-z,now", f"-Wl,-soname,{out.name}",
                        *objects, f"-L{prefix}/lib", "-lpython3.14", "-lm", "-o", out], check=True)
        check_elf(subprocess.check_output([readelf, "-Whld", "--dyn-syms", out], text=True), module)
        return "lib/arm64-v8a/" + out.name, out

    cython = [sys.executable, "-I", "-m", "cython", "-3", "-Xfreethreading_compatible=true", "--fast-fail"]

    def extension(module):
        extra = [objects[p] for p in EXTRA.get(module, ())]
        if module in NATIVE:
            return link(module, [objects[p] for p in NATIVE[module]])
        cpp = module == "window.aggregations"
        generated = root / (module + (".cpp" if cpp else ".c"))
        if module == "_cyutility":
            arguments = [f"--generate-shared={generated}"]
        else:
            arguments = ["-I", root, "-I", source, "-Xalways_allow_keywords=true", "--shared=pandas._libs._cyutility",
                         "--module-name", "pandas._libs." + module, "-o", generated, pyx[module].relative_to(source)]
            if cpp:
                arguments.insert(0, "--cplus")
        subprocess.run([*cython, *arguments], cwd=source, check=True)
        return link(module, [compile_source(generated), *extra])

    pyx = {".".join(p.relative_to(libs).with_suffix("").parts): p for p in sorted(libs.rglob("*.pyx"))}
    native_files = sorted({p for paths in (*NATIVE.values(), *EXTRA.values()) for p in paths})
    with ThreadPoolExecutor(max_workers=6) as pool:
        objects = dict(zip(native_files, pool.map(compile_source, (libs / p for p in native_files))))
        files = dict(pool.map(extension, (*NATIVE, "_cyutility", *pyx)))
    wheel = root / "pandas.whl"
    write_wheel(wheel, source, ndk)
    files["assets/infinity/pandas.whl"] = wheel
    return files
