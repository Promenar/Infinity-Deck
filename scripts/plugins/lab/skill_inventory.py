#!/usr/bin/env python3
"""离线盘点技能、工作流与命令。只输出受限标识、静态信号和摘要，不执行脚本。

从仓库根运行 python3 scripts/plugins/lab/skill_inventory.py，标准输出为本地 JSON。
来源为磁盘候选，无法据此判断启用状态、实际使用频率或可运行性。
"""
import hashlib
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

# 只访问表内明确的定义目录。插件版本使用目录标识，无需加载客户端配置。
CLIENTS = {
    "codex": ".codex", "zcode": ".zcode", "shared": ".agents",
    "agy": ".gemini/config", "agy.legacy": ".antigravity", "agy.gemini": ".gemini",
    "agy.desktop": ".gemini/antigravity", "agy.cli": ".gemini/antigravity-cli",
    "agy.ide": ".gemini/antigravity-ide",
}
DEFINITIONS = {"skills": "skill", "commands": "command", "workflows": "workflow",
               "global_workflows": "workflow"}
SCRIPT_TYPES = {
    ".py": "python", ".sh": "shell", ".zsh": "shell", ".bash": "shell",
    ".js": "node", ".ts": "node", ".mjs": "node", ".cjs": "node", ".ps1": "powershell",
    ".swift": "swift", ".rb": "ruby", ".scpt": "applescript", ".applescript": "applescript",
}
SKIP = re.compile(
    r"^\.|^(?:tests?|fixtures?|evals?|examples?|node_modules|venv|dist|build|archives?|cache|"
    r"history|logs?|configs?|settings|sessions?|private|auth)$|"
    r"(?:^|[-_.])(?:backups?|bak)(?:$|[-_.])", re.I)
PRIVATE = re.compile(r"(?:^|[-_.])(?:secrets?|credentials?|cookies?|keys?|tokens?|passwords?|"
                     r"configs?|settings|sessions?|history|logs?)(?:$|[-_.])", re.I)
UNSAFE = re.compile(r"(?i)(?:sk[-_]|gh[pousr]_|wrk_|pat_|xox[baprs]-|AKIA|eyJ[A-Za-z0-9]{8})[\w-]{6,}")
NAME = re.compile(r"[\w][\w.+:-]{0,127}\Z")
METADATA = re.compile(r"^name:[ \t]*['\"]?([\w][\w.+:-]{0,127})['\"]?\s*$", re.M)
WORKFLOW = re.compile(r"(?:^|[-_.])workflows?(?:$|[-_.])|工作流", re.I)

# 词项与验证建议固定映射。命中只是静态证据，模板、反例或可选路径也可能命中。
CHECKS = {
    "在空项目安装依赖，离线重跑并核对输出": "python pip pipx uv venv poetry",
    "隔离两个项目的包版本并交替运行": "node npm npx pnpm yarn bun deno",
    "检查相对路径、空格与脚本退出码": "shell bash zsh powershell",
    "用合成表格核对公式、空值、日期及汇总": "xlsx csv openpyxl pandas polars duckdb xlsxwriter numpy",
    "生成文档并核对分页、中文字体与提取文本": "docx pandoc soffice libreoffice reportlab",
    "抽取扫描页和文本页并核对坐标": "pdf pymupdf fitz pypdf pdfplumber tesseract ocr",
    "导出演示并核对页数、图文与媒体": "pptx pptxgenjs powerpoint keynote",
    "转换样图并核对尺寸、方向及透明通道": "pillow pil cv2 imagemagick sharp svg",
    "渲染图表并核对数据点及中文标注": "matplotlib plotly seaborn echarts",
    "转码短片并核对时长、帧率与声道": "ffmpeg ffprobe moviepy",
    "离线打开测试页并核对交互及截图": "playwright puppeteer chromium selenium",
    "在临时仓库复核差异与权限边界": "git",
    "核对 Android 工具链及设备访问边界": "gradle gradlew adb androidstudio",
    "核对 Apple 宿主依赖并验证可替代路径": "swift swiftui xcodebuild xcrun osascript applescript",
    "用本地替身验证鉴权缺失、超时与撤销": "mcp oauth curl requests httpx fetch websocket",
    "用合成任务核对远程执行及断线恢复": "ssh scp rsync docker",
    "核对硬件或服务要求并验证缺失时的反馈": "comfyui cuda torch mlx blender",
}
SPECIAL = {
    "env": (r"\b(?:getenv|environ)\b|process\.env\b|\$\{[A-Z_]", "用占位变量验证缺失与隔离"),
    "localhost": (r"\b(?:localhost|127\.0\.0\.1)\b", "使用本地替身验证服务中断"),
    "absolute_path": (r"/(?:Users|home|opt|usr|Applications)/", "切换工作目录核对可移植性"),
    "network": (r"https?://", "区分文档链接与运行请求，验证离线行为"),
    "font": (r"\bfonts?\b|字体|\.(?:ttf|otf)\b", "核对缺失字体替代及换行"),
    "resources": (r"(?:references|assets|templates|scripts)/", "检查相对引用与资源缺失"),
}
TERMS = {term: task for task, words in CHECKS.items() for term in words.split()}
TERMS.update({key: task for key, (_, task) in SPECIAL.items()})
TOKEN = re.compile(r"[a-z][a-z0-9]*")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def label(value):
    if NAME.fullmatch(value) and not UNSAFE.search(value):
        return value
    return "anon-" + digest(value.encode("utf-8", "replace"))[:16]


def relative(path):
    return "/".join(label(p) for p in path.parts)


def allowed_directory(path, home):
    # 不跟随插件别名、目录祖先链接或外部路径。
    return path.resolve() == home.joinpath(*path.relative_to(home).parts) and path.is_dir()


def children(root, home, depth):
    if not allowed_directory(root, home):
        return
    if not depth:
        yield root
        return
    for item in sorted(root.iterdir()):
        # 插件标识允许 example，测试夹具仅在进入技能目录后排除。
        if not SKIP.search(item.name) or item.name == "example":
            yield from children(item, home, depth - 1)


def roots(home):
    for client, base in CLIENTS.items():
        folder = home / base
        for sub, kind in DEFINITIONS.items():
            yield client + (".user" if sub == "skills" else "." + sub), folder / sub, kind
        if client == "codex":
            yield "codex.system", folder / "skills/.system", "skill"
        if client.startswith("agy."):
            yield client + ".builtin", folder / "builtin/skills", "skill"
        plugin_roots = [(folder / "plugins", 1)]
        if client == "codex":
            plugin_roots = [(folder / "plugins/cache", 3)]
        if client == "zcode":
            plugin_roots.append((folder / "plugin-workspace", 1))
        if client.startswith("agy."):
            plugin_roots.append((folder / "builtin/plugins", 1))
        for base_path, depth in plugin_roots:
            for plugin in children(base_path, home, depth):
                parts = list(plugin.relative_to(base_path).parts)
                if depth == 3 and not parts[0].startswith("openai-"):
                    parts[0] = "local-" + digest(parts[0].encode())[:12]
                key = client + "." + relative(base_path.relative_to(folder)) + "/" + relative(Path(*parts))
                for sub, kind in DEFINITIONS.items():
                    if allowed_directory(plugin / sub, home):
                        yield key + "/" + sub, plugin / sub, kind


def linked_skill(path, home):
    # 已知跨端共享安装，仅允许同名一级技能链接。
    target = path.resolve(strict=True)
    parent = target.parent.relative_to(home)
    if target.name != path.name:
        return False
    return parent.as_posix() in {".agents/skills", ".claude/skills", ".cua-driver/skills"} or (
        parent.parts[:-1] == (".local", "share", "xcode-agent-skills")
        and re.fullmatch(r"[A-Za-z0-9]+", parent.name))


def origin(source):
    if source.startswith("codex.plugins/cache/"):
        return "plugin_cache"
    if "/" in source:
        return "plugin"
    if source.endswith((".system", ".builtin")):
        return "system"
    if source.startswith("shared."):
        return "shared"
    return "user"


def classify(path, kind):
    ext = path.suffix.lower()
    if kind == "skill" and path.name == "SKILL.md":
        return "skill"
    if ext in SCRIPT_TYPES and ("scripts" in path.parts or len(path.parts) == 2):
        return "script"
    if ext not in {".md", ".mdx", ".json", ".yaml", ".yml", ".toml", ".star"}:
        return None
    if kind != "skill":
        return kind
    if "commands" in path.parts:
        return "command"
    if path.name.endswith((".provenance.json", "-baselines.json")):
        return None
    in_folder = bool({"workflows", "workflow"} & set(path.parts))
    if in_folder and not {"references", "docs"} & set(path.parts):
        return "workflow"
    if in_folder or (ext in {".md", ".mdx"} and WORKFLOW.search(path.stem)):
        return "workflow_reference"
    return None


def documents(root, kind, home, issues, max_bytes):
    found = {}
    incomplete = set()

    def visit(directory):
        for path in sorted(directory.iterdir()):
            if SKIP.search(path.name):
                continue
            rel = path.relative_to(root)
            try:
                # 例如 credentials 本身是某些插件的合法技能名，仅放行含定义的技能目录。
                if PRIVATE.search(path.name) and not (
                        kind == "skill" and not path.is_symlink() and path.is_dir()
                        and (path / "SKILL.md").is_file()):
                    continue
                if path.is_symlink():
                    if (kind != "skill" or len(rel.parts) != 1 or not linked_skill(path, home)):
                        issues["unsafe_link"] += 1
                        incomplete.add(rel)
                        continue
                if path.is_dir():
                    visit(path)
                    continue
                role = classify(rel, kind)
                if not role or not path.is_file():
                    continue
                with path.open("rb") as stream:
                    data = stream.read(max_bytes + 1)
                if len(data) > max_bytes:
                    issues["oversize"] += 1
                    found[rel] = (role, None, "")
                else:
                    found[rel] = (role, digest(data), data.decode("utf-8-sig", "replace"))
            except FileNotFoundError:
                issues["broken_link" if path.is_symlink() else "unreadable"] += 1
                incomplete.add(rel)
            except (OSError, ValueError, RuntimeError):
                issues["unreadable"] += 1
                incomplete.add(rel)

    visit(root)
    return found, incomplete


def title(path, kind, text):
    if text.startswith(("---\n", "---\r\n")):
        header = re.split(r"(?m)^---\s*$", text, maxsplit=2)
        if len(header) == 3:
            match = METADATA.search(header[1])
            if match:
                return label(match[1])
    return label(path.parent.name if kind == "skill" else path.stem)


def scan_signals(text):
    words = set(TOKEN.findall(text.lower()))
    if "python3" in words:
        words.add("python")
    return (words & TERMS.keys()) | {
        key for key, (pattern, _) in SPECIAL.items() if re.search(pattern, text)
    }


def analyze(source, docs, incomplete):
    # 子技能独立归属，父技能不会把子技能脚本误作自己的依赖。
    skills = {p.parent: p for p, (kind, _, _) in docs.items() if kind == "skill"}
    owners = {p: next((skills[d] for d in p.parents if d in skills), None) for p in docs}
    owned = defaultdict(list)
    for path, parent in owners.items():
        if parent and parent != path:
            owned[parent].append(path)
    ids = {p: source + "/" + relative(p) for p in docs}
    for path, (kind, sha, text) in docs.items():
        if kind == "script":
            continue
        name = title(path, kind, text)
        members = [path] + owned[path]
        parts = [(relative(p.relative_to(path.parent)), docs[p][1]) for p in members]
        complete = all(h for _, h in parts) and not any(path.parent in p.parents for p in incomplete)
        fingerprint = digest(json.dumps(sorted(parts), ensure_ascii=False).encode()) if complete else None
        scripts = [p for p in owned[path] if docs[p][0] == "script"]
        declared = scan_signals(text)
        inferred = set()
        for p in scripts:
            inferred.add(SCRIPT_TYPES[p.suffix.lower()])
            inferred.update(scan_signals(docs[p][2]))
        signals = sorted(declared | inferred)
        tests = sorted({TERMS[s] for s in signals})
        owner = owners[path]
        entry = {
            "id": ids[path], "source": source, "kind": kind, "name": name, "entry": relative(path),
            "origin": origin(source),
            "owner": ids[owner] if owner and owner != path else None,
            "sha256": sha, "bundle_sha256": fingerprint,
            "scripts": [relative(p.relative_to(path.parent)) for p in scripts],
            "signals": signals, "script_signals": sorted(inferred),
            "tests": tests or ["核对入口发现、指令读取与合成任务产物"],
            "workflow_refs": [ids[p] for p in owned[path] if docs[p][0].startswith("workflow")
                              and p.relative_to(path.parent).as_posix() in text],
        }
        if entry["origin"] == "plugin_cache":
            entry["cache_version"] = source.split("/")[-2]
        if kind == "workflow":
            entry["workflow_type"] = ("standalone" if not owner else
                                      "graph" if path.suffix == ".json" else "embedded")
        yield entry, text


def references(entries):
    # 仅输出已盘点技能的名称。普通短词要求具有明确引用标记，以减少语义误判。
    names = {e["name"] for e, _ in entries if e["kind"] == "skill"}
    for entry, text in entries:
        tokens = set(re.findall(r"[a-zA-Z0-9_][a-zA-Z0-9_+-]*", text))
        explicit = set(re.findall(r"(?:[`$@/]|skills?:)([\w][\w.+-]*)", text))
        refs = (explicit | {t for t in tokens if "-" in t or "_" in t}) & names
        if entry["kind"] == "skill":
            refs.discard(entry["name"])
        entry["references"] = sorted(refs)


def counts(entries):
    # 各来源内部及全局分别统计，缺件入口不参与等价判断。
    grouped = defaultdict(list)
    for entry in entries:
        grouped[entry["kind"]].append(entry)
    result = {}
    for kind, rows in sorted(grouped.items()):
        names = defaultdict(set)
        for row in rows:
            if row["bundle_sha256"]:
                names[row["name"]].add(row["bundle_sha256"])
        unique = sum(map(len, names.values()))
        incomplete = sum(row["bundle_sha256"] is None for row in rows)
        result[kind] = {"entries": len(rows), "unique": unique, "incomplete": incomplete,
                        "redundant": len(rows) - unique - incomplete,
                        "variant_names": sum(len(v) > 1 for v in names.values())}
    return result


def inventory(home, max_bytes=4 * 1024 * 1024):
    home = Path(home).resolve()
    pairs, sources = [], {}
    for source, folder, kind in roots(home):
        issues = Counter()
        row = sources[source] = {"status": "absent", "count": 0, "origin": origin(source)}
        try:
            if not allowed_directory(folder, home):
                if folder.is_symlink():
                    row["status"] = "blocked"
                continue
            docs, incomplete = documents(folder, kind, home, issues, max_bytes)
            rows = list(analyze(source, docs, incomplete))
        except (OSError, ValueError, RuntimeError):
            row["status"] = "unreadable"
            continue
        row.update(status="partial" if issues else "present", count=len(rows), issues=dict(issues))
        pairs.extend(rows)
    references(pairs)
    entries = [entry for entry, _ in pairs]
    same, variants = defaultdict(list), defaultdict(set)
    for entry in entries:
        sha = entry["bundle_sha256"]
        if sha:
            key = entry["kind"], entry["name"]
            same[key + (sha,)].append(entry["id"])
            variants[key].add(sha)
    return {
        "schema": 1,
        "scope": "磁盘候选，按原始入口和归属脚本、工作流的相对路径及字节去重。未验证启用与运行状态。",
        "summary": dict(Counter(e["kind"] for e in entries)),
        "deduplicated": counts(entries),
        "by_origin": {group: counts(e for e in entries if e["origin"] == group)
                      for group in ("user", "system", "shared", "plugin", "plugin_cache")},
        "workflow_types": dict(Counter(e["workflow_type"] for e in entries if e["kind"] == "workflow")),
        "sources": sources,
        "entries": entries,
        "duplicates": [{"kind": k, "name": n, "bundle_sha256": h, "ids": ids}
                       for (k, n, h), ids in sorted(same.items()) if len(ids) > 1],
        "variants": [{"kind": k, "name": n, "bundles": sorted(values)}
                     for (k, n), values in sorted(variants.items()) if len(values) > 1],
    }


if __name__ == "__main__":
    print(json.dumps(inventory(Path.home()), ensure_ascii=False, indent=2))
