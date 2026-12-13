#!/usr/bin/env python3
"""check-design-system.py 单元测试。"""

from __future__ import annotations

import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-design-system.py"
SPEC = importlib.util.spec_from_file_location("check_design_system", SCRIPT_PATH)
assert SPEC and SPEC.loader
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)


def make_minimal_repo(root: Path) -> None:
    ds = root / "docs/design-system"
    (ds / "recipes").mkdir(parents=True, exist_ok=True)
    (ds / "README.md").write_text("# DS\n", encoding="utf-8")
    (ds / "DESIGN_SYSTEM.md").write_text("# Spec\n", encoding="utf-8")
    (ds / "recipes/README.md").write_text("# Recipes\n", encoding="utf-8")
    (ds / "tokens.json").write_text(
        json.dumps({"primitive": {}, "semantic": {}, "component": {}}), encoding="utf-8"
    )
    (ds / "vi-board.html").write_text("<!doctype html><html><body>ok</body></html>", encoding="utf-8")
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/theme").mkdir(parents=True, exist_ok=True)
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/common").mkdir(parents=True, exist_ok=True)
    (root / "native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/settings").mkdir(parents=True, exist_ok=True)


class CheckDesignSystemTest(unittest.TestCase):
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


if __name__ == "__main__":
    unittest.main()
