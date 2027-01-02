"""用模拟的 SDK 验证正式资源插件封装，不调用实际签名工具。"""

import math
from pathlib import Path
import re
import shutil
import tempfile
import unittest
from unittest import mock
import xml.etree.ElementTree as ET
import zipfile

import catalog
import package_plugin
import plugin_icons


ANDROID = "{http://schemas.android.com/apk/res/android}"
BRAND = Path(__file__).resolve().parents[2] / "assets/branding"


class PluginIconTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def test_main_app_layers_and_adaptive_variants(self):
        res = self.root / "res"
        plugin_icons.write_resources(res, "office")
        for density in ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"):
            self.assertEqual((res / f"drawable-{density}/ic_launcher_foreground.png").read_bytes(),
                             (BRAND / f"launcher-foreground/{density}.png").read_bytes())
        master = ET.parse(BRAND / "infinity-dots-master.svg")
        source = master.find("./{*}g[@id='background']/{*}path")
        gradient = master.find("./{*}defs/{*}radialGradient[@id='bg']")
        path = ET.parse(res / "drawable/ic_launcher_background.xml").find("path")
        self.assertEqual(path.get(ANDROID + "pathData"), source.get("d"))
        radial = path.find("./{*}attr/gradient")
        self.assertEqual(radial.get(ANDROID + "type"), "radial")
        for attr, target in (("cx", "centerX"), ("cy", "centerY"), ("r", "gradientRadius")):
            self.assertEqual(radial.get(ANDROID + target), gradient.get(attr))
        self.assertEqual([(item.get(ANDROID + "offset"), item.get(ANDROID + "color")) for item in radial],
                         [(stop.get("offset"), "#FF" + stop.get("stop-color")[1:]) for stop in gradient])
        layers = ET.parse(res / "drawable/ic_plugin_foreground.xml")
        self.assertEqual([item.get(ANDROID + "drawable") for item in layers.findall("item")],
                         ["@drawable/ic_launcher_foreground", "@drawable/ic_plugin_badge"])
        for api in (26, 33):
            for name in ("ic_launcher", "ic_launcher_round"):
                icon = ET.parse(res / f"mipmap-anydpi-v{api}/{name}.xml").getroot()
                self.assertEqual(icon.tag, "adaptive-icon")
                expected = {"background": "@drawable/ic_launcher_background",
                            "foreground": "@drawable/ic_plugin_foreground"}
                if api == 33:
                    expected["monochrome"] = "@drawable/ic_plugin_monochrome"
                self.assertEqual({item.tag: item.get(ANDROID + "drawable") for item in icon}, expected)

    def test_badge_inside_round_safe_zone_and_monochrome_cutout(self):
        res = self.root / "res"
        plugin_icons.write_resources(res, "network")
        color = ET.parse(res / "drawable/ic_plugin_badge.xml")
        mono = ET.parse(res / "drawable/ic_plugin_monochrome.xml")
        ring = color.find("path").get(ANDROID + "pathData")
        self.assertEqual(mono.find("group/clip-path").get(ANDROID + "pathData"), "M0 0H108V108H0Z" + ring)
        # 从矢量本身读取外圈的两条半圆弧，以 66dp 安全圆验算裁切余量。
        x, y, radius, ry, *rest = map(float, re.findall(r"-?\d+(?:\.\d+)?", ring))
        self.assertEqual(ry, radius)
        self.assertEqual(rest, [0, 1, 0, radius * 2, 0, radius, radius, 0, 1, 0, -radius * 2, 0])
        self.assertGreater(x + radius, 54)
        self.assertGreater(y, 54)
        self.assertLessEqual(math.hypot(x + radius - 54, y - 54) + radius, 33)

    def test_wrong_raster_density_fails_closed(self):
        brand = self.root / "branding"
        (brand / "launcher-foreground").mkdir(parents=True)
        shutil.copyfile(BRAND / "infinity-dots-master.svg", brand / "infinity-dots-master.svg")
        shutil.copyfile(BRAND / "launcher-foreground/hdpi.png", brand / "launcher-foreground/mdpi.png")
        with mock.patch.object(plugin_icons, "BRAND", brand), self.assertRaisesRegex(ValueError, "密度"):
            plugin_icons.write_resources(self.root / "res", "office")

    def test_badge_shapes_distinguishable_in_both_modes_and_generic_fallback(self):
        source = ET.parse(BRAND / "infinity-dots-monochrome.svg").find("./{*}g/{*}path")
        badges = {}
        for plugin in ("network", "office", "science", "developer", "sheets", "runtime"):
            res = self.root / plugin
            plugin_icons.write_resources(res, plugin)
            color = ET.parse(res / "drawable/ic_plugin_badge.xml").getroot()
            mono = ET.parse(res / "drawable/ic_plugin_monochrome.xml").getroot()
            self.assertEqual(mono.find("group/path").get(ANDROID + "pathData"), source.get("d"))
            self.assertIsNotNone(mono.find("group/clip-path"))
            self.assertEqual(mono.find("path").get(ANDROID + "fillType"), "evenOdd")
            self.assertEqual(color[-1].get(ANDROID + "fillType"), "evenOdd")
            badges[plugin] = mono.find("path").get(ANDROID + "pathData")
            self.assertEqual(color[-1].get(ANDROID + "pathData"), badges[plugin])
        self.assertEqual(len(set(badges.values())), 5)
        self.assertEqual(badges["sheets"], badges["runtime"])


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
        if tool == "aapt2" and args[0] == "compile":
            res = Path(args[args.index("--dir") + 1])
            self.assertTrue((res / "drawable/ic_plugin_badge.xml").is_file())
            self.assertIn("--no-crunch", args)
            self.compiled = Path(args[args.index("-o") + 1])
            self.compiled.touch()
        elif tool == "aapt2":
            self.assertEqual(args[0], "link")
            self.assertIn(self.compiled, args)
            manifest = Path(args[args.index("--manifest") + 1]).read_text()
            for text in ("com.promenar.infinity.plugin.office", "com.promenar.infinity.plugin.DISCOVER",
                         "android.permission.DUMP", 'android:exported="true"', 'android:hasCode="false"'):
                self.assertIn(text, manifest)
            self.assertNotIn("pluginlab", manifest)
            app = ET.fromstring(manifest).find("application")
            self.assertEqual(app.get(ANDROID + "icon"), "@mipmap/ic_launcher")
            self.assertEqual(app.get(ANDROID + "roundIcon"), "@mipmap/ic_launcher_round")
            self.assertEqual([node.get(ANDROID + "name") for node in app.iter("action")],
                             ["com.promenar.infinity.plugin.DISCOVER"])
            self.assertIsNone(app.find(".//category"))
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
        self.assertEqual(self.commands, ["aapt2", "aapt2", "zipalign", "apksigner", "zipalign"])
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
