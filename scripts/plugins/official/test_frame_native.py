import csv
import io
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

import frame_native as frame


class FrameNativeTest(unittest.TestCase):
    def test_native_boundary(self):
        report = """Machine: AArch64
  LOAD 0x0 0x0 0x0 0x2 0x2 R E 0x4000
  LOAD 0x4 0x4 0x4 0x1 0x1 RW 0x4000
  0x1 (NEEDED) Shared library: [libpython3.14.so]
  0x1 (NEEDED) Shared library: [libm.so]
  42: 000000000010 16 FUNC GLOBAL DEFAULT 7 PyInit_aggregations
"""
        frame.check_elf(report, "window.aggregations")
        for old, new in (("0x4000", "0x1000"), ("AArch64", "X86_64"),
                         ("libm.so", "libc++_shared.so"), ("3.14", "3.13"),
                         ("PyInit_aggregations", "PyInit_other"), ("DEFAULT 7", "DEFAULT UND")):
            with self.subTest(new=new), self.assertRaises(ValueError):
                frame.check_elf(report.replace(old, new, 1), "window.aggregations")

    def test_reject_modified_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp)
            (src / frame.ARCHIVE).write_bytes(b"bad")
            with self.assertRaisesRegex(ValueError, "摘要"):
                frame.assemble(src, src, src, src, src / "numpy.whl")

    def test_python_payload_and_licenses(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ("pandas/__init__.py", "pandas/_libs/window/__init__.py",
                         "pandas/_testing/__init__.py", "pandas/tests/test_fixture.py",
                         "pandas/_libs/window/test.pyx", "pandas/_libs/window/test.so",
                         "pandas/io/formats/templates/html.tpl", "_version_meson.py",
                         "LICENSE", "LICENSES/XSIMD_LICENSE", "NOTICE.toolchain"):
                file = root / name
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text(name)
            (root / "PKG-INFO").write_text("License-File: LICENSE\nLicense-File: LICENSES/XSIMD_LICENSE\n")
            wheel = root / "pandas.whl"
            frame.write_wheel(wheel, root, root)
            with ZipFile(wheel) as archive:
                self.assertEqual(archive.read("pandas/_version_meson.py"), b"_version_meson.py")
                self.assertIn("pandas/_libs/window/__init__.py", archive.namelist())
                self.assertIn("pandas/_testing/__init__.py", archive.namelist())
                self.assertIn("pandas/io/formats/templates/html.tpl", archive.namelist())
                self.assertIn(frame.INFO + "licenses/LICENSES/XSIMD_LICENSE", archive.namelist())
                self.assertIn(frame.INFO + "licenses/NOTICE.toolchain", archive.namelist())
                self.assertFalse(any(n.endswith((".so", ".pyx")) or "/tests/" in n for n in archive.namelist()))
                rows = list(csv.reader(io.StringIO(archive.read(frame.INFO + "RECORD").decode())))
                self.assertEqual([r[0] for r in rows], archive.namelist())
                self.assertEqual(rows[-1][1:], ["", ""])
