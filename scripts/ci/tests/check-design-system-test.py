#!/usr/bin/env python3
"""check-design-system.py 单元测试。"""

from __future__ import annotations

import importlib.util
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-design-system.py"
SPEC = importlib.util.spec_from_file_location("check_design_system", SCRIPT_PATH)
assert SPEC and SPEC.loader
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)


def make_minimal_repo(root: Path) -> None:
    (root / "AGENTS.md").write_text("docs/design-system/DESIGN_SYSTEM.md", encoding="utf-8")
    ds = root / "docs/design-system"
    (ds / "recipes").mkdir(parents=True, exist_ok=True)
    (ds / "README.md").write_text("# DS\n", encoding="utf-8")
    (ds / "DESIGN_SYSTEM.md").write_text("场景与组件索引 PrecisionActions\n", encoding="utf-8")
    (ds / "recipes/README.md").write_text("# Recipes\n", encoding="utf-8")
    (ds / "tokens.json").write_text(
        json.dumps({"primitive": {}, "semantic": {}, "component": {"button": {"scheme": "隐锋", "precision": {"scheme": "微棱"}, "touchTargetDp": 48, "group": "end"}}}), encoding="utf-8"
    )
    (ds / "vi-board.html").write_text("<!doctype html><html><body>ok</body></html>", encoding="utf-8")
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/theme").mkdir(parents=True, exist_ok=True)
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common").mkdir(parents=True, exist_ok=True)
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings").mkdir(parents=True, exist_ok=True)


class CheckDesignSystemTest(unittest.TestCase):
    def test_visual_contract_keeps_actions_and_entry_in_sync(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "AGENTS.md").write_text("# 项目", encoding="utf-8")
            (root / "docs/design-system/tokens.json").write_text(
                json.dumps({"primitive": {}, "semantic": {}, "component": {}}), encoding="utf-8"
            )
            errors = MOD.check_design_system_docs(root)
            self.assertTrue(any("AGENTS.md" in error for error in errors))
            self.assertTrue(any("component.button" in error for error in errors))

    def test_clean_repo_passes(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/theme/Color.kt").write_text(
                "val Seed = Color(0xFF3D9BE9)\n", encoding="utf-8"
            )
            (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/Demo.kt").write_text(
                """
                package com.promenar.infinity.ui.settings
                import com.promenar.infinity.ui.common.InfinityButton
                import com.promenar.infinity.ui.common.InfinityTextField
                import com.promenar.infinity.ui.common.InfinityFilterChip
                import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
                import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
                import com.promenar.infinity.ui.common.InfinityConfirmDialog
                fun Demo() {
                    InfinityButton(text = "OK", onClick = {})
                    InfinityTextField(value = "", onValueChange = {})
                    InfinityFilterChip(selected = true, onClick = {}, label = {})
                    InfinityLinearProgressIndicator(progress = { 0.5f })
                    InfinityCircularProgressIndicator()
                    InfinityConfirmDialog(title = "", message = "", confirmText = "", onConfirm = {}, onCancel = {})
                }
                """,
                encoding="utf-8",
            )
            self.assertEqual(MOD.run(root), [])

    def test_flags_raw_color_and_forbidden_md3_and_retired_controls(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/Bad.kt").write_text(
                """
                fun Bad() {
                    val c = Color(0xFF123456)
                    OutlinedTextField(value = "", onValueChange = {})
                    FilterChip(selected = false, onClick = {}, label = {})
                    InputChip(selected = false, onClick = {}, label = {})
                    LinearProgressIndicator()
                    CircularProgressIndicator()
                    ConfirmDialog(show = true, onDismiss = {}, onConfirm = {}, title = "", description = "")
                    CollapsibleSection(title = "") {}
                }
                """,
                encoding="utf-8",
            )
            problems = MOD.run(root)
            self.assertEqual(len(problems), 8)
            joined = "\n".join(problems)
            self.assertIn("Color(0x...)", joined)
            self.assertIn("OutlinedTextField", joined)
            self.assertIn("FilterChip", joined)
            self.assertIn("InputChip", joined)
            self.assertIn("LinearProgressIndicator", joined)
            self.assertIn("CircularProgressIndicator", joined)
            self.assertIn("ConfirmDialog", joined)
            self.assertIn("CollapsibleSection", joined)

    def test_ignores_comments_and_allow_marker(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/Allowed.kt").write_text(
                """
                // OutlinedTextField(value = "", onValueChange = {})
                /* LinearProgressIndicator() Color(0xFFFFFFFF) */
                fun Allowed() {
                    OutlinedTextField(value = "", onValueChange = {}) // design-system-check: allow 特殊兼容
                }
                """,
                encoding="utf-8",
            )
            self.assertEqual(MOD.run(root), [])

    def test_flags_vi_board_cdn_and_emoji(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "docs/design-system/vi-board.html").write_text(
                '<script src="https://cdn.example.com/x.js"></script><p>\U0001F680</p>',
                encoding="utf-8",
            )
            problems = MOD.run(root)
            self.assertEqual(len(problems), 2)

    def test_flags_raw_dialog_outside_allowlist(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings/NewModal.kt").write_text(
                """
                fun NewModal(onDismiss: () -> Unit) {
                    Dialog(onDismissRequest = onDismiss) { }
                }
                """,
                encoding="utf-8",
            )
            problems = MOD.run(root)
            self.assertEqual(len(problems), 1)
            self.assertIn("Dialog(...)", problems[0])

    def test_shared_and_desktop_sources_enforce_the_same_rules(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            for source_set in ("jvmSharedMain", "desktopMain"):
                package = root / f"native-ui/shared/src/{source_set}/kotlin/com/promenar/infinity"
                primitive = package / "ui/common/InfinityExample.kt"
                primitive.parent.mkdir(parents=True)
                primitive.write_text(
                    'val color = Color(0xFF123456)\nButton(onClick = {})\nval icon = "\U0001F680"\n',
                    encoding="utf-8",
                )
                recording = package / "recording/NewDialog.kt"
                recording.parent.mkdir(parents=True)
                recording.write_text("Dialog(onDismissRequest = {}) {}\n", encoding="utf-8")

            theme = root / "native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Color.kt"
            theme.parent.mkdir()
            theme.write_text("val Seed = Color(0xFF3D9BE9)\n", encoding="utf-8")

            problems = MOD.run(root)
            self.assertEqual(len(problems), 8)
            for source_set in ("jvmSharedMain", "desktopMain"):
                with self.subTest(source_set=source_set):
                    joined = "\n".join(problem for problem in problems if f"/{source_set}/" in problem)
                    for expected in ("Color(0x...)", "MD3 控件 Button", "Emoji", "Dialog(...)"):
                        self.assertIn(expected, joined)
            self.assertFalse(any("/ui/theme/Color.kt" in problem for problem in problems))

    def test_allowlists_follow_the_package_path_and_control(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            package = "com/promenar/infinity/ui/common"
            prefix = "native-ui/shared/src"
            files = {
                f"{prefix}/androidMain/kotlin/{package}/InfinityBottomSheet.kt": "Dialog(onDismissRequest = {}) {}\n",
                f"{prefix}/commonMain/kotlin/{package}/InfinityBottomSheet.kt": "Dialog(onDismissRequest = {}) {}\n",
                f"{prefix}/jvmSharedMain/kotlin/{package}/LegacyButton.kt": "Button(onClick = {})\nIconButton(onClick = {})\n",
                f"{prefix}/desktopMain/kotlin/com/promenar/infinity/ui/settings/InfinityBottomSheet.kt": "Dialog(onDismissRequest = {}) {}\n",
            }
            for relative, code in files.items():
                path = root / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(code, encoding="utf-8")

            for allowed in (f"{package}/LegacyButton.kt", f"{prefix}/androidMain/kotlin/{package}/LegacyButton.kt"):
                with self.subTest(allowed=allowed), patch.dict(MOD.MD3_ALLOWLIST_BY_CONTROL, {"Button": {allowed}}):
                    problems = MOD.run(root)
                    self.assertEqual(len(problems), 2)
                    self.assertTrue(any("LegacyButton.kt:2:" in problem and "IconButton" in problem for problem in problems))
                    self.assertTrue(any("/ui/settings/InfinityBottomSheet.kt:1:" in problem and "Dialog(...)" in problem for problem in problems))

    def test_migrated_raw_dialog_allowlist_does_not_expand(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            make_minimal_repo(root)
            before = set(MOD.RAW_DIALOG_ALLOWLIST)
            for source_set in ("androidMain", "jvmSharedMain"):
                for name in ("InfinityConfirmDialog", "NewUnlistedDialog"):
                    path = root / f"native-ui/shared/src/{source_set}/kotlin/com/promenar/infinity/ui/common/{name}.kt"
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text("Dialog(onDismissRequest = {}) {}", encoding="utf-8")
            problems = MOD.run(root)
            self.assertEqual(len(problems), 2)
            self.assertTrue(all("NewUnlistedDialog" in p for p in problems))
            self.assertEqual(MOD.RAW_DIALOG_ALLOWLIST, before)


if __name__ == "__main__":
    unittest.main()
