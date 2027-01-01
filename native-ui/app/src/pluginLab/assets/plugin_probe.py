"""只读入实验宿主准备的模块，在本次任务工作目录验收真实产物。"""
import json
import time
import os
import shutil
import subprocess
from pathlib import Path

root = Path.cwd()
result = dict(office=0, runtime=0, combined=0, native=0)
assert not shutil.which("proot")
if (root / "sheet.whl").is_file():
    import openpyxl
    from openpyxl.styles import Font
    book = openpyxl.Workbook()
    sheet = book.active
    sheet.append(["样本", "值"])
    sheet["A1"].font = Font(bold=True)
    for n in range(1, 101):
        sheet.append([n, n * 2])
    sheet["B102"] = "=SUM(B2:B101)"
    book.save("report.xlsx")
    book.close()
    saved = openpyxl.load_workbook("report.xlsx")
    assert saved.active["B102"].value == "=SUM(B2:B101)"
    assert saved.active["A1"].font.bold
    values = [saved.active.cell(i, 2).value for i in range(2, 102)]
    saved.close()
    assert sum(values) == 10100
    result["office"] = int(openpyxl.__version__.split(".")[-1])
if (root / "infinity_stats.so").is_file():
    lib = root
    import infinity_stats
    assert Path(infinity_stats.__file__).samefile(lib / "infinity_stats.so")
    if os.environ.get("LAB_HOLD"):
        (root / "loaded").touch()
        time.sleep(4)
    summary = infinity_stats.summarize(range(1, 65537))
    assert summary["mean"] == 32768.5 and summary["variance"] == 357913941.25
    result["runtime"] = 1
    if result["office"]:
        assert infinity_stats.summarize(values)["mean"] == 101
        result["combined"] = 1
    run = subprocess.run([str(lib / "libdecksum.so")], capture_output=True, timeout=3, check=True)
    assert run.stdout.strip() == b"2147516416"
    result["native"] = 1
print(json.dumps(result))
