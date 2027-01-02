"""离线检查 QuickJS 来源、构建目标与交付边界，不调用编译器。"""

import hashlib
import io
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch

import quickjs


def fixture(version=quickjs.VERSION, omit=None):
    stream = io.BytesIO()
    with tarfile.open(fileobj=stream, mode="w:xz") as bundle:
        for name in (*quickjs.INPUTS, "../outside"):
            if name == omit:
                continue
            content = (version if name == "VERSION" else name).encode()
            item = tarfile.TarInfo(f"quickjs-{quickjs.VERSION}/{name}")
            item.size = len(content)
            bundle.addfile(item, io.BytesIO(content))
    return stream.getvalue()


class QuickJSTest(unittest.TestCase):
    def test_digest_before_unpack(self):
        data = fixture()
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with self.assertRaisesRegex(ValueError, "摘要"):
                quickjs.unpack(data, root)
            self.assertEqual(list(root.iterdir()), [])
            with patch.object(quickjs, "SHA256", hashlib.sha256(data).hexdigest()):
                quickjs.unpack(data, root)
            self.assertEqual({f.name for f in root.iterdir()}, set(quickjs.INPUTS))

    def test_reject_wrong_version_or_incomplete_source(self):
        for data in (fixture(version="other"), fixture(omit="quickjs.h"), fixture(omit="LICENSE")):
            with tempfile.TemporaryDirectory() as tmp, self.assertRaises(ValueError), \
                    patch.object(quickjs, "SHA256", hashlib.sha256(data).hexdigest()):
                quickjs.unpack(data, Path(tmp))

    def test_target(self):
        cmd = quickjs.command(Path("bin"))
        self.assertIn("--target=aarch64-linux-android31", cmd)
        self.assertIn("-Wl,-z,max-page-size=16384", cmd)
        self.assertIn("-pie", cmd)
        self.assertNotIn("-shared", cmd)
        self.assertIn("libdeckjs.so", cmd)
        self.assertIn("dtoa.c", cmd)
        self.assertNotIn("quickjs-libc.c", cmd)

    def test_android_elf_contract(self):
        elf = """  Type: DYN (Position-Independent Executable file)
  Machine: AArch64
  [Requesting program interpreter: /system/bin/linker64]
  LOAD 0x0 0x0 0x0 0x1 0x1 R E 0x4000
  LOAD 0x4000 0x4000 0x4000 0x1 0x1 RW 0x4000
  0x0001 (NEEDED) Shared library: [libc.so]
  0x0001 (NEEDED) Shared library: [libm.so]
"""
        quickjs.check_elf(elf)
        for old, new in (("AArch64", "ARM"), ("DYN", "EXEC"), ("linker64", "ld"),
                         ("libm.so", "libfoo.so"), ("RW 0x4000", "RW 0x1000"), ("LOAD", "NOTE")):
            with self.subTest(old=old), self.assertRaises(ValueError):
                quickjs.check_elf(elf.replace(old, new))

    def test_refuse_existing_directory_before_download(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(quickjs, "download") as network:
            with self.assertRaises(FileExistsError):
                quickjs.main(["--out", tmp])
            network.assert_not_called()

    def test_large_payload_published_intact(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "out"
            data = b"\0" * (1024 * 1024 + 1) + b"LICENSE"
            quickjs.publish(root, data, b"LICENSE")
            self.assertEqual((root / quickjs.BINARY).read_bytes(), data)
            self.assertEqual((root / "LICENSE").read_bytes(), b"LICENSE")
            with self.assertRaises(FileExistsError):
                quickjs.publish(root, b"LICENSE", b"LICENSE")
            self.assertEqual((root / quickjs.BINARY).read_bytes(), data)
            with self.assertRaises(ValueError):
                quickjs.publish(root.parent / "invalid", b"other", b"LICENSE")


if __name__ == "__main__":
    unittest.main()
