"""检查图像扩展的来源、链接边界和随包声明。"""
import hashlib
import io
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import imaging
import photo


class PhotoTest(unittest.TestCase):
    def test_bad_archive_never_reaches_cmake(self):
        with tempfile.TemporaryDirectory() as tmp, patch("photo.subprocess.run") as run:
            src = Path(tmp)
            (src / next(iter(photo.SOURCES))).write_bytes(b"bad")
            with self.assertRaisesRegex(ValueError, "摘要"):
                photo._unpack(src, src / "work")
            run.assert_not_called()

    def test_static_modules_and_notices(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp)
            cc = src / "toolchains/llvm/prebuilt/test/bin/aarch64-linux-android31-clang"
            cc.parent.mkdir(parents=True)
            cc.touch()

            def archive(name, folder, members):
                with tarfile.open(src / name, "w:gz") as tar:
                    for path in members:
                        member = tarfile.TarInfo(folder + "/" + path)
                        member.size = len(path)
                        tar.addfile(member, io.BytesIO(path.encode()))
                return hashlib.sha256((src / name).read_bytes()).hexdigest()

            digest = archive(imaging.DIST + ".tar.gz", imaging.DIST,
                             ["LICENSE", "PKG-INFO", "src/PIL/ImageFont.py", "src/libImaging/Mode.c"])
            sources = {}
            for name, (url, _) in photo.SOURCES.items():
                folder = name.split(".tar.")[0]
                members = (["LICENSE.md", "README.ijg"] if folder == photo.JPEG else
                           ["LICENSE.TXT", "docs/FTL.TXT", "src/pcf/README", "src/bdf/README",
                            "src/base/fthash.c"])
                sources[name] = (url, archive(name, folder, members))

            builds = []
            links = {}

            def compiler(cmd, *, check):
                self.assertTrue(check)
                if cmd[0] == cc:
                    output = cmd[cmd.index("-o") + 1]
                    links[output.name] = list(map(str, cmd))
                    output.write_bytes(b"so")
                elif "--build" in cmd:
                    builds.append(cmd[cmd.index("--target") + 1])
                else:
                    self.assertIn("-DCMAKE_POSITION_INDEPENDENT_CODE=ON", cmd)
                    self.assertIn("-DANDROID_ABI=arm64-v8a", cmd)

            with patch.dict(photo.SOURCES, sources), patch.object(imaging, "SHA256", digest), \
                    patch("photo.subprocess.run", side_effect=compiler):
                files = photo.assemble(src, src, src, src / "work")
            self.assertCountEqual(builds, ["jpeg-static", "freetype"])
            wheel = files.pop("assets/infinity/pillow.whl")
            self.assertEqual(set(files), {"lib/arm64-v8a/libpymod_PIL._imaging" + suffix + ".so"
                                          for suffix in ("", "math", "morph", "ft")})
            for module, flags in links.items():
                self.assertEqual("-DHAVE_LIBJPEG" in flags, module.endswith("_imaging.so"))
                for suffix, library in (("_imaging.so", "libjpeg.a"), ("_imagingft.so", "libfreetype.a")):
                    self.assertEqual(library in [Path(arg).name for arg in flags], module.endswith(suffix))
                self.assertNotIn("-ljpeg", flags)
                self.assertNotIn("-lfreetype", flags)
            with zipfile.ZipFile(wheel) as package:
                info = imaging.DIST + ".dist-info/"
                self.assertIn(b"Independent JPEG Group", package.read(info + "licenses/NOTICE.txt"))
                self.assertIn(b"The FreeType Project", package.read(info + "licenses/NOTICE.txt"))
                for path in ("README.ijg", "FTL.TXT", "NOTICE.txt"):
                    self.assertIn((info + "licenses/" + path).encode(), package.read(info + "RECORD"))
