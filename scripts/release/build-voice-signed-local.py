#!/usr/bin/env python3
"""在独立的长期发行工作树构建 Infinity Voice 签名 APK，可选构建并校验 macOS DMG。"""

import argparse
import json
import os
import platform
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SIGNING_KEYS = (
    "INFINITY_KEYSTORE_PATH",
    "INFINITY_STORE_PASSWORD",
    "INFINITY_KEY_ALIAS",
    "INFINITY_KEY_PASSWORD",
)
SIGNING_PROPERTIES = dict(zip(SIGNING_KEYS[1:], ("KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")))


def unsigned_env():
    return {key: value for key, value in os.environ.items()
            if key not in (*SIGNING_KEYS, "INFINITY_KEYSTORE_BASE64")}


def git(*args, cwd=ROOT):
    return subprocess.run(
        ["git", *args], cwd=cwd, env=unsigned_env(),
        check=True, capture_output=True, text=True,
    ).stdout.strip()


def common_dir(root):
    return (root / git("rev-parse", "--git-common-dir", cwd=root)).resolve()


def read_properties(path):
    props = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith(("#", "!")) and "=" in line:
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip()
    return props


def signing_env(roots):
    """完整环境变量优先，否则从当前仓库、主仓库的成对签名文件读取。"""
    env = dict(os.environ)
    # CI 还原 keystore 后不再向 Gradle 转发其 Base64 内容。
    env.pop("INFINITY_KEYSTORE_BASE64", None)
    try:
        if any(key in env for key in SIGNING_KEYS):
            if any(not env.get(key, "").strip() for key in SIGNING_KEYS):
                raise ValueError
        else:
            for root in roots:
                secure = root / "secure_env"
                props = secure / "secure.properties"
                keystore = secure / "promenar.keystore"
                if props.is_file() and keystore.is_file():
                    values = read_properties(props)
                    env["INFINITY_KEYSTORE_PATH"] = str(keystore)
                    for key, prop in SIGNING_PROPERTIES.items():
                        env[key] = values[prop]
                    break
            if any(not env.get(key, "").strip() for key in SIGNING_KEYS):
                raise ValueError
        # 相对路径按脚本调用位置解释，随后切换到发行工作树。
        keystore = Path(env["INFINITY_KEYSTORE_PATH"]).expanduser().resolve()
        if not keystore.is_file():
            raise ValueError
        env["INFINITY_KEYSTORE_PATH"] = str(keystore)
    except (OSError, KeyError, ValueError, RuntimeError):
        # 凭据文件内容、路径与异常对象均不能被回显。
        raise SystemExit("签名配置缺失或无效，请检查完整 INFINITY_* 签名变量或 secure_env 文件。") from None
    return env


def prepare_worktree(worktree, sha, main_root):
    if not worktree.exists():
        git("worktree", "add", "--detach", str(worktree), sha)
    else:
        if (Path(git("rev-parse", "--show-toplevel", cwd=worktree)).resolve() != worktree
                or common_dir(worktree) != common_dir(ROOT)):
            raise SystemExit("发行路径必须是当前仓库的独立工作树。")
        if git("rev-parse", "--abbrev-ref", "HEAD", cwd=worktree) != "HEAD":
            raise SystemExit("发行工作树正在使用分支，拒绝切换。")
        if git("status", "--porcelain", "--untracked-files=all", cwd=worktree):
            raise SystemExit("发行工作树含未提交的文件，拒绝切换。")
        if git("rev-parse", "HEAD", cwd=worktree) != sha:
            git("checkout", "--detach", "--quiet", sha, cwd=worktree)

    local_props = worktree / "native-ui/local.properties"
    if not local_props.exists():
        for root in (ROOT, main_root):
            source = root / "native-ui/local.properties"
            if source.is_file():
                shutil.copyfile(source, local_props)
                break


def build_android(cmd, native, env):
    # 仅将凭据注入此进程，禁止签名构建的标准输出与错误输出进入终端或脚本日志。
    print("正在构建 Voice 签名 APK（签名构建输出已屏蔽）", flush=True)
    result = subprocess.run(
        [*cmd, ":voice-android:assembleRelease"], cwd=native, env=env,
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )
    if result.returncode:
        raise SystemExit(f"Voice 签名 APK 构建失败，退出码 {result.returncode}。")


def verify_apk(worktree, apk, package):
    result = subprocess.run(
        [sys.executable, str(ROOT / "scripts/verify-voice-apk.py"), str(apk),
         "--expected-package", package, "--json"],
        cwd=worktree, env=unsigned_env(), capture_output=True, text=True,
    )
    report = json.loads(result.stdout)
    if result.returncode or not report["ok"]:
        for problem in report["problems"]:
            print(problem, file=sys.stderr)
        raise SystemExit("Voice APK 静态检查未通过。")
    return report


def verify_dmg(dmg, app_name):
    # 检查实际 DMG 内交付的 .app，挂载独立临时只读卷，失败时也卸载。
    with tempfile.TemporaryDirectory(prefix="infinity-voice-dmg-") as mount:
        subprocess.run(
            ["hdiutil", "attach", str(dmg), "-readonly", "-nobrowse", "-mountpoint", mount],
            env=unsigned_env(), check=True,
        )
        try:
            app = Path(mount) / f"{app_name}.app"
            if not app.is_dir():
                raise SystemExit("DMG 缺少预期的 Voice 应用。")
            subprocess.run(
                ["codesign", "--verify", "--deep", "--strict", str(app)],
                env=unsigned_env(), check=True,
            )
        finally:
            subprocess.run(["hdiutil", "detach", mount], env=unsigned_env(), check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sha", default="HEAD", help="要构建的提交，默认 HEAD")
    location = parser.add_mutually_exclusive_group()
    location.add_argument("--worktree", type=Path, help="长期发行工作树，默认主仓库同级 InfinityVoice-release")
    location.add_argument("--in-place", action="store_true", help="直接构建当前工作树，要求 --sha 对应当前 HEAD")
    parser.add_argument("--llama-source-dir", type=Path, help="复用已解压的 llama.cpp 源码")
    parser.add_argument("--desktop", action="store_true", help="在 Apple Silicon macOS 上同时构建 DMG 并验签")
    args = parser.parse_args()

    if args.desktop and (sys.platform != "darwin" or platform.machine() != "arm64"):
        parser.error("--desktop 需要 Apple Silicon macOS")
    llama_source = args.llama_source_dir.resolve() if args.llama_source_dir else None
    if llama_source and not (llama_source / "CMakeLists.txt").is_file():
        parser.error("--llama-source-dir 必须包含 llama.cpp 的 CMakeLists.txt")

    sha = git("rev-parse", "--verify", "--end-of-options", f"{args.sha}^{{commit}}")
    main_root = common_dir(ROOT).parent
    if args.in_place:
        if git("rev-parse", "HEAD") != sha:
            parser.error("--in-place 要求目标提交等于当前 HEAD")
        worktree = ROOT
        if git("status", "--porcelain", "--untracked-files=no"):
            print("当前工作树包含未提交的已跟踪改动，本次将一并构建。")
    else:
        worktree = (args.worktree or main_root.parent / "InfinityVoice-release").resolve()
        if worktree in (ROOT, main_root):
            parser.error("发行工作树必须独立于当前工作树和主仓库")
        prepare_worktree(worktree, sha, main_root)

    native = worktree / "native-ui"
    brand = read_properties(native / "voice-brand.properties")
    version = brand["voice.versionName"]
    version_code = int(brand["voice.versionCode"])
    package = brand["voice.applicationId"]
    if not version or version_code <= 0 or not package:
        raise SystemExit("Voice 品牌或版本配置非法。")
    cmd = ["./gradlew", "--console=plain"]
    # 复用已有用户级守护进程参数；没有覆盖时使用仓库自己的 gradle.properties。
    if llama_source:
        cmd.append(f"-Pinfinity.llamaSourceDir={llama_source}")
    print(f"构建 {sha[:8]} · Infinity Voice {version} ({version_code}) · {worktree}", flush=True)
    build_android(cmd, native, signing_env((ROOT, main_root)))
    apk = native / "voice-android/build/outputs/apk/release/voice-android-release.apk"
    report = verify_apk(worktree, apk, package)
    print(f"APK：{apk}")
    print(f"版本：{version} · versionCode：{version_code}")
    print(f"体积：{report['size_mib']:.3f} MiB · SHA-256：{report['sha256']}")

    if args.desktop:
        subprocess.run(
            [*cmd, ":voice-desktop:packageDmg", "-Pcompose.desktop.packaging.checkJdkVendor=false"],
            cwd=native, env=unsigned_env(), check=True,
        )
        display_name = brand["voice.displayName"]
        desktop_version = brand["voice.desktopPackageVersion"]
        dmg = native / "voice-desktop/build/compose/binaries/main/dmg" / f"{display_name}-{desktop_version}.dmg"
        verify_dmg(dmg, display_name)
        print(f"DMG：{dmg}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, subprocess.CalledProcessError, KeyError, ValueError) as error:
        # 子进程命令行、环境、异常正文都不进入签名脚本输出。
        print(f"Voice 出包失败（{type(error).__name__}），请检查构建与验收环境。", file=sys.stderr)
        raise SystemExit(1) from None
