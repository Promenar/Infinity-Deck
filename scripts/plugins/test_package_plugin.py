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

    def build(self, *payloads):
        argv = ["--id", "office", "--code", "2", "--version", "1.1.0", "--key", str(self.key),
                "--cert", str(self.root / "public.der"), "--output", str(self.output),
                "--build-tools", str(self.root), "--android-jar", str(self.root / "android.jar")]
        for spec in payloads or (self.payload,):
            argv.extend(["--payload", spec])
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
