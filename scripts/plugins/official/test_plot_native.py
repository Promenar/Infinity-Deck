"""验证 Matplotlib 载荷拆分、资源生命周期和依赖完整性。"""
import csv
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile

import plot_native as plot


class PlotNativeTest(unittest.TestCase):
    def test_tampered_input_fails_before_compiler(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp)
            (src / (plot.MPL + ".tar.gz")).write_bytes(b"broken")
            with self.assertRaisesRegex(ValueError, "摘要"):
                plot.assemble(src, src, src, src, src / "numpy.whl")

    def test_upstream_changes_fail_closed(self):
        for name in ("matplotlib/__init__.py", "matplotlib/mpl-data/matplotlibrc"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                plot.adapt(name, b"changed")

    @unittest.skipIf(sys.version_info < (3, 12), "目录资源展开需要 Python 3.12+")
    def test_zipimport_data_path_and_cleanup(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            src = root / plot.MPL
            files = {
                "matplotlib/__init__.py": 'def get_data_path():\n    return str(Path(__file__).with_name("mpl-data"))\n',
                "matplotlib/mpl-data/matplotlibrc": "##backend: Agg\n",
                "matplotlib/mpl-data/fonts/ttf/font.ttf": "font",
                "matplotlib/tests/test.py": "",
                "matplotlib/app.so": "",
                "matplotlib/_version.py.in": "version = @VCS_TAG@",
                "mpl_toolkits/mplot3d/__init__.py": "",
            }
            for name, body in files.items():
                path = src / "lib" / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(body)
            (src / "PKG-INFO").write_text("Name: matplotlib\nVersion: 3.10.9\n")
            (src / "LICENSE").mkdir()
            (src / "LICENSE/LICENSE").write_text("license")
            wheel = root / "matplotlib.whl"
            plot.write_wheel(wheel, src, src / "lib", {"extra": b"notice"})
            with zipfile.ZipFile(wheel) as archive:
                self.assertEqual(archive.read("matplotlib/mpl-data/matplotlibrc"), b"#backend: Agg\n")
                self.assertNotIn("matplotlib/app.so", archive.namelist())
                self.assertNotIn("matplotlib/tests/test.py", archive.namelist())
                info = plot.MPL + ".dist-info/"
                self.assertEqual(archive.read(info + "licenses/extra"), b"notice")
                self.assertEqual(archive.read(info + "licenses/LICENSE/LICENSE"), b"license")
                rows = csv.reader(io.StringIO(archive.read(info + "RECORD").decode()))
                self.assertEqual([row[0] for row in rows], [n for n in archive.namelist() if not n.endswith("/")])
            code = """import sys
from pathlib import Path
sys.path.insert(0, sys.argv[1])
import matplotlib
import mpl_toolkits.mplot3d
from matplotlib._version import version
assert version == "3.10.9"
assert mpl_toolkits.mplot3d.__file__.startswith(sys.argv[1])
data = Path(matplotlib.get_data_path())
assert (data / "fonts/ttf/font.ttf").read_text() == "font"
print(data)
"""
            path = subprocess.check_output([sys.executable, "-IS", "-c", code, wheel], text=True)
            self.assertFalse(Path(path.strip()).exists())
