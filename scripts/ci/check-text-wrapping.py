#!/usr/bin/env python3
"""全站文本换行与列表等高静态门禁。

扫描 :shared 原有生产源集及资源目录，以及 core-* / feature-* / voice-* 模块的生产源集。

规则：
1. 主题目录外不得直接新建 `TextStyle(...)`，除非紧跟 `.forInput()` 或 `.forReading()`；
   界面样式必须来自 typography 角色以继承换行策略。
2. 界面代码（`ui/` 目录）不得用 " · " 或 " • " 拼接元数据；通知、导出等非排版文本不受此限；多段元数据使用 `InfinityMetaLine`。
   确属单行省略号、无障碍描述或完整句子时，在同一行注释 `wrap-check: allow <原因>`。
3. `OutlinedTextField` / `TextField` 必须传入带 `.forInput()` 的 `textStyle`；
   `BasicTextField` 传入的 `textStyle` 必须带 `.forInput()`。
4. Android res 与共享 composeResources 的 `values*/*.xml` 中，`<string>` 与 `<plurals>` 带占位符且含 "·" 的格式串，
   只允许出现在永久白名单或存量棘轮基线中（只减不增）。
5. 界面代码（`ui/` 与 `recording/`）中 `Text(..., maxLines = 1, ...)` 必须显式指定 `overflow` 或 `softWrap = false`，禁止隐性回退为 `TextOverflow.Clip` 硬腰斩。
6. 禁止直调 `basicMarquee(`；T1 自动跑马灯统一使用 `InfinityMarqueeLine` / `InfinityMarqueeText`（保证尊重系统移除动画与手滑接管），且禁止与可编辑输入框混用。
7. 界面代码（`ui/` 与 `recording/`）禁止新增 `subtitleMaxLines` / `descriptionMaxLines` / `metaMaxLines` 大于 1 或条件放宽的调用及 `ui/common/` 公共原语 `> 1` 默认值（合法 T4 需同行声明 `wrap-check: allow T4-<原因>`；存量受棘轮约束只减不增）。
8. 中文列表/选项槽字符串（`values-zh-rCN/*.xml` 命名匹配 `*_subtitle` 或 `*_(option|toggle|choice|mode|menu)_*_desc` 且非 T4 脚注/横幅/弹窗/正文后缀）净字数不得超过 16 字且不得以句号「。」结尾（存量受棘轮约束只减不增）。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

ALLOW_MARKER = "wrap-check: allow"
SHARED_SOURCE_ROOT = "native-ui/shared/src"
SHARED_SOURCE_SETS = ("commonMain", "jvmSharedMain", "androidMain", "desktopMain")
MODULE_SOURCE_PATTERNS = ("core-*/src", "feature-*/src", "voice-*/src")
RATCHET_REL_PATH = Path("scripts/ci/baselines/text-wrapping-ratchet.json")
ZH_LIST_SLOT_MAX_NET_CHARS = 16

# 带占位符的“·”格式串永久白名单：标题前缀、完整句子或无障碍状态，排版上作为单个短语处理。
FORMAT_STRING_ALLOWLIST = {
    "settings_provider_status_summary",
    "chat_branch_title",
    "chat_task_title",
    "provider_models_test_success",
    "token_in_out",
    "doc_editor_statistics",
    "rag_debug_total_vectors",
    "share_import_pending_banner",
    "generation_notification_current_session",
}

FIELD_CALL = re.compile(r"(?<![A-Za-z_])(OutlinedTextField|TextField|BasicTextField)\(")
ALL_INPUT_CALL = re.compile(r"(?<![A-Za-z_])(InfinityTextField|InfinityFieldRow|OutlinedTextField|TextField|BasicTextField)\(")
TEXT_CALL = re.compile(r"(?<![A-Za-z_.])Text\(")
BASIC_MARQUEE = re.compile(r"(?<![A-Za-z_])basicMarquee\(")
RAW_STYLE = re.compile(r"(?<![A-Za-z_.])TextStyle\(")
DOT_JOIN = re.compile(r'" [·•] "|[·•] \$|\$\{?[A-Za-z_][\w.]*\}? [·•] ')
STRING_ENTRY = re.compile(r'<string\s+name="([^"]+)"[^>]*>([^<]*)</string>')
PLURALS_ENTRY = re.compile(r'<plurals\s+name="([^"]+)"[^>]*>(.*?)</plurals>', re.S)
MULTILINE_ROW_ARG = re.compile(r"\b(subtitleMaxLines|descriptionMaxLines|metaMaxLines)\s*=(?!=)\s*([^\s,)\n]+)")
XML_DOT_ALLOW_RE = re.compile(r"<!--\s*wrap-check:\s*allow\s+(non-ui|title|single-line|sentence)\s*:\s*\S.+?-->")
MULTILINE_DEFAULT_PARAM = re.compile(
    r"\b(subtitleMaxLines|descriptionMaxLines|metaMaxLines|titleMaxLines)\s*:\s*Int\s*=\s*([2-9]|\d{2,})\b"
)
LIST_SLOT_NAME_RE = re.compile(r"(_subtitle$|_(option|toggle|choice|mode|menu)_[a-z0-9_]*_desc$)")
LIST_SLOT_EXCLUDE_RE = re.compile(
    r"(footer|notice|banner|empty|dialog|sheet|card|hint_body|warning|error|intro|welcome|"
    r"onboarding_subtitle|page_subtitle|header_subtitle)"
)
PLACEHOLDER_OR_WS_RE = re.compile(r"%\d+\$[sd]|%[sd]|\s+")


def matching_paren(text: str, open_index: int) -> int:
    depth = 0
    in_string = False
    index = open_index
    while index < len(text):
        char = text[index]
        if char == '"' and text[index - 1] != "\\":
            in_string = not in_string
        elif not in_string:
            if char == "(":
                depth += 1
            elif char == ")":
                depth -= 1
                if depth == 0:
                    return index
        index += 1
    return len(text) - 1


def line_of(text: str, offset: int) -> int:
    return text.count("\n", 0, offset) + 1


def line_text(text: str, offset: int) -> str:
    start = text.rfind("\n", 0, offset) + 1
    end = text.find("\n", offset)
    return text[start : end if end >= 0 else len(text)]


def top_level_argument(arguments: str, name: str) -> str | None:
    """返回调用参数列表中顶层（括号深度 0）具名参数的表达式。"""
    depth = 0
    in_string = False
    index = 0
    value_start = None
    while index < len(arguments):
        char = arguments[index]
        if char == '"' and (index == 0 or arguments[index - 1] != "\\"):
            in_string = not in_string
        elif not in_string:
            if value_start is not None:
                if char in "([{":
                    depth += 1
                elif char in ")]}":
                    if depth == 0:
                        return arguments[value_start:index].strip()
                    depth -= 1
                elif char == "," and depth == 0:
                    return arguments[value_start:index].strip()
            elif char in "([{":
                depth += 1
            elif char in ")]}":
                depth -= 1
            elif depth == 0 and (index == 0 or arguments[index - 1] in " \t\n,("):
                match = re.match(rf"{name}\s*=(?!=)\s*", arguments[index:])
                if match:
                    value_start = index + match.end()
                    index = value_start
                    continue
        index += 1
    return arguments[value_start:].strip() if value_start is not None else None


def load_ratchet(root: Path) -> dict:
    ratchet_path = root / RATCHET_REL_PATH
    if not ratchet_path.is_file():
        return {
            "dot_format_strings": [],
            "multiline_row_args": {},
            "zh_list_slot_budget": [],
        }
    data = json.loads(ratchet_path.read_text(encoding="utf-8"))
    return {
        "dot_format_strings": list(data.get("dot_format_strings", [])),
        "multiline_row_args": dict(data.get("multiline_row_args", {})),
        "zh_list_slot_budget": list(data.get("zh_list_slot_budget", [])),
    }


def check_kotlin(path: Path, relative: str) -> tuple[list[str], list[tuple[int, str]]]:
    text = path.read_text(encoding="utf-8")
    problems: list[str] = []
    multiline_hits: list[tuple[int, str]] = []
    in_theme = "/ui/theme/" in f"/{relative}"
    in_common = "/ui/common/" in f"/{relative}"

    if not in_theme:
        for match in RAW_STYLE.finditer(text):
            if "import " in line_text(text, match.start()):
                continue
            close = matching_paren(text, match.end() - 1)
            tail = text[close + 1 : close + 20]
            if not re.match(r"\s*\.(forInput|forReading)\(\)", tail):
                problems.append(f"{relative}:{line_of(text, match.start())}: 主题外直接新建 TextStyle，改用 typography 角色")

    is_ui = "/ui/" in f"/{relative}"
    is_ui_or_recording = is_ui or "/recording/" in f"/{relative}"
    for match in DOT_JOIN.finditer(text) if is_ui else ():
        line = line_text(text, match.start())
        if ALLOW_MARKER in line or line.lstrip().startswith(("//", "*", "/*")):
            continue
        problems.append(f"{relative}:{line_of(text, match.start())}: 以“·”拼接元数据，改用 InfinityMetaLine")

    if is_ui_or_recording:
        for match in BASIC_MARQUEE.finditer(text):
            line = line_text(text, match.start())
            if ALLOW_MARKER in line or line.lstrip().startswith(("//", "*", "/*")):
                continue
            problems.append(f"{relative}:{line_of(text, match.start())}: 禁止直调 basicMarquee，T1 焦点状态槽统一使用 InfinityMarqueeLine / InfinityMarqueeText")

        for match in TEXT_CALL.finditer(text):
            prefix = line_text(text, match.start())
            if "fun " in prefix or "import " in prefix or ALLOW_MARKER in prefix or prefix.lstrip().startswith(("//", "*", "/*")):
                continue
            close = matching_paren(text, match.end() - 1)
            arguments = text[match.end() : close]
            max_lines = top_level_argument(arguments, "maxLines")
            if max_lines == "1":
                has_overflow = top_level_argument(arguments, "overflow") is not None
                soft_wrap = top_level_argument(arguments, "softWrap")
                if not has_overflow and soft_wrap != "false":
                    problems.append(f"{relative}:{line_of(text, match.start())}: Text(maxLines = 1) 缺少 overflow 或 softWrap = false，会触发隐性硬裁切")

        for match in ALL_INPUT_CALL.finditer(text):
            prefix = line_text(text, match.start())
            if "fun " in prefix or "import " in prefix or ALLOW_MARKER in prefix or prefix.lstrip().startswith(("//", "*", "/*")):
                continue
            close = matching_paren(text, match.end() - 1)
            arguments = text[match.end() : close]
            if "InfinityMarquee" in arguments or "basicMarquee" in arguments:
                problems.append(f"{relative}:{line_of(text, match.start())}: 可编辑输入框禁止叠加跑马灯（视觉宪法 v1.4 T3）")

        for match in MULTILINE_ROW_ARG.finditer(text):
            arg, val = match.groups()
            line = line_text(text, match.start())
            stripped = line.lstrip()
            if ALLOW_MARKER in line or stripped.startswith(("//", "*", "/*")) or "fun " in line:
                continue
            if val in ("1", "subtitleMaxLines", "descriptionMaxLines", "metaMaxLines"):
                continue
            if re.search(rf"\b{arg}\s*:\s*Int\s*=", line):
                continue
            multiline_hits.append((line_of(text, match.start()), f"{arg} = {val}"))

        if in_common:
            for match in MULTILINE_DEFAULT_PARAM.finditer(text):
                arg, val = match.groups()
                line = line_text(text, match.start())
                stripped = line.lstrip()
                if ALLOW_MARKER in line or stripped.startswith(("//", "*", "/*")):
                    continue
                multiline_hits.append((line_of(text, match.start()), f"default {arg}: Int = {val}"))

    for match in FIELD_CALL.finditer(text):
        prefix = line_text(text, match.start())
        if "fun " in prefix or "import " in prefix:
            continue
        close = matching_paren(text, match.end() - 1)
        style = top_level_argument(text[match.end() : close], "textStyle")
        kind = match.group(1)
        if style is None:
            if kind != "BasicTextField":
                problems.append(f"{relative}:{line_of(text, match.start())}: {kind} 缺少 textStyle = ….forInput()")
        elif ".forInput()" not in style:
            problems.append(f"{relative}:{line_of(text, match.start())}: {kind} 的 textStyle 未使用 .forInput()")
    return problems, multiline_hits


def _has_xml_dot_allow(lines: list[str], line_num: int) -> bool:
    """检查 XML 条目所在行或紧邻上一行是否带有带分类与原因的 wrap-check 豁免注释。"""
    current = lines[line_num - 1] if 1 <= line_num <= len(lines) else ""
    if XML_DOT_ALLOW_RE.search(current):
        return True
    prev_idx = line_num - 2
    while prev_idx >= 0 and not lines[prev_idx].strip():
        prev_idx -= 1
    return prev_idx >= 0 and XML_DOT_ALLOW_RE.search(lines[prev_idx]) is not None


def scan_strings(path: Path, relative: str) -> tuple[list[tuple[str, int, str]], list[tuple[str, int, str, int]]]:
    """返回 (dot_format_hits, zh_budget_hits)。"""
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines()
    dot_hits: list[tuple[str, int, str]] = []
    budget_hits: list[tuple[str, int, str, int]] = []
    is_zh = "/values-zh-rCN/" in f"/{relative}"

    for match in STRING_ENTRY.finditer(text):
        name, value = match.groups()
        line = line_of(text, match.start())
        if "·" in value and "%" in value and name not in FORMAT_STRING_ALLOWLIST and not _has_xml_dot_allow(lines, line):
            dot_hits.append((f"{relative}:{name}", line, name))
        if is_zh and LIST_SLOT_NAME_RE.search(name) and not LIST_SLOT_EXCLUDE_RE.search(name):
            clean = PLACEHOLDER_OR_WS_RE.sub("", value)
            if len(clean) > ZH_LIST_SLOT_MAX_NET_CHARS or value.rstrip().endswith("。"):
                budget_hits.append((f"{relative}:{name}", line, name, len(clean)))

    for match in PLURALS_ENTRY.finditer(text):
        name, body = match.groups()
        line = line_of(text, match.start())
        if "·" in body and "%" in body and name not in FORMAT_STRING_ALLOWLIST and not _has_xml_dot_allow(lines, line):
            dot_hits.append((f"{relative}:plurals:{name}", line, f"plurals:{name}"))

    return dot_hits, budget_hits


def resolve_source_roots(
    root: Path, source_roots: list[Path] | None = None, extra_source_roots: tuple[Path, ...] = (),
) -> list[Path]:
    if source_roots is None:
        source_roots = [root / SHARED_SOURCE_ROOT]
        source_roots.extend(sorted(
            path for pattern in MODULE_SOURCE_PATTERNS
            for path in (root / "native-ui").glob(pattern) if path.is_dir()
        ))
    else:
        for path in source_roots:
            if not (root / path).is_dir():
                raise ValueError(f"源根目录不存在：{path}")
    for path in extra_source_roots:
        if not (root / path).is_dir():
            raise ValueError(f"源根目录不存在：{path}")

    resolved = dict.fromkeys((root / path).resolve() for path in (*source_roots, *extra_source_roots))
    for path in resolved:
        if not path.is_relative_to(root):
            raise ValueError(f"源根必须位于仓库内：{path}")
    return list(resolved)


def scan_directories(root: Path, source_root: Path) -> tuple[list[Path], list[Path]]:
    if source_root == root / SHARED_SOURCE_ROOT:
        # 保留 shared 的 Kotlin 与资源扫描范围、顺序及棘轮键。
        return (
            [source_root / source_set / "kotlin" for source_set in SHARED_SOURCE_SETS],
            [source_root / "androidMain/res", source_root / "commonMain/composeResources"],
        )
    source_sets = [
        path for path in sorted(source_root.iterdir())
        if path.is_dir() and (path.name == "main" or path.name.endswith("Main"))
    ]
    return (
        [source_set / directory for source_set in source_sets for directory in ("kotlin", "java")],
        [source_set / directory for source_set in source_sets for directory in ("res", "composeResources")],
    )


def collect_all(
    root: Path, source_roots: list[Path] | None = None, extra_source_roots: tuple[Path, ...] = (),
) -> tuple[list[str], list[tuple[str, int, str]], dict[str, list[tuple[int, str]]], list[tuple[str, int, str, int]]]:
    root = root.resolve()
    hard_problems: list[str] = []
    multiline_by_file: dict[str, list[tuple[int, str]]] = {}
    dot_hits: list[tuple[str, int, str]] = []
    budget_hits: list[tuple[str, int, str, int]] = []

    for source_root in resolve_source_roots(root, source_roots, extra_source_roots):
        kotlin_roots, resource_roots = scan_directories(root, source_root)
        for kotlin_root in kotlin_roots:
            for path in sorted(kotlin_root.rglob("*.kt")):
                if ".mimosa" in path.parts:
                    continue
                relative = path.relative_to(root).as_posix()
                problems, ml_hits = check_kotlin(path, relative)
                hard_problems.extend(problems)
                if ml_hits:
                    multiline_by_file[relative] = ml_hits

        for res_root in resource_roots:
            if not res_root.is_dir():
                continue
            for path in sorted(res_root.glob("values*/*.xml")):
                relative = path.relative_to(root).as_posix()
                d_hits, b_hits = scan_strings(path, relative)
                dot_hits.extend(d_hits)
                budget_hits.extend(b_hits)

    return hard_problems, dot_hits, multiline_by_file, budget_hits


def is_registered_resource_mirror(root: Path, key: str, allowed: set[str]) -> bool:
    """镜像仅继承同名 Android 原词条的登记，新增或改写内容仍受门禁约束。"""
    prefix = f"{SHARED_SOURCE_ROOT}/commonMain/composeResources/"
    relative, _, entry = key.partition(":")
    if not relative.startswith(prefix):
        return False
    original = relative.replace(prefix, f"{SHARED_SOURCE_ROOT}/androidMain/res/", 1)
    if f"{original}:{entry}" not in allowed:
        return False
    name = entry.removeprefix("plurals:")

    def content(path: Path) -> tuple | None:
        if not path.is_file():
            return None
        node = next((n for n in ET.parse(path).getroot() if n.get("name") == name), None)
        if node is None:
            return None
        # CMP 使用字符串承载精度参数，百分号转义不改变词条含义。
        text = "".join(node.itertext()).replace("%%", "%")
        text = re.sub(r"%(\d+\$)?\.\d+f", lambda m: "%" + (m[1] or "") + "s", text)
        return node.tag, text, tuple((n.tag, n.get("quantity")) for n in node)
    source = content(root / original)
    return source is not None and source == content(root / relative)


def multiline_limit(relative: str, limits: dict[str, int]) -> int:
    if relative in limits:
        return int(limits[relative])
    source_set, _, kotlin_path = relative.removeprefix(f"{SHARED_SOURCE_ROOT}/").partition("/kotlin/")
    if source_set in SHARED_SOURCE_SETS and source_set != "androidMain" and kotlin_path:
        return int(limits.get(f"{SHARED_SOURCE_ROOT}/androidMain/kotlin/{kotlin_path}", 0))
    return 0


def run(
    root: Path, source_roots: list[Path] | None = None, extra_source_roots: tuple[Path, ...] = (),
) -> list[str]:
    ratchet = load_ratchet(root)
    allowed_dot = set(ratchet["dot_format_strings"])
    allowed_ml = ratchet["multiline_row_args"]
    allowed_budget = set(ratchet["zh_list_slot_budget"])

    problems, dot_hits, multiline_by_file, budget_hits = collect_all(root, source_roots, extra_source_roots)

    for key, line, name in dot_hits:
        if key not in allowed_dot and not is_registered_resource_mirror(root, key, allowed_dot):
            rel = key.split(":", 1)[0]
            problems.append(f"{rel}:{line}: 带占位符的“·”格式串 {name}，拆成分段资源并用 InfinityMetaLine")

    for rel, hits in sorted(multiline_by_file.items()):
        limit = multiline_limit(rel, allowed_ml)
        if len(hits) > limit:
            sample = ", ".join(f"L{ln}({expr})" for ln, expr in hits[:4])
            problems.append(
                f"{rel}:{hits[0][0]}: 列表/设置行多行放宽超棘轮上限（当前 {len(hits)} > 上限 {limit}：{sample}）；"
                "单行列表请用默认单行横滑，合法 T4 多行请同行注明 wrap-check: allow T4-<原因>"
            )

    for key, line, name, net_len in budget_hits:
        if key not in allowed_budget and not is_registered_resource_mirror(root, key, allowed_budget):
            rel = key.split(":", 1)[0]
            problems.append(
                f"{rel}:{line}: 中文列表槽字符串 {name} 超字数预算或带句末句号（净 {net_len} 字，上限 {ZH_LIST_SLOT_MAX_NET_CHARS} 字）；"
                "请精简为短分段，或改名 *_footer/*_notice 移至分组脚注"
            )

    return problems


def write_ratchet(
    root: Path, source_roots: list[Path] | None = None, extra_source_roots: tuple[Path, ...] = (),
) -> Path:
    _, dot_hits, multiline_by_file, budget_hits = collect_all(root, source_roots, extra_source_roots)
    payload = {
        "schema_version": 1,
        "policy": "只减不增存量棘轮基线：修复存量后可重新执行 --write-ratchet 收紧，严禁借机新增违例。",
        "dot_format_strings": sorted({key for key, _, _ in dot_hits}),
        "multiline_row_args": {rel: len(hits) for rel, hits in sorted(multiline_by_file.items())},
        "zh_list_slot_budget": sorted({key for key, _, _, _ in budget_hits}),
    }
    target = root / RATCHET_REL_PATH
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return target


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--root", default=Path(__file__).resolve().parents[2], type=Path)
    parser.add_argument("--source-root", type=Path, action="append", help="覆盖默认扫描源根，可重复指定，路径相对于仓库根目录")
    parser.add_argument("--extra-source-root", type=Path, action="append", default=[], help="追加扫描源根，可重复指定，路径相对于仓库根目录")
    parser.add_argument("--write-ratchet", action="store_true", help="刷新存量棘轮基线文件")
    args = parser.parse_args()
    if args.write_ratchet:
        try:
            out = write_ratchet(args.root, args.source_root, tuple(args.extra_source_root))
        except ValueError as exc:
            parser.error(str(exc))
        data = json.loads(out.read_text(encoding="utf-8"))
        print(
            f"已写入棘轮基线 {out.relative_to(args.root)}: "
            f"dot_format_strings={len(data['dot_format_strings'])}, "
            f"multiline_row_args={sum(data['multiline_row_args'].values())} ({len(data['multiline_row_args'])} files), "
            f"zh_list_slot_budget={len(data['zh_list_slot_budget'])}"
        )
        return 0

    try:
        problems = run(args.root, args.source_root, tuple(args.extra_source_root))
    except ValueError as exc:
        parser.error(str(exc))
    for problem in problems:
        print(problem)
    if problems:
        print(f"文本换行门禁失败：{len(problems)} 项", file=sys.stderr)
        return 1
    print("文本换行门禁通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
