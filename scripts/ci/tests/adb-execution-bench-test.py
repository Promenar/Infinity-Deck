import contextlib
import io
import json
from pathlib import Path
import shlex
import subprocess
import sys
from unittest import TestCase, main, mock
from uuid import UUID


with mock.patch.object(sys, "path", [str(Path(__file__).resolve().parents[2] / "dev"), *sys.path]):
    import adb_execution_bench as bench


class AdbExecutionBenchTest(TestCase):
    def setUp(self):
        self.commands = []
        self.requests = []
        self.now = 0
        self.result = {"gitOk": 1, "sampleOk": 1, "elapsedMs": 200, "extra_ms": 0.5, "runtimeOk": 1,
                       "verifiedClones": 1, "branchOk": 1, "occupiedProtected": 1}

    def respond(self, action, row):
        return [row]

    def adb(self, command, **kwargs):
        self.commands.append(command)
        remote = shlex.split(command[-1])
        flag, action, lease, *params = remote[4:]
        self.assertEqual(flag, "--bench")
        self.requests.append((action, lease, *params))
        if action == "start":
            self.identity = dict(zip(("id", "mode", "suite"), params))
        state = {"arm": "armed", "start": "running", "status": "done", "cancel": "cancelled", "close": "closed"}
        row = {"event": "diagnostics.bench", "state": state[action], "lease": lease, "message": "内部详情"}
        if action in ("start", "status", "cancel"):
            row.update(self.identity)
        if action == "status":
            row["result"] = self.result
        rows = self.respond(action, row)
        body = "\n".join(json.dumps(item, ensure_ascii=False) for item in rows)
        return subprocess.CompletedProcess(command, 0, f"  Client:\n{body}\n", "")

    def invoke(self, *args):
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(subprocess, "run", side_effect=self.adb), \
                mock.patch.object(bench.time, "sleep", side_effect=self.advance), \
                mock.patch.object(bench.time, "monotonic", side_effect=lambda: self.now), \
                contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            code = bench.main(list(args))
        self.actions = [req[0] for req in self.requests]
        combined = stdout.getvalue() + stderr.getvalue()
        self.assertNotIn(self.requests[0][1], combined)
        self.assertNotIn("内部详情", combined)
        return code, [json.loads(line) for line in stdout.getvalue().splitlines()]

    def advance(self, seconds):
        self.now += seconds

    def test_standard_abba_uses_one_lease_distinct_runs_and_target(self):
        code, rows = self.invoke("--serial", "target", "--app-id", "com.example.debug")
        self.assertEqual(code, 0)
        self.assertEqual(self.actions, ["arm"] + ["start", "status"] * 4 + ["close"])
        lease = self.requests[0][1]
        self.assertEqual({req[1] for req in self.requests}, {lease})
        self.assertEqual([row["mode"] for row in rows], ["builtin", "linux", "linux", "builtin"])
        self.assertEqual(len({lease, *(row["id"] for row in rows)}), 5)
        for value in [lease, *(row["id"] for row in rows)]:
            self.assertEqual(UUID(hex=value).version, 4)
            self.assertEqual(len(value), 32)
        for index, row in enumerate(rows):
            self.assertEqual(self.requests[1 + 2 * index], ("start", lease, row["id"], row["mode"], "standard"))
            self.assertEqual(self.requests[2 + 2 * index], ("status", lease, row["id"]))
            self.assertEqual(row["state"], "done")
            self.assertEqual(row["result"], self.result)
        for command in self.commands:
            self.assertEqual(command[:3], ["adb", "-s", "target"])
            self.assertIn("com.example.debug/", command[-1])

    def test_success_requires_verified_outputs(self):
        for key in ("ptyOk", "runtimeOk", "verifiedClones", "occupiedProtected", "branchOk"):
            with self.subTest(key=key):
                self.result[key] = 0
                code, _ = self.invoke("--modes", "builtin")
                self.assertNotEqual(code, 0)
                self.result[key] = 1

    def test_git_polls_same_id_without_restarting(self):
        def respond(action, row):
            if action == "status" and len(self.requests) == 3:
                return [{"event": "diagnostics.error", "reason": "busy"}]
            if action == "status" and len(self.requests) == 4:
                row["state"] = "running"
            return [row]
        self.respond = respond
        del self.result["sampleOk"]
        self.result["verifiedClones"] = 20
        code, rows = self.invoke("--suite", "git", "--modes", "linux", "builtin")
        self.assertEqual(code, 0)
        self.assertEqual(self.actions, ["arm", "start", "status", "status", "status", "start", "status", "close"])
        self.assertEqual(len(set(self.requests[2:5])), 1)
        self.assertEqual([(row["suite"], row["mode"]) for row in rows], [("git", "linux"), ("git", "builtin")])

    def test_bad_measurement_persists_and_next_mode_still_runs(self):
        for key in ("gitOk", "sampleOk"):
            with self.subTest(key=key):
                self.requests.clear()
                self.result[key] = 0
                code, rows = self.invoke("--modes", "linux", "builtin")
                self.assertNotEqual(code, 0)
                self.assertEqual([row["result"][key] for row in rows], [0, 0])
                self.result[key] = 1

    def test_timeout_or_interrupt_cancels_then_closes_even_if_cancel_fails(self):
        for failure in ("deadline", "late_done", "interrupt", "lost_start"):
            with self.subTest(failure=failure):
                self.requests.clear()

                def respond(action, row):
                    if action == "start" and failure == "lost_start":
                        raise subprocess.TimeoutExpired(self.commands[-1], 8)
                    if action == "status":
                        if failure == "interrupt":
                            raise KeyboardInterrupt()
                        if failure != "late_done":
                            row["state"] = "running"
                        self.advance(2)
                    if action == "cancel":
                        raise OSError("内部详情")
                    return [row]

                self.respond = respond
                code, _ = self.invoke("--timeout", "1")
                self.assertNotEqual(code, 0)
                self.assertEqual(self.actions[-2:], ["cancel", "close"])
                self.assertEqual(self.actions.count("start"), 1)
                self.assertEqual(self.requests[-2][2], self.requests[1][2])

    def test_untrusted_or_mismatched_replies_fail_closed(self):
        for change in ({"mode": "linux"}, {"id": "stale"}, {"suite": "git"}, {"event": "trace.turn"},
                       {"result": {}}, {"result": {**self.result, "gitOk": True}},
                       {"result": {**self.result, "raw": "内部详情"}}, {"result": {**self.result, "x": float("nan")}},
                       {"result": {**self.result, "bad-key": 1}}, {"state": "error", "code": "内部详情"}):
            with self.subTest(change=change):
                self.requests.clear()
                self.respond = lambda action, row: [{**row, **change} if action == "status" else row]
                code, rows = self.invoke()
                self.assertNotEqual(code, 0)
                self.assertFalse(any(row.get("state") == "done" for row in rows))
                self.assertEqual(self.actions.count("start"), 1)
                self.assertEqual(self.actions[-1], "close")

    def test_bridge_refusal_or_ambiguous_arm_never_starts(self):
        for reply in ([{"event": "diagnostics.blocked"}], [{"event": "diagnostics.error"}], [],
                      [{"event": "diagnostics.bench", "state": "armed"}] * 2):
            with self.subTest(reply=reply):
                self.requests.clear()
                self.respond = lambda action, row: reply if action == "arm" else [row]
                code, _ = self.invoke()
                self.assertNotEqual(code, 0)
                self.assertNotIn("start", self.actions)

    def test_failure_codes_are_archived_and_close_is_checked(self):
        for step in ("status", "close"):
            with self.subTest(step=step):
                self.requests.clear()

                def respond(action, row):
                    if action == step:
                        row.update(state="failed" if step == "status" else "error", code="expired")
                    return [row]

                self.respond = respond
                code, rows = self.invoke("--modes", "builtin")
                self.assertNotEqual(code, 0)
                self.assertEqual(rows[-1]["code"], "expired")
                self.assertNotIn("result", rows[-1])
                self.assertEqual(self.actions[-1], "close")


if __name__ == "__main__":
    main()
