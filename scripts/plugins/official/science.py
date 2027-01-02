"""从受信目录升级科学计算插件。在独立目录交叉编译，签名阶段不联网。"""
import argparse
import base64
import csv
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request
import zipfile

import build
import catalog
import frame_native
import imaging
import package_plugin
import sign_feed
import xml_native

LOCK = json.loads((build.HERE / "extensions.json").read_text())
BASE = json.loads((build.HERE / "sources.json").read_text())
PYTHON = dict(line.split("=", 1) for line in (catalog.ROOT / "native-ui/app/python/python-android.properties")
              .read_text().splitlines() if line and not line.startswith("#"))
PY_ARCHIVE = "python-" + PYTHON["version"] + "-aarch64-linux-android.tar.gz"


def check_archive(path, sha):
    catalog.require(not path.is_symlink() and path.is_file(), "归档须为普通文件")
    with path.open("rb") as stream:
        catalog.require(hashlib.file_digest(stream, "sha256").hexdigest() == sha, "来源摘要不匹配")


def prepare(cache, fetch):
    cache.mkdir(parents=True, exist_ok=True)
    files = {k: build.source(cache, v, fetch) for k, v in (dict(numpy=BASE["numpy"]) | LOCK).items()}
    for name, (url, sha) in (xml_native.SOURCES | {
        PY_ARCHIVE: (PYTHON["baseUrl"] + PY_ARCHIVE, PYTHON["sha256.aarch64"])}).items():
        path = cache / name
        if fetch and not path.exists():
            with tempfile.NamedTemporaryFile(dir=cache) as tmp:
                with urllib.request.urlopen(url, timeout=90) as src:
                    shutil.copyfileobj(src, tmp)
                tmp.flush()
                check_archive(Path(tmp.name), sha)
                os.link(tmp.name, path)
        check_archive(path, sha)
    return files


def merge(target, files):
    for key, path in files.items():
        catalog.require(key not in target and catalog.valid_payload(key, 2), "重复或非法的插件载荷")
        target[key] = path
    return target


def rust(archive, prefix, ndk, work):
    check_archive(archive, LOCK["orjson"]["sha256"])
    with tarfile.open(archive) as src:
        src.extractall(work, filter="data")
    folder = work / ("orjson-" + LOCK["orjson"]["version"])
    compiler, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/aarch64-linux-android31-clang")
    env = dict(os.environ, CARGO_TARGET_DIR=str(work / "cargo"),
               CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=str(compiler),
               CC_aarch64_linux_android=str(compiler), AR_aarch64_linux_android=str(compiler.parent / "llvm-ar"),
               PYO3_CROSS_PYTHON_VERSION="3.14", PYO3_CROSS_LIB_DIR=str(prefix / "lib"),
               CARGO_ENCODED_RUSTFLAGS="\x1f".join(("-C", "link-arg=-Wl,-z,max-page-size=16384", "-C",
                   "link-arg=-L" + str(prefix / "lib"), "-C", "link-arg=-lpython3.14")))
    subprocess.run(["cargo", "build", "--offline", "--locked", "--release", "--target",
                    "aarch64-linux-android", "-j", "5"], cwd=folder, env=env, check=True)
    wheel = work / "orjson.whl"
    info = folder.name + ".dist-info/"
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(wheel, "x") as dest:
        def add(key, data):
            sha = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([key, "sha256=" + sha, len(data)])
            dest.writestr(zipfile.ZipInfo(key), data, compress_type=zipfile.ZIP_DEFLATED)
        for path in sorted((folder / "pysrc/orjson").iterdir()):
            if path.is_file():
                add("orjson/" + path.name, path.read_bytes())
        for path in sorted(folder.glob("LICENSE*")):
            add(info + "licenses/" + path.name, path.read_bytes())
        add(info + "METADATA", (folder / "PKG-INFO").read_bytes())
        add(info + "WHEEL", b"Wheel-Version: 1.0\nRoot-Is-Purelib: false\nTag: cp314-cp314-android_31_arm64_v8a\n")
        writer.writerow([info + "RECORD", "", ""])
        dest.writestr(zipfile.ZipInfo(info + "RECORD"), rows.getvalue())
    return {"assets/infinity/orjson.whl": wheel, build.LIB + "libpymod_orjson.orjson.so":
            work / "cargo/aarch64-linux-android/release/liborjson.so"}


def compile_all(src, files, ndk, work):
    with tarfile.open(src / PY_ARCHIVE) as archive:
        archive.extractall(work, filter="data")
    prefix = work / "prefix"
    native = {}
    for module in (imaging, xml_native, frame_native):
        temp = work / module.__name__
        temp.mkdir()
        extra = (files["numpy"],) if module == frame_native else ()
        merge(native, module.assemble(src, prefix, ndk, temp, *extra))
    merge(native, rust(files["orjson"], prefix, ndk, work))
    reader, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-readelf")
    for name, path in native.items():
        module = name.removeprefix(build.LIB + "libpymod_").removesuffix(".so")
        if module.startswith(("PIL.", "orjson.")):
            report = subprocess.check_output([reader, "-Whld", "--dyn-syms", path], text=True)
            frame_native.check_elf(report, module)
    return native


def upgrade(previous, out, keys, files, extra, work, revision, version, code):
    trust = catalog.ROOT / "native-ui/app/src/sideload/assets/plugins"
    cert = (trust / "apk.sha256").read_text().strip()
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools/37.0.0"
    config = argparse.Namespace(lab=False, protocol=2, build_tools=tools, cert_sha256=cert)
    catalog.require(package_plugin.certificate_digest(keys / "apk.der") == cert, "签名身份不符")
    old = catalog.load_index(previous / "index.json", False, cert, 2)
    build.verify_history(previous, (trust / "feed.der").read_bytes(), old, revision)
    catalog.require(code > old["science"]["versionCode"], "版本码未递增")
    out.mkdir(parents=True)
    entries = []
    for name, entry in old.items():
        apk = previous / entry["filename"]
        checked = catalog.inspect_apk(name, apk, config, "plugins-" + entry["versionName"])
        catalog.require(dict(checked, title=entry["title"], summary=entry["summary"]) == entry, "旧载荷不符")
        if name != "science":
            shutil.copyfile(apk, out / apk.name)
            entries.append(entry)
            continue
        (work / "numpy-check").mkdir()
        expected = build.adapt("numpy", files["numpy"], work / "numpy-check")
        with zipfile.ZipFile(apk) as z:
            for path, original in expected.items():
                catalog.require(z.read(path) == original.read_bytes(), "NumPy 运行库不匹配本轮编译头文件")
            for path in z.namelist():
                if catalog.valid_payload(path, 2):
                    local = work / Path(path).name
                    with z.open(path) as data, local.open("xb") as dest:
                        shutil.copyfileobj(data, dest)
                    merge(extra, {path: local})
        for dep in ("six", "python-dateutil", "tzdata"):
            merge(extra, build.adapt(dep, files[dep], work))
        output = out / f"science-{code}.apk"
        payload = [v for k, f in sorted(extra.items()) for v in ("--payload", k + "=" + str(f))]
        package_plugin.main(["--id", "science", "--protocol", "2", "--code", str(code), "--version", version,
                             "--key", str(keys / "apk.pk8"), "--cert", str(keys / "apk.der"),
                             "--output", str(output), "--android-jar", str(sdk / "platforms/android-37.0/android.jar"),
                             "--build-tools", str(tools), *payload])
        current = catalog.inspect_apk("science", output, config, "plugins-" + version)
        entries.append(dict(current, title=entry["title"], summary="矩阵计算、数据表、PNG、XML 与 JSON"))
    index = out / "index.json"
    index.write_text(json.dumps(dict(schemaVersion=1, channel="release", plugins=entries), ensure_ascii=False))
    sign_feed.main(["--index", str(index), "--protocol", "2", "--cert-sha256", cert,
                    "--feed-cert", str(trust / "feed.der"), "--key", str(keys / "feed.pem"),
                    "--revision", str(revision), "--output", str(out / "feed-v2.json")])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--fetch", action="store_true")
    for option in ("previous", "out", "sign-dir", "ndk"):
        parser.add_argument("--" + option, type=Path)
    args = parser.parse_args()
    sources = prepare(args.cache, args.fetch)
    if not args.fetch:
        if not (args.previous and args.out and args.sign_dir and args.ndk):
            parser.error("本机候选需要上一版目录、输出、签名目录及 NDK")
        with tempfile.TemporaryDirectory() as tmp:
            work = Path(tmp)
            native = compile_all(args.cache.resolve(), sources, args.ndk.resolve(), work)
            upgrade(args.previous, args.out, args.sign_dir, sources, native, work, 4, "1.1.0", 3)
