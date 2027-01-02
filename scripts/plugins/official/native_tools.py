"""将已锁定的 Android ARM64 工具和依赖组装为开发插件的原生载荷。"""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
SOURCE = "https://packages.termux.dev/apt/termux-main/"
PREFIX = "data/data/com.termux/files/usr/"
LIB = "lib/arm64-v8a/"
BACKENDS = {"node": "node", "npm": "node", "npx": "node", "cc": "tcc", "tcc": "tcc", "ccrun": "tcc"}
# 只取本 ABI 实际用到的依赖闭包。不将发行环境中的全局前缀带入宿主搜索路径。
NATIVE = {
    "libz.so.1": "libz.so.1.4", "libcares.so": "libcares.so",
    "libsqlite3.so": "libsqlite3.so.3.55.0", "libcrypto.so.4": "libcrypto.so.4",
    "libssl.so.4": "libssl.so.4", "libicui18n.so.79": "libicui18n.so.79.1",
    "libicuuc.so.79": "libicuuc.so.79.1", "libicudata.so.79": "libicudata.so.79.1",
    "libc++_shared.so": "libc++_shared.so", "libtcc.so": "libtcc.so",
}


def library_file(name):
    if not re.fullmatch(r"lib[A-Za-z0-9_+.-]+[.]so(?:[.][0-9]+)*", name) or ".." in name:
        raise ValueError("原生依赖名无效")
    return "libdeckdep_" + name.encode("ascii").hex() + ".so"


def sources(cache, fetch):
    lock = json.loads((HERE / "native_sources.json").read_text())
    for name, record in lock.items():
        path = cache / (name + ".deb")
        if fetch and not path.exists():
            with tempfile.NamedTemporaryFile(dir=cache) as tmp:
                with urllib.request.urlopen(SOURCE + record["Filename"], timeout=60) as stream:
                    shutil.copyfileobj(stream, tmp)
                tmp.flush()
                if digest(tmp.name) != record["SHA256"]:
                    raise ValueError("下载的原生依赖与锁定版本不符")
                os.link(tmp.name, path)
        if path.is_symlink() or digest(path) != record["SHA256"]:
            raise ValueError("原生依赖与锁定版本不符：" + name)
        yield name, path


def digest(path):
    value = hashlib.sha256()
    with open(path, "rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def asset_path(package, path):
    if package == "npm" and path.startswith("lib/node_modules/npm/"):
        return path[len("lib/node_modules/"):]
    if package == "ndk-sysroot":
        if path.startswith("include/") and path.split("/")[1] not in {
            "c++", "arm-linux-androideabi", "i686-linux-android", "x86_64-linux-android", "riscv64-linux-android"
        }:
            return "sys/" + path
        if path in ("lib/crtbegin_dynamic.o", "lib/crtend_android.o"):
            return "sys/" + path
    if package == "tcc" and path.startswith("lib/tcc/"):
        return "sys/" + path
    if path.startswith("share/doc/") and path.endswith(("/copyright", "/LICENSE")):
        return "notices/" + path[len("share/doc/"):]
    if package == "termux-licenses" and path.startswith("share/LICENSES/"):
        return "notices/" + path[len("share/"):]
    return None


def assemble(cache, work):
    sdk = Path(os.environ["ANDROID_HOME"])
    ndk = sdk / "ndk" / "28.2.13676358" / "toolchains" / "llvm" / "prebuilt"
    tools, = ndk.glob("*/bin/aarch64-linux-android31-clang")
    wanted = {"lib/" + f: library_file(lib) for lib, f in NATIVE.items()}
    wanted.update({"bin/" + name: "libdeckpriv_" + name + ".so" for name in set(BACKENDS.values())})
    data = work / "developer_assets.whl"
    payload = {"assets/infinity/" + data.name: data}
    seen = set()
    with zipfile.ZipFile(data, "x") as assets:
        for package, path in sources(cache, False):
            with tempfile.TemporaryFile() as stream:
                subprocess.run(["tar", "-xOf", path, "data.tar.xz"], stdout=stream, check=True)
                stream.seek(0)
                with tarfile.open(fileobj=stream, mode="r|xz") as archive:
                    for item in archive:
                        name = item.name.removeprefix("./")
                        if not item.isfile() or not name.startswith(PREFIX):
                            continue
                        rel = name[len(PREFIX):]
                        if any(p in ("", ".", "..") or "\\" in p for p in rel.split("/")):
                            raise ValueError("依赖文件路径无效")
                        if rel in wanted:
                            target = work / wanted[rel]
                            with archive.extractfile(item) as src, target.open("xb") as dest:
                                shutil.copyfileobj(src, dest)
                            payload[LIB + target.name] = target
                            continue
                        output = asset_path(package, rel)
                        if output:
                            if output in seen:
                                raise ValueError("工具资源重复：" + output)
                            seen.add(output)
                            entry = zipfile.ZipInfo(output)
                            entry.compress_type = zipfile.ZIP_DEFLATED
                            with archive.extractfile(item) as src, assets.open(entry, "w") as dest:
                                shutil.copyfileobj(src, dest)
        assets.write(HERE / "native_sources.json", "notices/native_sources.json")
    if len(payload) != len(wanted) + 1 or not {
        "npm/bin/npm-cli.js", "npm/bin/npx-cli.js", "sys/include/stdio.h",
        "sys/lib/crtbegin_dynamic.o", "sys/lib/crtend_android.o", "sys/lib/tcc/libtcc1.a"
    } <= seen:
        raise ValueError("缺失运行时、系统头文件或工具资源")
    driver = (HERE / "tool_driver.py").read_text()
    (work / "driver.h").write_text("#define DRIVER " + json.dumps(driver, ensure_ascii=False) + "\n")
    for alias, backend in BACKENDS.items():
        target = work / ("libdeckcmd_" + alias + ".so")
        subprocess.run([tools, "-Wall", "-Wextra", "-Werror", "-Os", "-Wl,-z,max-page-size=16384",
                        "-Wl,-z,relro,-z,now", "-s", '-DTOOL="' + alias + '"', '-DBACKEND="' + backend + '"',
                        "-I", work, HERE / "tool_launcher.c", "-o", target], check=True)
        payload[LIB + target.name] = target
    for key, path in payload.items():
        if not key.startswith(LIB):
            continue
        report = subprocess.check_output([tools.parent / "llvm-readelf", "-Wld", path], text=True)
        loads = [int(row.split()[-1], 16) for row in report.splitlines() if row.strip().startswith("LOAD ")]
        deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", report))
        if not loads or min(loads) < 16384 or deps - set(NATIVE) - {"libc.so", "libm.so", "libdl.so"}:
            raise ValueError("原生程序对齐或依赖不匹配：" + path.name)
    return payload
