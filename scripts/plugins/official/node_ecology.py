"""为开发插件组装 Android ARM64 esbuild、Node API 与 sharp 官方 WebAssembly 实现。"""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tarfile
import zipfile


ESBUILD = "0.28.2"
SHARP = "0.35.6"
COMMAND = "libdeckcmd_esbuild.so"
MODULES = "node_modules.whl"
WASM = f"lib/sharp-wasm32-{SHARP}.node.wasm"
# npm 安装脚本不参与构建。原生命令、JS 接口和对应的 WASM 胶水代码须严格同版。
PACKAGES = {
    "@esbuild/android-arm64": (ESBUILD, "faf07e1f4ffd327051edaa982cceacff8a15138d4b7cdaa91064a1f0fe6f0943"),
    "esbuild": (ESBUILD, "e045f94c235c7adc50e77ba2a579c7bec41b496b6b47c3a7845f7c1e19959a88"),
    "sharp": (SHARP, "a25cc735c6353da86410bbdbd2d8de88d66f6bf392cb791f2a70c3b784df2022"),
    "@img/sharp-wasm32": (SHARP, "011130ad2328435c4bedb619466518ea5429150b5ae20eed9db8d5a40d65d5d9"),
    "@emnapi/runtime": ("1.11.3", "e6eb8913a08b551436d65f9a5cfbdcc8006f58e6798226d24e695c25679b5e49"),
    "semver": ("7.8.6", "c6584c324e8b1e5d0403c6c16ee2b25dd61567c13f0449a58820350c21cd71bf"),
    "detect-libc": ("2.1.2", "270dec0fc06cff86481da8af2dd8f18dee6b602790b14ef0e1c2c18d7da39427"),
    "@img/colour": ("1.1.0", "6c2df3ac33d4b8647191ad8942a579e6004be00c25846677eab85f04702d85b1"),
    "tslib": ("2.9.1", "8092ae46b512c361b086443cc1b6ae94bfe2587b75034663e4b89d24ba40670a"),
}
NOTICES = {
    "node-go-LICENSE": ("https://raw.githubusercontent.com/golang/go/go1.26.5/LICENSE",
                        "911f8f5782931320f5b8d1160a76365b83aea6447ee6c04fa6d5591467db9dad"),
    "node-go-sys-LICENSE": ("https://raw.githubusercontent.com/golang/sys/c0bba94af5f8/LICENSE",
                            "2d36597f7117c38b006835ae7f537487207d8ec407aa9d9980794b2030cbc067"),
    "node-lgpl-3.0.txt": ("https://www.gnu.org/licenses/lgpl-3.0.txt",
                          "e3a994d82e644b03a792a930f574002658412f62407f5fee083f2555c5f23118"),
    "node-gpl-3.0.txt": ("https://www.gnu.org/licenses/gpl-3.0.txt",
                         "3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986"),
}


def filename(name):
    return f"{name.split('/')[-1]}-{PACKAGES[name][0]}.tgz"


SOURCES = {filename(name): (f"https://registry.npmjs.org/{name}/-/{filename(name)}", sha)
           for name, (_, sha) in PACKAGES.items()} | NOTICES


def check_elf(report):
    loads = re.findall(r"^\s*LOAD\s+(.+)$", report, re.M)
    if not (re.search(r"Type:\s+DYN\b", report) and re.search(r"Machine:\s+AArch64\b", report)
            and "interpreter: /system/bin/linker64]" in report and "(NEEDED)" not in report
            and loads and all(int(row.split()[-1], 0) >= 16384 for row in loads)):
        raise ValueError("esbuild 的架构、解释器、依赖或 16 KiB 对齐不符")


def put(out, name, data):
    out.writestr(zipfile.ZipInfo(name), data, compress_type=zipfile.ZIP_DEFLATED)


def add_module(src, out, name, version):
    seen = set()
    for item in src:
        path = item.name.removeprefix("package/")
        if (not item.isfile() or path == item.name or path in seen or "\\" in path
                or any(part in ("", ".", "..") for part in path.split("/"))):
            raise ValueError("Node 模块路径无效或重复")
        seen.add(path)
        if path.startswith(("bin/", "install/", "src/")) or path == "install.js":
            continue
        if path != "LICENSE" and not path.endswith((".js", ".mjs", ".cjs", ".json", ".md", ".txt")):
            if path.endswith((".ts", ".mts", ".cts", ".html", ".bnf")):
                continue
            if (name, path) != ("@img/sharp-wasm32", WASM):
                raise ValueError("模块包含不支持的文件：" + path)
        with src.extractfile(item) as stream:
            data = stream.read()
        if path == WASM:
            if not data.startswith(b"\x00asm\x01\x00\x00\x00"):
                raise ValueError("sharp WebAssembly 格式不符")
        elif data.startswith(b"\x7fELF") or b"\x00" in data:
            raise ValueError("模块中禁止夹带可执行文件")
        else:
            data.decode("utf-8")
        if name == "esbuild" and path == "lib/main.js":
            # 路径只作用于随包版本，项目中独立安装的版本保持上游选取逻辑。
            start = b"process.env.ESBUILD_BINARY_PATH || ESBUILD_BINARY_PATH;"
            if data.count(start) != 1:
                raise ValueError("esbuild 上游入口已变化")
            data = data.replace(start, b"process.env.ESBUILD_BINARY_PATH || process.env.INFINITY_ESBUILD;")
        if path == "package.json":
            meta = json.loads(data)
            if (meta.get("name"), meta.get("version")) != (name, version):
                raise ValueError("Node 包名或版本不符")
        put(out, f"node_modules/{name}/{path}", data)
    if "package.json" not in seen or not seen.intersection({"LICENSE", "LICENSE.txt", "LICENSE.md"}):
        raise ValueError("Node 模块缺少包说明或许可")


def assemble(src, prefix, ndk, work):
    for key, (_, expected) in SOURCES.items():
        path = src / key
        if path.is_symlink() or not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != expected:
            raise ValueError("Node 依赖摘要不符：" + key)
    binary, modules = work / COMMAND, work / MODULES
    reader, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-readelf")
    with zipfile.ZipFile(modules, "x") as out:
        for name, (version, _) in PACKAGES.items():
            with tarfile.open(src / filename(name), "r:gz") as package:
                if name != "@esbuild/android-arm64":
                    add_module(package, out, name, version)
                    continue
                # 原生程序仅交由 Android 安装器部署。npm 包附带的说明和 Go 许可随资源归档。
                entry = package.getmember("package/bin/esbuild")
                if not entry.isfile():
                    raise ValueError("缺少 esbuild 原生命令")
                with package.extractfile(entry) as stream, binary.open("xb") as dest:
                    dest.write(stream.read())
                check_elf(subprocess.check_output([reader, "-Whld", binary], text=True))
                for path in ("README.md", "package.json"):
                    put(out, "notices/@esbuild/android-arm64/" + path, package.extractfile("package/" + path).read())
        for file in NOTICES:
            put(out, "notices/" + file, (src / file).read_bytes())
        put(out, "notices/sources.json", json.dumps(SOURCES, sort_keys=True, indent=2).encode())
        for path in ("esbuild/lib/main.js", "sharp/dist/index.cjs", "@img/sharp-wasm32/" + WASM,
                     "@img/sharp-wasm32/" + WASM[:-4] + "js", "@img/sharp-wasm32/versions.json"):
            out.getinfo("node_modules/" + path)
    return {"lib/arm64-v8a/" + COMMAND: binary, "assets/infinity/" + MODULES: modules}
