#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."

python3 scripts/ci/screenshot-baseline.py --check-only \
  --base native-ui/app/src/screenshotTestDebug/reference \
  --overlay native-ui/app/src/screenshotTestDebug/reference-linux-overlay
python3 scripts/model-catalog/update-model-catalog.py \
  --check \
  --input native-ui/shared/src/androidMain/assets/model-catalog/models-dev.normalized.json \
  --manifest native-ui/shared/src/androidMain/assets/model-catalog/manifest.json
python3 scripts/ci/tests/check-text-wrapping-test.py
python3 scripts/ci/check-text-wrapping.py
python3 scripts/ci/tests/check-component-tree-geometry-test.py
python3 scripts/ci/tests/check-design-system-test.py
python3 scripts/ci/check-design-system.py
# 视觉宪法防线：禁止业务层生产代码直接导入或调用裸 androidx.compose.ui.window.Dialog
python3 - <<'PY'
import re
import sys
from pathlib import Path

root = Path(".")
allow_marker = "design-system-check: allow"
common_prefixes = (
    "com/promenar/infinity/ui/common/InfinityConfirmDialog",
    "com/promenar/infinity/ui/common/InfinityDialog",
    "com/promenar/infinity/ui/common/InfinityFullscreenDialog",
    "com/promenar/infinity/ui/common/InfinityBottomSheet",
    "com/promenar/infinity/ui/common/InfinityModalSheet",
)
special_allowlist = {
    "com/promenar/infinity/recording/RecordingDialog.kt",
    "com/promenar/infinity/ui/chat/TouchLock.kt",
    "com/promenar/infinity/ui/chat/components/BackgroundJobLogDialog.kt",
}
bare_import_re = re.compile(r"^\s*import\s+androidx\.compose\.ui\.window\.Dialog\s*(?:as\s+\w+\s*)?$")
bare_call_re = re.compile(r"(?<![A-Za-z0-9_.])Dialog\s*\(")

def package_rel(rel: str) -> str:
    m = re.search(r"/src/[^/]+/(?:kotlin|java)/(.+)$", rel)
    return m.group(1) if m else rel

def is_allowed(pkg_rel: str) -> bool:
    return pkg_rel in special_allowlist or any(pkg_rel.startswith(p) for p in common_prefixes)

def strip_comments_and_strings(text: str):
    in_block = False
    for line_no, raw in enumerate(text.splitlines(), start=1):
        if allow_marker in raw:
            yield line_no, ""
            continue
        out = []
        i, n = 0, len(raw)
        in_str = False
        while i < n:
            ch = raw[i]
            nxt = raw[i + 1] if i + 1 < n else ""
            if in_block:
                if ch == "*" and nxt == "/":
                    in_block = False
                    i += 2
                    continue
                i += 1
                continue
            if in_str:
                if ch == "\\" and i + 1 < n:
                    i += 2
                    continue
                if ch == '"':
                    in_str = False
                i += 1
                continue
            if ch == "/" and nxt == "/":
                break
            if ch == "/" and nxt == "*":
                in_block = True
                i += 2
                continue
            if ch == '"':
                in_str = True
                i += 1
                continue
            out.append(ch)
            i += 1
        yield line_no, "".join(out)

violations = []
for src_root in sorted(root.glob("native-ui/*/src/*")):
    if not src_root.is_dir():
        continue
    if not (src_root.name == "main" or src_root.name.endswith("Main")):
        continue
    for lang in ("kotlin", "java"):
        base = src_root / lang
        if not base.is_dir():
            continue
        for kt in sorted(base.rglob("*.kt")):
            if ".mimosa" in kt.parts or "Preview" in kt.name:
                continue
            rel = kt.relative_to(root).as_posix()
            pkg_rel = package_rel(rel)
            if is_allowed(pkg_rel):
                continue
            text = kt.read_text(encoding="utf-8")
            hit_line = None
            for line_no, code in strip_comments_and_strings(text):
                if bare_import_re.match(code):
                    hit_line = line_no
                    break
                for m in bare_call_re.finditer(code):
                    before = code[: m.start()].rstrip()
                    if not before.endswith("fun"):
                        hit_line = line_no
                        break
                if hit_line is not None:
                    break
            if hit_line is not None:
                violations.append(f"{rel}:{hit_line}")

if violations:
    print("静态契约门禁失败：以下业务层文件直接使用了裸 androidx.compose.ui.window.Dialog：", file=sys.stderr)
    for item in violations:
        print(f"  - {item}", file=sys.stderr)
    print("请迁移至标准弹层原语 InfinityConfirmDialog / InfinityFullscreenDialog / InfinityBottomSheet。", file=sys.stderr)
    sys.exit(1)
print("裸 Dialog 静态防线通过（业务层 0 命中）")
PY
python3 scripts/ci/tests/check-distribution-manifests-test.py
python3 scripts/ci/tests/check-native-page-alignment-test.py
python3 -m unittest scripts.tests.test_verify_release_apk
python3 scripts/ci/tests/screenshot-baseline-test.py
python3 scripts/ci/tests/screenshot-results-test.py
python3 scripts/ci/tests/validate-screenshots-parallel-test.py
python3 scripts/ci/tests/release-workflow-reliability-test.py
python3 scripts/ci/tests/release-notes-style-test.py
python3 -m unittest scripts/ci/tests/adb-session-trace-test.py
python3 -m unittest scripts/ci/tests/adb-execution-bench-test.py
bash scripts/ci/tests/android-device-core-e2e-contract-test.sh
bash scripts/ci/tests/android-minified-blackbox-contract-test.sh
