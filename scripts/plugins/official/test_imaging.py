"""验证 Pillow 离线构建的输入边界和 Android 插件载荷。"""
import base64
import csv
import hashlib
import io
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import imaging


class PillowTest(unittest.TestCase):
    def test_sdist_digest_is_pinned_before_build(self):
        with tempfile.TemporaryDirectory() as tmp, patch("imaging.subprocess.run") as run:
            root = Path(tmp)
            (root / "pillow-13.0.0.tar.gz").write_bytes(b"bad")
            with self.assertRaisesRegex(ValueError, "摘要"):
                imaging.assemble(root, root, root, root / "work")
            run.assert_not_called()

    def test_split_extensions_and_record(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            cc = root / "toolchains/llvm/prebuilt/test/bin/aarch64-linux-android31-clang"
            cc.parent.mkdir(parents=True)
            cc.touch()
            archive = root / "pillow-13.0.0.tar.gz"
            with tarfile.open(archive, "w:gz") as tar:
                for name in ("LICENSE", "PKG-INFO", "src/PIL/__init__.py", "src/PIL/PngImagePlugin.py",
                             "src/PIL/unwanted.so", "src/libImaging/Mode.c", "src/libImaging/ZipDecode.c",
                             "src/libImaging/ZipEncode.c", "src/thirdparty/pythoncapi_compat.h"):
                    item = tarfile.TarInfo("pillow-13.0.0/" + name)
                    item.size = len(name)
                    tar.addfile(item, io.BytesIO(name.encode()))

            def compiler(command, *, check, **kwargs):
                self.assertTrue(check)
                self.assertEqual(Path(command[0]), cc)
                self.assertIn("-Wl,-z,max-page-size=16384", command)
                self.assertIn("-lpython3.14", command)
                output = Path(command[command.index("-o") + 1])
                if output.name == "libpymod_PIL._imaging.so":
                    self.assertIn("-lz", command)
                    self.assertIn("-DHAVE_LIBZ", command)
                    self.assertIn("ZipDecode.c", [Path(arg).name for arg in command])
                    self.assertIn("Mode.c", [Path(arg).name for arg in command])
                output.write_bytes(b"so")

            digest = hashlib.sha256(archive.read_bytes()).hexdigest()
            with patch.object(imaging, "SHA256", digest), patch("imaging.subprocess.run", side_effect=compiler):
                files = imaging.assemble(root, root, root, root / "work")
            wheel = files.pop("assets/infinity/pillow.whl")
            self.assertEqual(set(files), {"lib/arm64-v8a/libpymod_PIL._imaging" + suffix + ".so"
                                          for suffix in ("", "math", "morph")})
            with zipfile.ZipFile(wheel) as z:
                info = "pillow-13.0.0.dist-info/"
                self.assertEqual(z.read(info + "licenses/LICENSE"), b"LICENSE")
                self.assertEqual(z.read(info + "METADATA"), b"PKG-INFO")
                self.assertIn("PIL/__init__.py", z.namelist())
                self.assertIn("PIL/PngImagePlugin.py", z.namelist())
                self.assertFalse(any(name.endswith(".so") for name in z.namelist()))
                record = info + "RECORD"
                rows = list(csv.reader(io.StringIO(z.read(record).decode())))
                self.assertEqual(rows[-1], [record, "", ""])
                self.assertCountEqual([row[0] for row in rows], z.namelist())
                for name, checksum, size in rows[:-1]:
                    data = z.read(name)
                    digest = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=")
                    self.assertEqual(checksum, "sha256=" + digest.decode())
                    self.assertEqual(int(size), len(data))
