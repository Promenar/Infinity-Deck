"""用临时 APK 和模拟 SDK 输出验证插件目录的信任边界。"""

import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock
import zipfile

import catalog


CERT = "ab" * 32
TAG = "plugins-v1.0.0"
SIGNER = f"Number of signers: 1\nSigner #1 certificate SHA-256 digest: {CERT}\n"


class CatalogTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name).resolve()
        root = mock.patch.object(catalog, "ROOT", self.root)
        root.start()
        self.addCleanup(root.stop)
        self.output = self.root / "website/public/plugins/index.json"
        self.output.parent.mkdir(parents=True)
        self.output.write_text('{"schemaVersion":1,"channel":"release","plugins":[]}')
        self.lab = self.root / "artifacts/demo/index.json"
        self.apk = self.root / "office.apk"
        self.write_apk()
        self.signer = SIGNER
        self.badging = (
            "package: name='com.promenar.infinity.plugin.office' versionCode='1' "
            "versionName='1.0.0' compileSdkVersion='36'\nsdkVersion:'31'\n"
        )
        sdk = mock.patch.object(catalog, "sdk", side_effect=self.fake_tool)
        self.tool = sdk.start()
        self.addCleanup(sdk.stop)

    def write_apk(self, plugin="office", *, extra=None, content=b"sheet", **changes):
        descriptor = dict(id=plugin, minHostProtocol=1, maxHostProtocol=1)
        descriptor.update(changes)
        with zipfile.ZipFile(self.apk, "w") as apk:
            apk.writestr("assets/infinity/plugin.json", json.dumps(descriptor))
            if content is not None:
                apk.writestr("assets/infinity/sheet.whl", content)
                apk.writestr("assets/infinity/payload.json", json.dumps({
                    "assets/infinity/sheet.whl": hashlib.sha256(content if plugin == "runtime" else b"sheet").hexdigest(),
                    **({extra: hashlib.sha256(b"test").hexdigest()} if extra and plugin=="runtime" else {}),
                }))
            if extra:
                apk.writestr(extra, b"test")

    def fake_tool(self, directory, tool, *args):
        if args[0:2] == ("dump", "permissions"):
            return getattr(self, "permissions", "package: test")
        if args[0:2] == ("dump", "xmltree"):
            return getattr(self, "tree", "E: application (line=4)\n A: android:hasCode(0x0101000c)=false")
        return self.signer if tool == "apksigner" else self.badging

    def build(self, *, lab=False, plugin="office", tag=TAG, output=None, cert=CERT, more=()):
        dest = output or (self.lab if lab else self.output)
        mode = ["--lab"] if lab else ["--tag", tag]
        catalog.main(["build", "--output", str(dest), "--cert-sha256", cert,
                      "--apk", f"{plugin}={self.apk}", *mode, *more])
        return json.loads(dest.read_text())

    def verify(self, *, cert=CERT):
        catalog.main(["verify", "--index", str(self.output), "--cert-sha256", cert,
                      "--apk", f"office={self.apk}"])

    def test_protocol_two_index_inherits_legacy_without_modifying_it(self):
        original = self.build()
        self.badging = self.badging.replace("plugin.office", "plugin.runtime") + "native-code: 'arm64-v8a'\n"
        path = self.output.with_name("index-v2.json")
        module = "lib/arm64-v8a/libpymod_numpy._core._multiarray_umath.so"
        wheel = io.BytesIO()
        with zipfile.ZipFile(wheel, "w") as archive:
            archive.writestr("numpy/__init__.py", b"")
        for lib in [module, "lib/arm64-v8a/libc++_shared-d523468d.so"]:
            self.write_apk("runtime", extra=lib, content=wheel.getvalue(), minHostProtocol=2, maxHostProtocol=2)
            with self.assertRaises(ValueError):
                self.build(plugin="runtime", output=path, more=("--protocol", "2"))
        with zipfile.ZipFile(wheel, "a") as archive:
            archive.writestr("numpy/_core/__init__.py", b"")
        self.write_apk("runtime", extra=module, content=wheel.getvalue(), minHostProtocol=2, maxHostProtocol=2)
        self.apk = self.apk.rename(self.root / "runtime.apk")
        with self.assertRaises(ValueError):
            self.build(plugin="runtime")
        result = self.build(plugin="runtime", output=path, more=("--protocol", "2"))
        self.assertEqual([entry["minHostProtocol"] for entry in result["plugins"]], [1, 2])
        self.assertEqual(json.loads(self.output.read_text()), original)
        catalog.check_item(dict(result["plugins"][1], sizeBytes=33554433), False, CERT)
        for minimum, maximum, size in [(1, 0, 1), (2, 3, 1), (3, 3, 1), (1, 1, 4194305), (2, 2, 2**63)]:
            with self.assertRaises(ValueError):
                catalog.check_item(dict(result["plugins"][1], minHostProtocol=minimum, maxHostProtocol=maximum,
                                        sizeBytes=size), False, CERT)

    def test_signed_listing(self):
        row = self.build(more=("--listing", "office", "电子表格", "读取与保存工作簿"))["plugins"][0]
        self.assertEqual(row["title"], "电子表格")
        self.assertEqual(row["summary"], "读取与保存工作簿")
        self.verify()
        with self.assertRaises(ValueError):
            self.build(more=("--listing", "office", "不合法\n标题", "简介"))
        with self.assertRaises(ValueError):
            self.build(more=("--listing", "missing", "未收录", "简介"))

    def test_release_and_local_verification(self):
        data = self.build(cert=CERT.upper())
        self.assertEqual(data, {"schemaVersion": 1, "channel": "release", "plugins": [{
            "id": "office", "packageName": "com.promenar.infinity.plugin.office",
            "versionName": "1.0.0", "versionCode": 1, "minSdk": 31, "abis": [],
            "minHostProtocol": 1, "maxHostProtocol": 1, "filename": "office.apk",
            "certSha256": CERT, "sizeBytes": self.apk.stat().st_size,
            "sha256": hashlib.sha256(self.apk.read_bytes()).hexdigest(),
            "url": f"https://github.com/Promenar/Infinity-Deck/releases/download/{TAG}/office.apk"
        }]})
        self.assertEqual(self.build(), data)
        self.verify()
        with self.assertRaises(ValueError):
            self.verify(cert="0" * 64)
        with self.apk.open("ab") as stream:
            stream.write(b"changed")
        with self.assertRaises(ValueError):
            self.verify()
        with self.assertRaises(ValueError):
            self.build()
        self.assertEqual(json.loads(self.output.read_text()), data)

    def test_lab_is_separate_and_has_no_public_url(self):
        self.badging = self.badging.replace("plugin.office", "pluginlab.runtime")
        self.badging += "application-debuggable\nnative-code: 'arm64-v8a'\n"
        self.write_apk("runtime", extra="lib/arm64-v8a/libdeckexample.so")
        data = self.build(lab=True, plugin="runtime")
        self.assertEqual(data["channel"], "lab")
        self.assertNotIn("url", data["plugins"][0])
        self.assertEqual(data["plugins"][0]["abis"], ["arm64-v8a"])
        with self.assertRaises(ValueError):
            self.build(plugin="runtime")
        (self.lab.parent / "linked").symlink_to(self.output.parent)
        for dest in [self.output, self.lab.parent / "linked/index.json", self.root / "index.json"]:
            with self.subTest(dest=dest), self.assertRaises(ValueError):
                self.build(lab=True, plugin="runtime", output=dest)

    def test_refuse_missing_ambiguous_or_untrusted_signers(self):
        for self.signer in ["", SIGNER.replace(CERT, "0" * 64), SIGNER.replace(": 1", ": 2"),
                            SIGNER * 2, SIGNER + f"Signer #2 certificate SHA-256 digest: {CERT}\n",
                            SIGNER + "Signer #1 certificate DN: CN=Android Debug, O=Android, C=US\n"]:
            with self.subTest(signer=self.signer), self.assertRaises(ValueError):
                self.build()
        self.signer = f"Number of signers: 1\nV3.1 Signer: certificate SHA-256 digest: {CERT}\n"
        self.build()

    def test_refuse_debug_wrong_identity_version_sdk_or_abi(self):
        good = self.badging
        for self.badging in [
            good + "application-debuggable\n", good + "native-code: 'x86_64'\n",
            good.replace("plugin.", "pluginlab."), good.replace("office", "runtime"),
            good.replace("'31'", "'30'"), good.replace("'1'", "'0'"),
            good.replace("1.0.0", "1.0.0-debug"), good + good,
            good.replace("versionCode=", "versionCode='1' versionCode="),
        ]:
            with self.subTest(info=self.badging), self.assertRaises(ValueError):
                self.build()

    def test_refuse_bad_signed_descriptor_and_archive(self):
        for kwargs in [dict(plugin="runtime"), dict(minHostProtocol=True),
                       dict(minHostProtocol=2), dict(maxHostProtocol=0),
                       dict(extra="../escape"), dict(extra="classes.dex"),
                       dict(extra="lib/arm64-v8a/hidden.so")]:
            self.write_apk(**kwargs)
            with self.subTest(kwargs=kwargs), self.assertRaises(ValueError):
                self.build()
        self.apk.write_bytes(b"invalid")
        with self.assertRaises(ValueError):
            self.build()

    def test_refuse_rollback_and_duplicate_candidates(self):
        self.badging = self.badging.replace("'1'", "'2'").replace("1.0.0", "1.1.0")
        self.build()
        with self.assertRaises(ValueError):
            self.build(more=["--apk", f"office={self.apk}"])
        self.badging = self.badging.replace("'2'", "'1'")
        with self.assertRaises(ValueError):
            self.build()

    def test_refuse_unsafe_release_paths_and_tampered_directory(self):
        for tag in ["..", "../tag", "test?x", "%2f", "one/two", "a#b", "t\n"]:
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                self.build(tag=tag)
        original = self.apk
        for name in ["one#two.apk", "percent%20.apk", "bad.zip", "office-debug.apk"]:
            self.apk = original.with_name(name)
            self.apk.write_bytes(original.read_bytes())
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.build()
        self.apk = original
        data = self.build()
        for field, value in [("url", "https://example.org/office.apk"), ("versionCode", True),
                             ("certSha256", "0" * 64), ("sha256", "1" * 64),
                             ("minHostProtocol", 2), ("sizeBytes", 1), ("abis", ["x86"])]:
            changed = dict(data, plugins=[dict(data["plugins"][0], **{field: value})])
            self.output.write_text(json.dumps(changed))
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.verify()

    def test_future_plugin_and_single_signer_across_schemes(self):
        self.badging = self.badging.replace("office", "photo_tools")
        self.write_apk("photo_tools")
        self.signer = "Number of signers: 1\n" + "".join(
            f"V{scheme} Signer: certificate SHA-256 digest: {CERT}\n"
            for scheme in ("2", "3", "3.1")
        )
        self.build(plugin="photo_tools")
        self.signer = self.signer.replace(CERT, "0" * 64, 1)
        with self.assertRaises(ValueError):
            self.build(plugin="photo_tools")
        for plugin in ["x.y", "../x", "a-", "A", "8abc"]:
            with self.subTest(plugin=plugin), self.assertRaises(ValueError):
                self.build(plugin=plugin)

    def test_no_permissions_and_fixed_content(self):
        for kwargs in [dict(content=None), dict(content=b"altered"), dict(extra="assets/infinity/other.whl")]:
            self.write_apk(**kwargs)
            with self.subTest(kwargs=kwargs), self.assertRaises(ValueError):
                self.build()
        self.write_apk()
        self.permissions = "package: test\nuses-permission: name='android.permission.INTERNET'"
        with self.assertRaises(ValueError):
            self.build()

    def test_no_exported_code(self):
        self.tree = "E: application (line=4)\n A: android:hasCode(0x0101000c)=true"
        with self.assertRaises(ValueError):
            self.build()

    def test_marker_requires_system_permission(self):
        self.tree = ("E: application (line=4)\n A: android:hasCode(0x0101000c)=false\n"
                     "E: activity (line=6)\n A: android:name(0x01010003)=\"android.app.Activity\"\n"
                     " A: android:permission(0x01010006)=\"android.permission.DUMP\"\n"
                     " A: android:exported(0x01010010)=true\n"
                     "E: intent-filter (line=7)\n E: action (line=8)\n"
                     " A: android:name(0x01010003)=\"com.promenar.infinity.plugin.DISCOVER\"")
        self.build()
        self.tree = self.tree.replace("android.permission.DUMP","example.permission.TEST")
        with self.assertRaises(ValueError):
            self.build()

    def test_unknown_payload_rejected(self):
        self.badging = self.badging.replace("plugin.office", "pluginlab.runtime")
        self.badging += "native-code: 'arm64-v8a'\n"
        self.write_apk("runtime",extra="lib/arm64-v8a/libunexpected.so")
        with self.assertRaises(ValueError):
            self.build(lab=True,plugin="runtime")
