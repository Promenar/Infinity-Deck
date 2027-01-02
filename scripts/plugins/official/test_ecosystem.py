import importlib.util
from pathlib import Path
import unittest

path = Path(__file__).resolve().parents[3] / "native-ui/app/src/pluginLab/assets/ecosystem.py"
spec = importlib.util.spec_from_file_location("ecosystem", path)
eco = importlib.util.module_from_spec(spec)
spec.loader.exec_module(eco)


class EcosystemTest(unittest.TestCase):
    def test_actions_are_closed(self):
        for value in ("", "shell", "../../evil", "npm_a; id", "install", "undefined"):
            with self.assertRaises(ValueError):
                eco.action(value)
        for name in eco.ACTIONS:
            self.assertTrue(callable(eco.action(name)))

    def test_receipts_are_enumerated(self):
        self.assertEqual(eco.failure("SSLError: CERTIFICATE_VERIFY_FAILED raw-data"), "tls")
        self.assertEqual(eco.failure("No matching distribution found for x"), "no-wheel")
        self.assertEqual(eco.failure("unknown sensitive data"), "command")

    def test_project_dependency_rules(self):
        for mode in (True, False):
            argv = eco.pip_args(mode, "packaging==24.2")
            self.assertEqual(argv[0], __import__("sys").executable)
            self.assertIn("--target", argv)
            self.assertIn("--only-binary=:all:", argv)
            self.assertEqual(argv[2], "infinity_pip" if mode else "pip")
        self.assertIn("--ignore-scripts", eco.npm_args("semver@7.7.2"))
        self.assertIn("--save-exact", eco.npm_args("semver@7.7.2"))

    def test_chosen_libraries_use_local_versions(self):
        import tempfile
        import os
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as td:
            cwd = os.getcwd()
            try:
                os.chdir(td)
                with patch.object(eco, "run") as cmd:
                    eco.action("markdown")()
                    argv = cmd.call_args_list[0][0][0]
                    self.assertIn("--require-hashes", argv)
                    self.assertIn("Markdown==3.8.2", Path("md/requirements.txt").read_text())
                    with self.assertRaises(FileNotFoundError):
                        eco.action("csv_parse")()
                    self.assertIn("csv-parse@6.1.0", cmd.call_args[0][0])
            finally:
                os.chdir(cwd)
