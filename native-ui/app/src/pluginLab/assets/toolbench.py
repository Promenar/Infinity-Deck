"""两端共用的固定开发工具回归。回执中不包含用户输入、路径或程序输出。"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import time

import bench


def run(*args):
    result = subprocess.run(args, capture_output=True, timeout=25, text=True)
    if result.returncode:
        raise ChildProcessError(result.returncode)
    return result.stdout.strip()


def node_child():
    Path("child.cjs").write_text("console.log(process.argv.slice(2).map(Number).reduce((a,b)=>a+b,0))")
    Path("parent.mjs").write_text("""
        import {execFileSync} from 'node:child_process';
        import {readFile} from 'node:fs/promises';
        const args = JSON.parse(await readFile('values.json','utf8'));
        process.stdout.write(execFileSync(process.execPath,['child.cjs', ...args]));
    """)
    Path("values.json").write_text(json.dumps([str(i) for i in range(1, 101)]))
    return run("node", "parent.mjs") == "5050"


def npm_local():
    dep = Path("local-dep")
    dep.mkdir()
    (dep / "package.json").write_text(json.dumps({"name": "local-dep", "version": "1.0.0"}))
    (dep / "index.js").write_text("module.exports = (xs) => xs.reduce((total,x)=>total+x*x,0)")
    Path("package.json").write_text(json.dumps({
        "name": "local-app", "version": "1.0.0", "dependencies": {"local-dep": "file:./local-dep"},
        "scripts": {"test": "node test.cjs"},
    }))
    Path("test.cjs").write_text("console.log(require('local-dep')([3,4,5]))")
    run("npm", "install", "--offline", "--ignore-scripts", "--no-audit", "--no-fund")
    return (Path("package-lock.json").is_file() and Path("node_modules/local-dep/index.js").is_file()
            and run("npm", "--offline", "--silent", "test") == "50")


def elf(path, types):
    with open(path, "rb") as f:
        header = f.read(20)
    return (header[:6] == b"\x7fELF\x02\x01" and int.from_bytes(header[16:18], "little") in types
            and int.from_bytes(header[18:20], "little") == 183)


def c_objects():
    Path("calc.h").write_text("int total(int n);\n")
    Path("calc.c").write_text('#include "calc.h"\nint total(int n){return n*(n+1)/2;}\n')
    Path("use.c").write_text('''#include "calc.h"
#include <stdio.h>
#include <stdlib.h>
int main(int argc,char **argv){
    if(argc!=2) return 2;
    printf("%d",total(atoi(argv[1])));
    return 0;
}
''')
    for name in ("calc", "use"):
        run("cc", "-c", name + ".c", "-o", name + ".o")
        if not elf(name + ".o", {1}):
            return False
    run("cc", "calc.o", "use.o", "-o", "native")
    if not elf("native", {2, 3}):
        return False
    if shutil.which("ccrun"):
        return run("ccrun", "calc.o", "use.o", "--", "100") == "5050"
    return run("./native", "100") == "5050"


def c_source():
    Path("sample.c").write_text('#include <stdio.h>\nint main(){printf("%d",6*7);return 0;}')
    if shutil.which("ccrun"):
        return run("cc", "-run", "sample.c") == "42"
    run("cc", "sample.c", "-o", "sample")
    return run("./sample") == "42"


def invalid():
    Path("valid.c").write_text("int square(int a){return a*a;}")
    valid = subprocess.run(["cc", "-c", "valid.c", "-o", "valid.o"], capture_output=True, timeout=25)
    if valid.returncode or not elf("valid.o", {1}):
        return False
    Path("invalid.c").write_text("int main( {")
    p = subprocess.run(["cc", "-c", "invalid.c", "-o", "invalid.o"], capture_output=True, timeout=20)
    return (p.returncode == 1 and b"invalid.c" in p.stderr and b"error" in p.stderr.lower()
            and not Path("invalid.o").exists())


def main():
    data = {"prootOnPath": bool(shutil.which("proot")), "machine": os.uname().machine,
            "runner": "ccrun" if shutil.which("ccrun") else "direct"}
    for name in ("node", "npm"):
        if shutil.which(name):
            try:
                version = run(name, "--version")
            except (OSError, subprocess.SubprocessError, ChildProcessError) as exc:
                data[name + "ProbeError"] = type(exc).__name__
                continue
            if version.lstrip("v").replace(".", "").isdigit():
                data[name + "Version"] = version
    checks = dict(nodeChild=node_child, npmTest=bench.web, npmLocal=npm_local,
                  ccDirect=lambda: bench.build() == "5050", cSource=c_source, cObjects=c_objects, badInput=invalid)
    for name, fn in checks.items():
        start = time.perf_counter()
        try:
            item = {"ok": bool(fn())}
        except Exception as exc:
            item = {"ok": False, "error": type(exc).__name__}
            if isinstance(exc, ChildProcessError):
                item["code"] = exc.args[0]
            if isinstance(exc, OSError) and exc.errno:
                item["errno"] = exc.errno
        item["ms"] = round((time.perf_counter() - start) * 1000, 2)
        if name == "ccDirect":
            data["linkedElf"] = Path("sum").is_file() and elf("sum", {2, 3})
        data[name] = item
        Path("report.json").write_text(json.dumps(data))
    data["allChecksPassed"] = all(data[name]["ok"] for name in checks)
    Path("report.json").write_text(json.dumps(data))


if __name__ == "__main__":
    main()
