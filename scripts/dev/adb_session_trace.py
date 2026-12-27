#!/usr/bin/env python3
"""通过已开启的 ADB 诊断桥读取脱敏的会话轨迹。"""

import argparse
import datetime
import json
import os
import re
import shlex
import subprocess
import sys


PROVIDER = "com.promenar.infinity.startup.diagnostics.DiagnosticDumpProvider"
FAILED = {"FAILED", "REJECTED", "DENIED", "ERROR", "CANCELLED", "TIMED_OUT"}
MESSAGE_OPERATION_FAILURES = FAILED | {"BUSY"}
SYNC_TURN_FAILURES = FAILED | {"BUSY", "STALE_RUN"}
INTENT_EXPANSION_FAILURES = {"FAILED", "CANCELLED", "STALE_RUN"}


class TraceError(Exception):
    def __init__(self, code, message):
        super().__init__(message)
        self.code = code


def adb_records(args, *options):
    command = ["adb"]
    serial = args.serial or os.environ.get("ANDROID_SERIAL")
    if serial:
        command.extend(["-s", serial])
    # adb shell 会重新经过设备端 shell，逐个引用参数。
    remote = ["dumpsys", "activity", "provider", f"{args.app_id}/{PROVIDER}", *options]
    command.extend(["shell", " ".join(shlex.quote(str(part)) for part in remote)])
    timed_out = False
    try:
        result = subprocess.run(command, capture_output=True, encoding="utf-8", errors="replace", timeout=8)
    except FileNotFoundError:
        raise TraceError(2, "找不到 adb。请将 Android SDK platform-tools 加入 PATH。") from None
    except subprocess.TimeoutExpired as error:
        # 超时时 subprocess 仍可能交回已经接收的客户端记录。
        partial_stdout = error.stdout or ""
        if isinstance(partial_stdout, bytes):
            partial_stdout = partial_stdout.decode("utf-8", errors="replace")
        result = subprocess.CompletedProcess(command, 0, partial_stdout, "")
        timed_out = True
    error = result.stderr.lower()
    if "more than one device" in error:
        raise TraceError(2, "检测到多台设备。请用 --serial 或 ANDROID_SERIAL 指定目标。")
    if result.returncode or error.startswith("adb:"):
        raise TraceError(2, "ADB 连接失败。请用 adb devices 检查设备连接与授权。")
    records = []
    has_client = False
    incomplete = timed_out
    # JSONL 的分隔符是 LF，正文内的 Unicode 行分隔符属于 JSON 字符串。
    for line in result.stdout.split("\n"):
        line = line.strip()
        if line == "Client:":
            has_client = True
            continue
        if not has_client or not line:
            continue
        if not line.startswith("{"):
            if "timeout" in line.lower() or "timed out" in line.lower():
                incomplete = True
            continue
        try:
            row = json.loads(line)
        except json.JSONDecodeError:
            incomplete = True
            break
        if not isinstance(row, dict) or not isinstance(row.get("event"), str):
            incomplete = True
            break
        if row["event"] == "diagnostics.blocked":
            cause = "开发者模式" if row.get("reason") == "developer_mode_disabled" else "ADB 实时调试桥"
            raise TraceError(3, f"应用已阻止导出。请在目标应用启用{cause}。")
        if row["event"] == "diagnostics.error":
            reason = row.get("reason")
            if reason in {"timeout", "busy", "interrupted"}:
                raise TraceError(4, "应用诊断超时或繁忙。")
            descriptions = {
                "startup_unavailable": "应用尚未准备好。请检查应用启动状态。",
                "invalid_arguments": "应用拒绝了诊断参数。请检查应用版本及设备端 --help。",
                "session_or_cursor_not_found": "找不到指定会话或分页游标。",
                "message_not_found": "找不到指定会话中的消息。",
                "call_not_found": "找不到指定会话中的工具调用。",
                "attempt_not_found": "工具调用尝试索引无效。请先查询候选列表。",
            }
            raise TraceError(6, descriptions.get(reason, "应用诊断暂不可用。"))
        records.append(row)
    if timed_out and not records:
        raise TraceError(4, "ADB 等待设备响应超时。")
    if not has_client:
        if "timeout" in result.stdout.lower() or "timed out" in result.stdout.lower():
            raise TraceError(4, "设备端诊断请求超时。")
        raise TraceError(6, "应用诊断 Provider 尚未运行或应用 ID 有误。")
    return records, incomplete


def trace_page(rows):
    header = rows[0] if rows and rows[0]["event"] == "trace.header" else None
    end = rows[-1] if rows and rows[-1]["event"] == "trace.end" else None
    return header, rows[(1 if header else 0):(-1 if end else None)], end


MESSAGE_OPERATIONS = {
    "RETRY_FAILED_TURN": "恢复失败的剧场回合",
    "CONTINUE_STORY": "顺延剧场剧情",
    "SWITCH_BRANCH": "切换剧场分支",
    "MOVE_STATE_TO_PLAYER": "公共字段移入主角状态卡",
    "UPDATE_STATE_VISIBILITY": "调整状态字段可见域",
    "ADD_STATE_FIELD": "新增状态字段",
    "UPDATE_STATE_FIELD": "编辑状态字段",
    "DELETE_STATE_FIELD": "删除状态字段",
    "REORDER_STATE_FIELD": "重排或移动状态字段",
    "COMPACT_CHARACTER_CONTEXT": "压缩角色视角历史",
}


def is_intent_expansion_outcome(row):
    return row["event"] == "theater.host_outcome" and row.get("stage") == "PLAYER_INTENT_EXPANSION"


def is_partial_host_settlement(row):
    return (row["event"] == "theater.host_tool_result" and row.get("stage") == "HOST_SETTLEMENT"
            and row.get("outcome") == "ACCEPTED" and type(row.get("acceptedActions")) is int
            and type(row.get("droppedActions")) is int)


def failed_context(rows):
    failures = [
        row for row in rows if row["event"] == "trace.tool_call"
        and (row.get("status") or row.get("ledgerStatus") or "").upper() in FAILED
    ]
    failure_records = {id(row) for row in failures}
    failed_ids = {row.get("messageId") for row in failures}
    receipt_ids = {row["resultMessageId"] for row in failures if row.get("resultMessageId")}
    turns = [row for row in rows if row["event"] == "trace.turn"]
    neighbors = set(receipt_ids)
    for index, turn in enumerate(turns):
        if turn.get("messageId") in failed_ids or turn.get("isError") is True:
            neighbors.update(item.get("messageId") for item in turns[max(0, index - 1):index + 2])
    return [
        row for row in rows
        if (row["event"] == "trace.turn" and row.get("messageId") in neighbors) or id(row) in failure_records
        or row["event"] == "theater.host_retry"
        or is_partial_host_settlement(row)
        or (row["event"] == "theater.sync_turn" and row.get("outcome") in SYNC_TURN_FAILURES)
        or (is_intent_expansion_outcome(row) and row.get("outcome") in INTENT_EXPANSION_FAILURES)
        or (row["event"] == "theater.message_operation" and row.get("operation") in MESSAGE_OPERATIONS
            and row.get("status") in MESSAGE_OPERATION_FAILURES)
    ]


def timeline(args):
    pages = []
    header = None
    cursor = args.before
    session = args.session_id
    seen = {cursor} if cursor else set()
    partial = False
    warning = None
    while args.pages is None or len(pages) < args.pages:
        options = ["--trace", session, "--limit", args.limit]
        if cursor:
            options.extend(["--before", cursor])
        if args.format != "jsonl":
            options.extend(["--format", "rich-jsonl"])
        if args.include:
            options.extend(["--include", args.include])
        try:
            rows, incomplete = adb_records(args, *options)
        except TraceError as error:
            if not pages:
                raise
            warning = str(error)
            partial = True
            break
        page_header, body, page_end = trace_page(rows)
        if not page_header or not page_header.get("sessionId"):
            partial = True
            break
        if header and page_header["sessionId"] != session:
            partial = True
            break
        if header is None:
            header = page_header
            session = header["sessionId"]
        if not page_end:
            partial = True
            # 第一页仍可提供已收到的完整行，有确认页时保留其游标供重新读取。
            if not pages:
                pages.append(body)
            break
        pages.append(body)
        partial |= incomplete or bool(page_end.get("truncatedReason"))
        partial |= any(row.get("truncatedReason") for row in body)
        next_cursor = page_end.get("nextBeforeMessageId")
        if not next_cursor:
            cursor = None
            break
        if next_cursor in seen:
            partial = True
            break
        cursor = next_cursor
        seen.add(cursor)
    else:
        partial |= cursor is not None

    rows = [row for page in reversed(pages) for row in page]
    if args.failed_only:
        rows = failed_context(rows)
    if header:
        end = {
            "event": "trace.end",
            "turnCount": sum(row["event"] == "trace.turn" for row in rows),
            "nextBeforeMessageId": cursor,
        }
        if partial:
            end["truncatedReason"] = "partial_timeline"
        rows = [header, *rows, end]
    return rows, partial, warning


def time_label(value):
    try:
        return datetime.datetime.fromtimestamp(value / 1000, datetime.timezone.utc).isoformat(timespec="milliseconds")
    except (TypeError, ValueError, OverflowError, OSError):
        return "时间未知"


TEXT_FIELDS = {
    "content": "正文",
    "sourceIntent": "原始指令",
    "reasoning": "思考",
    "arguments": "入参",
    "result": "回执",
    "steps": "步骤",
    "errorSummary": "错误",
    "errorCode": "错误码",
    "resultAssociation": "回执关联",
    "truncatedReason": "截断原因",
    "contextFailure": "上下文超限",
}


def _normalize_field_names(value):
    if value is None:
        return []
    if isinstance(value, str):
        return [item.strip() for item in value.split(",") if item.strip()]
    if isinstance(value, dict):
        return [str(key) for key, item in value.items() if item not in (None, "", False)]
    if isinstance(value, (list, tuple)):
        return [str(item) for item in value if item is not None and str(item)]
    return [str(value)]


def text_lines(rows):
    for row in rows:
        event = row["event"]
        if event == "trace.header":
            yield f"会话 {row.get('sessionId', '')} · {row.get('title') or ''}"
        elif event == "trace.turn":
            raw_author = row.get("storyAuthorKind")
            author = "导演指令" if raw_author == "DIRECTOR" else (raw_author or row.get("role"))
            private = " · 私聊" if row.get("isPrivate") is True and raw_author != "DIRECTOR" else ""
            doc_count = row.get("documentCount")
            ws_count = row.get("workspaceOnlyDocumentCount")
            docs = ""
            if isinstance(doc_count, int) and doc_count > 0:
                if isinstance(ws_count, int) and ws_count > 0:
                    docs = f" · 附件 {doc_count}（工作区直存 {ws_count}）"
                else:
                    docs = f" · 附件 {doc_count}"
            yield f"[{time_label(row.get('createdAt'))}] {author}{private}{docs} · {row.get('messageId')}"
        elif event in {"trace.tool_call", "trace.call_candidate"}:
            elapsed = f" · {row['durationMs']} ms" if row.get("durationMs") is not None else ""
            attempt = f" · 尝试 {row['attempt']}" if row.get("attempt") is not None else ""
            call_ref = f" · {row['callId']}" if row.get("toolName") and row.get("callId") else ""
            status = row.get("status") or row.get("ledgerStatus") or "未知"
            yield f"工具 {row.get('toolName') or row.get('callId', '')}{call_ref} · {status}{elapsed}{attempt}"
        elif event == "trace.story_dice":
            marker = "暗骰" if row.get("isSecret") else "公开"
            yield f"判定日志 [{marker}] · {row.get('expression', '')} = {row.get('total', '')}"
            if row.get("reason"):
                yield f"  事由  {row['reason']}"
            if row.get("outcome"):
                yield f"  结论  {row['outcome']}"
        elif event == "trace.chapter_bookmark":
            yield f"章节存档点 · {row.get('title', '')}"
            if row.get("note"):
                yield f"  备注  {row['note']}"
        elif event == "trace.relation_snapshot":
            yield "双向关系快照 · " + json.dumps(row.get("relations", []), ensure_ascii=False)
        elif event == "trace.story_room":
            proposals_flag = "开" if row.get("hostCastProposalsEnabled", True) else "关"
            yield (f"剧场房间 · 模式 {row.get('participationMode') or 'ROLEPLAY'}"
                   f" · 文体 {row.get('narrativeStyle') or 'RPG_DIALOGUE'}"
                   f" · 画室 {row.get('studioSessionId') or '无'}"
                   f" · 活跃场景 {row.get('activeSceneBindingId') or '无'}"
                   f" · 视角 {row.get('activeSceneViewId') or '默认'}"
                   f" · 场景呈现 {row.get('sceneBackdropMode') or '跟随全局'}"
                   f" · 遮罩 {row.get('sceneScrimLevel') or '跟随全局'}"
                   f" · 立绘策略 {row.get('opaquePortraitScenePolicy') or '跟随全局'}"
                   f" · 已绑场景 {row.get('boundSceneCount', 0)}"
                   f" · 场景演员组 {row.get('sceneCastCount', 0)}"
                   f" · 仅主持资料 {row.get('gmOnlyExternalCount', 0)}"
                   f" · 角色提案 {proposals_flag}")
        elif event == "trace.stage_media":
            yield (f"舞台媒体 · {row.get('id', '')} · {row.get('kind', '')} · {row.get('status', '')}"
                   f" · 锚点 {row.get('anchorMessageId', '')} · 已选 {row.get('selected')}"
                   f" · 用途 {row.get('purpose') or 'illustration'}"
                   f" · 换景 {row.get('replaceActiveScene', False)}"
                   f" · {row.get('mediaPath') or '无路径'}")
        elif event == "trace.media_suggestion":
            yield (f"舞台媒体建议 · {row.get('id', '')} · {row.get('kind', '')}"
                   f" · {row.get('title', '')} · 已忽略 {row.get('dismissed')}"
                   f" · 用途 {row.get('purpose') or 'illustration'}")
        elif event == "trace.scene_change_event":
            yield (f"分支切景 · {row.get('anchorMessageId', '')}"
                   f" · 场景 {row.get('sceneBindingId') or '无'}"
                   f" · 视角 {row.get('viewId') or '默认'}"
                   f" · 来源 {row.get('updatedBy') or '初始'}")
        elif event == "trace.actor_soul_profile":
            soul_fields = _normalize_field_names(row.get("soulFields"))
            suffix = f" · {','.join(soul_fields)}" if soul_fields else ""
            yield f"角色灵魂档案 · {row.get('participantId', '')}{suffix}"
        elif event == "trace.cast_proposal":
            proposal_fields = list(dict.fromkeys(
                _normalize_field_names(row.get("profileChangeFields"))
                + _normalize_field_names(row.get("soulFields"))
            ))
            suffix = f" · 字段 {','.join(proposal_fields)}" if proposal_fields else ""
            yield (f"角色变动提案 · {row.get('id', '')} · {row.get('kind', '')} · {row.get('status', '')}"
                   f" · {row.get('actorName', '')}{suffix}")
        elif event == "trace.cast_archive_event":
            action = "退场归档" if row.get("archived") else "恢复活跃"
            yield (f"角色分支归档 · {row.get('participantId', '')} · {row.get('actorName', '')}"
                   f" · {action} · 来源 {row.get('updatedBy', '')}")
        elif event == "trace.end":
            yield f"消息 {row.get('turnCount', 0)} 条 · 游标 {row.get('nextBeforeMessageId') or '无'}"
        elif event == "theater.message_operation" and row.get("operation") in MESSAGE_OPERATIONS:
            yield f"{MESSAGE_OPERATIONS[row['operation']]} · {row.get('status', '未知')}"
            continue
        elif event == "theater.host_retry":
            yield (f"剧场传输重试 · {row.get('stage', '未知')} · {row.get('failureCode', '未知')}"
                   f" · 第 {row.get('attempt', '未知')} 次 · 等待 {row.get('delayMs', '未知')} ms")
            continue
        elif is_partial_host_settlement(row):
            yield f"幕后结算部分提交 · 已接受 {row['acceptedActions']} 项 · 已丢弃 {row['droppedActions']} 项"
            continue
        elif is_intent_expansion_outcome(row):
            yield (f"玩家指令扩写 · {row.get('outcome', '未知')} · {row.get('reasonCode', '未知')}"
                   f" · {row.get('requests', '未知')} 次请求")
            continue
        elif event == "theater.sync_turn":
            settlement = {True: "是", False: "否"}.get(row.get("hasWorldSettlement"), "未知")
            yield (
                f"同步回合 {row.get('operation', '未知')} · {row.get('outcome', '未知')}"
                f" · {row.get('segmentCount', '未知')} 轨"
                f"（公开 {row.get('publicCount', '未知')} · 私聊 {row.get('privateCount', '未知')}"
                f" · 旁白 {row.get('narratorCount', '未知')}）"
                f" · 世界结算 {settlement}"
            )
            continue
        for key, label in TEXT_FIELDS.items():
            value = row.get(key)
            if value is not None:
                rendered = value if isinstance(value, str) else json.dumps(value, ensure_ascii=False)
                yield f"  {label}  {rendered}"


def output_rows(args, rows):
    if getattr(args, "format", None) == "text":
        lines = text_lines(rows)
    else:
        lines = (json.dumps(row, ensure_ascii=False, separators=(",", ":")) for row in rows)
    if not args.output or args.output == "-":
        for line in lines:
            print(line)
        return
    # 诊断正文仅保存到用户指定的新文件，默认只允许当前用户读取。
    fd = os.open(args.output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as stream:
        for line in lines:
            print(line, file=stream)


def integer(lower, upper=None):
    def parse(value):
        number = int(value)
        if number < lower or (upper is not None and number > upper):
            raise argparse.ArgumentTypeError(f"数值须介于 {lower} 和 {upper}" if upper else f"数值至少为 {lower}")
        return number
    return parse


def common_options(parser, **kwargs):
    parser.add_argument("--serial", help="目标 ADB 设备序列号", **kwargs)
    parser.add_argument("--app-id", help="应用 ID，默认 com.promenar.infinity", **kwargs)
    parser.add_argument("--output", help="输出到指定的新文件，默认标准输出", **kwargs)


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    common_options(parser)
    commands = parser.add_subparsers(dest="command", required=True)

    def subcommand(name, help_text):
        command = commands.add_parser(name, help=help_text)
        common_options(command, default=argparse.SUPPRESS)
        return command

    sessions = subcommand("sessions", "列出最近会话")
    sessions.add_argument("--limit", type=integer(1, 50), default=50)
    recent = subcommand("recent", "读取最近或增量诊断事件")
    recent.add_argument("--since", type=integer(0, 2**63 - 1))
    recent.add_argument("--session")
    recent.add_argument("--limit", type=integer(1, 500), default=200)
    history = subcommand("timeline", "按时间顺序输出会话轨迹")
    history.add_argument("session_id")
    history.add_argument("--limit", type=integer(1, 100), default=100)
    history.add_argument("--pages", type=integer(1))
    history.add_argument("--before", help="从已获得的 nextBeforeMessageId 继续向前读取")
    history.add_argument("--format", choices=["text", "rich-jsonl", "jsonl"], default="text")
    history.add_argument("--include", help="以逗号分隔 content,reasoning,arguments,results,steps")
    history.add_argument("--failed-only", action="store_true")
    call = subcommand("call", "查看单个工具调用或同 ID 的候选尝试")
    call.add_argument("session_id")
    call.add_argument("target_id")
    call.add_argument("--attempt", type=integer(1, 2**31 - 1))
    message = subcommand("message", "查看单条消息和关联工具")
    message.add_argument("session_id")
    message.add_argument("target_id")
    for command in (call, message):
        command.add_argument("--format", choices=["text", "rich-jsonl"], default="text")
    args = parser.parse_args(argv)
    args.app_id = args.app_id or "com.promenar.infinity"
    if not re.fullmatch(r"[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+", args.app_id):
        parser.error("应用 ID 格式无效。")
    if getattr(args, "include", None) is not None:
        selections = args.include.split(",")
        allowed = {"content", "reasoning", "arguments", "results", "steps"}
        if args.format == "jsonl" or len(set(selections)) != len(selections) or not set(selections) <= allowed:
            parser.error("--include 需要 text 或 rich-jsonl，且只能使用帮助列出的字段。")
    return args


def main(argv=None):
    args = parse_args(argv)
    warning = None
    try:
        if args.command == "timeline":
            rows, partial, warning = timeline(args)
        elif args.command == "sessions":
            rows, partial = adb_records(args, "--sessions")
            rows = [row for row in rows if row["event"] == "trace.session"][:args.limit]
        elif args.command == "recent":
            options = ["--recent", "--limit", args.limit]
            if args.since is not None:
                options.extend(["--since", args.since])
            if args.session:
                options.extend(["--session", args.session])
            rows, partial = adb_records(args, *options)
        else:
            options = [f"--{args.command}", args.session_id, args.target_id, "--format", "rich-jsonl"]
            if getattr(args, "attempt", None) is not None:
                options.extend(["--attempt", args.attempt])
            rows, partial = adb_records(args, *options)
            header, _, end = trace_page(rows)
            partial |= not header or not end or any(row.get("truncatedReason") for row in rows)
        output_rows(args, rows)
    except TraceError as error:
        print(error, file=sys.stderr)
        return error.code
    except OSError:
        print("无法写出结果。请检查输出路径、写入权限或文件是否已存在。", file=sys.stderr)
        return 6
    if partial:
        detail = f" {warning}" if warning else ""
        print(f"仅获得部分结果。请检查末尾游标、分页上限或截断原因。{detail}", file=sys.stderr)
        return 5
    return 0


if __name__ == "__main__":
    sys.exit(main())
