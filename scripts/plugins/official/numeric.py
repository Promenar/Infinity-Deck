"""从锁定的 Termux Android 归档构建 SciPy。依赖改为插件专有名称。"""
import json
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
import zipfile

import build
import native_tools

LOCK = json.loads(Path(__file__).with_name("scipy_sources.json").read_text())
SOURCES = {k + ".deb": (native_tools.SOURCE + v["Filename"], v["SHA256"]) for k, v in LOCK.items()}


def module_path(rel):
    if not rel.startswith("scipy/") or not rel.endswith(build.SUFFIX):
        raise ValueError("SciPy 扩展版本或路径不符")
    parts = rel[:-len(build.SUFFIX)].split("/")
    if not all(p.isidentifier() for p in parts):
        raise ValueError("非法的模块名")
    return native_tools.LIB + "libpymod_" + ".".join(parts) + ".so"


def names(digests):
    return {name: name[:-3].replace("-", "_") + "-" + digest[:8] + ".so"
            for name, digest in digests.items()}


def extract(src, work):
    for filename, (_, expected) in SOURCES.items():
        path = src / filename
        if path.is_symlink() or native_tools.digest(path) != expected:
            raise ValueError("数值库摘要不符")
        with tempfile.TemporaryFile() as stream:
            subprocess.run(["tar", "-xOf", path, "data.tar.xz"], stdout=stream, check=True)
            stream.seek(0)
            with tarfile.open(fileobj=stream, mode="r|xz") as archive:
                for member in archive:
                    name = member.name.removeprefix("./")
                    if not member.isfile() or not name.startswith(native_tools.PREFIX):
                        continue
                    rel = name[len(native_tools.PREFIX):]
                    if not rel.startswith(("lib/", "share/doc/")) or ".." in rel.split("/"):
                        continue
                    dest = work / rel
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    with archive.extractfile(member) as inp, dest.open("xb") as out:
                        shutil.copyfileobj(inp, out)


def assemble(src, prefix, ndk, work):
    extract(src, work)
    tools, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/aarch64-linux-android31-clang")
    lib = work / "lib"
    # 从静态库重链接，避免发行包中旧的 4 KiB 段对齐。
    subprocess.run([tools, "-shared", "-Wl,-z,max-page-size=16384", "-Wl,--no-undefined",
                    "-Wl,--whole-archive", lib / "libandroid-complex-math.a", "-Wl,--no-whole-archive",
                    "-lm", "-o", lib / "libandroid-complex-math.so"], check=True)
    mapping = names({p.name: native_tools.digest(p) for p in lib.glob("*.so")})
    result = {}
    for original, name in mapping.items():
        target = lib / original
        subprocess.run(["patchelf", "--page-size", "16384", "--set-soname", name, target], check=True)
        result[native_tools.LIB + name] = target
    site = lib / "python3.14/site-packages"
    wheel = work / "scipy.whl"
    with zipfile.ZipFile(wheel, "x", compression=zipfile.ZIP_DEFLATED) as z:
        for p in sorted(site.rglob("*")):
            if not p.is_file() or "tests" in p.parts or p.name in {"RECORD", "direct_url.json"}:
                continue
            rel = p.relative_to(site).as_posix()
            if p.suffix == ".so":
                args = ["patchelf", "--page-size", "16384", "--remove-rpath"]
                for dep, renamed in mapping.items():
                    args.extend(["--replace-needed", dep, renamed])
                subprocess.run([*args, p], check=True)
                result[module_path(rel)] = p
            elif p.suffix != ".pyc":
                z.writestr(rel, p.read_bytes())
        for p in (work / "share/doc").rglob("copyright"):
            z.writestr("notices/" + p.parent.name + "/copyright", p.read_bytes())
    for key, p in result.items():
        elf = subprocess.check_output([tools.parent / "llvm-readelf", "-Whld", p], text=True)
        loads = [int(line.split()[-1], 16) for line in elf.splitlines() if line.strip().startswith("LOAD ")]
        deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", elf))
        if (not loads or min(loads) < 16384 or not re.search(r"Machine:\s+AArch64", elf) or
                deps - set(mapping.values()) - {"libm.so", "libc.so", "libdl.so", "libpython3.14.so"}):
            raise ValueError("无效的数值扩展依赖或对齐 " + key)
    result["assets/infinity/scipy.whl"] = wheel
    return result
