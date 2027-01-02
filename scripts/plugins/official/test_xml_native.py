"""校验 lxml 原生插件的输入、动态链接边界与配套 wheel。"""
import base64
import csv
import hashlib
import io
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import xml_native as xml


class XmlNativeTest(unittest.TestCase):
    def test_untrusted_archive_fails_before_build(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in xml.SOURCES:
                (root / name).write_bytes(b"invalid")
            with self.assertRaisesRegex(ValueError, "摘要"):
                xml.assemble(root, root, root, root)

    def test_requires_arm64_python_and_page_alignment(self):
        valid = """Machine: AArch64
LOAD 0x0000 0x0000 0x0000 0x1 0x1 R E 0x4000
LOAD 0x4000 0x4000 0x4000 0x1 0x1 RW 0x4000
0x1 (NEEDED) Shared library: [libpython3.14.so]
0x1 (NEEDED) Shared library: [libc.so]
1: 0000000000081234 16 FUNC GLOBAL DEFAULT 12 PyInit_etree
"""
        xml.check_elf(valid)
        for old, new in (("AArch64", "X86-64"), ("0x4000", "0x1000"), ("LOAD", "NOTE"),
                         ("libpython3.14", "libpython3.13"), ("libc.so", "libxml2.so"),
                         ("PyInit_etree", "PyInit_other")):
            with self.subTest(old=old), self.assertRaises(ValueError):
                xml.check_elf(valid.replace(old, new))

    def test_wheel_record_and_notices(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            lxml, libxml, xslt, prefix = (root / n for n in ("lxml", "xml", "xslt", "prefix"))
            for path in (lxml / "src/lxml/__init__.py", lxml / "src/lxml/_elementpath.py",
                         lxml / "src/lxml/tests/no.py", lxml / "src/lxml/etree.so",
                         lxml / "PKG-INFO", lxml / "LICENSE.txt", lxml / "LICENSES.txt",
                         lxml / "doc/licenses/elementtree.txt", prefix / "lib/python3.14/LICENSE.txt",
                         libxml / "Copyright", libxml / "dict.c", libxml / "list.c", xslt / "Copyright"):
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(b"/* notice */")
            wheel = root / "lxml.whl"
            xml.write_wheel(wheel, lxml, libxml, xslt, prefix)
            with zipfile.ZipFile(wheel) as archive:
                names = set(archive.namelist())
                self.assertIn("lxml/__init__.py", names)
                self.assertIn("lxml/_elementpath.py", names)
                self.assertFalse(any("/tests/" in n or n.endswith(".so") for n in names))
                for name in ("LICENSE.txt", "libxml2.txt", "libxslt.txt", "elementtree.txt", "PSF.txt"):
                    self.assertIn(xml.INFO + "licenses/" + name, names)
                record = xml.INFO + "RECORD"
                rows = list(csv.reader(io.StringIO(archive.read(record).decode())))
                self.assertEqual(rows[-1], [record, "", ""])
                self.assertEqual({row[0] for row in rows}, names)
                for name, digest, size in rows[:-1]:
                    data = archive.read(name)
                    actual = base64.urlsafe_b64encode(hashlib.sha256(data).digest()).rstrip(b"=")
                    self.assertEqual(digest, "sha256=" + actual.decode())
                    self.assertEqual(int(size), len(data))
