"""目录样本只供隔离调试宿主读取。"""
import json
import unittest
from prepare_manager import offline_history


class ManagerFixtureTest(unittest.TestCase):
    def test_listing_identity(self):
        index = dict(schemaVersion=1, channel="release", plugins=[dict(id="sheets", title="电子表格")])
        history = json.loads(offline_history(index, "verified", "a" * 64))
        self.assertEqual(history["feed"], "verified")
        stored = json.loads(history["history"])
        self.assertEqual(stored["active"], ["sheets"])
        self.assertEqual(stored["plugins"], index["plugins"])
        self.assertNotIn("active", index)
