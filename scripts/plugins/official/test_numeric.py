import unittest
import numeric


class NumericTests(unittest.TestCase):
    def test_nested_module(self):
        self.assertEqual(numeric.module_path("scipy/special/_ufuncs" + numeric.build.SUFFIX),
                         "lib/arm64-v8a/libpymod_scipy.special._ufuncs.so")
        for bad in ("../a.so", "scipy/a.so", "evil/a" + numeric.build.SUFFIX,
                    "scipy/../b" + numeric.build.SUFFIX):
            with self.assertRaises(ValueError):
                numeric.module_path(bad)

    def test_scoped_names(self):
        names = numeric.names({"libopenblas.so": "12345678"})
        self.assertEqual(names["libopenblas.so"], "libopenblas-12345678.so")
        self.assertFalse("libc.so" in names)
