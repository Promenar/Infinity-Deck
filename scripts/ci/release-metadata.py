#!/usr/bin/env python3
"""从 Android 源码、精选发布说明与 CHANGELOG 读取发行元数据。

版本名与版本号以 native-ui/app/build.gradle.kts 为准，标签固定为 v<versionName>；
发布说明优先读取 docs/release-notes/v<versionName>.md（并校验公开文案规范），
若不存在则回退读取 CHANGELOG.md 中 `## [<versionName>]` 小节的正文。
无后缀与 `-beta` 后缀按正式发行公开并设为 Latest；其它后缀（如 `-alpha`、`-rc.1`）标为 prerelease。
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VERSION_NAME_PATTERN = re.compile(r'^\s*versionName\s*=\s*"([^"\n]+)"\s*$', re.MULTILINE)
VERSION_CODE_PATTERN = re.compile(r"^\s*versionCode\s*=\s*(\d+)\s*$", re.MULTILINE)
SEMVER_NAME = re.compile(r"\d+\.\d+\.\d+(?:-[0-9A-Za-z.]+)?")
LATEST_SUFFIXES = ("", "beta")

MAX_RELEASE_NOTES_CHARS = 700
SOURCE_PATH_PATTERN = re.compile(
    r"(?:native-ui/|scripts/|website/|\b[A-Za-z0-9_/-]+\.(?:kt|kts|ts|tsx|py|xml|java|cpp|gradle)\b)"
)
FORBIDDEN_TERMS = (
    "熏黑玻璃",
    "黑曜石",
    "光轨胶囊",
    "暗室光学",
    "方案 C",
    "工程甲板",
    "逐条审批",
    "RenderEffect",
    "graphicsLayer",
    "LocalFrostedChromeMaterial",
    "史诗级",
    "革命性",
    "颠覆性",
    "全站治理",
    "彻底重构",
    "全面重构",
    "零延迟闭环",
    "震撼",
)
ALLOWED_HEADINGS = {"### 新功能", "### 体验优化", "### 问题修复", "### 升级说明"}


def read_version(build_file: Path) -> tuple[str, int]:
    source = build_file.read_text(encoding="utf-8")
    names = VERSION_NAME_PATTERN.findall(source)
    codes = VERSION_CODE_PATTERN.findall(source)
    if len(names) != 1 or len(codes) != 1:
        raise SystemExit(f"{build_file} 必须恰好声明一个 versionName 与一个 versionCode")
    if not SEMVER_NAME.fullmatch(names[0]):
        raise SystemExit(f"versionName {names[0]!r} 不符合 主.次.补丁[-后缀]")
    return names[0], int(codes[0])


def is_latest_release(version_name: str) -> bool:
    suffix = version_name.partition("-")[2]
    return suffix in LATEST_SUFFIXES


def changelog_section(changelog: str, version_name: str) -> str:
    heading = re.compile(rf"^## \[{re.escape(version_name)}\](?:\s+-\s+\d{{4}}-\d{{2}}-\d{{2}})?\s*$", re.MULTILINE)
    matches = list(heading.finditer(changelog))
    if len(matches) != 1:
        raise SystemExit(f"CHANGELOG 必须恰好有一个 ## [{version_name}] 小节，实际 {len(matches)} 个")
    start = matches[0].end()
    following = re.compile(r"^## ", re.MULTILINE).search(changelog, start)
    body = changelog[start:following.start() if following else len(changelog)].strip()
    if not body:
        raise SystemExit(f"CHANGELOG 的 ## [{version_name}] 小节为空")
    return body + "\n"


def lint_release_notes(notes: str) -> list[str]:
    """按 docs/release-notes-style.md 校验面向用户的 GitHub Release 正文。"""
    errors: list[str] = []
    stripped = notes.strip()
    if not stripped:
        return ["发布说明为空"]

    compact_len = len(re.sub(r"\s+", "", stripped))
    if compact_len > MAX_RELEASE_NOTES_CHARS:
        errors.append(
            f"发布说明偏长（{compact_len} 字符，上限 {MAX_RELEASE_NOTES_CHARS} 字符），请精简为用户可感知的要点"
        )

    for match in SOURCE_PATH_PATTERN.finditer(stripped):
        errors.append(f"不得包含源码文件名或仓库路径：{match.group(0)}")
        break

    for term in FORBIDDEN_TERMS:
        if term in stripped:
            errors.append(f"包含禁止面向用户使用的内部术语或夸大表述：{term}")

    lines = stripped.splitlines()
    for index, line in enumerate(lines):
        if line.startswith("#"):
            if line.strip() not in ALLOWED_HEADINGS:
                errors.append(f"使用了未约定的标题 {line.strip()!r}（允许：{', '.join(sorted(ALLOWED_HEADINGS))}）")
            else:
                next_non_empty = next((l.strip() for l in lines[index + 1 :] if l.strip()), "")
                if not next_non_empty or next_non_empty.startswith("#"):
                    errors.append(f"分段 {line.strip()!r} 下没有正文条目，请删除空分段")

    if not any(line.lstrip().startswith("- ") for line in lines):
        errors.append("发布说明至少应包含一条以 `- ` 开头的清晰要点")

    return errors


def resolve_release_notes(
    changelog_text: str,
    version_name: str,
    release_notes_dir: Path | None,
    check_style: bool,
) -> tuple[str, str]:
    # 始终核验 CHANGELOG.md 包含当前版本的完整工程记录（fail-closed）
    fallback_notes = changelog_section(changelog_text, version_name)
    curated_file = release_notes_dir / f"v{version_name}.md" if release_notes_dir else None
    if curated_file and curated_file.is_file():
        curated_body = curated_file.read_text(encoding="utf-8").strip()
        if not curated_body:
            raise SystemExit(f"精选发布说明 {curated_file} 为空")
        violations = lint_release_notes(curated_body)
        if violations:
            joined = "\n".join(f"  - {item}" for item in violations)
            raise SystemExit(f"精选发布说明 {curated_file} 未通过文案规范校验：\n{joined}")
        return curated_body + "\n", f"curated:{curated_file.name}"

    if check_style:
        violations = lint_release_notes(fallback_notes)
        if violations:
            joined = "\n".join(f"  - {item}" for item in violations)
            raise SystemExit(
                f"未找到精选发布说明 docs/release-notes/v{version_name}.md，"
                f"且 CHANGELOG 的 ## [{version_name}] 未通过公开文案规范校验（请按 docs/release-notes-style.md 编写精选发布说明）：\n{joined}"
            )
    return fallback_notes, "changelog"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--build-file", type=Path, default=ROOT / "native-ui/app/build.gradle.kts")
    parser.add_argument("--changelog", type=Path, default=ROOT / "CHANGELOG.md")
    parser.add_argument(
        "--release-notes-dir",
        type=Path,
        default=None,
        help="精选发布说明目录（默认与 CHANGELOG 同根下的 docs/release-notes）",
    )
    parser.add_argument("--check-style", action="store_true", help="强制校验最终发布说明符合 docs/release-notes-style.md")
    parser.add_argument("--notes", type=Path, help="把本版发布说明写入该文件")
    parser.add_argument("--github-output", type=Path, help="以 key=value 追加到 GITHUB_OUTPUT")
    args = parser.parse_args(argv)

    release_notes_dir = args.release_notes_dir
    if release_notes_dir is None:
        release_notes_dir = args.changelog.resolve().parent / "docs" / "release-notes"

    version_name, version_code = read_version(args.build_file)
    notes, _source = resolve_release_notes(
        args.changelog.read_text(encoding="utf-8"),
        version_name,
        release_notes_dir,
        check_style=args.check_style,
    )
    if args.notes:
        args.notes.write_text(notes, encoding="utf-8")

    values = {
        "tag": f"v{version_name}",
        "version-name": version_name,
        "version-code": str(version_code),
        "prerelease": "false" if is_latest_release(version_name) else "true",
    }
    lines = "".join(f"{key}={value}\n" for key, value in values.items())
    if args.github_output:
        with args.github_output.open("a", encoding="utf-8") as output:
            output.write(lines)
    sys.stdout.write(lines)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
