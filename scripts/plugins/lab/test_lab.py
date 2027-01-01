"""验证实验打包边界，不下载也不生成密钥。"""
import unittest
import hashlib
import tempfile
from pathlib import Path
from prepare import payload, publish

class Lab(unittest.TestCase):
    def test_pinned(self):
        sample=b"office"
        digest=hashlib.sha256(sample).hexdigest()
        self.assertEqual(payload(sample, digest), sample)
        with self.assertRaises(ValueError): payload(sample+b"x",digest)

    def test_no_replacement(self):
        with tempfile.TemporaryDirectory() as d:
            target=Path(d)/"release"
            target.mkdir()
            with self.assertRaises(FileExistsError): publish(Path(d)/"stage",target)

if __name__=="__main__": unittest.main()
