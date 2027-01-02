#!/usr/bin/env python3
"""使用本地 SDK 和独立 RSA 签名封装正式资源插件。只生成一个新 APK，不发布。"""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile

import catalog
from catalog import require
import plugin_icons
import sign_feed


def check_subject(der):
    subject = sign_feed.openssl("x509", "-inform", "DER", "-noout", "-subject", data=der)
    require(not re.search(rb"Infinity\s+Lab\s+Only|Android\s+Debug|PluginLab", subject, re.I),
            "正式插件禁止实验和调试证书")


def certificate_digest(path):
    der = path.read_bytes()
    require(sign_feed.openssl("x509", "-inform", "DER", "-outform", "DER", data=der) == der,
            "需要单个 DER X.509 证书")
    check_subject(der)
    sign_feed.openssl("x509", "-inform", "DER", "-noout", "-checkend", "0", data=der)
    public = sign_feed.openssl("x509", "-inform", "DER", "-noout", "-pubkey", data=der)
    bits = re.search(rb"\(([0-9]+) bit\)", sign_feed.openssl("rsa", "-pubin", "-noout", "-text", data=public))
    require(bits and int(bits[1]) >= 2048, "插件证书须为至少 2048 位 RSA")
    return hashlib.sha256(der).hexdigest()


def read_payloads(specs, key, protocol=1):
    require(specs and (protocol != 1 or len(specs) <= 16), "载荷数量超出协议限制")
    files = {}
    for spec in specs:
        name, sep, source = spec.partition("=")
        require(sep and source and catalog.valid_payload(name, protocol) and name not in files, "载荷路径无效或重复")
        path = Path(source)
        require(path.is_file() and not path.is_symlink() and not path.samefile(key), "载荷须为独立普通文件")
        with path.open("rb") as stream:
            info = os.fstat(stream.fileno())
            require(not os.path.samestat(info, key.stat()), "载荷须独立于签名文件")
            require(info.st_size > 0 and (protocol != 1 or info.st_size <= catalog.MIB), "载荷体积超过协议限制")
            if name.endswith(".whl"):
                require(zipfile.is_zipfile(stream), "wheel 格式无效")
            else:
                data = stream.read(20)
                require(data.startswith(b"\x7fELF\x02\x01") and data[18:20] == b"\xb7\x00", "仅接受 arm64 ELF")
        files[name] = (path, info)
    return files


def package(folder, args, files):
    manifest = folder / "AndroidManifest.xml"
    manifest.write_text(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.promenar.infinity.plugin.{args.id}" android:versionCode="{args.code}" android:versionName="{args.version}">
    <uses-sdk android:minSdkVersion="31" android:targetSdkVersion="36"/>
    <application android:label="Infinity Deck {args.id}" android:hasCode="false"
        android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round"
        android:allowBackup="false" android:extractNativeLibs="true">
        <activity android:name="android.app.Activity" android:exported="true" android:permission="android.permission.DUMP">
            <intent-filter><action android:name="com.promenar.infinity.plugin.DISCOVER"/></intent-filter>
        </activity>
    </application>
</manifest>''', encoding="utf-8")
    unsigned = folder / "unsigned.apk"
    aligned = folder / "aligned.apk"
    signed = folder / "signed" / args.output.name
    signed.parent.mkdir()
    resources = folder / "res"
    compiled = folder / "icons.zip"
    plugin_icons.write_resources(resources, args.id)
    catalog.sdk(args.build_tools, "aapt2", "compile", "--no-crunch", "--dir", resources, "-o", compiled)
    catalog.sdk(args.build_tools, "aapt2", "link", "-I", args.android_jar, "--manifest", manifest, compiled,
                "-o", unsigned)
    descriptor = dict(id=args.id, minHostProtocol=args.protocol, maxHostProtocol=args.protocol)
    hashes = {}
    with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_STORED, allowZip64=False) as archive:
        archive.writestr(catalog.DESCRIPTOR, json.dumps(descriptor))
        for name, (path, original) in sorted(files.items()):
            digest = hashlib.sha256()
            item = zipfile.ZipInfo(name)
            item.file_size = original.st_size
            with path.open("rb") as stream, archive.open(item, "w") as output:
                info = os.fstat(stream.fileno())
                require(os.path.samestat(info, original) and info.st_ctime_ns == original.st_ctime_ns,
                        "打包前载荷已变化")
                for block in iter(lambda: stream.read(catalog.MIB), b""):
                    output.write(block)
                    digest.update(block)
                require(os.fstat(stream.fileno()).st_ctime_ns == original.st_ctime_ns, "打包时载荷已变化")
            hashes[name] = digest.hexdigest()
        archive.writestr("assets/infinity/payload.json", json.dumps(hashes, sort_keys=True))
    catalog.sdk(args.build_tools, "zipalign", "-P", "16", "4", unsigned, aligned)
    catalog.sdk(args.build_tools, "apksigner", "sign", "--key", args.key, "--cert", args.cert,
                "--v4-signing-enabled", "false", "--out", signed, aligned)
    catalog.sdk(args.build_tools, "zipalign", "-c", "-P", "16", "4", signed)
    # 本地核验仅借用合法标签校验资产路径，实际发布标签由 catalog.py build 指定。
    item = catalog.inspect_apk(args.id, signed, args, "local-check")
    require(item["versionCode"] == args.code and item["versionName"] == args.version, "签名后版本不符")
    # 同卷硬链接保证目标已存在时拒绝提交，避免检查与输出之间发生覆盖。
    os.link(signed, args.output)


def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--protocol", type=int, choices=(1, 2), default=1)
    cli.add_argument("--id", required=True)
    cli.add_argument("--code", type=int, required=True)
    cli.add_argument("--version", required=True)
    cli.add_argument("--payload", action="append", required=True, metavar="APK内路径=本机文件")
    cli.add_argument("--key", type=Path, required=True, help="仓库外 RSA PKCS#8 DER 私钥文件")
    cli.add_argument("--cert", type=Path, required=True, help="对应的 DER X.509 插件证书")
    cli.add_argument("--output", type=Path, required=True)
    cli.add_argument("--build-tools", type=Path, required=True)
    cli.add_argument("--android-jar", type=Path, required=True)
    args = cli.parse_args(argv)
    require(re.fullmatch(r"[a-z][a-z0-9_]{0,62}", args.id), "插件 ID 无效")
    require(1 <= args.code <= 2100000000 and re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", args.version),
            "插件版本无效")
    require(re.fullmatch(catalog.SEGMENT + r"\.apk", args.output.name)
            and not re.search("debug|pluginlab", args.output.name, re.I), "输出文件名无效")
    require(not args.output.is_symlink() and not args.output.exists(), "输出已存在")
    args.key = sign_feed.private_file(args.key)
    args.lab = False
    args.cert_sha256 = certificate_digest(args.cert)
    files = read_payloads(args.payload, args.key, args.protocol)
    native = any(name.startswith("lib/") for name in files)
    require((args.id != "office" or not native) and (args.id != "runtime" or native), "插件 ABI 不符")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.output.parent) as folder:
        package(Path(folder), args, files)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.TimeoutExpired, zipfile.BadZipFile, zipfile.LargeZipFile):
        sys.exit("插件封装失败，请核对本地 SDK、载荷、签名身份和输出位置。")
