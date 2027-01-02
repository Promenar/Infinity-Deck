# 从 nativeLibraryDir 加载改名为 libpyext_<模块名>.so 的标准库原生扩展。
# 打包库目录对 isolatedProcess 可读，因此主进程与隔离进程都无需从数据目录 dlopen。
import importlib.machinery
import importlib.util
import os
import sys

_EXT_DIR = os.environ.get("INFINITY_PYEXT_DIR")


class _PackagedExtensionFinder:
    @classmethod
    def find_spec(cls, name, path=None, target=None):
        if not _EXT_DIR or "." in name:
            return None
        candidate = os.path.join(_EXT_DIR, "libpyext_" + name + ".so")
        if not os.path.exists(candidate):
            return None
        loader = importlib.machinery.ExtensionFileLoader(name, candidate)
        return importlib.util.spec_from_file_location(name, candidate, loader=loader)


if _EXT_DIR:
    sys.meta_path.append(_PackagedExtensionFinder)


def _plugin_extensions():
    # 宿主只传已验签、逐项核对过的 wheel 和安装库路径对。绝不扫描库目录或按导入名拼文件名。
    paths = iter(os.environ.get("INFINITY_PYMOD_FILES", "").split(os.pathsep))
    modules = {}
    for wheel, candidate in zip(paths, paths):
        filename = os.path.basename(candidate)
        if not (wheel in sys.path and wheel.endswith(".whl") and os.path.isabs(wheel)
                and os.path.isabs(candidate) and os.path.realpath(candidate) == candidate
                and filename.startswith("libpymod_") and filename.endswith(".so")):
            continue
        name = filename.removeprefix("libpymod_").removesuffix(".so")
        if "." not in name or not all(part.isidentifier() for part in name.split(".")):
            continue
        parent = os.path.join(wheel, *name.split(".")[:-1])
        modules[(name, parent)] = candidate
    return modules


class _PluginExtensionFinder:
    modules = _plugin_extensions()

    @classmethod
    def find_spec(cls, name, path=None, target=None):
        # 必须来自该插件的父包，宿主、其它插件和用户安装的同名包不能借入扩展。
        for parent in path or ():
            candidate = cls.modules.get((name, parent))
            if candidate and os.path.isfile(candidate) and not os.path.islink(candidate):
                loader = importlib.machinery.ExtensionFileLoader(name, candidate)
                return importlib.util.spec_from_file_location(name, candidate, loader=loader)
        return None


if _PluginExtensionFinder.modules:
    sys.meta_path.append(_PluginExtensionFinder)
