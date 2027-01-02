"""在隔离工作区用产物断言对照内置、插件和 Linux。"""
import io
import json
import os
import shutil
import sys
import time
import traceback
import zipfile
from pathlib import Path

import bench


def sheets():
    import openpyxl
    import xlsxwriter
    with xlsxwriter.Workbook("sales.xlsx") as book:
        page = book.add_worksheet()
        for i in range(100):
            page.write(i, 0, i + 1)
    workbook = openpyxl.load_workbook("sales.xlsx")
    return sum(x.value for x in workbook.active["A"]) == 5050


def pdf():
    from pypdf import PdfReader, PdfWriter
    writer = PdfWriter()
    writer.add_blank_page(width=300, height=400)
    writer.write("blank.pdf")
    return PdfReader("blank.pdf").pages[0].mediabox.width == 300


def document():
    import docx2txt
    with zipfile.ZipFile("sample.docx", "x") as z:
        z.writestr("word/document.xml", '<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>合计 42</w:t></w:r></w:p></w:body></w:document>')
    return docx2txt.process("sample.docx").strip() == "合计 42"


def numerical():
    import numpy as np
    a = np.array([[3., 1.], [1., 2.]])
    return bool(np.allclose(np.linalg.solve(a, [9., 8.]), [2., 3.]) and
                np.array_equal(a @ a, [[10, 5], [5, 5]]))


def picture():
    import png
    rows = [[(x+y) % 256 for x in range(128)] for y in range(96)]
    png.from_array(rows, "L").save("raster.png")
    w, h, data, _ = png.Reader(filename="raster.png").read()
    return (w, h) == (128, 96) and list(map(list, data)) == rows


def js():
    engine = "node" if shutil.which("node") else "deckjs"
    return bench.run(engine, "-e", "console.log(JSON.stringify([1,2,3].map(x=>x*x)))") == "[1,4,9]"


def compile_object():
    from ppci import api
    obj = api.cc(io.StringIO("int add(int a,int b){return a+b;}"), "arm")
    return any(s.name == "code" and len(s.data) > 0 for s in obj.sections)


def network():
    import requests
    resp = requests.get("https://pypi.org/pypi/idna/3.22/json", timeout=10)
    return resp.status_code == 200 and resp.json()["info"]["name"] == "idna"


def measure(fn):
    start = time.perf_counter()
    try:
        value = {"ok": bool(fn())}
    except Exception as exc:
        frame = traceback.extract_tb(exc.__traceback__)[-1]
        value = {"ok": False, "error": type(exc).__name__, "source": os.path.basename(frame.filename),
                 "line": frame.lineno}
        if isinstance(exc, ModuleNotFoundError):
            value["module"] = exc.name
    value["ms"] = round((time.perf_counter() - start) * 1000, 2)
    return value


def main():
    results = {"python": sys.version.split()[0], "prootOnPath": bool(shutil.which("proot"))}
    checks = dict(files=lambda: bench.files() == 7140, code=lambda: bench.code() == 1921,
                  git=lambda: bench.git() == 1, archive=lambda: bench.pack(Path(".")) == 42,
                  office=lambda: bench.office(Path("base.xlsx")) == [10, 55],
                  analysis=lambda: bench.analysis() == 5000.5, media=lambda: "flac,48000" in bench.media(),
                  npm=bench.web, cc=lambda: bench.build() == "5050", xlsx=sheets, pdf=pdf,
                  docx=document, numpy=numerical, png=picture, js=js, arm=compile_object, https=network)
    for name, check in checks.items():
        results[name] = measure(check)
        Path("report.json").write_text(json.dumps(results), encoding="utf8")


if __name__ == "__main__":
    main()
