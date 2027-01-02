#!/usr/bin/env python3
"""本地签名正式插件目录。独立 RSA 私钥保存在仓库外，仅通过文件交给 OpenSSL。"""

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import tempfile
import time

import catalog
from catalog import require


PREFIX = {1: b"Infinity-Deck-Plugin-Feed-v1", 2: b"Infinity-Deck-Plugin-Feed-v2"}
MAX_FEED = 512 * 1024


def openssl(*args, data=b""):
    result = subprocess.run(["openssl", *args], input=data, capture_output=True, timeout=60)
    require(result.returncode == 0, "本机签名或证书验证失败")
    return result.stdout


def private_file(path):
    info = path.lstat()
    require(stat.S_ISREG(info.st_mode) and not info.st_mode & 0o077
            and info.st_uid == os.getuid() and catalog.ROOT not in path.resolve().parents,
            "密钥须为仓库外、仅本人可读的普通文件")
    return path.resolve()


def verify(payload, signature, public):
    with tempfile.TemporaryDirectory() as folder:
        pub = Path(folder) / "public.pem"
        sig = Path(folder) / "signature.bin"
        pub.write_bytes(public)
        sig.write_bytes(signature)
        openssl("dgst", "-sha256", "-verify", pub, "-signature", sig, "-sigopt", "rsa_padding_mode:pkcs1",
                data=payload)


def check_previous(path, revision, public, protocol):
    require(path.is_file() and path.stat().st_size <= MAX_FEED, "原目录不可用")
    previous = json.loads(path.read_bytes(), object_pairs_hook=catalog.unique_object)
    require(isinstance(previous, dict) and set(previous) == {"payload", "signature"}
            and all(isinstance(value, str) for value in previous.values()), "原目录格式无效")
    payload = base64.b64decode(previous["payload"], validate=True)
    verify(payload, base64.b64decode(previous["signature"], validate=True), public)
    header = payload.split(b"\n", 4)
    require(len(header) == 5 and header[0] == PREFIX[protocol] and 0 < int(header[1]) < revision,
            "修订号须高于原目录")
    return json.loads(header[4], object_pairs_hook=catalog.unique_object)


def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--protocol", type=int, choices=(1, 2), default=1)
    cli.add_argument("--index", type=Path, required=True)
    cli.add_argument("--cert-sha256", type=str.lower, required=True, help="受信 APK 证书指纹")
    cli.add_argument("--feed-cert", type=Path, required=True, help="独立的 DER X.509 目录证书")
    cli.add_argument("--key", type=Path, required=True, help="离线 RSA 私钥文件")
    cli.add_argument("--pass-file", type=Path, help="加密私钥的独立口令文件")
    cli.add_argument("--revision", type=int, required=True)
    cli.add_argument("--valid-days", type=int, default=14)
    cli.add_argument("--output", type=Path, required=True)
    args = cli.parse_args(argv)
    require(0 < args.revision < 2 ** 63 and 1 <= args.valid_days <= 30, "修订号或有效期无效")
    require(re.fullmatch(catalog.DIGEST, args.cert_sha256), "APK 证书指纹格式无效")
    filename = "feed.json" if args.protocol == 1 else "feed-v2.json"
    require(args.output.name == filename and not args.output.is_symlink(), "输出须使用对应协议的目录名")
    key = private_file(args.key)
    passin = ["-passin", "file:" + str(private_file(args.pass_file))] if args.pass_file else []
    require(args.index.stat().st_size <= MAX_FEED, "源目录过大")
    entries = catalog.load_index(args.index, False, args.cert_sha256, args.protocol)
    require(len({entry["url"] for entry in entries.values()}) == len(entries), "重复的发布资产地址")
    index = dict(schemaVersion=1, channel="release", plugins=[entries[k] for k in sorted(entries)])
    issued = int(time.time())
    ttl = args.valid_days * 86400
    payload = b"\n".join([PREFIX[args.protocol], str(args.revision).encode(), str(issued).encode(), str(issued + ttl).encode(),
                           json.dumps(index, separators=(",", ":"), sort_keys=True).encode()])
    der = args.feed_cert.read_bytes()
    require(hashlib.sha256(der).hexdigest() != args.cert_sha256, "目录和 APK 须使用独立证书")
    require(openssl("x509", "-inform", "DER", "-outform", "DER", data=der) == der, "目录证书格式无效")
    openssl("x509", "-inform", "DER", "-noout", "-checkend", str(ttl), data=der)
    public = openssl("x509", "-inform", "DER", "-noout", "-pubkey", data=der)
    bits = re.search(rb"\(([0-9]+) bit\)", openssl("rsa", "-pubin", "-noout", "-text", data=public))
    require(bits and int(bits[1]) >= 2048, "目录证书须为至少 2048 位 RSA")
    if args.output.exists():
        check_previous(args.output, args.revision, public, args.protocol)
    legacy = args.output.with_name("feed.json")
    if args.protocol == 2 and legacy.exists():
        check_previous(legacy, args.revision, public, 1)
    signature = openssl("dgst", "-sha256", "-sign", key, *passin, "-sigopt", "rsa_padding_mode:pkcs1",
                        data=payload)
    verify(payload, signature, public)
    envelope = dict(payload=base64.b64encode(payload).decode(), signature=base64.b64encode(signature).decode())
    document = json.dumps(envelope, separators=(",", ":")) + "\n"
    require(len(document) <= MAX_FEED, "签名目录超过 512 KiB")
    with tempfile.TemporaryDirectory(dir=args.output.parent) as folder:
        tmp = Path(folder) / "feed.json"
        tmp.write_text(document, encoding="ascii")
        tmp.replace(args.output)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.TimeoutExpired):
        sys.exit("本地目录签名失败，请核对目录、修订号、离线证书和密钥权限。")
