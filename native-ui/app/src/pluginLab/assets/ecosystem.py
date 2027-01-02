"""纯合成工作区的包生态回归。服务端只能选择固定动作，子进程输出不离开本机。"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time


def failure(text):
    for kind, markers in (
        ("tls", ["CERTIFICATE_VERIFY_FAILED", "SSLError", "UNABLE_TO_VERIFY", "SELF_SIGNED"]),
        ("dns", ["getaddrinfo", "Name or service", "EAI_AGAIN", "ENOTFOUND", "name resolution"]),
        ("network", ["Connection", "ETIMEDOUT", "ECONN", "timed out", "Network is unreachable"]),
        ("no-wheel", ["No matching distribution", "Could not find a version"]),
        ("binding", ["Could not locate the bindings", "ERR_DLOPEN_FAILED"]),
        ("module", ["No module named", "MODULE_NOT_FOUND"]),
        ("denied", ["Permission denied", "EACCES"]),
        ("unsupported", ["EBADPLATFORM", "Unsupported platform"]),
        ("integrity", ["EINTEGRITY", "THESE PACKAGES DO NOT MATCH"]),
        ("runtime", ["Traceback", "SyntaxError"]),
    ):
        if any(m in text for m in markers):
            return kind
    return "command"


def run(args, folder, expected=None):
    folder.mkdir(exist_ok=True)
    p = subprocess.run(args, cwd=folder, capture_output=True, timeout=55)
    if p.returncode:
        raise ChildProcessError(failure((p.stderr + p.stdout).decode(errors="replace")))
    if expected is not None and p.stdout.strip() != expected.encode():
        raise ChildProcessError("result")


def pip_args(builtin, *req):
    return [sys.executable, "-m", "infinity_pip" if builtin else "pip", "install", "--target", "vendor",
            "--disable-pip-version-check", "--no-input", "--only-binary=:all:", "--retries", "1",
            "--timeout", "15", "--index-url", "https://pypi.org/simple", *req]


def npm_args(dep):
    return ["npm", "install", "--ignore-scripts", "--no-audit", "--no-fund", "--save-exact",
            "--fetch-retries=1", "--fetch-timeout=15000", "--registry=https://registry.npmjs.org", dep]


def install_py(project, version):
    req = ["packaging==" + version]
    if project == "a":
        req.extend(["python-dateutil==2.9.0.post0", "six==1.17.0"])
    run(pip_args(os.getenv("INFINITY_PIP") == "1", *req), Path(project))


def python_use(project, version):
    code = """import sys, pathlib
root = pathlib.Path('vendor').resolve()
sys.path.insert(0, str(root))
import packaging
from packaging.version import Version
assert root in pathlib.Path(packaging.__file__).resolve().parents
assert Version('1.10') > Version('1.9')
print(packaging.__version__)"""
    if project == "a":
        code += """
import dateutil, six
from dateutil.parser import isoparse
for module in (dateutil, six):
    assert root in pathlib.Path(module.__file__).resolve().parents
assert isoparse('2026-01-01T08:00:00+08:00').timestamp() == 1767225600
print(dateutil.__version__, six.__version__)"""
        version += "\n2.9.0.post0 1.17.0"
    run([sys.executable, "-c", code], Path(project), version)


def install_js(project, requirement):
    folder = Path(project)
    folder.mkdir(exist_ok=True)
    manifest = folder / "package.json"
    if not manifest.exists():
        manifest.write_text('{"name":"sample","private":true,"version":"1.0.0"}')
    run(npm_args(requirement), folder)


def node_use(project, version):
    entry = json.loads((Path(project) / "package-lock.json").read_text())["packages"]["node_modules/semver"]
    if not entry["integrity"].startswith("sha512-") or entry["version"] != version:
        raise ChildProcessError("integrity")
    run(["node", "-e", """
const semver = require('./node_modules/semver');
if (!semver.satisfies('1.10.0','^1.9.0') || semver.satisfies('2.0.0','^1.9.0')) process.exit(1)
console.log(require('./node_modules/semver/package.json').version)
"""], Path(project), version)


def markdown():
    folder = Path("md")
    folder.mkdir(exist_ok=True)
    (folder / "requirements.txt").write_text(
        "Markdown==3.8.2 --hash=sha256:5c83764dbd4e00bdd94d85a19b8d55ccca20fe35b2e678a1422b380324dd5f24\n")
    run(pip_args(os.getenv("INFINITY_PIP") == "1", "--require-hashes", "-r", "requirements.txt"), folder)
    run([sys.executable, "-c", r"""
import sys, pathlib
sys.path.insert(0, 'vendor')
import markdown
assert pathlib.Path('vendor').resolve() in pathlib.Path(markdown.__file__).resolve().parents
md = "| 名称 | 数值 |\n| --- | --- |\n| A | 1 |\n| B | 2 |"
html = markdown.markdown(md, extensions=["tables"])
assert "<table>" in html and "<th>名称</th>" in html and "<td>2</td>" in html
print(markdown.__version__)
"""], folder, "3.8.2")


def csv_parse():
    folder = Path("csv")
    install_js("csv", "csv-parse@6.1.0")
    lock = json.loads((folder / "package-lock.json").read_text())
    entry = lock["packages"]["node_modules/csv-parse"]
    digest = "sha512-CEE+jwpgLn+MmtCpVcPtiCZpVtB6Z2OKPTr34pycYYoL7sxdOkXDdQ4lRiw6ioC0q6BLqhc6cKweCVvral8yhw=="
    if entry["version"] != "6.1.0" or entry["integrity"] != digest:
        raise ChildProcessError("integrity")
    run(["node", "-e", r"""
const {parse} = require('csv-parse/sync');
const input = 'name,note\nAlice,"hello, world"\nBob,"line1\nline2"';
const rows = parse(input, {columns: true, skip_empty_lines: true});
console.log(JSON.stringify(rows));
"""], folder, '[{"name":"Alice","note":"hello, world"},{"name":"Bob","note":"line1\\nline2"}]')


def addon():
    install_js("extension", "better-sqlite3@11.8.1")
    run(["node", "-e", """const db = require('better-sqlite3')(':memory:');
console.log(db.prepare('SELECT 6*7 AS val').get().val); db.close()"""], Path("extension"), "42")


def wheel():
    folder = Path("wheel")
    run(pip_args(os.getenv("INFINITY_PIP") == "1", "orjson==3.11.3"), folder)
    run([sys.executable, "-c", """import sys
sys.path.insert(0,'vendor')
import orjson, pathlib
assert orjson.__version__ == '3.11.3'
assert pathlib.Path('vendor').resolve() in pathlib.Path(orjson.__file__).resolve().parents
print(orjson.loads(b'{"v":42}')['v'])"""], folder, "42")


def portable():
    run([sys.executable, "-c", """import sqlite3,json
db = sqlite3.connect(':memory:')
value = json.loads('{"n":6}')['n']
print(json.dumps(db.execute('SELECT ?*7', (value,)).fetchone()[0]))"""], Path("fallback"), "42")


def compile_c(memory):
    folder = Path("native")
    folder.mkdir(exist_ok=True)
    (folder / "answer.c").write_text('#include <stdio.h>\nint main(){printf("%d",6*7);return 0;}')
    if memory:
        run(["ccrun", "answer.c"], folder, "42")
    else:
        run(["cc", "answer.c", "-o", "answer"], folder)
        run(["./answer"], folder, "42")


ACTIONS = dict(probe=lambda: {k: bool(shutil.which(k)) for k in ("node", "npm", "cc", "ccrun", "proot")},
               pip_a=lambda: install_py("a", "24.2"), pip_b=lambda: install_py("b", "25.0"),
               py_a=lambda: python_use("a", "24.2"), py_b=lambda: python_use("b", "25.0"),
               npm_a=lambda: install_js("a", "semver@7.7.2"), npm_b=lambda: install_js("b", "semver@7.6.3"),
               js_a=lambda: node_use("a", "7.7.2"), js_b=lambda: node_use("b", "7.6.3"),
               markdown=markdown, csv_parse=csv_parse, wheel=wheel, addon=addon, portable=portable,
               ccrun=lambda: compile_c(True), direct=lambda: compile_c(False))


def action(name):
    if name not in ACTIONS:
        raise ValueError("未授权的样本")
    return ACTIONS[name]


def main(names):
    report = []
    for name in names:
        operation = action(name)
        start = time.monotonic()
        row = {"action": name, "ok": False}
        try:
            row.update(operation() or {})
            row["ok"] = True
        except ChildProcessError as exc:
            row["error"] = exc.args[0]
        except Exception as exc:
            row["error"] = type(exc).__name__
        row["ms"] = round(1000 * (time.monotonic() - start))
        report.append(row)
        Path("report.json").write_text(json.dumps(report))


if __name__ == "__main__":
    main(sys.argv[1:])
