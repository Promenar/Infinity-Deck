import tempfile
import unittest
from pathlib import Path
import science


class ScienceTest(unittest.TestCase):
    def test_no_replacement_or_aliasing(self):
        with self.assertRaises(ValueError):
            science.merge({"a":1}, {"a":2})
        with self.assertRaises(ValueError):
            science.merge({}, {"assets/infinity/python/../abc.whl":2})
        self.assertEqual(science.merge({}, {"assets/infinity/pkg.whl":1}), {"assets/infinity/pkg.whl":1})

    def test_reject_bad_python_archive(self):
        with tempfile.TemporaryDirectory() as tmp:
            bad = Path(tmp) / "bad"
            bad.write_bytes(b"bad")
            with self.assertRaises(ValueError):
                science.check_archive(bad,"a"*64)

    def test_extension_policy_is_module_specific(self):
        elf = """Machine: AArch64
    LOAD 0x0 0x0 0x0 0x2 0x2 R E 0x4000
    0x1 (NEEDED) Shared library: [libpython3.14.so]
    0x2 (NEEDED) Shared library: [libz.so]
    42: 000000000010 16 FUNC GLOBAL DEFAULT 7 PyInit__imaging
"""
        science.frame_native.check_elf(elf, "PIL._imaging")
        with self.assertRaises(ValueError):
            science.frame_native.check_elf(elf.replace("_imaging","orjson"), "orjson.orjson")
