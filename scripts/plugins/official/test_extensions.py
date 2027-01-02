import importlib.util
from pathlib import Path
import unittest

class ExtensionTest(unittest.TestCase):
    def test_honest_failure_and_real_result(self):
        path = Path(__file__).resolve().parents[3] / "native-ui/app/src/pluginLab/assets/extensions.py"
        spec = importlib.util.spec_from_file_location("extensions", path)
        suite = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(suite)
        self.assertFalse(suite.measure(lambda: ("0", False))["ok"])
        self.assertTrue(suite.measure(lambda: ("1.2", True))["ok"])
        def missing():
            raise ImportError("private")
        row = suite.measure(missing)
        self.assertEqual(row["error"], "ImportError")
        self.assertNotIn("private", str(row))
