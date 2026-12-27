import contextlib
import importlib.util
import io
import json
from pathlib import Path
import subprocess
from unittest import TestCase, main, mock


SPEC = importlib.util.spec_from_file_location(
    "adb_session_trace", Path(__file__).resolve().parents[2] / "dev" / "adb_session_trace.py"
)
trace = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(trace)


def wrapped(*rows):
    body = "\n".join("    " + json.dumps(row) for row in rows)
    return subprocess.CompletedProcess([], 0, f"PROVIDER 示例\n  Client:\n{body}\n", "")


def page(message, cursor=None, *tools):
    return wrapped(
        {"event": "trace.header", "formatVersion": 2, "sessionId": "chat-fixed"},
        {"event": "trace.turn", "messageId": message, "role": "assistant", "content": message},
        *tools,
        {"event": "trace.end", "turnCount": 1, "nextBeforeMessageId": cursor},
    )


class AdbSessionTraceTest(TestCase):
    def invoke(self, args, *responses):
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(trace.subprocess, "run", side_effect=responses) as runner:
            with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
                code = trace.main(args)
        return code, stdout.getvalue(), stderr.getvalue(), [call.args[0] for call in runner.call_args_list]

    def test_sessions_reads_only_client_rows_and_limits(self):
        response = wrapped(
            {"event": "trace.session", "sessionId": "one"},
            {"event": "trace.session", "sessionId": "two"},
        )
        response.stdout = '{"event":"wrong"}\n' + response.stdout
        code, output, _, commands = self.invoke(["sessions", "--limit", "1", "--serial", "device"], response)
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(output)["sessionId"], "one")
        self.assertEqual(commands[0][:3], ["adb", "-s", "device"])
        self.assertIn("--sessions", commands[0][-1])

    def test_pages_pin_latest_and_join_in_time_order(self):
        result = self.invoke(
            ["timeline", "latest", "--format", "rich-jsonl"], page("new", "new"), page("old")
        )
        code, output, _, commands = result
        self.assertEqual(code, 0)
        rows = [json.loads(line) for line in output.splitlines()]
        self.assertEqual([row.get("messageId") for row in rows[1:-1]], ["old", "new"])
        self.assertEqual(rows[-1]["turnCount"], 2)
        self.assertIn("chat-fixed", commands[1][-1])
        self.assertIn("--before new", commands[1][-1])

    def test_failed_only_preserves_nearby_context_but_filters_other_tools(self):
        fail = {"event": "trace.tool_call", "messageId": "bad", "status": "REJECTED", "toolName": "被拒工具"}
        ok = {"event": "trace.tool_call", "messageId": "bad", "status": "SUCCEEDED", "toolName": "正常工具"}
        records = wrapped(
            {"event": "trace.header", "sessionId": "chat"},
            *[{"event": "trace.turn", "messageId": item} for item in ["skip", "near", "bad"]],
            fail, ok,
            {"event": "trace.turn", "messageId": "after"},
            {"event": "trace.turn", "messageId": "skip2"},
            {"event": "trace.end"},
        )
        code, output, _, _ = self.invoke(["timeline", "chat", "--format", "rich-jsonl", "--failed-only"], records)
        self.assertEqual(code, 0)
        self.assertEqual([json.loads(line).get("messageId") for line in output.splitlines()[1:-1]], ["near", "bad", "bad", "after"])
        self.assertNotIn("正常工具", output)

    def test_theater_intent_source_and_episode_continuation(self):
        rows = [
            {"event": "trace.header", "sessionId": "room"},
            {"event": "trace.turn", "messageId": "player", "storyAuthorKind": "PLAYER",
             "sourceIntent": "观察门口 token=[omitted]"},
            {"event": "theater.host_outcome", "stage": "PLAYER_INTENT_EXPANSION",
             "outcome": "FAILED", "reasonCode": "EMPTY_OUTPUT", "requests": 2},
            {"event": "theater.message_operation", "operation": "CONTINUE_STORY", "status": "FAILED"},
            {"event": "trace.end"},
        ]
        code, output, _, _ = self.invoke(["timeline", "room", "--format", "text"], wrapped(*rows))
        self.assertEqual(code, 0)
        self.assertIn("原始指令  观察门口 token=[omitted]", output)
        self.assertIn("玩家指令扩写 · FAILED · EMPTY_OUTPUT · 2 次请求", output)
        self.assertIn("顺延剧场剧情 · FAILED", output)
        code, output, _, _ = self.invoke(
            ["timeline", "room", "--format", "rich-jsonl", "--failed-only"], wrapped(*rows))
        self.assertEqual(code, 0)
        self.assertEqual([json.loads(line)["event"] for line in output.splitlines()],
                         ["trace.header", "theater.host_outcome", "theater.message_operation", "trace.end"])

    def test_partial_host_settlement_preserves_only_counts_in_text(self):
        partial = {"event": "theater.host_tool_result", "stage": "HOST_SETTLEMENT", "outcome": "ACCEPTED",
                   "toolName": "state_update", "acceptedActions": 2, "droppedActions": 1}
        rows = wrapped(
            {"event": "trace.header", "sessionId": "room"},
            {"event": "theater.host_tool_result", "stage": "HOST_SETTLEMENT", "outcome": "ACCEPTED"},
            partial, {"event": "trace.end"},
        )
        code, output, _, _ = self.invoke(["timeline", "room", "--format", "text", "--failed-only"], rows)
        self.assertEqual(code, 0)
        self.assertIn("幕后结算部分提交 · 已接受 2 项 · 已丢弃 1 项", output)
        self.assertNotIn("state_update", output)
        code, output, _, _ = self.invoke(["timeline", "room", "--format", "rich-jsonl", "--failed-only"], rows)
        self.assertEqual(code, 0)
        self.assertEqual([json.loads(line) for line in output.splitlines()[1:-1]], [partial])

    def test_user_turn_renders_document_counts_in_text(self):
        rows = wrapped(
            {"event": "trace.header", "sessionId": "s1"},
            {"event": "trace.turn", "messageId": "u1", "role": "user", "documentCount": 3, "workspaceOnlyDocumentCount": 2},
            {"event": "trace.turn", "messageId": "u2", "role": "user", "documentCount": 1, "workspaceOnlyDocumentCount": 0},
            {"event": "trace.end"},
        )
        code, output, _, _ = self.invoke(["timeline", "s1", "--format", "text"], rows)
        self.assertEqual(code, 0)
        self.assertIn("附件 3（工作区直存 2）", output)
        self.assertIn("附件 1 · u2", output)

    def test_story_snapshots_are_rendered_with_safe_metadata(self):
        rows = wrapped(
            {"event": "trace.header", "sessionId": "room"},
            {"event": "trace.story_dice", "isSecret": True, "reason": "脱敏事由", "expression": "1d20", "total": 18},
            {"event": "trace.chapter_bookmark", "title": "第一章", "note": "章节备注"},
            {"event": "trace.relation_snapshot", "relations": [{"label": "互信", "attitude": 20}]},
            {"event": "trace.end"},
        )
        code, output, _, _ = self.invoke(["timeline", "room", "--format", "text"], rows)
        self.assertEqual(code, 0)
        for expected in ["暗骰", "脱敏事由", "1d20", "18", "第一章", "章节备注", "互信"]:
            self.assertIn(expected, output)

    def test_call_selects_attempt_and_shell_quotes_identifiers(self):
        code, output, _, commands = self.invoke(
            ["call", "latest", "call;literal", "--attempt", "2", "--format", "rich-jsonl"],
            wrapped({"event": "trace.header"}, {"event": "trace.tool_call", "result": "回执"}, {"event": "trace.end"}),
        )
        self.assertEqual(code, 0)
        self.assertIn("回执", output)
        self.assertIn("--call latest 'call;literal' --format rich-jsonl --attempt 2", commands[0][-1])

    def test_errors_have_distinct_exit_codes(self):
        blocked = wrapped({"event": "diagnostics.blocked", "reason": "adb_bridge_disabled"})
        offline = subprocess.CompletedProcess([], 1, "", "adb: no devices/emulators found")
        timeout = subprocess.TimeoutExpired([], 5)
        self.assertEqual(self.invoke(["sessions"], offline)[0], 2)
        self.assertEqual(self.invoke(["sessions"], blocked)[0], 3)
        self.assertEqual(self.invoke(["sessions"], timeout)[0], 4)
        code, output, err, _ = self.invoke(["timeline", "latest", "--pages", "1"], page("last", "last"))
        self.assertEqual(code, 5)
        self.assertIn("last", output)
        self.assertIn("部分", err)

    def test_incomplete_json_does_not_forward_raw_fragment(self):
        response = page("safe")
        response.stdout = response.stdout.rsplit("\n", 2)[0] + '\n{"event":"fragment"'
        code, output, err, _ = self.invoke(["timeline", "latest", "--format", "rich-jsonl"], response)
        self.assertEqual(code, 5)
        self.assertIn("safe", output)
        self.assertNotIn("fragment", output + err)


    def test_timeout_already_received_records_are_preserved(self):
        response = page("已收到")
        timeout = subprocess.TimeoutExpired([], 5, output=response.stdout.encode())
        code, output, _, _ = self.invoke(["timeline", "latest", "--format", "rich-jsonl"], timeout)
        self.assertEqual(code, 5)
        self.assertIn("已收到", output)

    def test_unicode_line_separator_inside_json_string(self):
        response = wrapped({"event": "trace.session", "sessionId": "session", "title": "甲\u2028乙"})
        response.stdout = response.stdout.replace(r"\u2028", "\u2028")
        code, output, _, _ = self.invoke(["sessions"], response)
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(output)["title"], "甲\u2028乙")


    def test_interrupted_followup_keeps_last_confirmed_cursor(self):
        response = page("older")
        response.stdout = response.stdout.rsplit("\n", 2)[0]
        code, output, _, commands = self.invoke(
            ["timeline", "chat-fixed", "--before", "existing", "--format", "rich-jsonl"],
            page("confirmed", "confirmed"), response,
        )
        self.assertEqual(code, 5)
        self.assertIn("--before existing", commands[0][-1])
        self.assertNotIn("older", output)
        self.assertEqual(json.loads(output.splitlines()[-1])["nextBeforeMessageId"], "confirmed")

    def test_text_format_includes_call_id_for_drilldown(self):
        fail = {
            "event": "trace.tool_call", "messageId": "m1", "callId": "call_ref_42",
            "status": "FAILED", "toolName": "theater_room", "result": '{"code":"INVALID_STATE_VALUE"}',
        }
        code, output, _, _ = self.invoke(["timeline", "chat", "--format", "text"], page("m1", None, fail))
        self.assertEqual(code, 0)
        self.assertIn("工具 theater_room · call_ref_42 · FAILED", output)
        self.assertIn("INVALID_STATE_VALUE", output)

    def test_剧场轮次文本标记作者和私聊且保留原始记录(self):
        turns = [
            {"event": "trace.turn", "role": "assistant", "messageId": "private",
             "storyAuthorKind": "CHARACTER", "isPrivate": True, "content": "私聊正文"},
            {"event": "trace.turn", "role": "assistant", "messageId": "public",
             "storyAuthorKind": "NARRATOR", "content": "公开正文"},
            {"event": "trace.turn", "role": "user", "messageId": "chat"},
        ]
        rendered = "\n".join(trace.text_lines(turns))
        self.assertIn("CHARACTER · 私聊 · private", rendered)
        self.assertIn("NARRATOR · public", rendered)
        self.assertIn("user · chat", rendered)
        self.assertIn("私聊正文", rendered)
        args = ["message", "story", "private", "--format", "rich-jsonl"]
        code, output, _, _ = self.invoke(args, wrapped(
            {"event": "trace.header"}, turns[0], {"event": "trace.end"},
        ))
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(output.splitlines()[1]), turns[0])

    def test_state_operations_preserve_only_status_in_text(self):
        operations = [
            {"event": "theater.message_operation", "operation": name, "status": status}
            for name, status in [
                ("MOVE_STATE_TO_PLAYER", "REJECTED"),
                ("UPDATE_STATE_VISIBILITY", "COMPLETED"),
                ("COMPACT_CHARACTER_CONTEXT", "FAILED"),
            ]
        ]
        render = "\n".join(trace.text_lines(operations))
        self.assertIn("公共字段移入主角状态卡 · REJECTED", render)
        self.assertIn("调整状态字段可见域 · COMPLETED", render)
        self.assertIn("压缩角色视角历史 · FAILED", render)
        self.assertEqual(trace.failed_context(operations), [operations[0], operations[2]])

    def test_manual_state_operations_show_fixed_labels_and_omit_fields(self):
        cases = (
            ("ADD_STATE_FIELD", "新增状态字段", "COMPLETED"),
            ("UPDATE_STATE_FIELD", "编辑状态字段", "REJECTED"),
            ("DELETE_STATE_FIELD", "删除状态字段", "FAILED"),
            ("REORDER_STATE_FIELD", "重排或移动状态字段", "BUSY"),
        )
        operations = [
            {"event": "theater.message_operation", "operation": name, "status": status,
             "content": "隐藏正文", "value": "隐藏值", "label": "隐藏标签", "fieldId": "隐藏标识"}
            for name, _, status in cases
        ]
        rendered = "\n".join(trace.text_lines(operations))
        for _, label, status in cases:
            self.assertIn(f"{label} · {status}", rendered)
        for secret in ("隐藏正文", "隐藏值", "隐藏标签", "隐藏标识"):
            self.assertNotIn(secret, rendered)
        self.assertEqual(trace.failed_context(operations), operations[1:])

    def test_sync_turn_metadata_is_visible_in_failed_timeline_without_extra_fields(self):
        event = {
            "event": "theater.sync_turn", "operation": "SYNC_TURN", "outcome": "FAILED",
            "segmentCount": 3, "publicCount": 1, "privateCount": 2, "narratorCount": 0,
            "hasWorldSettlement": True, "content": "私密正文样本", "audience": "隐藏角色样本",
        }
        success = dict(event, outcome="COMPLETED")
        args = ["timeline", "chat", "--format", "text", "--failed-only"]
        code, output, _, _ = self.invoke(args, page("m1", None, event, success))
        self.assertEqual(code, 0)
        self.assertIn("同步回合 SYNC_TURN · FAILED", output)
        self.assertIn("3 轨（公开 1 · 私聊 2 · 旁白 0）", output)
        self.assertIn("世界结算 是", output)
        for hidden in ("COMPLETED", "私密正文样本", "隐藏角色样本"):
            self.assertNotIn(hidden, output)

    def test_branch_switch_shows_status_and_is_included_in_failed_timeline(self):
        event = {"event": "theater.message_operation", "operation": "SWITCH_BRANCH", "status": "BUSY",
                 "content": "密谈", "audience": "隐藏受众", "targetMessageId": "隐藏节点", "headRevision": 943}
        success = dict(event, status="COMPLETED")
        self.assertEqual(list(trace.text_lines([success])), ["切换剧场分支 · COMPLETED"])
        args = ["timeline", "chat", "--format", "text", "--failed-only"]
        code, output, _, _ = self.invoke(args, page("m1", None, event, success))
        self.assertEqual(code, 0)
        self.assertIn("切换剧场分支 · BUSY", output)
        for hidden in ("COMPLETED", "密谈", "隐藏受众", "隐藏节点", "943"):
            self.assertNotIn(hidden, output)

    def test_retry_event_and_recovery_failure_are_formatted(self):
        rows = [
            {"event": "theater.host_retry", "stage": "NARRATOR", "failureCode": "RATE_LIMIT",
             "attempt": 2, "delayMs": 15_000},
            {"event": "theater.message_operation", "operation": "RETRY_FAILED_TURN", "status": "FAILED"},
        ]
        self.assertEqual(trace.failed_context(rows), rows)
        rendered = "\n".join(trace.text_lines(rows))
        self.assertIn("NARRATOR · RATE_LIMIT · 第 2 次 · 等待 15000 ms", rendered)
        self.assertIn("恢复失败的剧场回合 · FAILED", rendered)

    def test_soul_profile_and_cast_proposal_do_not_corrupt_text_fields_mapping(self):
        rows = [
            {"event": "trace.header", "sessionId": "room-soul", "title": "深海空间站"},
            {
                "event": "trace.actor_soul_profile",
                "participantId": "actor_mori",
                "soulFields": ["appearance", "speech_style", "boundaries"],
            },
            {
                "event": "trace.actor_soul_profile",
                "participantId": "actor_legacy_str",
                "soulFields": "appearance, mannerisms",
            },
            {
                "event": "trace.actor_soul_profile",
                "participantId": "actor_empty",
                "soulFields": [],
            },
            {
                "event": "trace.cast_proposal",
                "id": "prop_1",
                "kind": "create_room_actor",
                "status": "pending",
                "actorName": "Dr-Kael",
                "profileChangeFields": ["personality"],
                "soulFields": ["appearance", "personality"],
            },
            {
                "event": "trace.cast_archive_event",
                "participantId": "actor_kael",
                "actorName": "Dr-Kael",
                "archived": True,
                "updatedBy": "GM",
            },
            {
                "event": "trace.turn",
                "messageId": "m-after-soul",
                "storyAuthorKind": "CHARACTER",
                "createdAt": 1700000000000,
                "content": "灵魂档案之后的剧情正文",
                "reasoning": "内部推理摘要",
            },
            {
                "event": "trace.tool_call",
                "messageId": "m-after-soul",
                "callId": "call_after_soul",
                "toolName": "state_update",
                "status": "SUCCEEDED",
                "arguments": '{"depth":3200}',
                "result": '{"ok":true}',
            },
            {"event": "trace.end", "turnCount": 1},
        ]

        code, output, err, _ = self.invoke(["timeline", "room-soul", "--format", "text"], wrapped(*rows))
        self.assertEqual(code, 0, msg=err)
        self.assertIn("角色灵魂档案 · actor_mori · appearance,speech_style,boundaries", output)
        self.assertIn("角色灵魂档案 · actor_legacy_str · appearance,mannerisms", output)
        self.assertIn("角色灵魂档案 · actor_empty", output)
        self.assertIn("角色变动提案 · prop_1 · create_room_actor · pending · Dr-Kael · 字段 personality,appearance", output)
        self.assertIn("角色分支归档 · actor_kael · Dr-Kael · 退场归档 · 来源 GM", output)
        self.assertIn("  正文  灵魂档案之后的剧情正文", output)
        self.assertIn("  思考  内部推理摘要", output)
        self.assertIn('  入参  {"depth":3200}', output)
        self.assertIn('  回执  {"ok":true}', output)

        code_jsonl, out_jsonl, err_jsonl, _ = self.invoke(
            ["timeline", "room-soul", "--format", "rich-jsonl"], wrapped(*rows)
        )
        self.assertEqual(code_jsonl, 0, msg=err_jsonl)
        parsed = [json.loads(line) for line in out_jsonl.splitlines()]
        self.assertEqual(
            [row["event"] for row in parsed],
            [
                "trace.header",
                "trace.actor_soul_profile",
                "trace.actor_soul_profile",
                "trace.actor_soul_profile",
                "trace.cast_proposal",
                "trace.cast_archive_event",
                "trace.turn",
                "trace.tool_call",
                "trace.end",
            ],
        )


if __name__ == "__main__":
    main()
