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

    def test_old_script_is_not_the_selected_suite(self):
        from verify_host import verify_scripts
        import zipfile
        import io
        with zipfile.ZipFile(io.BytesIO(), "w") as apk:
            apk.writestr("assets/ecosystem.py", b"old sample")
            with self.assertRaisesRegex(ValueError, "ecosystem.py"):
                verify_scripts(apk)

    def test_shared_benchmark_is_verified(self):
        from pathlib import Path
        from verify_host import verify_scripts
        import zipfile
        import io
        source = Path(__file__).resolve().parents[3] / "native-ui/app/src"
        with zipfile.ZipFile(io.BytesIO(), "w") as apk:
            for name in ("extensions.py", "workflows.py", "ecosystem.py", "toolbench.py", "suite.py", "plugin_probe.py"):
                apk.write(source / "pluginLab/assets" / name, "assets/" + name)
            with self.assertRaisesRegex(ValueError, "bench.py"):
                verify_scripts(apk)
            apk.write(source / "sideload/assets/diagnostics/bench.py", "assets/diagnostics/bench.py")
            verify_scripts(apk)
