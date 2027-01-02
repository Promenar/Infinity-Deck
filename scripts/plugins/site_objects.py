#!/usr/bin/env python3
"""从已签名候选生成官网索引，或在官网构建时恢复独立于 Git 的插件分块。"""

import argparse
import hashlib
import http.client
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import urllib.request

import catalog
from catalog import require
import sign_feed


CHUNK = 16 * catalog.MIB
ENV = "INFINITY_PLUGIN_APK_DIR"


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def download(url):
    # 只读固定主机，不跟随跳转，不携带凭据、Cookie 或自定义请求头中的认证信息。
    request = urllib.request.Request(url, headers={"Accept-Encoding": "identity", "User-Agent": "Infinity-Deck-Plugin-Archive/1"})
    response = urllib.request.build_opener(NoRedirect()).open(request, timeout=90)
    if response.status != 200 or response.geturl() != url or response.headers.get("Content-Encoding", "identity") != "identity":
        response.close()
        raise ValueError("官网分块响应无效")
    return response


def signed_index(path, cert, public, revision):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size <= sign_feed.MAX_FEED,
            "缺少有效插件索引")
    entries = catalog.load_index(path, False, cert, 2)
    feed = path.with_name("feed-v2.json")
    require(not feed.is_symlink(), "目录签名文件不能是链接")
    signed = sign_feed.check_previous(feed, revision, public, 2)
    require(signed == index_document(entries), "签名目录与插件索引不一致")
    require(len({row["url"] for row in entries.values()}) == len(entries), "插件地址重复")
    return entries


def index_document(entries):
    return dict(schemaVersion=1, channel="release", plugins=[entries[key] for key in sorted(entries)])


def local_apk(source, item):
    path = source / item["filename"]
    require(path.is_file() and not path.is_symlink() and path.stat().st_size == item["sizeBytes"],
            f'{item["id"]} 缺少匹配长度的完整 APK')
    return path.open("rb")


def prepare(source, target, cert, public, revision):
    require(0 < revision < 2**63, "目录修订号无效")
    entries = signed_index(source / "index.json", cert, public, revision)
    require(entries, "候选目录不能为空")
    index = target / "index-v2.json"
    if index.exists() or index.with_name("feed-v2.json").exists():
        previous = signed_index(index, cert, public, revision)
    else:
        previous = catalog.load_index(target / "index.json", False, cert)
    require(previous.keys() <= entries.keys(), "候选缺少已收录插件")
    for name, item in entries.items():
        old = previous.get(name)
        if old:
            require(item["versionCode"] > old["versionCode"] or item == dict(old, url=item["url"]),
                    "禁止版本回退或同版本替换")
        digest = hashlib.sha256()
        with local_apk(source, item) as stream:
            for block in iter(lambda: stream.read(catalog.MIB), b""):
                digest.update(block)
        require(digest.hexdigest() == item["sha256"], f"{name} 完整 APK 摘要不符")
        item["url"] = catalog.website_url(item)
    require(len({row["url"] for row in entries.values()}) == len(entries), "官网首块地址重复")
    with tempfile.TemporaryDirectory(dir=target) as folder:
        staged = Path(folder) / index.name
        staged.write_text(json.dumps(index_document(entries), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        require(staged.stat().st_size <= sign_feed.MAX_FEED, "官网索引过大")
        staged.replace(index)


def blocks(item, source):
    remaining = item["sizeBytes"]
    if source is not None:
        with local_apk(source, item) as stream:
            while remaining:
                length = min(CHUNK, remaining)
                data = stream.read(length)
                require(len(data) == length, "本地 APK 分块长度不符")
                yield data
                remaining -= length
            require(not stream.read(1), "读取期间 APK 长度变化")
        return
    prefix = catalog.website_url(item).rsplit("/", 1)[0]
    number = 0
    while remaining:
        length = min(CHUNK, remaining)
        with download(f"{prefix}/{number}.bin") as stream:
            data = stream.read(length + 1)
        require(len(data) == length, f'{item["id"]} 第 {number} 块长度不符')
        yield data
        remaining -= length
        number += 1


def restore(entries, target, source):
    hosted = [row for row in entries if row["url"] == catalog.website_url(row)]
    if not hosted:
        return
    objects = target / "objects"
    require(not objects.exists() and not objects.is_symlink(), "构建目录已有分块，请从官网构建命令重新生成")
    with tempfile.TemporaryDirectory(dir=target) as folder:
        staged = Path(folder) / "objects"
        staged.mkdir()
        for item in hosted:
            directory = staged / item["sha256"]
            directory.mkdir()
            digest = hashlib.sha256()
            size = 0
            for number, data in enumerate(blocks(item, source)):
                digest.update(data)
                size += len(data)
                (directory / f"{number}.bin").write_bytes(data)
            require(size == item["sizeBytes"] and digest.hexdigest() == item["sha256"],
                    f'{item["id"]} 分块还原后的整包长度或摘要不符')
        staged.rename(objects)



def restore_source(item, target, source):
    import re
    name = item["filename"]
    require(re.fullmatch(r"[A-Za-z0-9][a-zA-Z0-9._+-]*", name), "非法源码名")
    remaining = item["sizeBytes"]
    require(remaining > 0, "无效源码长度")
    parts = [name] if remaining <= CHUNK else [
        f"{name}.part{i}" for i in range((remaining + CHUNK - 1) // CHUNK)]
    require(parts == item["parts"], "非法源码分块")
    digest = hashlib.sha256()
    with tempfile.TemporaryDirectory(dir=target) as tmp:
        for index, part in enumerate(parts):
            n = min(CHUNK, remaining)
            if source is not None:
                local = source / name
                require(not local.is_symlink() and local.stat().st_size == item["sizeBytes"], "源码文件异常")
                with local.open("rb") as stream:
                    stream.seek(index * CHUNK)
                    data = stream.read(n)
            else:
                with download(f"https://infinityware.work/plugins/sources/{part}") as stream:
                    data = stream.read(n + 1)
            require(len(data) == n, "源码长度异常")
            digest.update(data)
            (Path(tmp) / part).write_bytes(data)
            remaining -= n
        require(digest.hexdigest() == item["sha256"], f"{name} 源码摘要异常")
        for part in parts:
            (Path(tmp) / part).replace(target / part)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="mode", required=True)
    convert = commands.add_parser("prepare", help="从有独立签名的完整候选目录生成官网 index-v2.json")
    convert.add_argument("--source", type=Path, required=True)
    convert.add_argument("--revision", type=int, required=True, help="即将签名的新版修订号")
    commands.add_parser("restore", help=f"恢复官网分块，优先从 {ENV} 指定的完整 APK 目录读取")
    args = parser.parse_args(argv)
    website = catalog.ROOT / "website"
    trust = catalog.ROOT / "native-ui/app/src/sideload/assets/plugins"
    cert = (trust / "apk.sha256").read_text("ascii").strip()
    public = sign_feed.openssl("x509", "-inform", "DER", "-noout", "-pubkey", data=(trust / "feed.der").read_bytes())
    if args.mode == "prepare":
        prepare(args.source, website / "public/plugins", cert, public, args.revision)
        return
    target = website / "dist/plugins"
    require(target.resolve() == target and target.is_dir(), "官网构建目录不可用")
    entries = signed_index(target / "index-v2.json", cert, public, 2**63)
    source = os.environ.get(ENV)
    require(source is None or (source.strip() and Path(source).is_dir()), f"{ENV} 不是有效目录")
    restore(entries.values(), target, Path(source) if source is not None else None)
    import site_notices
    site_notices.generate(entries.values(), target)
    materials = target / "sources"
    root = os.environ.get("INFINITY_PLUGIN_SOURCE_DIR")
    for row in json.loads((materials / "sources.json").read_text())["files"]:
        restore_source(row, materials, Path(root) if root else None)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, subprocess.TimeoutExpired, http.client.HTTPException) as exc:
        sys.exit(f"官网插件校验失败：{exc}")
