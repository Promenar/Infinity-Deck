#!/usr/bin/env python3
"""Layoutlib Compose Preview 组件树几何等高门禁。

解析 `android preview render --component-tree` 产出的 JSON 组件树，
自动校验同一容器内同类兄弟列表项 / 选项卡的真实渲染像素高度一致（默认容差 ≤ 2px），
用于在 351dp 外屏宽与 1.3× 大字号下客观拦截“有的 1 行、有的 2 行”的高低参差问题。
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any

# 被视为同类列表行 / 选项卡的标准组件名（或按父容器内同名兄弟自动成组）
ROW_COMPOSABLE_NAMES = {
    "InfinitySettingsItem",
    "InfinitySettingsRowLayout",
    "SettingsToggle",
    "InfinityValueRow",
    "InfinityNumericSetting",
    "InfinityOptionItem",
    "InfinityStepperSetting",
    "InfinityChoiceOptionCard",
    "RetentionOptionCard",
    "ProtoRetentionOptionCard",
    "ProtoChoiceOptionCard",
    "ProtoOptionItem",
    "ProtoStepperRow",
    "ProtoSettingsRow",
    "ModelSelectionListItem",
    "HubSessionRow",
    "HubAgentRow",
    "TheaterRoomRow",
    "TheaterPickerOptionRow",
    "TheaterRoomConfigSwitchRow",
}

GROUP_CONTAINER_NAMES = {
    "BettboxListGroup",
    "InfinitySettingsSection",
    "Column",
}


def node_height(node: dict[str, Any]) -> int:
    bounds = node.get("bounds") or {}
    if "height" in bounds:
        return int(bounds["height"])
    return int(bounds.get("bottom", 0)) - int(bounds.get("top", 0))


def node_location(node: dict[str, Any]) -> str:
    loc = node.get("sourceLocation") or {}
    file_name = loc.get("fileName")
    line = loc.get("lineNumber")
    if file_name and line:
        return f"{file_name}:{line}"
    return node.get("name", "<unknown>")


def collect_immediate_rows(node: dict[str, Any], max_depth: int = 2) -> list[dict[str, Any]]:
    """收集容器内直属（或隔一层透明包装的）列表行节点。"""
    rows: list[dict[str, Any]] = []
    for child in node.get("children") or []:
        name = child.get("name", "")
        if name in ROW_COMPOSABLE_NAMES:
            if node_height(child) > 0:
                rows.append(child)
        elif max_depth > 1 and name in {"Box", "Surface", "CompositionLocalProvider", "ProvideUniformRowHeight", "AnimatedVisibility", "Column"}:
            # 不跨嵌套组容器收集，仅穿透单一装饰/Provider 壳
            if name == "Column" and node.get("name") == "Column":
                continue
            nested = collect_immediate_rows(child, max_depth=max_depth - 1)
            if nested:
                rows.extend(nested)
    return rows


def check_tree(data: dict[str, Any], source_label: str, tolerance_px: int = 2) -> list[str]:
    problems: list[str] = []
    preview_id = data.get("previewId") or source_label
    font_scale = data.get("fontScale", 1.0)
    width = data.get("width", 0)
    checked_group_ids: set[int] = set()

    def walk(node: dict[str, Any]) -> None:
        name = node.get("name", "")
        if name in GROUP_CONTAINER_NAMES and id(node) not in checked_group_ids:
            rows = collect_immediate_rows(node, max_depth=2 if name != "Column" else 1)
            if len(rows) >= 2:
                heights = [node_height(r) for r in rows]
                delta = max(heights) - min(heights)
                if delta > tolerance_px:
                    checked_group_ids.add(id(node))
                    detail = ", ".join(f"{r.get('name')}@{node_location(r)}={node_height(r)}px" for r in rows)
                    problems.append(
                        f"{preview_id} (w={width}px, fontScale={font_scale}) [{name}@{node_location(node)}]: "
                        f"同组 {len(rows)} 个兄弟列表项高度差 {delta}px > {tolerance_px}px（{detail}）"
                    )
        for child in node.get("children") or []:
            walk(child)

    for root_node in data.get("components") or []:
        walk(root_node)
    return problems


def run_paths(paths: list[Path], tolerance_px: int = 2) -> tuple[int, list[str]]:
    json_files: list[Path] = []
    for path in paths:
        if path.is_dir():
            json_files.extend(sorted(path.rglob("*.json")))
        elif path.is_file():
            json_files.append(path)

    problems: list[str] = []
    checked = 0
    for jf in json_files:
        try:
            data = json.loads(jf.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            continue
        if not isinstance(data, dict) or "components" not in data:
            continue
        checked += 1
        problems.extend(check_tree(data, jf.name, tolerance_px=tolerance_px))
    return checked, problems


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("paths", nargs="+", type=Path, help="组件树 JSON 文件或目录")
    parser.add_argument("--tolerance-px", type=int, default=2, help="允许的最大像素高度差（默认 2px）")
    args = parser.parse_args()
    checked, problems = run_paths(args.paths, tolerance_px=args.tolerance_px)
    if checked == 0:
        print("未找到包含 components 字段的组件树 JSON", file=sys.stderr)
        return 1
    for p in problems:
        print(p, file=sys.stderr)
    if problems:
        print(f"组件树几何等高门禁失败：{len(problems)} 处不齐（共检查 {checked} 帧）", file=sys.stderr)
        return 1
    print(f"组件树几何等高门禁通过（{checked} 帧，容差 ≤ {args.tolerance_px}px）")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
