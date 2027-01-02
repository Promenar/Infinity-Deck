import io
import sys
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import native_tools as native
import tool_driver as driver


class NativeToolsTest(unittest.TestCase):
    def test_abi_and_dependency_identity(self):
        self.assertEqual(native.library_file("libicuuc.so.79"), "libdeckdep_6c696269637575632e736f2e3739.so")
        for name in ["../libc.so", "lib..test.so", "foo.so", "libbar.so.bad", "lib/abc.so", "libhi.so\x00"]:
            with self.assertRaises(ValueError):
                native.library_file(name)

    def test_extract_is_scoped(self):
        with tempfile.TemporaryDirectory() as tmp:
            dest = Path(tmp) / "data"
            dest.mkdir()
            with ZipFile(io.BytesIO(), "w") as z:
                z.writestr("sys/include/math.h", "a")
                z.writestr("npm/scripts/a.js", "b")
                driver.unpack(z, dest, "sys")
                self.assertEqual((dest / "include/math.h").read_text(), "a")
                self.assertFalse((dest / "scripts").exists())
                z.writestr("npm/../../escape", "bad")
                with self.assertRaises(ValueError):
                    driver.unpack(z, dest, "npm")

    def test_version_does_not_require_inputs(self):
        for flag in ("-v", "-version", "--version", "-h", "--help"):
            self.assertEqual(driver.c_args(Path("/tmp/c"), "cc", [flag]), [flag])

    def test_link_driver(self):
        root = Path("/tmp/c")
        options = driver.c_args(root, "cc", ["first.o", "file.c", "-lm", "-o", "a"])
        self.assertLess(options.index("/tmp/c/lib/crtbegin_dynamic.o"), options.index("first.o"))
        self.assertIn("-ltcc1", options)
        self.assertEqual(options[-1], "/tmp/c/lib/crtend_android.o")
        for flag in ["-c", "-E", "-run", "-shared", "-version", "-print-search-dirs"]:
            self.assertNotIn("-nostdlib", driver.c_args(root, "tcc", [flag, "x.c"]))
        self.assertEqual(driver.c_args(root, "ccrun", ["first.o", "two.o", "--", "a b", "-c"])[-5:],
                         ["first.o", "-run", "two.o", "a b", "-c"])
        with self.assertRaises(ValueError):
            driver.c_args(root, "ccrun", ["--", "x"])

    def test_old_contract_preserved(self):
        from catalog import valid_payload
        for stem in ["cmd_3bad", "priv_", "dep_2e2e", "dep_47", "dep_"]:
            path = "lib/arm64-v8a/libdeck" + stem + ".so"
            self.assertTrue(valid_payload(path, 1))
            self.assertFalse(valid_payload(path, 2))

    def test_alias_conflict(self):
        import catalog
        paths = ["lib/arm64-v8a/libdeckcalc.so", "lib/arm64-v8a/libdeckcmd_deckcalc.so"]
        with self.assertRaises(ValueError):
            catalog.check_native_modules(None, paths)

    def test_failure_is_not_a_valid_compiler_diagnostic(self):
        from unittest.mock import patch
        import subprocess
        import importlib.util
        assets = Path(__file__).resolve().parents[3] / "native-ui/app/src"
        sys.path.insert(0, str(assets / "sideload/assets/diagnostics"))
        spec = importlib.util.spec_from_file_location("toolbench", assets / "pluginLab/assets/toolbench.py")
        bench = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(bench)
        with patch.object(Path, "write_text"), patch.object(subprocess, "run",
                return_value=subprocess.CompletedProcess([], 126, stderr=b"launcher error")):
            self.assertFalse(bench.invalid())


class NodeRuntimeTest(unittest.TestCase):
    def test_prefer_project_and_preserve_user_paths(self):
        env = {"NODE_PATH": "old"}
        driver.node_paths(env, Path("/tmp/example"), "/native/node")
        self.assertEqual(env["NODE_PATH"], "old:/tmp/example")
        self.assertNotIn("ESBUILD_BINARY_PATH", env)
        self.assertEqual(env["INFINITY_ESBUILD"], "/native/libdeckcmd_esbuild.so")
        env = {"ESBUILD_BINARY_PATH": "custom"}
        driver.node_paths(env, Path("/tmp/example"), "/native/node")
        self.assertEqual(env["ESBUILD_BINARY_PATH"], "custom")

    def test_npm_owns_its_private_modules(self):
        import os
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as d:
            temp = Path(d)
            for zipname, path, text in [("developer_assets", "npm/node_modules/semver/package.json", "npm"),
                                        ("node_modules", "node_modules/semver/package.json", "extra")]:
                with ZipFile(temp / (zipname + ".whl"), "w") as archive:
                    archive.writestr(path, text)
            def check(argv, env):
                self.assertEqual((Path(argv[1]).parents[1] / "node_modules/semver/package.json").read_text(), "npm")
                self.assertEqual((Path(env["NODE_PATH"]) / "semver/package.json").read_text(), "extra")
                return 0
            with patch.dict(os.environ, {"INFINITY_PLUGIN_developer_DATA": d, "INFINITY_PLUGIN_developer_LIB": d,
                                        "HOME": d, "NODE_PATH": ""}), patch.object(driver.signal, "signal"), \
                    patch.object(driver.subprocess, "call", check):
                for cmd in ("npm", "npx"):
                    with patch.object(sys, "argv", ["driver", cmd, "/native/node", "-v"]):
                        self.assertEqual(driver.main(), 0)
