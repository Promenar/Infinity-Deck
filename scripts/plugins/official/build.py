"""构建本机候选。依赖准备与离线签名分开运行，不上传制品。"""
import argparse
import base64
import csv
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import catalog
import package_plugin
import sign_feed
import native_tools

GROUPS = {
    "network": ("网络请求", "请求与证书校验", "requests certifi idna charset-normalizer urllib3"),
    "office": ("文档处理", "表格读写、PDF 与文档提取", "openpyxl et-xmlfile xlsxwriter pypdf docx2txt defusedxml"),
    "science": ("数值与图像", "矩阵计算、表格与 PNG", "numpy tabulate pypng"),
    "developer": ("开发工具", "Node.js、npm 与本机 C 编译运行", "ppci legacy-cgi"),
}
LIB = "lib/arm64-v8a/"
SUFFIX = ".cpython-314-aarch64-linux-android.so"


def source(cache, item, fetch=False):
    url = item["url"]
    catalog.require(url.startswith("https://files.pythonhosted.org/packages/"), "来源不在锁定仓库")
    path = cache / url.split("/")[-1]
    if fetch and not path.exists():
        with tempfile.NamedTemporaryFile(dir=cache) as tmp:
            with urllib.request.urlopen(url, timeout=60) as response:
                shutil.copyfileobj(response, tmp)
            tmp.flush()
            os.link(tmp.name, path)
    catalog.require(path.is_file() and not path.is_symlink(), "请先准备依赖")
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(block)
    catalog.require(digest.hexdigest() == item["sha256"], "依赖摘要不符")
    return path


def adapt(name, wheel, work):
    """拆开 Android 扩展并重建 RECORD，原生代码只由安装器解包。"""
    short = name.replace("-", "_") + ".whl"
    key = "assets/infinity/" + short
    if name not in {"numpy", "ppci"}:
        return {key: wheel}
    files = {key: work / short}
    rows = io.StringIO()
    writer = csv.writer(rows)
    with zipfile.ZipFile(wheel) as src, zipfile.ZipFile(files[key], "x") as dest:
        record, = [n for n in src.namelist() if n.endswith(".dist-info/RECORD")]

        def add(path, data):
            digest = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=").decode()
            writer.writerow([path, "sha256=" + digest, len(data)])
            dest.writestr(zipfile.ZipInfo(path), data, compress_type=zipfile.ZIP_DEFLATED)

        for path in src.namelist():
            if path == record or path.endswith("/"):
                continue
            if path.endswith(".so"):
                if path.startswith("numpy.libs/"):
                    lib = Path(path).name
                else:
                    catalog.require(path.endswith(SUFFIX), "不支持的扩展 ABI")
                    lib = "libpymod_" + path[:-len(SUFFIX)].replace("/", ".") + ".so"
                catalog.require(catalog.valid_payload(LIB + lib, 2) and LIB + lib not in files, "无效的原生库")
                files[LIB + lib] = work / lib
                with src.open(path) as f, (work / lib).open("xb") as out:
                    shutil.copyfileobj(f, out)
                continue
            data = src.read(path)
            if path == "ppci/lang/tools/yacc.py":
                old = b"        transform(open(filename), ob)"
                catalog.require(data.count(old) == 1, "语法资源加载点变化")
                data = data.replace(old, b'''        if str(filename).endswith("/ppci/codegen/burg.grammar"):
            from importlib.resources import files
            transform(io.StringIO(files("ppci.codegen").joinpath("burg.grammar").read_text()), ob)
        else:
            with open(filename) as stream:
                transform(stream, ob)''')
            add(path, data)
        if name == "ppci":
            add(record[:-6] + "LICENSE", (HERE / "PPCI-LICENSE.txt").read_bytes())
        writer.writerow([record, "", ""])
        dest.writestr(zipfile.ZipInfo(record), rows.getvalue())
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--fetch", action="store_true")
    parser.add_argument("--sign-dir", type=Path)
    parser.add_argument("--out", type=Path)
    parser.add_argument("--quickjs", type=Path)
    version = parser.add_mutually_exclusive_group()
    version.add_argument("--fresh", action="store_true", help="仅限没有已签名旧目录的新环境")
    version.add_argument("--previous", type=Path, help="保留已签名的首批非开发插件及其版本")
    parser.add_argument("--revision", type=int, default=2)
    args = parser.parse_args()
    args.cache.mkdir(exist_ok=True, parents=True)
    lock = json.loads((HERE / "sources.json").read_text())
    sources = {k: source(args.cache, v, args.fetch) for k, v in lock.items()}
    if args.fetch:
        list(native_tools.sources(args.cache, True))
        return
    if not (args.previous or args.fresh):
        parser.error("升级须传 --previous，首次构建请显式选择 --fresh")
    if not (args.out and args.sign_dir and args.quickjs):
        parser.error("签名需要输出目录、签名目录与 QuickJS 构建目录")
    out, keys = args.out, args.sign_dir
    sdk = Path(os.environ["ANDROID_HOME"])
    trust = catalog.ROOT / "native-ui/app/src/sideload/assets/plugins"
    cert = (trust / "apk.sha256").read_text().strip()
    catalog.require(package_plugin.certificate_digest(keys / "apk.der") == cert, "签名身份不符")
    tools = sdk / "build-tools/37.0.0"
    config = argparse.Namespace(lab=False, protocol=2, build_tools=tools, cert_sha256=cert)
    out.mkdir(parents=True)
    previous = {}
    if args.previous:
        previous = catalog.load_index(args.previous / "index.json", False, cert, 2)
        catalog.require(set(previous) == set(GROUPS) and previous["developer"]["versionCode"] == 1,
                        "仅从首批插件目录升级")
        catalog.require(args.revision > 1, "新修订须高于首批目录")
    entries = []
    with tempfile.TemporaryDirectory(dir=out) as tmp:
        for name, (title, summary, packages) in GROUPS.items():
            if previous and name != "developer":
                old = previous[name]
                apk = args.previous / old["filename"]
                baseline = catalog.inspect_apk(name, apk, config, "plugins-1.0.0")
                catalog.require(dict(baseline, title=title, summary=summary) == old, "原始插件与首批签名不符")
                shutil.copyfile(apk, out / apk.name)
                entries.append(old)
                continue
            files = {}
            for package in packages.split():
                files.update(adapt(package, sources[package], Path(tmp)))
            if name == "developer":
                files.update(native_tools.assemble(args.cache, Path(tmp)))
                files[LIB + "libdeckjs.so"] = args.quickjs / "libdeckjs.so"
            code, version = ("2", "1.1.0") if name == "developer" else ("1", "1.0.0")
            apk = out / (name + "-" + code + ".apk")
            payload = [v for k, path in files.items() for v in ("--payload", k + "=" + str(path))]
            package_plugin.main(["--id", name, "--protocol", "2", "--code", code, "--version", version,
                                 "--key", str(keys / "apk.pk8"), "--cert", str(keys / "apk.der"),
                                 "--output", str(apk), "--android-jar", str(sdk / "platforms/android-37.0/android.jar"),
                                 "--build-tools", str(tools), *payload])
            entry = catalog.inspect_apk(name, apk, config, "plugins-" + version)
            entries.append(dict(entry, title=title, summary=summary))
    index = out / "index.json"
    index.write_text(json.dumps(dict(schemaVersion=1, channel="release", plugins=entries), ensure_ascii=False))
    sign_feed.main(["--index", str(index), "--protocol", "2", "--cert-sha256", cert,
                    "--feed-cert", str(trust / "feed.der"), "--key", str(keys / "feed.pem"),
                    "--revision", str(args.revision), "--output", str(out / "feed-v2.json")])


if __name__ == "__main__":
    main()
