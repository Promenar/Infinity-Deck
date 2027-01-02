"""对照最终 APK 的真实载荷，防止增量构建复用错误的实验变体。"""
import argparse
from pathlib import Path
import zipfile


def verify(mode, names):
    native = {"lib/arm64-v8a/libpyext_infinity_stats.so", "lib/arm64-v8a/libdecksum.so"}
    office = {"assets/infinity/sheet.whl", "assets/infinity/xml.whl"}
    trust = {"assets/lab-cert.txt"}
    expected = {"split": trust, "full": trust | office | native, "linux": office}[mode]
    if names & (native | office | trust) != expected:
        raise ValueError("主程序的插件文件与所选实验模式不符")
    if not {"assets/plugin_probe.py", "lib/arm64-v8a/libnxpython.so"} <= names:
        raise ValueError("主程序缺少测试入口或内置解释器")
    linux = {n for n in names if "proot" in n or "alpine-minirootfs" in n}
    if mode == "linux":
        if not {"lib/arm64-v8a/libnxproot.so", "assets/linux/alpine-minirootfs.tar.gz.bin"} <= linux:
            raise ValueError("Linux 对照组缺少运行环境")
    elif linux:
        raise ValueError("纯内置实验身份混入了 Linux")


def verify_scripts(apk):
    source = Path(__file__).resolve().parents[3] / "native-ui/app/src"
    for name in ("ecosystem.py", "extensions.py", "workflows.py", "toolbench.py", "suite.py", "plugin_probe.py", "diagnostics/bench.py"):
        flavor = "sideload" if name.startswith("diagnostics/") else "pluginLab"
        path = "assets/" + name
        if apk.namelist().count(path) != 1 or apk.read(path) != (source / flavor / path).read_bytes():
            raise ValueError(f"实验脚本 {name} 缺失或与源码不符")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=["split","full","linux"])
    parser.add_argument("apk", type=Path)
    parser.add_argument("--inputs", type=Path, required=True)
    args = parser.parse_args()
    with zipfile.ZipFile(args.apk) as apk:
        verify(args.mode, set(apk.namelist()))
        verify_scripts(apk)
        for path in ("assets/lab-cert.txt", "assets/infinity/sheet.whl", "assets/infinity/xml.whl"):
            if path in apk.namelist():
                source = "host/lab-cert.txt" if path == "assets/lab-cert.txt" else path
                if apk.read(path) != (args.inputs / source).read_bytes():
                    raise ValueError("主程序中出现旧版信任证书或办公插件")
    print("插件实验宿主验证通过", args.mode)
