"""离线构建科学计算与开发工具的原生生态候选。"""
import argparse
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
import frame_native
import native_tools
import node_ecology
import numeric
import photo
import plot_native
import science
from build import catalog, package_plugin, sign_feed

REVISION = 6
TARGETS = {"science": ("1.2.0", 4, "科学计算、绘图与图像处理"),
           "developer": ("1.2.1", 5, "Node.js、打包、图像处理与本机 C")}


def prepare(cache, fetch):
    cache.mkdir(parents=True, exist_ok=True)
    sources = {}
    for group in (photo, plot_native, numeric, node_ecology):
        for name, spec in group.SOURCES.items():
            catalog.require(sources.setdefault(name, spec)[1] == spec[1], "来源锁冲突")
    py = science.PY_ARCHIVE
    sources[py] = (science.PYTHON["baseUrl"] + py, science.PYTHON["sha256.aarch64"])
    for name, (url, expected) in sources.items():
        path = cache / name
        if fetch and not path.exists():
            with tempfile.NamedTemporaryFile(dir=cache) as temp:
                with urllib.request.urlopen(url, timeout=120) as source:
                    shutil.copyfileobj(source, temp)
                temp.flush()
                science.check_archive(Path(temp.name), expected)
                os.link(temp.name, path)
        science.check_archive(path, expected)
    build.source(cache, science.LOCK["pillow"], fetch)
    list(native_tools.sources(cache, fetch))
    return build.source(cache, science.BASE["numpy"], fetch)


def compile_all(src, ndk, work, numpy):
    with tarfile.open(src / science.PY_ARCHIVE) as archive:
        archive.extractall(work, filter="data")
    result = {k: {} for k in TARGETS}
    for module in (numeric, photo, node_ecology, plot_native):
        directory = work / module.__name__
        directory.mkdir()
        items = module.assemble(src, work / "prefix", ndk, directory, *([numpy] if module is plot_native else []))
        science.merge(result["developer" if module is node_ecology else "science"], items)
    directory = work / "developer"
    directory.mkdir()
    # 保留已签名版本的运行时和数据，仅更新启动器。
    rebuilt = native_tools.assemble(src, directory)
    science.merge(result["developer"], {k: v for k, v in rebuilt.items() if k.startswith(build.LIB + "libdeckcmd_")})
    reader, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-readelf")
    for key, path in result["science"].items():
        if key.startswith(build.LIB + "libpymod_PIL."):
            report = subprocess.check_output([reader, "-Whld", "--dyn-syms", path], text=True)
            frame_native.check_elf(report, path.name[9:-3])
    return result


def replaceable(plugin, path):
    if plugin == "science":
        return path == "assets/infinity/pillow.whl" or path.startswith(build.LIB + "libpymod_PIL.")
    return plugin == "developer" and path in {"assets/infinity/node_modules.whl", build.LIB + "libdeckcmd_esbuild.so"} | {
        build.LIB + "libdeckcmd_" + name + ".so" for name in native_tools.BACKENDS}


def validate_delta(plugin, existing, additions):
    if plugin == "science":
        for stem in ("numpy", "pillow", "pandas", "python_dateutil", "six", "tzdata", "orjson", "lxml"):
            catalog.require(f"assets/infinity/{stem}.whl" in existing, "科学计算升级基线不完整")
    catalog.require(all(replaceable(plugin, k) for k in set(existing) & set(additions)), "禁止无关覆盖")
    catalog.require(all(k in additions for k in existing if replaceable(plugin, k)), "未完整更新旧模块")
    needed = {"science": {"assets/infinity/scipy.whl", "assets/infinity/matplotlib.whl",
                          build.LIB + "libpymod_PIL._imagingft.so"},
              "developer": {"assets/infinity/node_modules.whl", build.LIB + "libdeckcmd_esbuild.so"}}
    catalog.require(needed[plugin] <= set(additions), "新增模块缺失")


def upgrade(previous, out, keys, additions, work, numpy):
    trust = catalog.ROOT / "native-ui/app/src/sideload/assets/plugins"
    cert = (trust / "apk.sha256").read_text().strip()
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools/37.0.0"
    config = argparse.Namespace(lab=False, protocol=2, build_tools=tools, cert_sha256=cert)
    catalog.require(package_plugin.certificate_digest(keys / "apk.der") == cert, "签名身份不符")
    old = catalog.load_index(previous / "index.json", False, cert, 2)
    build.verify_history(previous, (trust / "feed.der").read_bytes(), old, REVISION)
    catalog.require(set(TARGETS) <= set(old), "缺少升级基线")
    baseline = tuple(old[k]["versionCode"] for k in ("science", "developer"))
    catalog.require(baseline in ((3, 3), (4, 4)), "不支持的插件基线")
    out.mkdir(parents=True)
    entries = []
    for name, entry in old.items():
        apk = previous / entry["filename"]
        checked = catalog.inspect_apk(name, apk, config, "plugins-" + entry["versionName"])
        catalog.require(dict(checked, title=entry["title"], summary=entry["summary"]) == entry, "旧载荷不符")
        if name not in TARGETS or (name == "science" and baseline == (4, 4)):
            shutil.copyfile(apk, out / apk.name)
            entries.append(entry)
            continue
        version, code, summary = TARGETS[name]
        catalog.require(code > entry["versionCode"], "版本码未递增")
        stage = work / ("old-" + name)
        stage.mkdir()
        files = {}
        with zipfile.ZipFile(apk) as z:
            if name == "science":
                for path, src in build.adapt("numpy", numpy, work).items():
                    catalog.require(z.read(path) == src.read_bytes(), "NumPy 头文件与运行库不匹配")
            for path in z.namelist():
                if catalog.valid_payload(path, 2):
                    dest = stage / Path(path).name
                    with z.open(path) as source, dest.open("xb") as target:
                        shutil.copyfileobj(source, target)
                    files[path] = dest
        validate_delta(name, files, additions[name])
        files.update(additions[name])
        output = out / f"{name}-{code}.apk"
        payload = [v for k, f in sorted(files.items()) for v in ("--payload", k + "=" + str(f))]
        package_plugin.main(["--id", name, "--protocol", "2", "--code", str(code), "--version", version,
                             "--key", str(keys / "apk.pk8"), "--cert", str(keys / "apk.der"),
                             "--output", str(output), "--android-jar", str(sdk / "platforms/android-37.0/android.jar"),
                             "--build-tools", str(tools), *payload])
        current = catalog.inspect_apk(name, output, config, "plugins-" + version)
        entries.append(dict(current, title=entry["title"], summary=summary))
    index = out / "index.json"
    index.write_text(json.dumps(dict(schemaVersion=1, channel="release", plugins=entries), ensure_ascii=False))
    sign_feed.main(["--index", str(index), "--protocol", "2", "--cert-sha256", cert,
                    "--feed-cert", str(trust / "feed.der"), "--key", str(keys / "feed.pem"),
                    "--revision", str(REVISION), "--output", str(out / "feed-v2.json")])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--fetch", action="store_true")
    for option in ("previous", "out", "sign-dir", "ndk"):
        parser.add_argument("--" + option, type=Path)
    args = parser.parse_args()
    wheel = prepare(args.cache, args.fetch)
    if not args.fetch:
        if not (args.previous and args.out and args.sign_dir and args.ndk):
            parser.error("需要上一版目录、输出、签名目录及 NDK")
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            built = compile_all(args.cache.resolve(), args.ndk.resolve(), root, wheel)
            upgrade(args.previous, args.out, args.sign_dir, built, root, wheel)
