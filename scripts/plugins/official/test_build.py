import hashlib
import tempfile
import unittest
import zipfile
from pathlib import Path

import build


class OfficialTest(unittest.TestCase):
    def test_corrupt_cache(self):
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp, "x.whl").write_bytes(b"bad")
            with self.assertRaises(ValueError):
                build.source(Path(tmp), dict(url="https://files.pythonhosted.org/packages/x.whl",
                                             sha256=hashlib.sha256(b"ok").hexdigest()))

    def test_numpy_split(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            wheel = root / "n.whl"
            with zipfile.ZipFile(wheel, "w") as z:
                z.writestr("numpy/sub/a.cpython-314-aarch64-linux-android.so", b"so")
                z.writestr("numpy.libs/libabc-12345678.so", b"lib")
                z.writestr("numpy/sub/__init__.py", b"")
                z.writestr("numpy-1.dist-info/RECORD", b"old")
            files = build.adapt("numpy", wheel, root)
            self.assertEqual(files["lib/arm64-v8a/libpymod_numpy.sub.a.so"].read_bytes(), b"so")
            self.assertEqual(files["lib/arm64-v8a/libabc-12345678.so"].read_bytes(), b"lib")
            with zipfile.ZipFile(files["assets/infinity/numpy.whl"]) as z:
                self.assertNotIn(b".so", z.read("numpy-1.dist-info/RECORD"))
                self.assertIn(b"__init__.py,sha256=", z.read("numpy-1.dist-info/RECORD"))
