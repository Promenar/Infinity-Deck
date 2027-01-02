import json
import tempfile
import unittest
from pathlib import Path

from skill_inventory import inventory


class InventoryTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.home = Path(tmp.name)

    def put(self, name, content):
        path = self.home / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content.encode())
        return path

    def test_same_name_different_script_and_entry_bytes(self):
        for root, script in [(".codex", "import pandas"), (".zcode", "import pandas"),
                             (".gemini/config", "import openpyxl")]:
            self.put(root + "/skills/sheet/SKILL.md", "导出 XLSX\n")
            self.put(root + "/skills/sheet/scripts/export.py", script)
        self.put(".agents/skills/sheet/SKILL.md", "导出 XLSX\r\n")
        result = inventory(self.home)
        self.assertEqual(result, inventory(self.home))
        self.assertEqual(len(result["entries"]), 4)
        self.assertEqual(len(result["duplicates"]), 1)
        self.assertEqual(len(result["duplicates"][0]["ids"]), 2)
        self.assertEqual(len(result["variants"][0]["bundles"]), 3)
        self.assertEqual(len({e["sha256"] for e in result["entries"]}), 2)
        local = next(e for e in result["entries"] if e["source"] == "codex.user")
        self.assertIn("pandas", local["signals"])
        self.assertIn("表格", "".join(local["tests"]))
        self.assertEqual(local["scripts"], ["scripts/export.py"])

    def test_nested_command_workflow_plugin_and_references(self):
        self.put(".codex/skills/router/SKILL.md", "调用 `assist` 和 workflows/start.md")
        self.put(".codex/skills/router/workflows/start.md", "使用 $assist")
        self.put(".codex/skills/router/assets/vision/workflows/run.json", '{"class_type":"Test"}')
        self.put(".codex/skills/router/other/SKILL.md", "---\nname: assist\n---\n执行")
        self.put(".codex/skills/router/other/scripts/main.sh", "exit 1")
        self.put(".zcode/commands/start.md", "使用 `router`")
        self.put(".gemini/config/plugins/example/skills/a/SKILL.md", "试验")
        self.put(".gemini/antigravity-cli/builtin/skills/b/SKILL.md", "试验")
        self.put(".codex/plugins/cache/public/plugin/1.0/skills/c/SKILL.md", "试验")
        self.put(".codex/plugins/cache/public/plugin/1.0/fixtures/skills/d/SKILL.md", "夹具")
        data = inventory(self.home)
        self.assertEqual(len(data["entries"]), 8)
        self.assertFalse(data["variants"])
        router = next(e for e in data["entries"] if e["name"] == "router")
        self.assertFalse(router["scripts"])
        self.assertEqual(router["references"], ["assist"])
        steps = [e for e in data["entries"] if e["kind"] == "workflow"]
        self.assertEqual(len(steps), 2)
        first = next(e for e in steps if e["name"] == "start")
        self.assertEqual(first["references"], ["assist"])
        self.assertEqual(first["owner"], router["id"])
        self.assertIn(first["id"], router["workflow_refs"])
        self.assertTrue(any(e["kind"] == "command" for e in data["entries"]))

    def test_no_secret_paths_backups_or_script_execution(self):
        marker = self.home / "executed"
        self.put(".codex/skills/good/SKILL.md", "neverprint /Users/tester/hidden")
        self.put(".codex/skills/good/scripts/check.py", f"open({str(marker)!r}, 'w')")
        self.put(".codex/skills/good/scripts/credentials.py", "neverprint")
        self.put(".codex/skills/good/.env", "neverprint")
        for directory in [".skill-sync-backups", "history", "configs", "backups", "node_modules"]:
            self.put(f".codex/skills/{directory}/neverprint/SKILL.md", "neverprint")
        outside = self.put("outside/neverprint/SKILL.md", "neverprint")
        (self.home / ".codex/skills/escape").symlink_to(outside.parent)
        (self.home / ".codex/skills/good/scripts/escape.py").symlink_to(outside)
        shared = self.put(".claude/skills/linked/SKILL.md", "文档")
        (self.home / ".codex/skills/linked").symlink_to(shared.parent)
        data = inventory(self.home)
        self.assertEqual({e["name"] for e in data["entries"]}, {"good", "linked"})
        self.assertFalse(marker.exists())
        for value in ("neverprint", "credentials.py", "escape.py", "tester", str(self.home)):
            self.assertNotIn(value, json.dumps(data))

    def test_incomplete_bundles_and_empty_commands(self):
        (self.home / ".zcode/commands").mkdir(parents=True)
        for root in [".codex", ".zcode"]:
            self.put(root + "/skills/a/SKILL.md", "相同")
            self.put(root + "/skills/a/scripts/x.py", "a" * 1025)
        data = inventory(self.home, max_bytes=1024)
        self.assertFalse(data["duplicates"])
        self.assertTrue(all(not e["bundle_sha256"] for e in data["entries"]))
        self.assertEqual(data["sources"]["zcode.commands"]["count"], 0)
        self.assertEqual(data["sources"]["zcode.commands"]["status"], "present")

    def test_versions_references_and_broken_links(self):
        for version in ("1.0", "2.0"):
            prefix = f".codex/plugins/cache/vendor/test-plugin/{version}/skills/api-key"
            self.put(prefix + "/SKILL.md", "参考 references/workflows/help.md")
            self.put(prefix + "/references/workflows/help.md", "示例")
            self.put(prefix + "/evals/workflow-evals.json", "{}")
        self.put(".codex/skills/.system/info/SKILL.md", "说明")
        self.put(".codex/skills/local/SKILL.md", "说明")
        (self.home / ".codex/skills/missing").symlink_to(self.home / ".claude/skills/missing")
        self.put(".gemini/config/global_workflows/task.md", "任务")
        result = inventory(self.home)
        self.assertEqual(result["summary"], {"skill": 4, "workflow_reference": 2, "workflow": 1})
        self.assertEqual(result["by_origin"]["plugin_cache"]["skill"]["unique"], 1)
        self.assertEqual(result["by_origin"]["user"]["skill"]["unique"], 1)
        self.assertEqual(result["by_origin"]["system"]["skill"]["unique"], 1)
        self.assertEqual(result["sources"]["codex.user"]["issues"]["broken_link"], 1)
        self.assertEqual({e["cache_version"] for e in result["entries"] if e["origin"] == "plugin_cache"},
                         {"1.0", "2.0"})
