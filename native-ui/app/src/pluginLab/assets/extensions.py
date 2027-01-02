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
    for fn in (imaging, xml, fast_json, matrix, frame, optimize, plot):
        rows[fn.__name__] = measure(fn)
        Path("report.json").write_text(json.dumps(rows))
