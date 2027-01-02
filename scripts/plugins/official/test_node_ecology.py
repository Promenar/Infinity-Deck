import io
import json
from pathlib import Path
import tarfile
import tempfile
import unittest
from zipfile import ZipFile

import node_ecology as node


class NodeEcologyTest(unittest.TestCase):
    def test_native_command_boundary(self):
        report = """Type: DYN (Position-Independent Executable file)
  Machine: AArch64
  [Requesting program interpreter: /system/bin/linker64]
  LOAD 0x0 0x0 0x0 0x2 0x2 R E 0x10000
  LOAD 0x10000 0x10000 0x10000 0x1 0x1 RW 0x10000
"""
        node.check_elf(report)
        for invalid in (report.replace("0x10000", "0x1000", 1), report.replace("DYN", "EXEC"),
                        report.replace("AArch64", "X86_64"), report.replace("linker64", "ld-linux"),
                        report + "0x1 (NEEDED) Shared library: [libc.so.6]"):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                node.check_elf(invalid)

    def test_digest_checked_before_unpacking(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / next(iter(node.SOURCES))).write_bytes(b"damaged")
            with self.assertRaisesRegex(ValueError, "摘要"):
                node.assemble(root, root, root, root)

    def package(self, files):
        buffer = io.BytesIO()
        with tarfile.open(fileobj=buffer, mode="w:gz") as src:
            for name, data in files:
                entry = tarfile.TarInfo("package/" + name)
                if data is None:
                    entry.type = tarfile.SYMTYPE
                    entry.linkname = "../../outside"
                    src.addfile(entry)
                else:
                    entry.size = len(data)
                    src.addfile(entry, io.BytesIO(data))
        buffer.seek(0)
        return tarfile.open(fileobj=buffer, mode="r:gz")

    def test_module_contents_and_licenses(self):
        metadata = json.dumps({"name": "esbuild", "version": node.ESBUILD}).encode()
        files = [("package.json", metadata), ("LICENSE.md", b"license"), ("lib/main.js", b"process.env.ESBUILD_BINARY_PATH || ESBUILD_BINARY_PATH;"),
                 ("install.js", b"postinstall"), ("bin/esbuild", b"cli")]
        with self.package(files) as src, ZipFile(io.BytesIO(), "w") as out:
            node.add_module(src, out, "esbuild", node.ESBUILD)
            self.assertIn(b"process.env.INFINITY_ESBUILD", out.read("node_modules/esbuild/lib/main.js"))
            self.assertEqual(sorted(out.namelist()), ["node_modules/esbuild/LICENSE.md",
                                                     "node_modules/esbuild/lib/main.js",
                                                     "node_modules/esbuild/package.json"])

    def test_refuse_unsafe_or_mismatched_modules(self):
        for name, data in [("../x.js", b"bad"), ("lib/x.so", b"bad"), ("a.js", b"\x7fELF"),
                           ("lib/x.node", b"bad"), ("lib/y.js", None), ("a.wasm", b"bad"),
                           ("package.json", b"{}"), ("LICENSE.md", b"duplicate")]:
            metadata = json.dumps({"name": "esbuild", "version": node.ESBUILD}).encode()
            files = [("package.json", metadata), ("LICENSE.md", b"license"), (name, data)]
            with self.subTest(name=name), self.package(files) as src, ZipFile(io.BytesIO(), "w") as out:
                with self.assertRaises(ValueError):
                    node.add_module(src, out, "esbuild", node.ESBUILD)
        with self.package([("package.json", b'{"name":"other","version":"1"}'),
                           ("LICENSE", b"license")]) as src, ZipFile(io.BytesIO(), "w") as out:
            with self.assertRaises(ValueError):
                node.add_module(src, out, "esbuild", node.ESBUILD)
