"""生成隔离的侧载管理页验收样本，签名身份临时生成，不接受外部密钥或发布路径。"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import shutil

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import catalog
import package_plugin
import sign_feed


def offline_history(index, envelope, certificate):
    def compact(obj):
        return json.dumps(obj, ensure_ascii=False, separators=(",", ":"))
    state = dict(index, certSha256=certificate, active=[item["id"] for item in index["plugins"]])
    return compact(dict(feed=envelope.strip(), history=compact(state)))


def identity(directory, name):
    private, public = directory / (name + ".pem"), directory / (name + ".der")
    subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:3072", "-nodes",
                    "-days", "35", "-subj", "/CN=Infinity Deck Internal Verification " + name,
                    "-keyout", private, "-outform", "DER", "-out", public],
                   stderr=subprocess.DEVNULL, check=True)
    if name == "apk":
        path = directory / "apk.pk8"
        subprocess.run(["openssl", "pkcs8", "-topk8", "-nocrypt", "-in", private, "-outform", "DER",
                        "-out", path], check=True)
        private = path
    return private, public


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inputs", type=Path, required=True)
    options = parser.parse_args()
    folder = options.inputs.resolve()
    if catalog.ROOT / "native-ui/app/build" not in folder.parents:
        parser.error("请输入应用构建目录内的实验素材")
    target = folder / "manager"
    if target.exists() or target.is_symlink():
        parser.error("请为本轮准备新的实验目录")
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools/37.0.0"
    os.umask(0o077)
    with tempfile.TemporaryDirectory() as keys, tempfile.TemporaryDirectory(dir=folder) as stage:
        out = Path(stage)
        key, cert = identity(Path(keys), "apk")
        feed_key, feed_cert = identity(Path(keys), "feed")
        trust = out / "assets/plugins"
        trust.mkdir(parents=True)
        fingerprint = hashlib.sha256(cert.read_bytes()).hexdigest()
        (trust / "apk.sha256").write_text(fingerprint)
        shutil.copyfile(feed_cert, trust / "feed.der")
        assets = folder / "assets/infinity"
        lib = folder / "jniLibs/arm64-v8a"
        entries = []
        for plugin, version, title, summary, files in [
            ("office", 2, "电子表格", "读写 Excel 工作簿，保留公式和单元格样式。", {
                "assets/infinity/sheet.whl": assets / "sheet.whl",
                "assets/infinity/xml.whl": assets / "xml.whl",
            }),
            ("runtime", 1, "数值统计", "计算均值与方差，提供 Python 扩展和命令行工具。", {
                "lib/arm64-v8a/libdecksum.so": lib / "libdecksum.so",
                "lib/arm64-v8a/libpyext_infinity_stats.so": lib / "libpyext_infinity_stats.so",
            }),
        ]:
            apk = out / (plugin + ".apk")
            payload = [opt for name, file in files.items() for opt in ("--payload", f"{name}={file}")]
            package_plugin.main(["--id", plugin, "--code", str(version), "--version", f"1.{version-1}.0",
                                 "--key", str(key), "--cert", str(cert), "--output", str(apk),
                                 "--build-tools", str(tools), "--android-jar", str(sdk / "platforms/android-37.0/android.jar"),
                                 *payload])
            args = argparse.Namespace(lab=False, cert_sha256=fingerprint, build_tools=tools)
            entry = catalog.inspect_apk(plugin, apk, args, "verification-local")
            entries.append(dict(entry, title=title, summary=summary))
        index = dict(schemaVersion=1, channel="release", plugins=entries)
        (out / "index.json").write_text(json.dumps(index))
        sign_feed.main(["--index", str(out / "index.json"), "--cert-sha256", fingerprint,
                        "--feed-cert", str(feed_cert), "--key", str(feed_key), "--revision", "1",
                        "--output", str(out / "feed.json")])
        history = offline_history(index, (out / "feed.json").read_text(), fingerprint)
        (out / "plugin-history.json").write_text(history)
        out.rename(target)


if __name__ == "__main__":
    main()
