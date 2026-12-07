#!/usr/bin/env python3
"""check-component-tree-geometry.py 契约单元测试。"""

from __future__ import annotations

import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-component-tree-geometry.py"
SPEC = importlib.util.spec_from_file_location("check_component_tree_geometry", SCRIPT_PATH)
assert SPEC and SPEC.loader
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)


def row_node(name: str, height: int, line: int) -> dict:
    return {
        "name": name,
        "bounds": {"left": 0, "top": 0, "right": 800, "bottom": height, "width": 800, "height": height},
        "sourceLocation": {"fileName": "Sample.kt", "lineNumber": line},
        "children": [],
    }


class CheckComponentTreeGeometryTest(unittest.TestCase):
    def test_uniform_sibling_rows_pass(self) -> None:
        tree = {
            "previewId": "UniformPreview",
            "width": 921,
            "fontScale": 1.3,
            "components": [
                {
                    "name": "InfinitySettingsSection",
                    "bounds": {"height": 400},
                    "children": [
                        row_node("InfinitySettingsItem", 168, 10),
                        row_node("SettingsToggle", 168, 20),
                        row_node("InfinityStepperSetting", 169, 30),
                    ],
                }
            ],
        }
        self.assertEqual(MOD.check_tree(tree, "test.json", tolerance_px=2), [])

    def test_ragged_sibling_rows_fail_with_pixel_delta(self) -> None:
        tree = {
            "previewId": "RaggedDialogPreview",
            "width": 921,
            "fontScale": 1.0,
            "components": [
                {
                    "name": "Column",
                    "bounds": {"height": 500},
                    "children": [
                        row_node("RetentionOptionCard", 135, 190),
                        row_node("RetentionOptionCard", 185, 199),
                        row_node("RetentionOptionCard", 185, 208),
                    ],
                }
            ],
        }
        problems = MOD.check_tree(tree, "ragged.json", tolerance_px=2)
        self.assertEqual(len(problems), 1)
        self.assertIn("高度差 50px > 2px", problems[0])
        self.assertIn("RaggedDialogPreview", problems[0])

    def test_run_paths_reads_directory(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "frame.json").write_text(
                json.dumps({
                    "previewId": "DirPreview",
                    "components": [
                        {
                            "name": "Column",
                            "bounds": {"height": 300},
                            "children": [
                                row_node("InfinityChoiceOptionCard", 150, 10),
                                row_node("InfinityChoiceOptionCard", 150, 20),
                            ],
                        }
                    ],
                }),
                encoding="utf-8",
            )
            checked, problems = MOD.run_paths([root])
            self.assertEqual(checked, 1)
            self.assertEqual(problems, [])


if __name__ == "__main__":
    unittest.main()
