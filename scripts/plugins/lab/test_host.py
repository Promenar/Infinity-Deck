import unittest
from verify_host import verify

MAIN = {"assets/plugin_probe.py","assets/lab-cert.txt","lib/arm64-v8a/libnxpython.so"}
OFFICE = {"assets/infinity/sheet.whl","assets/infinity/xml.whl"}
NATIVE = {"lib/arm64-v8a/libpyext_infinity_stats.so","lib/arm64-v8a/libdecksum.so"}
SYSTEM = {"lib/arm64-v8a/libnxproot.so","assets/linux/alpine-minirootfs.tar.gz.bin"}

class HostTest(unittest.TestCase):
    def test_two_forms_and_control(self):
        verify("split", MAIN)
        verify("full", MAIN|OFFICE|NATIVE)
        verify("linux", (MAIN|OFFICE|SYSTEM)-{"assets/lab-cert.txt"})

    def test_no_stale_assets(self):
        for variant,files in [("full", MAIN),("full", MAIN|OFFICE),("split",MAIN|OFFICE),
                              ("split",MAIN|NATIVE),("split",MAIN|SYSTEM),("split",set())]:
            with self.subTest(variant=variant, files=files), self.assertRaises(ValueError):
                verify(variant,files)
