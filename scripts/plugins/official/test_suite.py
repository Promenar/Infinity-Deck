"""固定断言能识别缺失能力，异常回执不泄露工作区或网络输入。"""
import importlib.util
import sys
import unittest
from pathlib import Path
from unittest.mock import patch


ASSETS = Path(__file__).resolve().parents[3] / "native-ui/app/src"


def load(path):
    spec = importlib.util.spec_from_file_location(path.stem, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


with patch.dict(sys.modules, {"bench": load(ASSETS / "sideload/assets/diagnostics/bench.py")}):
    suite = load(ASSETS / "pluginLab/assets/suite.py")


class SuiteTest(unittest.TestCase):
    def test_reports(self):
        self.assertTrue(suite.measure(lambda: True)["ok"])
        self.assertFalse(suite.measure(lambda: False)["ok"])

        def fail():
            raise ConnectionError("不可记录的测试地址")

        result = suite.measure(fail)
        self.assertEqual(result["error"], "ConnectionError")
        self.assertNotIn("测试地址", str(result))
        self.assertNotIn("/", result["source"])

    def test_js_runtime_actual_result(self):
        for engine in ("node", "deckjs"):
            with patch.object(suite.shutil, "which", return_value=engine if engine == "node" else None):
                with patch.object(suite.bench, "run", return_value="[1,4,9]") as run:
                    self.assertTrue(suite.js())
                    self.assertEqual(run.call_args.args[0], engine)
                    run.return_value = "OK"
                    self.assertFalse(suite.js())
