#!/usr/bin/env python3
"""验证 release-metadata.py 的精选发布说明优先读取与公开文案护栏。"""

from __future__ import annotations

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
METADATA = str(ROOT / "scripts/ci/release-metadata.py")


class ReleaseNotesStyleTest(unittest.TestCase):
    def run_metadata(
        self,
        build: str,
        changelog: str,
        curated: dict[str, str] | None = None,
        extra_args: list[str] | None = None,
    ) -> tuple[subprocess.CompletedProcess[str], str]:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp_root = Path(tmp_dir)
            (tmp_root / "build.gradle.kts").write_text(build, encoding="utf-8")
            (tmp_root / "CHANGELOG.md").write_text(changelog, encoding="utf-8")
            if curated:
                notes_dir = tmp_root / "docs" / "release-notes"
                notes_dir.mkdir(parents=True, exist_ok=True)
                for filename, content in curated.items():
                    (notes_dir / filename).write_text(content, encoding="utf-8")
            notes = tmp_root / "out-notes.md"
            cmd = [
                sys.executable,
                METADATA,
                "--build-file",
                str(tmp_root / "build.gradle.kts"),
                "--changelog",
                str(tmp_root / "CHANGELOG.md"),
                "--notes",
                str(notes),
            ]
            if extra_args:
                cmd.extend(extra_args)
            result = subprocess.run(cmd, text=True, capture_output=True, check=False)
            return result, notes.read_text(encoding="utf-8") if notes.exists() else ""

    def test_prefers_curated_release_notes_over_verbose_changelog(self) -> None:
        build = '        versionCode = 259\n        versionName = "0.87.0-beta"\n'
        changelog = (
            "## [0.87.0-beta] - 2026-11-29\n\n"
            "- 重构 InfinityButtons.kt 与 LocalFrostedChromeMaterial\n"
        )
        curated = {
            "v0.87.0-beta.md": (
                "### 体验优化\n\n"
                "- 统一按钮与弹窗外观，窄屏和大字号下排版更紧凑。\n"
                "- 精简界面提示并补全中英文文案。\n"
            )
        }
        result, notes = self.run_metadata(build, changelog, curated=curated)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(notes, curated["v0.87.0-beta.md"])

    def test_rejects_curated_notes_with_source_paths_internal_jargon_or_hype(self) -> None:
        build = '        versionCode = 260\n        versionName = "0.88.0-beta"\n'
        changelog = "## [0.88.0-beta] - 2026-11-30\n\n- 工程记录\n"
        bad_cases = [
            "### 体验优化\n\n- 调整 InfinityButtons.kt 按钮样式。\n",
            "### 新功能\n\n- 上线全站熏黑玻璃与光轨胶囊视觉。\n",
            "### 体验优化\n\n- 全站治理并彻底重构输入面板。\n",
            "### 未知标题\n\n- 某项更新。\n",
            "### 新功能\n\n### 问题修复\n\n- 修复闪退。\n",
            "### 新功能\n\n- " + "很长的说明" * 200 + "\n",
        ]
        for body in bad_cases:
            with self.subTest(body=body[:40]):
                result, _ = self.run_metadata(
                    build,
                    changelog,
                    curated={"v0.88.0-beta.md": body},
                )
                self.assertNotEqual(result.returncode, 0)

    def test_check_style_validates_current_repo_curated_notes(self) -> None:
        result = subprocess.run(
            [sys.executable, METADATA, "--check-style"],
            text=True,
            capture_output=True,
            check=False,
        )
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_check_style_rejects_missing_curated_file_with_engineering_changelog(self) -> None:
        build = '        versionCode = 261\n        versionName = "0.88.0-beta"\n'
        changelog = (
            "## [0.88.0-beta] - 2026-11-30\n\n"
            "- 重构 InfinityButtons.kt 并同步原生构建脚本\n"
        )
        result, _ = self.run_metadata(build, changelog, extra_args=["--check-style"])
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("docs/release-notes/v0.88.0-beta.md", result.stderr)

    def test_release_workflow_enforces_check_style_in_validate_and_publish(self) -> None:
        workflow = (ROOT / ".github/workflows/release.yml").read_text(encoding="utf-8")
        validate_job = workflow.split("\n  validate-release-inputs:", 1)[1].split("\n  device-e2e:", 1)[0]
        publish_job = workflow.split("\n  publish:", 1)[1]
        self.assertIn("--check-style", validate_job)
        self.assertIn("python3 scripts/ci/release-metadata.py --notes release-notes.md --check-style", publish_job)


if __name__ == "__main__":
    unittest.main()
