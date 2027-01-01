#!/usr/bin/env python3
"""用 ADB 诊断桥顺序比较内置与 Linux 执行环境，向标准输出写入 JSONL。"""

import argparse
import json
import math
import re
import signal
import sys
import time
import uuid

import adb_session_trace as trace


EVENT = "diagnostics.bench"
BRIDGE_CODES = {2: "adb_unavailable", 3: "blocked", 4: "bridge_timeout", 6: "bridge_error"}


class BenchError(Exception):
    def __init__(self, code, state="error"):
        super().__init__(code)
        self.code = code
        self.state = state


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", help="目标 ADB 设备序列号，默认沿用 ANDROID_SERIAL")
    parser.add_argument("--app-id", default="com.promenar.infinity", help="应用 ID，默认 %(default)s")
    parser.add_argument("--modes", nargs="+", choices=("builtin", "linux"),
                        default=["builtin", "linux", "linux", "builtin"], help="按指定顺序逐轮执行，默认 %(default)s")
    parser.add_argument("--suite", choices=("git", "standard"), default="standard", help="基准套件，默认 %(default)s")
    parser.add_argument("--timeout", type=trace.integer(1), default=180, help="单轮超时秒数，默认 %(default)s")
    args = parser.parse_args(argv)
    if not re.fullmatch(r"[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+", args.app_id):
        parser.error("应用 ID 格式无效。")
    return args


def request(args, action, lease, *params):
    try:
        rows, incomplete = trace.adb_records(args, "--bench", action, lease, *params)
    except trace.TraceError as error:
        raise BenchError(BRIDGE_CODES.get(error.code, "bridge_error")) from None
    except OSError:
        raise BenchError("adb_unavailable") from None
    except (ValueError, RecursionError):
        raise BenchError("invalid_response") from None
    if incomplete or len(rows) != 1 or rows[0].get("event") != EVENT:
        raise BenchError("invalid_response")
    row = rows[0]
    if row.get("state") == "error":
        raise BenchError(failure_code(row, lease))
    return row


def failure_code(row, lease):
    code = row.get("code")
    if isinstance(code, str) and re.fullmatch(r"[a-z_]{1,40}", code) and lease not in code:
        return code
    return "invalid_response"


def measurement(result, suite, lease):
    if not isinstance(result, dict):
        raise BenchError("invalid_result")
    for name, value in result.items():
        if (not re.fullmatch(r"[a-zA-Z][a-zA-Z0-9_]{0,47}", name) or lease in name
                or type(value) not in (int, float) or (isinstance(value, float) and not math.isfinite(value))):
            raise BenchError("invalid_result")
    checks = ("gitOk", "sampleOk") if suite == "standard" or "sampleOk" in result else ("gitOk",)
    if "ptyOk" in result:
        checks += ("ptyOk",)
    if result.get("elapsedMs", -1) < 0 or any(result.get(key) not in (0, 1) for key in checks):
        raise BenchError("invalid_result")
    if result["gitOk"] and (result.get("branchOk") != 1 or result.get("occupiedProtected") != 1
                            or result.get("verifiedClones") != (20 if suite == "git" else 1)):
        raise BenchError("invalid_result")
    if suite == "standard" and result["sampleOk"] and result.get("runtimeOk") != 1:
        raise BenchError("invalid_result")
    return all(result[key] == 1 for key in checks)


def run_one(args, lease, identity):
    deadline = time.monotonic() + args.timeout
    run_id = identity["id"]
    # 无法判断启动是否成功时只尝试取消，绝不补发启动。
    active = True
    try:
        row = request(args, "start", lease, run_id, identity["mode"], args.suite)
        while True:
            if time.monotonic() >= deadline:
                raise BenchError("timeout")
            if any(row.get(key) != value for key, value in identity.items()):
                raise BenchError("mismatched_run")
            state = row.get("state")
            if state in ("failed", "cancelled", "done"):
                active = False
                if state != "done":
                    raise BenchError(failure_code(row, lease), state)
                result = row.get("result")
                return result, measurement(result, args.suite, lease)
            if state != "running":
                raise BenchError("invalid_response")
            remaining = deadline - time.monotonic()
            if remaining > 0:
                time.sleep(min(0.5, remaining))
            if time.monotonic() >= deadline:
                raise BenchError("timeout")
            try:
                row = request(args, "status", lease, run_id)
            except BenchError as error:
                # 只有幂等查询可以在同一截止时间内重试。
                if error.code != "bridge_timeout":
                    raise
    finally:
        if active:
            try:
                request(args, "cancel", lease, run_id)
            except BenchError:
                # 保留原始失败的分类，外层仍需释放租约。
                pass


def emit(state, **fields):
    print(json.dumps({"event": EVENT, "state": state, **fields}, separators=(",", ":"), allow_nan=False),
          flush=True)


def main(argv=None):
    args = parse_args(argv)
    lease = uuid.uuid4().hex
    identity = {}
    status = 0
    try:
        if request(args, "arm", lease).get("state") != "armed":
            raise BenchError("invalid_response")
        for mode in args.modes:
            identity = {"id": uuid.uuid4().hex, "mode": mode, "suite": args.suite}
            result, passed = run_one(args, lease, identity)
            emit("done", **identity, result=result)
            if not passed:
                status = 1
    except BenchError as error:
        emit(error.state, **identity, code=error.code)
        status = 1
    except KeyboardInterrupt:
        emit("error", **identity, code="interrupted")
        status = 130
    finally:
        try:
            if request(args, "close", lease).get("state") != "closed":
                raise BenchError("invalid_response")
        except BenchError as error:
            emit("error", action="close", code=error.code)
            status = status or 1
    return status


def interrupt(signum, frame):
    raise KeyboardInterrupt()


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, interrupt)
    sys.exit(main())
