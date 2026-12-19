#!/usr/bin/env python3
"""Infinity Deck 设计系统静态护栏门禁。

规则（扫描 :shared 原有界面目录，以及 core-* / feature-* / voice-* 模块的生产 Kotlin 源码）：
1. 主题目录（ui/theme/）之外禁止硬编码 `Color(0x...)`。
2. 除登记的底座实现文件外，禁止直接调用已由 Infinity* 原语接管的原生 Material 3 控件：
   - 按钮：Button / OutlinedButton / TextButton / FilledTonalButton / ElevatedButton /
           IconButton / FilledIconButton / FilledTonalIconButton / OutlinedIconButton /
           FloatingActionButton / SmallFloatingActionButton / ExtendedFloatingActionButton
   - 表单输入框：OutlinedTextField
   - 筛选芯片：FilterChip
   - 进度指示器：LinearProgressIndicator / CircularProgressIndicator
   - 确认弹窗：AlertDialog
3. 禁止使用已退役旧组件：ConfirmDialog / CollapsibleSection。
4. 禁止在设计系统归档与 Infinity* 公共原语中引入 Emoji 符号充当图标。
5. 校验 docs/design-system/ 核心资产完整、tokens.json 合法且 vi-board.html 零外部 CDN。
6. 禁止业务代码绕过 `InfinityConfirmDialog` / `InfinityFullscreenDialog` / `InfinityBottomSheet` 直接调用裸 `Dialog(...)`（仅登记底座与既有全屏/自定义弹层白名单可调用）。

极特殊场景需豁免时，在同一行注释 `design-system-check: allow <原因>`。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ALLOW_MARKER = "design-system-check: allow"
SHARED_SOURCE_ROOT = "native-ui/shared/src"
SHARED_SOURCE_SETS = ("commonMain", "jvmSharedMain", "androidMain", "desktopMain")
MODULE_SOURCE_PATTERNS = ("core-*/src", "feature-*/src", "voice-*/src")

RAW_COLOR_RE = re.compile(r"(?<![A-Za-z_])Color\s*\(\s*0x[0-9A-Fa-f_]+")

FORBIDDEN_MD3_CONTROLS = (
    "Button",
    "OutlinedButton",
    "TextButton",
    "FilledTonalButton",
    "ElevatedButton",
    "IconButton",
    "FilledIconButton",
    "FilledTonalIconButton",
    "OutlinedIconButton",
    "FloatingActionButton",
    "SmallFloatingActionButton",
    "ExtendedFloatingActionButton",
    "OutlinedTextField",
    "FilterChip",
    "InputChip",
    "LinearProgressIndicator",
    "CircularProgressIndicator",
    "AlertDialog",
)
FORBIDDEN_MD3_RE = re.compile(
    r"(?<![A-Za-z0-9_.])(" + "|".join(FORBIDDEN_MD3_CONTROLS) + r")\s*\("
)

RETIRED_COMPONENTS = (
    "ConfirmDialog",
    "CollapsibleSection",
)
RETIRED_RE = re.compile(
    r"(?<![A-Za-z0-9_.])(" + "|".join(RETIRED_COMPONENTS) + r")\s*\("
)
RAW_DIALOG_RE = re.compile(r"(?<![A-Za-z0-9_.])Dialog\s*\(")

# 允许直接调用原生 Dialog(...) 的受控底座与存量全屏/宽弹层白名单（只减不增）
RAW_DIALOG_ALLOWLIST: set[str] = {
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common/FloatingCodeEditor.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityBottomSheet.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityFullscreenDialog.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/chat/TouchLock.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/chat/components/BackgroundJobLogDialog.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/media/WorkspaceMediaPlayers.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/renderer/EChartsRenderer.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/renderer/HtmlArtifactRenderer.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/renderer/ImageLightbox.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/renderer/MermaidRenderer.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/ComfyWorkflowEditorScreen.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/story/TheaterExternalKnowledgeViews.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/story/TheaterObservabilityViews.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/story/TheaterPortraitViews.kt",
    "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/recording/RecordingDialog.kt",
}

EMOJI_RE = re.compile(r"[\U0001F300-\U0001FAFF\u2600-\u26FF\u2700-\u27BF]")
EXT_URL_RE = re.compile(r"https?://[^\s\"'<>]+")

# 允许直接调用特定底座能力的文件白名单（如有需要仅限 ui/common/ 基础封装层）
MD3_ALLOWLIST_BY_CONTROL: dict[str, set[str]] = {
    # 目前全部列举控件均已由自绘或 BasicTextField 原语实现，白名单为空。
}

REPLACEMENT_HINTS = {
    "Button": "InfinityButton",
    "OutlinedButton": "InfinityButton(variant = InfinityButtonVariant.Outline)",
    "TextButton": "InfinityButton(variant = InfinityButtonVariant.Subtle)",
    "FilledTonalButton": "InfinityButton(variant = InfinityButtonVariant.AccentSurface)",
    "ElevatedButton": "InfinityButton(variant = InfinityButtonVariant.Surface)",
    "IconButton": "InfinityIconButton",
    "FilledIconButton": "InfinityIconButton(variant = InfinityIconButtonVariant.Primary)",
    "FilledTonalIconButton": "InfinityIconButton(variant = InfinityIconButtonVariant.Surface)",
    "OutlinedIconButton": "InfinityIconButton(variant = InfinityIconButtonVariant.Outline)",
    "FloatingActionButton": "InfinityFloatingActionButton",
    "SmallFloatingActionButton": "InfinityFloatingActionButton",
    "ExtendedFloatingActionButton": "InfinityButton",
    "OutlinedTextField": "InfinityTextField",
    "FilterChip": "InfinityFilterChip / InfinityChip",
    "InputChip": "InfinityFilterChip / InfinityChip",
    "LinearProgressIndicator": "InfinityLinearProgressIndicator",
    "CircularProgressIndicator": "InfinityCircularProgressIndicator",
    "AlertDialog": "InfinityConfirmDialog",
    "ConfirmDialog": "InfinityConfirmDialog",
    "CollapsibleSection": "InfinityCollapsibleSection",
}


def strip_kotlin_comments(text: str) -> list[tuple[int, str]]:
    """逐行剥离行注释与块注释，返回 (1-based line_no, code_without_comments)。"""
    result: list[tuple[int, str]] = []
    in_block = False
    for line_no, raw in enumerate(text.splitlines(), start=1):
        if ALLOW_MARKER in raw:
            result.append((line_no, ""))
            continue
        out: list[str] = []
        i = 0
        n = len(raw)
        in_str = False
        while i < n:
            ch = raw[i]
            nxt = raw[i + 1] if i + 1 < n else ""
            if in_block:
                if ch == "*" and nxt == "/":
                    in_block = False
                    i += 2
                    continue
                i += 1
                continue
            if in_str:
                out.append(ch)
                if ch == "\\" and i + 1 < n:
                    out.append(nxt)
                    i += 2
                    continue
                if ch == '"':
                    in_str = False
                i += 1
                continue
            if ch == "/" and nxt == "/":
                break
            if ch == "/" and nxt == "*":
                in_block = True
                i += 2
                continue
            if ch == '"':
                in_str = True
            out.append(ch)
            i += 1
        result.append((line_no, "".join(out)))
    return result


def is_allowlisted(relative: str, allowlist: set[str]) -> bool:
    def package_path(value: str) -> str:
        # 白名单按完整包路径继承，源集迁移不会增加允许的文件或控件。
        for source_set in SHARED_SOURCE_SETS:
            prefix = f"native-ui/shared/src/{source_set}/kotlin/"
            if value.startswith(prefix):
                return value.removeprefix(prefix)
        return value
    return package_path(relative) in {package_path(entry) for entry in allowlist}


def check_kotlin_file(path: Path, relative: str) -> list[str]:
    text = path.read_text(encoding="utf-8")
    problems: list[str] = []
    in_theme = "/ui/theme/" in f"/{relative}"
    filename = path.name
    raw_dialog_allowed = is_allowlisted(relative, RAW_DIALOG_ALLOWLIST)

    for line_no, code in strip_kotlin_comments(text):
        stripped = code.strip()
        if not stripped or stripped.startswith("import ") or stripped.startswith("package "):
            continue

        if not in_theme and RAW_COLOR_RE.search(code):
            problems.append(
                f"{relative}:{line_no}: 主题目录外禁止硬编码 Color(0x...)，请使用 MaterialTheme.colorScheme 或 ui/theme 语义令牌"
            )

        if not stripped.startswith(("fun ", "internal fun ", "private fun ", "@Composable fun ")):
            for m in FORBIDDEN_MD3_RE.finditer(code):
                ctrl = m.group(1)
                # 排除类似 "fun Button(" 的声明前缀
                before = code[: m.start()].rstrip()
                if before.endswith("fun"):
                    continue
                if is_allowlisted(relative, MD3_ALLOWLIST_BY_CONTROL.get(ctrl, set())):
                    continue
                hint = REPLACEMENT_HINTS.get(ctrl, "Infinity* 原语")
                problems.append(
                    f"{relative}:{line_no}: 禁止直接调用原生 MD3 控件 {ctrl}(...)，请改用 {hint}"
                )

            for m in RETIRED_RE.finditer(code):
                comp = m.group(1)
                before = code[: m.start()].rstrip()
                if before.endswith("fun"):
                    continue
                hint = REPLACEMENT_HINTS.get(comp, "对应 Infinity* 原语")
                problems.append(
                    f"{relative}:{line_no}: 禁止使用已退役组件 {comp}(...)，请改用 {hint}"
                )

            if not raw_dialog_allowed:
                for m in RAW_DIALOG_RE.finditer(code):
                    before = code[: m.start()].rstrip()
                    if before.endswith("fun"):
                        continue
                    problems.append(
                        f"{relative}:{line_no}: 禁止绕过统一弹层原语直接调用 Dialog(...)，请改用 InfinityConfirmDialog / InfinityFullscreenDialog / InfinityBottomSheet"
                    )

        if "/ui/common/" in f"/{relative}" and filename.startswith("Infinity"):
            if EMOJI_RE.search(code):
                problems.append(
                    f"{relative}:{line_no}: Infinity* 公共原语禁止使用 Emoji 充当图标或标识"
                )

    return problems


def check_design_system_docs(root: Path) -> list[str]:
    problems: list[str] = []
    ds_root = root / "docs/design-system"
    if not ds_root.is_dir():
        return [f"docs/design-system: 缺少设计系统归档目录"]

    required = ["README.md", "DESIGN_SYSTEM.md", "tokens.json", "vi-board.html", "recipes/README.md"]
    for rel in required:
        if not (ds_root / rel).is_file():
            problems.append(f"docs/design-system/{rel}: 缺少必要设计系统文件")

    tokens_path = ds_root / "tokens.json"
    if tokens_path.is_file():
        try:
            data = json.loads(tokens_path.read_text(encoding="utf-8"))
            for key in ("primitive", "semantic", "component"):
                if key not in data:
                    problems.append(f"docs/design-system/tokens.json: 缺少顶层令牌分层 '{key}'")
        except json.JSONDecodeError as exc:
            problems.append(f"docs/design-system/tokens.json: JSON 解析失败: {exc}")

    vi_path = ds_root / "vi-board.html"
    if vi_path.is_file():
        html = vi_path.read_text(encoding="utf-8")
        ext = EXT_URL_RE.findall(html)
        if ext:
            problems.append(f"docs/design-system/vi-board.html: 检测到外部链接/CDN {ext[:3]}，须保持零外链自包含")

    for doc_file in sorted(ds_root.rglob("*")):
        if doc_file.suffix in (".md", ".html") and doc_file.is_file():
            content = doc_file.read_text(encoding="utf-8")
            if EMOJI_RE.search(content):
                rel = doc_file.relative_to(root).as_posix()
                problems.append(f"{rel}: 设计系统文档/VI大卡禁止包含 Emoji 符号")

    return problems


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


def kotlin_files(root: Path, source_root: Path):
    if source_root == root / SHARED_SOURCE_ROOT:
        # 保留 shared 的扫描范围、顺序及白名单语义。
        for source_set in SHARED_SOURCE_SETS:
            package_root = source_root / source_set / "kotlin/com/promenar/infinity"
            for directory in ("ui", "recording"):
                yield from sorted((package_root / directory).rglob("*.kt"))
        return

    # 新模块支持 KMP 和 Android 原生源集，覆盖不同包名及 Java 目录中的 Kotlin 文件。
    for source_set in sorted(source_root.iterdir()):
        if source_set.is_dir() and (source_set.name == "main" or source_set.name.endswith("Main")):
            for directory in ("kotlin", "java"):
                yield from sorted((source_set / directory).rglob("*.kt"))


def run(
    root: Path, source_roots: list[Path] | None = None, extra_source_roots: tuple[Path, ...] = (),
) -> list[str]:
    root = root.resolve()
    problems: list[str] = []
    for source_root in resolve_source_roots(root, source_roots, extra_source_roots):
        for path in kotlin_files(root, source_root):
            if ".mimosa" in path.parts:
                continue
            relative = path.relative_to(root).as_posix()
            problems.extend(check_kotlin_file(path, relative))

    problems.extend(check_design_system_docs(root))
    return problems


def main() -> int:
    parser = argparse.ArgumentParser(description="检查 Infinity Deck 设计系统静态规范")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument("--source-root", type=Path, action="append", help="覆盖默认扫描源根，可重复指定，路径相对于仓库根目录")
    parser.add_argument("--extra-source-root", type=Path, action="append", default=[], help="追加扫描源根，可重复指定，路径相对于仓库根目录")
    args = parser.parse_args()
    try:
        problems = run(args.root, args.source_root, tuple(args.extra_source_root))
    except ValueError as exc:
        parser.error(str(exc))
    if problems:
        for item in problems:
            print(item, file=sys.stderr)
        print(f"设计系统静态门禁失败：共 {len(problems)} 处违例。", file=sys.stderr)
        return 1
    print("设计系统静态门禁通过")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
