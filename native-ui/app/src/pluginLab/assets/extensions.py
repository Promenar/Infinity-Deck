"""独立宿主中的原生扩展回归，只有稳定版本号、断言结果和时间进入回执。"""
import io
import json
import time
import os
from pathlib import Path


def imaging():
    import PIL
    from PIL import Image
    buf = io.BytesIO()
    Image.new("RGBA", (3, 2), (12, 34, 56, 255)).save(buf, "PNG")
    buf.seek(0)
    with Image.open(buf) as image:
        resized = image.resize((9, 5))
        return PIL.__version__, resized.size == (9, 5) and resized.getpixel((4, 1)) == (12, 34, 56, 255)


def xml():
    import lxml
    from lxml import etree
    doc = etree.fromstring(b"<r><i x='7'/><i x='5'/></r>")
    return lxml.__version__, doc.xpath("sum(/r/i/@x)") == 12


def fast_json():
    import orjson
    obj = {"海": [3, None, True]}
    return orjson.__version__, orjson.loads(orjson.dumps(obj)) == obj


def matrix():
    import numpy as np
    return np.__version__, bool(np.allclose(np.linalg.solve([[2., 1.], [1., 2.]], [5., 4.]), [2., 1.]))


def frame():
    import pandas as pd
    df = pd.DataFrame({"x": ["a", "b", "a"], "y": [2, 3, 5]})
    return pd.__version__, df.groupby("x").y.sum().to_dict() == {"a": 7, "b": 3}


def optimize():
    import scipy
    from scipy.optimize import brentq
    return scipy.__version__, abs(brentq(lambda x: x*x-9, 0, 5) - 3) < 1.e-8


def plot():
    os.environ["MPLBACKEND"] = "Agg"
    import matplotlib
    from matplotlib.figure import Figure
    buf = io.BytesIO()
    fig = Figure(figsize=(2, 1))
    fig.subplots().plot([1, 2, 3], [2, 5, 4])
    fig.savefig(buf, format="png")
    return matplotlib.__version__, buf.getvalue().startswith(b"\x89PNG") and buf.tell() > 200



def jpeg():
    import PIL
    from PIL import Image
    buf = io.BytesIO()
    Image.new("RGB", (40, 30), (220, 45, 20)).save(buf, "JPEG", quality=92)
    buf.seek(0)
    with Image.open(buf) as img:
        return PIL.__version__, img.format == "JPEG" and img.size == (40, 30) and img.getpixel((1, 1))[0] > 200


def glyph():
    import PIL
    from PIL import Image, ImageDraw, ImageFont
    font = ImageFont.load_default(size=24)
    img = Image.new("L", (200, 64))
    ImageDraw.Draw(img).text((3, 4), "Deck 75", font=font, fill=255)
    return PIL.__version__, isinstance(font, ImageFont.FreeTypeFont) and img.getbbox() is not None


def node(code):
    import subprocess
    p = subprocess.run(["node", "-e", code], text=True, timeout=45, capture_output=True)
    if p.returncode:
        if "MODULE_NOT_FOUND" in p.stderr:
            raise ModuleNotFoundError()
        raise ChildProcessError(p.returncode)
    result = json.loads(p.stdout.strip())
    return result["version"], result["ok"] is True


def sqlite():
    return node("""
    const db = new (require('node:sqlite').DatabaseSync)(':memory:');
    db.exec('create table sales(n integer); insert into sales values(12),(30)');
    const row = db.prepare('select sum(n) s, sqlite_version() v from sales').get();
    db.close();
    console.log(JSON.stringify({version:row.v, ok:row.s===42}));
    """)


def esbuild():
    return node("""
    const api = require('esbuild');
    const code = api.transformSync('const n:number=6; module.exports=n*7', {loader:'ts'}).code;
    const scope = {};
    new Function('module',code)(scope);
    console.log(JSON.stringify({version:api.version,ok:scope.exports===42}));
    """)


def sharp():
    return node("""
    const api = require('sharp');
    (async () => {
      const data = await api({create:{width:24,height:12,channels:3,background:'red'}})
        .resize(8,4).png().toBuffer();
      const meta = await api(data).metadata();
      const [red,green] = await api(data).raw().toBuffer();
      console.log(JSON.stringify({version:api.versions.sharp,
        ok:meta.width===8 && meta.height===4 && meta.format==='png' && red===255 && green===0}));
    })().catch(()=>process.exitCode=1);
    """)


def prepare_node():
    import subprocess
    # 仅 Linux 对照组使用本地项目安装，依赖不执行生命周期脚本。安装耗时单列。
    packages = ["esbuild@0.28.2", "sharp@0.35.6"]
    result = subprocess.run(["npm", "install", "--no-audit", "--no-fund", "--save-exact",
                             "--ignore-scripts", "--registry=https://registry.npmjs.org/", *packages],
                            capture_output=True, timeout=100)
    return " ".join(packages), result.returncode == 0


def measure(fn):
    start = time.perf_counter()
    try:
        version, ok = fn()
        row = dict(ok=bool(ok), version=version)
    except Exception as exc:
        row = dict(ok=False, error=type(exc).__name__)
    row["ms"] = round((time.perf_counter()-start)*1000)
    return row


if __name__ == "__main__":
    rows = {}
    import sys
    if "--linux" in sys.argv:
        rows["prepare_node"] = measure(prepare_node)
    for fn in (imaging, xml, fast_json, matrix, frame, optimize, plot, jpeg, glyph, sqlite, esbuild, sharp):
        rows[fn.__name__] = measure(fn)
        Path("report.json").write_text(json.dumps(rows))
