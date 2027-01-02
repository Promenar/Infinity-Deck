"""使用一次性身份验证本地签名和目录更新边界。"""

import base64
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

import sign_feed


class FeedTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name).resolve()
        self.key = root / "private.pem"
        self.der = root / "public.der"
        self.index = root / "index.json"
        self.out = root / "feed.json"
        self.index.write_text('{"schemaVersion":1,"channel":"release","plugins":[]}', encoding="utf-8")
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "60",
                        "-subj", "/CN=PluginFeedTest", "-outform", "DER", "-out", self.der, "-keyout", self.key],
                       capture_output=True, check=True)
        self.key.chmod(0o600)

    def sign(self, revision=1, cert="ab" * 32, days=7, protocol=1):
        sign_feed.main(["--index", str(self.index), "--cert-sha256", cert, "--feed-cert", str(self.der),
                        "--key", str(self.key), "--revision", str(revision), "--valid-days", str(days),
                        "--output", str(self.out), "--protocol", str(protocol)])

    def test_v2_has_own_path_and_signature_header(self):
        self.sign()
        original = self.out.read_bytes()
        with self.assertRaises(ValueError):
            self.sign(2, protocol=2)
        self.out = self.out.with_name("feed-v2.json")
        with self.assertRaises(ValueError):
            self.sign(1, protocol=2)
        self.sign(2, protocol=2)
        payload = base64.b64decode(json.loads(self.out.read_bytes())["payload"])
        self.assertTrue(payload.startswith(b"Infinity-Deck-Plugin-Feed-v2\n2\n"))
        self.assertEqual(self.out.with_name("feed.json").read_bytes(), original)

    def test_signature_and_monotonic_revision(self):
        self.sign()
        original = self.out.read_bytes()
        envelope = json.loads(original)
        payload = base64.b64decode(envelope["payload"], validate=True)
        prefix, revision, issued, expires, index = payload.split(b"\n", 4)
        self.assertEqual(prefix, b"Infinity-Deck-Plugin-Feed-v1")
        self.assertEqual(revision, b"1")
        self.assertEqual(int(expires) - int(issued), 7 * 86400)
        self.assertEqual(json.loads(index), json.loads(self.index.read_bytes()))
        self.assertEqual(len(base64.b64decode(envelope["signature"], validate=True)), 256)
        with self.assertRaises(ValueError):
            self.sign()
        self.assertEqual(self.out.read_bytes(), original)
        self.sign(2)
        with self.assertRaises(ValueError):
            self.sign(1)
        self.out.write_bytes(original.replace(b'"signature":"', b'"signature":"AA'))
        with self.assertRaises(ValueError):
            self.sign(3)

    def test_requires_independent_identity_and_private_key_permissions(self):
        with self.assertRaises(ValueError):
            self.sign(cert=hashlib.sha256(self.der.read_bytes()).hexdigest())
        self.key.chmod(0o644)
        with self.assertRaises(ValueError):
            self.sign()
        self.assertFalse(self.out.exists())

    def test_rejects_lab_nonpositive_revision_and_excess_lifetime(self):
        for options in (dict(revision=0), dict(days=31), dict(days=0)):
            with self.assertRaises(ValueError):
                self.sign(**options)
        self.index.write_text('{"schemaVersion":1,"channel":"lab","plugins":[]}', encoding="utf-8")
        with self.assertRaises(ValueError):
            self.sign()
        self.assertFalse(self.out.exists())


if __name__ == "__main__":
    unittest.main()
