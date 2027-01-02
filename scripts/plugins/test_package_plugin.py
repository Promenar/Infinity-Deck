"""用模拟的 SDK 验证正式资源插件封装，不调用实际签名工具。"""

from pathlib import Path
import shutil
import tempfile
import unittest
from unittest import mock
import zipfile

import catalog
import package_plugin


class PackagePluginTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.output = self.root / "office.apk"
        self.key = self.root / "placeholder"
        self.key.touch(mode=0o600)
        self.wheel = self.root / "sheet.whl"
        with zipfile.ZipFile(self.wheel, "w") as archive:
            archive.writestr("sheet/__init__.py", "")
        self.payload = f"assets/infinity/sheet.whl={self.wheel}"
        self.commands = []
        self.cert = "ab" * 32
        for target, options in (
            ("package_plugin.certificate_digest", dict(return_value=self.cert)),
            ("catalog.sdk", dict(side_effect=self.sdk)),
            ("catalog.inspect_apk", dict(side_effect=self.inspect)),
        ):
            patch = mock.patch(target, **options)
            patch.start()
            self.addCleanup(patch.stop)

    def sdk(self, directory, tool, *args):
        self.commands.append(tool)
        if tool == "aapt2":
            manifest = Path(args[args.index("--manifest") + 1]).read_text()
            for text in ("com.promenar.infinity.plugin.office", "com.promenar.infinity.plugin.DISCOVER",
                         "android.permission.DUMP", 'android:exported="true"', 'android:hasCode="false"'):
                self.assertIn(text, manifest)
            self.assertNotIn("pluginlab", manifest)
            with zipfile.ZipFile(args[-1], "w") as archive:
                archive.writestr("AndroidManifest.xml", manifest)
        elif tool == "zipalign":
            self.assertEqual(args[args.index("-P") + 1], "16")
            if "-c" not in args:
                shutil.copyfile(args[-2], args[-1])
        elif tool == "apksigner":
            self.assertEqual(Path(args[args.index("--key") + 1]), self.key)
            self.assertIn("--cert", args)
            shutil.copyfile(args[-1], args[args.index("--out") + 1])
        else:
            self.fail("未知工具")

    def inspect(self, plugin, apk, args, tag):
        self.assertFalse(args.lab)
        self.assertEqual(args.cert_sha256, self.cert)
        self.assertFalse(self.output.exists())
        self.assertEqual(catalog.signed_descriptor(apk, plugin, [])["id"], "office")
        return dict(versionCode=2, versionName="1.1.0")

    def build(self, *payloads, protocol=None):
        argv = ["--id", "office", "--code", "2", "--version", "1.1.0", "--key", str(self.key),
                "--cert", str(self.root / "public.der"), "--output", str(self.output),
                "--build-tools", str(self.root), "--android-jar", str(self.root / "android.jar")]
        for spec in payloads or (self.payload,):
            argv.extend(["--payload", spec])
        if protocol is not None:
            argv.extend(["--protocol", str(protocol)])
        package_plugin.main(argv)

    def test_manifest_payload_alignment_and_no_overwrite(self):
        self.build()
        self.assertEqual(self.commands, ["aapt2", "zipalign", "apksigner", "zipalign"])
        original = self.output.read_bytes()
        with self.assertRaises((FileExistsError, ValueError)):
            self.build()
        self.assertEqual(self.output.read_bytes(), original)

    def test_rejects_unapproved_paths_duplicate_inputs_and_key_material(self):
        for specs in [(self.payload, self.payload), (f"classes.dex={self.wheel}",),
                      (f"assets/infinity/../a.whl={self.wheel}",), (f"assets/infinity/key.whl={self.key}",),
                      (f"lib/x86_64/libdecksum.so={self.wheel}",)]:
            with self.assertRaises(ValueError):
                self.build(*specs)
        self.assertFalse(self.commands)

    def test_protocol_two_requires_opt_in_and_preserves_sonames(self):
        native = self.root / "module.so"
        native.write_bytes(b"\x7fELF\x02\x01" + bytes(12) + b"\xb7\x00" + bytes(1048576))
        names = ["libpymod_numpy._core._multiarray_umath.so", "libscipy_openblas64_-43b7a4ce.so",
                 "libc++_shared-d523468d.so"]
        specs = [f"lib/arm64-v8a/{name}={native}" for name in names]
        with self.assertRaises(ValueError):
            package_plugin.read_payloads(specs, self.key)
        self.assertEqual(list(package_plugin.read_payloads(specs, self.key, 2)),
                         [f"lib/arm64-v8a/{name}" for name in names])
        for invalid in ["libpymod_numpy..core.so", "libpymod_numpy.0a.so", "libc++_shared.so", "libfoo-1234.so"]:
            with self.assertRaises(ValueError):
                package_plugin.read_payloads([f"lib/arm64-v8a/{invalid}={native}"], self.key, 2)

    def test_protocol_two_descriptor_and_limits(self):
        self.build(self.payload, protocol=2)
        descriptor = catalog.signed_descriptor(self.output, "office", [])
        self.assertEqual((descriptor["minHostProtocol"], descriptor["maxHostProtocol"]), (2, 2))
        specs = [f"assets/infinity/test{i}.whl={self.wheel}" for i in range(65)]
        self.assertEqual(len(package_plugin.read_payloads(specs, self.key, 2)), 65)
        with self.assertRaises(ValueError):
            package_plugin.read_payloads(specs[:17], self.key)

    def test_inspection_failure_does_not_publish(self):
        with mock.patch("catalog.inspect_apk", side_effect=ValueError("签名不匹配")):
            with self.assertRaises(ValueError):
                self.build()
        self.assertFalse(self.output.exists())

    def test_lab_certificate_rejected(self):
        with mock.patch("sign_feed.openssl", return_value=b"subject=CN=Infinity Lab Only"):
            with self.assertRaises(ValueError):
                package_plugin.check_subject(b"placeholder")


if __name__ == "__main__":
    unittest.main()
