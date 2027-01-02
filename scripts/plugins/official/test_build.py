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

    def test_upgrade_prevents_revision_or_version_reuse(self):
        previous = {k: {"versionCode": 2 if k == "developer" else 1} for k in build.GROUPS}
        build.check_upgrade(previous, 3)
        with self.assertRaises(ValueError):
            build.check_upgrade(previous, 2)
        for name in previous:
            old = previous[name]["versionCode"]
            previous[name]["versionCode"] += 1
            with self.assertRaises(ValueError):
                build.check_upgrade(previous, 4)
            previous[name]["versionCode"] = old

    def test_signed_history_must_match(self):
        from unittest.mock import patch
        previous = {k: {"id": k, "versionCode": 2 if k == "developer" else 1} for k in build.GROUPS}
        with patch.object(build.sign_feed, 'openssl', return_value=b'public'), \
                patch.object(build.sign_feed, 'check_previous', return_value={}) as verify:
            with self.assertRaises(ValueError):
                build.verify_history(Path("."), b'cert', previous, 4)
            verify.assert_called_once_with(Path("feed-v2.json"), 4, b'public', 2)
            verify.return_value = dict(channel="release", schemaVersion=1,
                                       plugins=[previous[k] for k in sorted(previous)])
            build.verify_history(Path("."), b'cert', previous, 4)
