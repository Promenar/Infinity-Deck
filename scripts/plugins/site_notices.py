#!/usr/bin/env python3
"""从已验签目录对应的完整 APK 或本地官网分块汇总公开许可。全程离线，不执行载荷。"""

import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import tempfile
import zipfile

OFFICIAL = Path(__file__).resolve().parent / "official"
TARGET = OFFICIAL.parents[2] / "website/dist/plugins"
BLOCK = 16 * 1024 * 1024
NAME = re.compile(r"(?:^|[_.-])(?:licen[sc]es?|copying|copyright(?:notice)?|notices?)(?:$|[_.-])", re.I)
PACKAGE = re.compile(r"((?:npm|(?:.*/)?node_modules/(?:@[^/]+/)?[^/]+|notices/@esbuild/android-arm64))/package.json")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def read_apk(row, target, source, output):
    sha = row["sha256"]
    name = row["filename"]
    size = row["sizeBytes"]
    require(re.fullmatch("[a-f0-9]{64}", sha) and re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9._-]*\.apk", name)
            and type(size) is int and size > 0, "无效的插件标识或长度")
    digest = hashlib.sha256()
    # 先验证聚合后的完整内容，再把同一临时文件交给 ZIP 读取器。
    for offset in range(0, size, size if source else BLOCK):
        path = source / name if source else target / "objects" / sha / f"{offset // BLOCK}.bin"
        count = size if source else min(BLOCK, size - offset)
        require(path.is_file() and not path.is_symlink() and path.stat().st_size == count, f"{name} 缺少匹配的文件或分块")
        with path.open("rb") as stream:
            while count:
                data = stream.read(min(count, 1024 * 1024))
                require(data, f"{name} 读取不完整")
                output.write(data)
                digest.update(data)
                count -= len(data)
            require(not stream.read(1), f"{name} 读取期间长度变化")
    require(digest.hexdigest() == sha, f"{name} 与目录摘要不符")


def is_notice(path):
    if ".dist-info/licenses/" in path or path.startswith("notices/LICENSES/"):
        return True
    if path in {"notices/node-lgpl-3.0.txt", "notices/node-gpl-3.0.txt"}:
        return True
    name = path.rsplit("/", 1)[-1]
    return NAME.search(name) and not name.lower().endswith((".js", ".json", ".py", ".pyc", ".so"))


def decode(path, data):
    # 随 Termux 分发的法文许可使用 Latin-1。其它文件不猜测编码或丢弃字符。
    encoding = "latin-1" if path == "notices/LICENSES/CeCILL-2.1.txt" else "utf-8-sig"
    text = data.decode(encoding)
    require("\0" not in text, "许可文件包含二进制内容")
    return text if text.strip() and not text.strip().startswith("404:") else None


def collect(apk, row, supplements):
    plugin = row["id"]
    require(json.loads(apk.read("assets/infinity/plugin.json"))["id"] == plugin, "安装包插件标识不符")
    # 多个 wheel 常含同一份工具链说明，正文合并但保留所有归属。
    documents = {}
    missing = set()
    components = []
    locked = {}
    for filename in ("sources.json", "extensions.json"):
        for package, spec in json.loads((OFFICIAL / filename).read_text("utf-8")).items():
            locked[package.replace("-", "_")] = spec["version"]

    for item in sorted(apk.infolist(), key=lambda i: i.filename):
        if not re.fullmatch(r"assets/infinity/[a-z][a-z0-9_]*\.whl", item.filename):
            continue
        name = Path(item.filename).name
        stem = Path(name).stem
        with zipfile.ZipFile(io.BytesIO(apk.read(item))) as wheel:
            present = set()
            paths = sorted(wheel.namelist())
            for path in paths:
                if path.endswith("/") or not is_notice(path):
                    continue
                require(path.isprintable() and wheel.getinfo(path).file_size <= 4 * 1024 * 1024, "无效的许可文件")
                text = decode(path, wheel.read(path))
                if text:
                    present.add(path)
                    documents.setdefault(text, []).append(f"{name} / {path}")
            if not present:
                missing.add(stem)
            if stem in locked and not any(p.startswith(f"{stem}-{locked[stem]}.dist-info/") for p in paths):
                raise ValueError(f"{name} 与本地锁定版本不符")
            for path in paths:
                match = PACKAGE.fullmatch(path)
                if not match:
                    continue
                meta = json.loads(wheel.read(path))
                package = meta["name"]
                if not any(p.rpartition("/")[0] == match[1] for p in present):
                    missing.add(package.replace("/", "+"))
            if stem in {"developer_assets", "scipy"}:
                lock = "native_sources.json" if stem == "developer_assets" else "scipy_sources.json"
                sources = json.loads((OFFICIAL / lock).read_text("utf-8"))
                if stem == "developer_assets":
                    require(json.loads(wheel.read("notices/native_sources.json")) == sources, "原生依赖锁与载荷不一致")
                for component, spec in sorted(sources.items()):
                    components.append(f"{component} {spec['Version']}")
                    prefix = {"termux-licenses": "notices/LICENSES/", "npm": "npm/"}.get(component, f"notices/{component}/")
                    if not any(path.startswith(prefix) for path in present):
                        missing.add(component)

    # 官方 QuickJS 启动器的 --license 文本直接编译在独立只读字符串中。
    binary = "lib/arm64-v8a/libdeckjs.so"
    if binary in apk.namelist():
        notices = [part for part in apk.read(binary).split(b"\0")
                   if part.startswith(b"QuickJS Javascript Engine\n") and b"Permission is hereby granted" in part]
        if len(notices) == 1:
            documents.setdefault(notices[0].decode("utf-8"), []).append("QuickJS / deckjs --license")
        else:
            missing.add("quickjs")

    extra = supplements / plugin
    require(not extra.is_symlink(), "补充许可目录不能是链接")
    for path in sorted(extra.glob("*.txt")):
        require(path.is_file() and not path.is_symlink() and path.name.isprintable(), "无效的补充许可")
        text = decode(path.name, path.read_bytes())
        require(text, f"{path.name} 补充许可无效")
        documents.setdefault(text, []).append(f"补充许可 / {path.name}")
        missing.discard(path.stem)
    require(documents, f"{plugin} 未提取到公开许可")
    lines = [f"Infinity Deck · {plugin} {row['versionName']} 第三方许可与版权说明",
             f"APK SHA-256  {row['sha256']}", "", "相同正文合并列示，文件名标明各自出处。"]
    if components:
        lines.extend(["", "原生依赖来源清单", *components, "",
                      "通用许可证文本供查阅，各组件适用条款以对应声明为准。"])
    for text, origins in documents.items():
        lines.extend(["", "=" * 72, *origins, "", text])
    return "\n".join(lines) + "\n", sorted(missing)


def generate(entries, target, source=None, supplements=OFFICIAL / "notices"):
    """调用方提供已验证的目录条目。缺失清单仅供维护人员核对，不写入公开正文。"""
    destination = target / "notices"
    require(target.is_dir() and not destination.exists() and not destination.is_symlink(), "请使用干净的官网构建目录")
    gaps = {}
    with tempfile.TemporaryDirectory(dir=target) as temp:
        staged = Path(temp) / "notices"
        staged.mkdir()
        for row in entries:
            plugin = row["id"]
            require(re.fullmatch("[a-z][a-z0-9_]{0,62}", plugin), "无效的插件编号")
            with tempfile.TemporaryFile() as output:
                read_apk(row, target, source, output)
                with zipfile.ZipFile(output) as apk:
                    text, missing = collect(apk, row, supplements)
            with (staged / f"{plugin}.txt").open("x", encoding="utf-8", newline="\n") as file:
                file.write(text)
            if missing:
                gaps[plugin] = missing
                print(f"{plugin} 未找到组件单独许可，请按锁定版本核对并补充原文：{', '.join(missing)}", file=sys.stderr)
        staged.rename(destination)
    return gaps


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", type=Path, default=TARGET, help="官网 dist/plugins 目录")
    parser.add_argument("--source", type=Path, help="已验证的完整 APK 与 index.json 所在目录，默认读取官网分块")
    parser.add_argument("--supplements", type=Path, default=OFFICIAL / "notices", help="补充许可根目录，按插件编号/组件名.txt 存放")
    args = parser.parse_args()
    index = args.source / "index.json" if args.source else args.target / "index-v2.json"
    entries = json.loads(index.read_text("utf-8"))["plugins"]
    generate(entries, args.target, args.source, args.supplements)


if __name__ == "__main__":
    main()
