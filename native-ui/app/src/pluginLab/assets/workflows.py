"""仅隔离设备。运行经审阅的固定入口，回收判定与计时，不保存正文和环境变量。"""
import csv
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import zipfile


def main():
    results = {}
    report = Path("report.json")

    def check(name, args, validate, limit=18):
        start = time.monotonic()
        record = {}
        try:
            run = subprocess.run(args, capture_output=True, timeout=limit)
            record["exit"] = run.returncode
            if not run.returncode:
                record["ok"] = bool(validate(run.stdout.decode("utf-8", errors="replace")))
            elif b"No module named" in run.stderr:
                record["reason"] = "missing_module"
            elif b"ImportError" in run.stderr:
                record["reason"] = "import"
            else:
                record["reason"] = "nonzero"
                if name.startswith("video"):
                    record["signals"] = [v for v in ("Unknown input format", "Unknown encoder", "No such file",
                        "not found", "Unrecognized option", "Error opening input", "Permission denied",
                        "not permitted", "Invalid argument", "Error initializing") if v.encode() in run.stderr]
        except (OSError, ValueError, KeyError, IndexError, TypeError, subprocess.TimeoutExpired) as exc:
            record["reason"] = type(exc).__name__
        record.setdefault("ok", False)
        record["ms"] = round((time.monotonic() - start) * 1000)
        results[name] = record
        report.write_text(json.dumps(results))

    py = [sys.executable, "-B"]
    def script(name, cmd, valid):
        check(name, py+cmd.split(), valid)
    def snippet(name, code):
        check(name, py+["-c",code], lambda out: True)

    tools = "python3 pip pipx uv git bash zsh sh pwsh ffmpeg ffprobe curl libreoffice soffice pandoc tesseract chromium chromium-browser node npm npx pnpm yarn bun deno ssh scp docker swift xcodebuild xcrun adb gradle blender osascript magick sqlite3 gs pdftoppm java latex flutter godot playwright rustc gcc tcc".split()
    mods = "requests docx pptx openpyxl numpy pandas matplotlib scipy cv2 PIL pypdf pymupdf fitz pdfplumber duckdb reportlab lxml playwright xlsxwriter pypdfium2 plotly seaborn torch aiohttp yaml polars bs4 cryptography cairosvg fontTools".split()
    results["commands"] = {key: bool(shutil.which(key)) for key in tools}
    results["modules"] = {key: bool(importlib.util.find_spec(key)) for key in mods}
    results["nodeModules"] = {}
    if shutil.which("node"):
        for key in ("sharp","esbuild","playwright","puppeteer","pptxgenjs","echarts","@oai/artifact-tool"):
            check("node_"+key,["node","-e","require.resolve(process.argv[1])",key],lambda _:True)
            results["nodeModules"][key]=results.pop("node_"+key)["ok"]
    script("writing","prose-lint.py --candidate sample-post-copy.md",lambda x:json.loads(x)["stats"]["cjk_chars"]==29)
    script("social","lint_social_copy.py sample-post-copy.md --json",lambda x:json.loads(x)[0]["status"]=="PASS")
    script("svg","validate_svg_production.py --svg input.svg --width 120 --height 60",lambda x:json.loads(x)["ok"])
    script("ppt_master","ppt-master/scripts/compact_svg_coordinates.py input.svg",lambda x:json.loads(x)["files_scanned"]==1)
    script("fields","fields_report.py weekly.docx",lambda x:"PAGE: 1" in x)
    def office(suffix):
        script("table"+suffix,"docx_table_to_csv.py weekly.docx --out cells.csv",
               lambda _:list(csv.reader(Path("cells.csv").read_text(encoding="utf-8-sig").splitlines()))==[["coffee","18"]])
        script("slides"+suffix,"audit_pptx.py weekly.pptx --json",lambda x:json.loads(x)["slides"]==1)
    office("_cold")
    snippet("word_extract","import docx2txt; assert 'coffee' in docx2txt.process('weekly.docx')")
    snippet("sheet","from openpyxl import Workbook,load_workbook; w=Workbook(); w.active.append([3,4,'=A1*B1']);w.save('orders.xlsx');assert load_workbook('orders.xlsx').active['C1'].value=='=A1*B1'")
    snippet("pdf","from pypdf import PdfWriter,PdfReader; w=PdfWriter();w.add_blank_page(width=300,height=400);w.write('test.pdf');assert PdfReader('test.pdf').pages[0].mediabox.width==300")
    snippet("data","import pandas as p;assert p.DataFrame({'a':[3,4]}).a.sum()==7")
    snippet("sql","import duckdb;assert duckdb.sql('select 4+5').fetchone()[0]==9")
    snippet("render_cn","from matplotlib import font_manager as fm; assert any(fm.get_font(p).get_char_index(20013) for p in fm.findSystemFonts())")
    snippet("image","from PIL import Image;Image.new('RGBA',(36,60)).resize((12,20)).save('t.png');assert Image.open('t.png').size==(12,20)")
    check("video_file",["ffmpeg","-v","error","-loop","1","-i","t.png","-t","1","-c:v","mpeg4","-y","local.mp4"],lambda _: Path("local.mp4").stat().st_size>128)
    check("video",["ffmpeg","-v","error","-f","lavfi","-i","color=blue:s=80x48:d=1","-an","-c:v","mpeg4","-y","demo.mp4"],lambda _: Path("demo.mp4").stat().st_size>128)
    check("video_probe",["ffprobe","-v","error","-select_streams","v:0","-show_entries","stream=width,height","-of","csv=p=0","demo.mp4"],lambda text:text.strip()=="80,48")
    check("node_image",["node","-e","require('sharp')('t.png').resize(6,10).toBuffer({resolveWithObject:true}).then(({info})=>console.log(info.width,info.height))"],lambda t:t.strip()=="6 10")
    check("bundle",["node","-e","console.log(require('esbuild').transformSync('const n:number=17',{loader:'ts'}).code)"],lambda x:"17" in x and ":number" not in x)
    check("web",["node","-e","(async()=>{const b=await require('playwright').chromium.launch({headless:true});try{const p=await b.newPage();await p.setContent('<h1>audit</h1>');console.log(await p.textContent('h1'))}finally{await b.close()}})()"],lambda x:x.strip()=="audit")
    check("office_pdf",["soffice","-env:UserInstallation="+Path("profile").resolve().as_uri(),"--headless","--convert-to","pdf","weekly.docx"],lambda _: Path("weekly.pdf").read_bytes().startswith(b"%PDF"))
    check("git",["git","init","-q","示例 1"],lambda _:Path("示例 1/.git/HEAD").is_file())
    # 同一组锁定的纯 Python 包只放在本次临时目录，不触碰系统环境。
    dst=Path(".deps/py")
    dst.mkdir(parents=True, exist_ok=True)
    for wheel in sorted(Path("wheels").glob("*-none-any.whl")):
        with zipfile.ZipFile(wheel) as z:
            for item in z.infolist():
                path=Path(item.filename)
                if path.is_absolute() or ".." in path.parts or path.suffix in (".pth",".so"):
                    raise ValueError("非预期组件")
            z.extractall(dst)
    os.environ["PYTHONPATH"]=str(dst.resolve())+os.pathsep+os.environ.get("PYTHONPATH","")
    office("_warm")
    snippet("sheet_warm","from openpyxl import Workbook,load_workbook; w=Workbook();w.active.append([4,5,'=A1*B1']);w.save('w.xlsx');assert load_workbook('w.xlsx').active['C1'].value=='=A1*B1'")
    snippet("pdf_warm","from pypdf import PdfWriter,PdfReader; w=PdfWriter();w.add_blank_page(width=300,height=400);w.write('w.pdf');assert len(PdfReader('w.pdf').pages)==1")


if __name__ == "__main__":
    main()
