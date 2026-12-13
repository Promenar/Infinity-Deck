#!/usr/bin/env python3
"""文本换行静态门禁的契约测试。"""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
import textwrap
import unittest
from pathlib import Path

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-text-wrapping.py"


class CheckTextWrappingTest(unittest.TestCase):
    def _run(self, files: dict[str, str]) -> subprocess.CompletedProcess[str]:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for relative, content in files.items():
                path = root / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(textwrap.dedent(content), encoding="utf-8")
            return subprocess.run(
                [sys.executable, str(SCRIPT_PATH), "--root", str(root)],
                text=True,
                capture_output=True,
            )

    UI = "native-ui/shared/src/androidMain/kotlin/com/example/ui/Screen.kt"
    THEME = "native-ui/shared/src/androidMain/kotlin/com/example/ui/theme/Type.kt"
    DATA = "native-ui/shared/src/androidMain/kotlin/com/example/data/Export.kt"
    STRINGS = "native-ui/shared/src/androidMain/res/values/strings.xml"

    def test_clean_sources_pass(self) -> None:
        result = self._run({
            self.UI: """
                fun Screen() {
                    OutlinedTextField(value = v, textStyle = LocalTextStyle.current.forInput())
                    BasicTextField(value = v)
                    InfinityMetaLine(segments = listOf(a, b))
                    val code = TextStyle(fontFamily = Mono).forInput()
                }
            """,
            self.THEME: "val Body = TextStyle(fontSize = 15.sp)\n",
            self.STRINGS: '<resources><string name="kg_nodes">%1$d 节点</string></resources>\n',
        })
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_dot_join_in_ui_fails_but_allow_marker_and_non_ui_pass(self) -> None:
        failing = self._run({self.UI: 'val s = "$type · $state"\nval t = list.joinToString(" · ")\nval u = list.joinToString(" • ")\n'})
        self.assertEqual(failing.returncode, 1)
        self.assertEqual(failing.stdout.count("InfinityMetaLine"), 3)

        allowed = self._run({
            self.UI: 'val a11y = "$a · $b" // wrap-check: allow 无障碍描述\n',
            self.DATA: 'val title = "$name · 分支"\n',
        })
        self.assertEqual(allowed.returncode, 0, allowed.stdout)

    def test_text_fields_require_input_line_break(self) -> None:
        result = self._run({
            self.UI: """
                fun Screen() {
                    OutlinedTextField(value = v, onValueChange = {})
                    TextField(value = v, textStyle = MaterialTheme.typography.bodyLarge)
                    BasicTextField(value = v, textStyle = style)
                }
            """,
        })
        self.assertEqual(result.returncode, 1)
        self.assertIn("OutlinedTextField 缺少", result.stdout)
        self.assertIn("TextField 的 textStyle 未使用", result.stdout)
        self.assertIn("BasicTextField 的 textStyle 未使用", result.stdout)

    def test_raw_text_style_outside_theme_fails(self) -> None:
        result = self._run({self.UI: "val s = TextStyle(fontSize = 13.sp)\n"})
        self.assertEqual(result.returncode, 1)
        self.assertIn("主题外直接新建 TextStyle", result.stdout)

    def test_dot_format_strings_require_allowlist(self) -> None:
        result = self._run({
            self.STRINGS: """
                <resources>
                    <string name="kg_stats_summary">%1$d 节点 · %2$d 边</string>
                    <string name="chat_task_title">任务 · %1$s</string>
                    <string name="share_status">已导入 · 等待索引</string>
                </resources>
            """,
        })
        self.assertEqual(result.returncode, 1)
        self.assertIn("kg_stats_summary", result.stdout)
        self.assertNotIn("chat_task_title", result.stdout)
        self.assertNotIn("share_status", result.stdout)

    def test_single_line_text_requires_explicit_overflow_or_no_soft_wrap(self) -> None:
        failing = self._run({
            self.UI: """
                fun Screen() {
                    Text(text = title, maxLines = 1)
                }
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("缺少 overflow 或 softWrap = false", failing.stdout)

        passing = self._run({
            self.UI: """
                fun Screen() {
                    Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = badge, maxLines = 1, softWrap = false)
                }
            """,
        })
        self.assertEqual(passing.returncode, 0, passing.stdout + passing.stderr)

    def test_basic_marquee_and_input_marquee_are_blocked(self) -> None:
        failing = self._run({
            self.UI: """
                fun Screen() {
                    Text(text = title, maxLines = 1, softWrap = false, modifier = Modifier.basicMarquee())
                    InfinityTextField(value = v, onValueChange = {}, modifier = Modifier.then(InfinityMarquee))
                }
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("禁止直调 basicMarquee", failing.stdout)
        self.assertIn("可编辑输入框禁止叠加跑马灯", failing.stdout)

    def test_shared_and_desktop_ui_enforce_text_wrapping_rules(self) -> None:
        for source_set in ("jvmSharedMain", "desktopMain"):
            with self.subTest(source_set=source_set):
                relative = self.UI.replace("/androidMain/", f"/{source_set}/")
                result = self._run({
                    relative: """
                        Text(text = title, maxLines = 1)
                        Text(text = status, modifier = Modifier.basicMarquee())
                        InfinityTextField(value = v, onValueChange = {}, modifier = Modifier.then(InfinityMarquee))
                        val style = TextStyle(fontSize = 13.sp)
                    """,
                })
                self.assertEqual(result.returncode, 1)
                self.assertIn(relative, result.stdout)
                for expected in (
                    "缺少 overflow 或 softWrap = false",
                    "禁止直调 basicMarquee",
                    "可编辑输入框禁止叠加跑马灯",
                    "主题外直接新建 TextStyle",
                ):
                    self.assertIn(expected, result.stdout)

    def test_moved_multiline_rows_use_legacy_limit_without_loosening_it(self) -> None:
        row = "InfinitySettingsItem(title = title, subtitle = subtitle, subtitleMaxLines = 2)\n"
        ratchet = "scripts/ci/baselines/text-wrapping-ratchet.json"
        for source_set in ("commonMain", "jvmSharedMain", "desktopMain"):
            with self.subTest(source_set=source_set):
                relative = self.UI.replace("/androidMain/", f"/{source_set}/")
                legacy_limit = json.dumps({"multiline_row_args": {self.UI: 1}})
                within_limit = self._run({relative: row, ratchet: legacy_limit})
                self.assertEqual(within_limit.returncode, 0, within_limit.stdout + within_limit.stderr)

                over_limit = self._run({relative: row * 2, ratchet: legacy_limit})
                self.assertEqual(over_limit.returncode, 1)
                self.assertIn("当前 2 > 上限 1", over_limit.stdout)

                exact_limit = json.dumps({"multiline_row_args": {self.UI: 1, relative: 0}})
                exact = self._run({relative: row, ratchet: exact_limit})
                self.assertEqual(exact.returncode, 1)
                self.assertIn("当前 1 > 上限 0", exact.stdout)

    def test_split_xml_and_plurals_dot_format_strings_are_caught_and_ratcheted(self) -> None:
        split_xml = "native-ui/shared/src/androidMain/res/values-zh-rCN/feature_strings.xml"
        failing = self._run({
            split_xml: """
                <resources>
                    <string name="feature_row_summary">%1$s · %2$d 项</string>
                    <plurals name="feature_items_meta"><item quantity="other">%1$d 篇 · %2$s</item></plurals>
                </resources>
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("feature_row_summary", failing.stdout)
        self.assertIn("plurals:feature_items_meta", failing.stdout)

        # Ratchet locks legacy entries, while a brand-new entry still fails.
        ratcheted = self._run({
            split_xml: """
                <resources>
                    <string name="feature_row_summary">%1$s · %2$d 项</string>
                    <string name="feature_new_summary">%1$s · 新项</string>
                </resources>
            """,
            "scripts/ci/baselines/text-wrapping-ratchet.json": """
                {
                  "dot_format_strings": [
                    "native-ui/shared/src/androidMain/res/values-zh-rCN/feature_strings.xml:feature_row_summary"
                  ],
                  "multiline_row_args": {},
                  "zh_list_slot_budget": []
                }
            """,
        })
        self.assertEqual(ratcheted.returncode, 1)
        self.assertNotIn("feature_row_summary", ratcheted.stdout)
        self.assertIn("feature_new_summary", ratcheted.stdout)

    def test_multiline_row_args_require_t4_allow_or_single_line(self) -> None:
        common = "native-ui/shared/src/androidMain/kotlin/com/example/ui/common/OptionRow.kt"
        failing = self._run({
            self.UI: """
                fun Screen() {
                    InfinitySettingsItem(title = "标题", subtitle = "说明", subtitleMaxLines = 2, onClick = {})
                    SettingsToggle(title = "开关", description = "说明", descriptionMaxLines = 3, checked = true, onCheckedChange = {})
                }
            """,
            common: """
                fun BadPrimitive(subtitleMaxLines: Int = 2) {}
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("Screen.kt", failing.stdout)
        self.assertIn("OptionRow.kt", failing.stdout)

        passing = self._run({
            self.UI: """
                fun Screen() {
                    InfinitySettingsItem(title = "标题", subtitle = "说明", subtitleMaxLines = 1, onClick = {})
                    InfinitySettingsItem(
                        title = "错误摘要",
                        subtitle = err,
                        subtitleMaxLines = 2, // wrap-check: allow T4-错误说明
                        onClick = {},
                    )
                }
            """,
        })
        self.assertEqual(passing.returncode, 0, passing.stdout + passing.stderr)

    def test_zh_list_slot_budget_blocks_verbose_subtitles_but_allows_t4_footers(self) -> None:
        zh_xml = "native-ui/shared/src/androidMain/res/values-zh-rCN/feature_strings.xml"
        failing = self._run({
            zh_xml: """
                <resources>
                    <string name="feature_toggle_auto_desc">默认开启；开启后后台自动增量维护人物关系与线索图谱</string>
                    <string name="feature_entry_subtitle">简短说明带句号。</string>
                </resources>
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("feature_toggle_auto_desc", failing.stdout)
        self.assertIn("feature_entry_subtitle", failing.stdout)

        passing = self._run({
            zh_xml: """
                <resources>
                    <string name="feature_toggle_auto_desc">后台增量维护关系图谱</string>
                    <string name="feature_entry_subtitle">自动备份与语义检索</string>
                    <string name="feature_section_footer">这是一段合法的分组底部脚注说明，可以超过十六个汉字并以句号结尾。</string>
                    <string name="feature_dialog_subtitle">这是弹窗说明正文，同样属于合法多行区域不受列表槽上限约束。</string>
                </resources>
            """,
        })
        self.assertEqual(passing.returncode, 0, passing.stdout + passing.stderr)

    def test_equality_comparison_on_multiline_param_is_not_flagged(self) -> None:
        common = "native-ui/shared/src/androidMain/kotlin/com/example/ui/common/Row.kt"
        result = self._run({
            common: """
                fun Row(subtitleMaxLines: Int = 1) {
                    if (subtitleMaxLines == 1) {
                        println("ok")
                    }
                }
            """,
        })
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_xml_dot_format_inline_allow_requires_category_and_reason(self) -> None:
        zh_xml = "native-ui/shared/src/androidMain/res/values-zh-rCN/notify_strings.xml"
        passing = self._run({
            zh_xml: """
                <resources>
                    <!-- wrap-check: allow non-ui: 后台前台服务通知正文 -->
                    <string name="bg_running_notice">运行中 · %1$d 个任务</string>
                    <string name="sheet_named_title">任务日志 · %1$s</string> <!-- wrap-check: allow title: 弹窗单行标题 -->
                    <!-- wrap-check: allow single-line: 单行状态胶囊 -->
                    <plurals name="items_badge"><item quantity="other">已就绪 · %1$d 项</item></plurals>
                </resources>
            """,
        })
        self.assertEqual(passing.returncode, 0, passing.stdout + passing.stderr)

        failing = self._run({
            zh_xml: """
                <resources>
                    <!-- wrap-check: allow 无分类原因 -->
                    <string name="bad_missing_cat">%1$s · %2$s</string>
                    <!-- wrap-check: allow title: -->
                    <string name="bad_missing_reason">标题 · %1$s</string>
                </resources>
            """,
        })
        self.assertEqual(failing.returncode, 1)
        self.assertIn("bad_missing_cat", failing.stdout)
        self.assertIn("bad_missing_reason", failing.stdout)

    def test_compose_resource_mirrors_share_existing_ratchet_only(self) -> None:
        android = "native-ui/shared/src/androidMain/res/values-zh-rCN/feature.xml"
        shared = "native-ui/shared/src/commonMain/composeResources/values-zh-rCN/feature.xml"
        xml = '<resources><string name="legacy_subtitle">这是一段超过十六个汉字的存量说明。</string><plurals name="legacy_meta"><item quantity="other">%d · 项</item></plurals></resources>'
        baseline = json.dumps({
            "dot_format_strings": [android + ":plurals:legacy_meta"],
            "zh_list_slot_budget": [android + ":legacy_subtitle"],
        })
        files = {android: xml, shared: xml,
                 "scripts/ci/baselines/text-wrapping-ratchet.json": baseline}
        self.assertEqual(self._run(files).returncode, 0)
        files[shared] = xml.replace('</resources>', '<string name="new_meta">%s · 新项</string></resources>')
        result = self._run(files)
        self.assertEqual(result.returncode, 1)
        self.assertIn("new_meta", result.stdout)
        files[shared] = xml.replace('这是一段超过十六个汉字的存量说明。', '这是一段新改写并且超过十六个汉字的说明。')
        result = self._run(files)
        self.assertEqual(result.returncode, 1)
        self.assertIn("legacy_subtitle", result.stdout)

    def test_new_compose_resources_are_checked_without_android_mirror(self) -> None:
        path = "native-ui/shared/src/commonMain/composeResources/values-zh-rCN/desktop_strings.xml"
        result = self._run({path: '<resources><string name="new_subtitle">这是一段超过十六个汉字的新说明。</string><string name="new_meta">%s · 项</string></resources>'})
        self.assertEqual(result.returncode, 1)
        self.assertIn("new_subtitle", result.stdout)
        self.assertIn("new_meta", result.stdout)


if __name__ == "__main__":
    unittest.main()
