"""官网插件托管的目录约束、分块恢复和失败边界，完全使用本地样本。"""

import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock

import catalog
import site_objects as site


class SiteObjectsTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.apks = self.root / "source"
        self.dist = self.root / "dist"
        self.apks.mkdir()
        self.dist.mkdir()
        self.cert = "ab" * 32
        self.content = b"sample-apk"
        self.apk = self.apks / "tools.apk"
        self.apk.write_bytes(self.content)
        digest = hashlib.sha256(self.content).hexdigest()
        self.item = dict(id="tools", packageName="com.promenar.infinity.plugin.tools",
                         versionCode=1, versionName="1.0.0", minSdk=31, abis=[],
                         minHostProtocol=2, maxHostProtocol=2, certSha256=self.cert,
                         sha256=digest, sizeBytes=len(self.content), filename="tools.apk",
                         url=f"https://infinityware.work/plugins/objects/{digest}/0.bin")
        self.github = catalog.DOWNLOAD + "v1/tools.apk"

    def test_address_is_canonical_and_bound_to_full_hash(self):
        catalog.check_item(self.item, False, self.cert)
        catalog.check_item(dict(self.item, url=self.github), False, self.cert)
        url = self.item["url"]
        for invalid in (url + "?v=1", url + "#", url.replace("0.bin", "1.bin"),
                        url.replace("work/", "work:443/"), url.replace("work/", "work.invalid/"),
                        url.replace("work/", "work//"), url.replace("https:", "http:"),
                        url.replace(self.item["sha256"], "0" * 64), url.replace("0.bin", "%30.bin")):
            with self.subTest(url=invalid), self.assertRaises(ValueError):
                catalog.check_item(dict(self.item, url=invalid), False, self.cert)

    @mock.patch.object(site, "CHUNK", 5)
    def test_local_exact_multiple_no_empty_tail(self):
        site.restore([self.item], self.dist, self.apks)
        folder = self.dist / "objects" / self.item["sha256"]
        self.assertEqual(sorted(p.name for p in folder.iterdir()), ["0.bin", "1.bin"])
        self.assertEqual((folder / "0.bin").read_bytes(), self.content[:5])
        self.assertEqual((folder / "1.bin").read_bytes(), self.content[5:])

    @mock.patch.object(site, "CHUNK", 6)
    def test_remote_uses_each_chunk_without_touching_github(self):
        with mock.patch.object(site, "download", side_effect=[io.BytesIO(self.content[:6]),
                                                               io.BytesIO(self.content[6:])]) as get:
            site.restore([dict(self.item, url=self.github), self.item], self.dist, None)
        self.assertEqual(get.call_args_list, [
            mock.call(self.item["url"]), mock.call(self.item["url"][:-5] + "1.bin")])
        self.assertEqual((self.dist / "objects" / self.item["sha256"] / "1.bin").read_bytes(),
                         self.content[6:])

    @mock.patch.object(site, "CHUNK", 6)
    def test_incomplete_or_extra_blocks_and_wrong_hash_leave_no_objects(self):
        for last in (self.content[6:-1], self.content[6:] + b"x", b"abcd"):
            with mock.patch.object(site, "download", side_effect=[io.BytesIO(self.content[:6]), io.BytesIO(last)]):
                with self.assertRaises(ValueError):
                    site.restore([self.item], self.dist, None)
            self.assertFalse((self.dist / "objects").exists())

    def test_bad_local_apk_has_no_network_fallback(self):
        with mock.patch.object(site, "download") as get:
            for data in (self.content + b"x", self.content[:-1], b"X" * len(self.content)):
                self.apk.write_bytes(data)
                with self.assertRaises(ValueError):
                    site.restore([self.item], self.dist, self.apks)
            self.assertFalse((self.dist / "objects").exists())
            get.assert_not_called()

    def test_prepare_requires_matching_signed_index(self):
        src = dict(self.item, url=self.github)
        index = dict(schemaVersion=1, channel="release", plugins=[src])
        (self.apks / "index.json").write_text(json.dumps(index))
        (self.dist / "index.json").write_text(json.dumps(dict(index, plugins=[])))
        with mock.patch.object(site.sign_feed, "check_previous", return_value=dict(index, plugins=[])):
            with self.assertRaises(ValueError):
                site.prepare(self.apks, self.dist, self.cert, b"public", 7)
        self.assertFalse((self.dist / "index-v2.json").exists())
        with mock.patch.object(site.sign_feed, "check_previous", return_value=index):
            site.prepare(self.apks, self.dist, self.cert, b"public", 7)
        self.assertEqual(catalog.load_index(self.dist / "index-v2.json", False, self.cert, 2), {"tools": self.item})

class SourceTests(unittest.TestCase):
    def test_source_integrity(self):
        import tempfile
        import hashlib
        from pathlib import Path
        import site_objects
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "source").write_bytes(b"sample")
            output = root / "site"
            output.mkdir()
            row = dict(filename="source", parts=["source"], sizeBytes=6, sha256=hashlib.sha256(b"sample").hexdigest())
            site_objects.restore_source(row, output, root)
            self.assertEqual((output / "source").read_bytes(), b"sample")
            for bad in (dict(row, filename="../source"), dict(row, sha256="0"*64), dict(row, parts=["../source"])):
                with self.assertRaises(ValueError):
                    site_objects.restore_source(bad, output, root)

class ArchiveClientTest(unittest.TestCase):
    def test_archive_client_identifies_itself(self):
        from unittest.mock import patch
        import site_objects
        with patch("urllib.request.build_opener") as factory:
            request = factory.return_value.open
            request.side_effect = OSError("offline")
            with self.assertRaises(OSError):
                site_objects.download("https://infinityware.work/plugins/feed-v2.json")
            self.assertEqual(request.call_args.args[0].get_header("User-agent"), "Infinity-Deck-Plugin-Archive/1")
