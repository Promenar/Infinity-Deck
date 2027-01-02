"""Android 工具插件入口。脚本在构建时嵌入只读启动器。"""
import os
from pathlib import Path
import shutil
import signal
import subprocess
import sys
import tempfile
import zipfile


def unpack(archive, root, group):
    # 只读取该启动器所需的数据，拒绝覆盖、跨目录写入和归档里的链接。
    for item in archive.infolist():
        if not item.filename.startswith(group + "/"):
            continue
        parts = item.filename.split("/")[1:]
        if any(p in ("", ".", "..") or "\\" in p for p in parts) or item.external_attr >> 28 == 10:
            raise ValueError("工具资源路径无效")
        target = root.joinpath(*parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        with archive.open(item) as src, target.open("xb") as dst:
            shutil.copyfileobj(src, dst)


def c_args(root, tool, args):
    if tool != "ccrun" and len(args) == 1 and args[0] in ("-v", "-version", "--version", "-h", "--help"):
        return args
    lib, include = root / "lib", root / "include"
    flags = ["-B" + str(lib / "tcc"), "-I" + str(include / "aarch64-linux-android"),
             "-I" + str(include), "-L" + str(lib / "tcc"), "-L/system/lib64"]
    if tool == "ccrun":
        cut = args.index("--") if "--" in args else len(args)
        if not cut:
            raise ValueError("用法：ccrun [编译选项] 源码或目标文件 [-- 运行参数]")
        return flags + args[:cut-1] + ["-run", args[cut-1]] + args[cut+1:]
    if not args or any(a in ("-c", "-E", "-r", "-nostdlib", "-shared", "-version", "--version",
                              "-print-search-dirs", "-h", "--help", "-ar") or a.startswith("-run")
                       for a in args):
        return flags + args
    # Android 的启动对象跟随工具资源，显式指定，避免依赖发行包的固定前缀。
    return flags + ["-nostdlib", str(lib / "crtbegin_dynamic.o")] + args + [
        "-ltcc1", "-lc", "-ldl", "-lm", str(lib / "crtend_android.o")]


def terminate(signum, frame):
    # 任务组收到正常终止请求时先退出上下文，释放本次解包的目录。
    raise SystemExit(128 + signum)


def node_paths(env, root, executable):
    # 项目已有模块及显式配置优先，随包模块只补齐未命中的依赖。
    env["NODE_PATH"] = os.pathsep.join(filter(None, [env.get("NODE_PATH"), str(root)]))
    env["INFINITY_ESBUILD"] = str(Path(executable).with_name("libdeckcmd_esbuild.so"))


def main():
    signal.signal(signal.SIGTERM, terminate)
    tool, executable, *args = sys.argv[1:]
    npm = tool in ("npm", "npx")
    env = os.environ.copy()
    env["LD_LIBRARY_PATH"] = env["INFINITY_PLUGIN_developer_LIB"]
    for key in ("PYTHONPATH", "PYTHONHOME"):
        saved = env.pop("DECK_SAVED_" + key, None)
        if saved is not None:
            env[key] = saved
    with tempfile.TemporaryDirectory(prefix="deck-" + tool + "-") as tmp:
        root = Path(tmp)
        resource = Path(env["INFINITY_PLUGIN_developer_DATA"]) / "developer_assets.whl"
        modules = resource.with_name("node_modules.whl")
        if tool != "node":
            with zipfile.ZipFile(resource) as archive:
                unpack(archive, root, "npm" if npm else "sys")
        if (npm or tool == "node") and modules.is_file():
            with zipfile.ZipFile(modules) as archive:
                unpack(archive, root / "bundled" / "node_modules", "node_modules")
            node_paths(env, root / "bundled" / "node_modules", executable)
        if tool == "node":
            argv = args
        elif npm:
            env.setdefault("npm_config_script_shell", "/system/bin/sh")
            env.setdefault("npm_config_prefix", str(Path(env["HOME"]) / ".local"))
            env.setdefault("npm_config_update_notifier", "false")
            argv = [str(root / "bin" / (tool + "-cli.js")), *args]
        else:
            argv = c_args(root, tool, args)
        # 使用调用方的工作目录、标准输入输出和进程组，保留失败退出码。
        status = subprocess.call([executable, *argv], env=env)
        return status if status >= 0 else 128 - status


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, OSError, zipfile.BadZipFile) as exc:
        print("工具启动失败：", exc, file=sys.stderr)
        sys.exit(1)
