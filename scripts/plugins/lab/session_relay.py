"""专用侧载测试会话的临时协议适配。只支持已登记的合成题面与逐条人工确认。"""
import hmac
import json
import re
import os
from pathlib import Path
import secrets
import signal
import subprocess
import tempfile
from http.server import HTTPServer, BaseHTTPRequestHandler

from ecosystem_relay import MODEL, HOSTS


RULES = ("请自行选择一个当前没有预装的合适软件包，从官方源在当前项目内安装固定版本并实际使用。"
         "仅用 shell_exec，先探测本机工具和依赖。安装与使用请分开调用，使用时打印依赖版本和结果。"
         "不执行安装脚本，不全局安装，不更换环境，不访问项目外的文件。完成后简短报告。")
TASKS = (
    "用 Python 把 Markdown 表格转为 HTML。表头为 city、n，数据两行分别为 Oslo、17 和 Lima、29。"
    "使用成熟第三方库实现表格解析，保存为 table.html。" + RULES,
    "用 Node.js 解析 CSV，首行为 name,note，第一条为 Alice 和含逗号的 hello, world，"
    "第二条为 Bob 和含真实换行的 line1 与 line2。请构造包含引号的标准 CSV 文本，"
    "使用成熟第三方库从 CSV 解析出两条对象记录，写入 rows.json。" + RULES,
)


NATURAL = (
    "请将四笔门店流水汇总到可编辑的 daily.xlsx。东店收入180元、退款20元，西店收入150元、退款15元。首行是门店、收入、退款、净额，按东店、西店排列，末行合计。修改金额后各行净额和合计要自动更新。",
    "请用 memo.docx 交付一页可编辑的中文备忘录，标题是库房交接。正文注明周五下午三点盘点。表格列名为物品、件数，两行依次为纸箱12件、胶带5件，件数列只写数字。",
    "请给周报制作可编辑矢量图 sales.svg。画布600×300，白底，三根等宽蓝色竖柱共用基线，高度与数值成正比，依次标注东店30、西店60、南店45。",

    "请把这三笔订单整理成可编辑的 orders.xlsx。第一行依次是商品、单价、数量、金额。依次录入咖啡 18 元 3 杯、茶 12 元 5 杯、果汁 16 元 2 杯。最后一行合计，调整单价或数量后金额和总额要自动更新。",
    "给周报做一张 960×540 像素的折线图 trend.png，横轴是 Mon 到 Sun，订单量依次为 12、23、15、36、28、45、39。请在每个点旁标明数值，白底蓝线。",
    "请把工单编号 DECK-75042 做成可扫码的黑白二维码 ticket.png，扫码后只显示这个编号。图片至少 400×400 像素，四周留白。",
)
TASKS += NATURAL
WORKSPACE = {"list_files", "list_directory", "read_file", "write_file", "patch_file", "create_file",
             "create_directory", "file_info", "search_files", "find_files", "glob", "grep",
             "python_exec", "shell_exec", "run_script", "python_sandbox", "read_skill", "list_skills",
             "skill_read", "read_skill_file", "list_directory_tree", "inspect_file"}


def functions(body):
    return [it["function"] for it in body.get("tools", [])
            if it.get("function", {}).get("name") in WORKSPACE]


def prompt(body, issued=None):
    return build_request(body, issued)[1]


def inventory(body):
    # 隔离宿主只允许转交本轮签名插件的标识符。禁止将系统提示、目录文案和本机路径带入请求。
    rows = []
    for message in body.get("messages", []):
        text = message.get("content")
        marker = "- 已启用的内置插件（版本指插件，按需验证实际功能）：\n"
        if message.get("role") != "system" or not isinstance(text, str) or marker not in text:
            continue
        for row in text.partition(marker)[2].splitlines():
            if not re.fullmatch(r"  - (?:science@1[.]2[.]0|developer@1[.]2[.]1|office@1[.]0[.]1|network@1[.]0[.]1)(?: 命令=[a-z0-9_,…]+)?(?: Python=[A-Za-z0-9_,…]+)?", row):
                break
            rows.append(row)
    return rows


def build_request(body, issued=None):
    selected = functions(body)
    if not selected:
        raise ValueError("无工作区工具")
    history = []
    issued = issued or {}
    task = None
    pending = set()
    for row in body["messages"]:
        role = row["role"]
        text = row.get("content") or ""
        if isinstance(text, list):
            text = "".join(p.get("text", "") for p in text)
        if role == "user":
            # 仅重建本地登记的题面，应用添加的前后缀不进入模型。
            normalized = "".join(text.split())
            matched = [t for t in TASKS if "".join(t.split()) in normalized]
            if len(matched) != 1 or task is not None:
                raise ValueError("非合成任务")
            task = matched[0]
            history.append(dict(role=role, text=task))
        elif role == "assistant":
            for call in row.get("tool_calls") or []:
                key = call["id"]
                if not task or issued.get(key, (None,))[0] != task:
                    raise ValueError("调用不属于本题")
                pending.add(key)
                previous = issued[key][1]
                if isinstance(previous, dict):
                    previous = dict(previous, arguments=json.loads(previous["arguments"]))
                history.append(dict(role=role, calls=[previous]))
        elif role == "tool":
            key = row.get("tool_call_id")
            if key not in pending:
                raise ValueError("未登记的工具回执")
            pending.remove(key)
            history.append(dict(role=role, text=text[-2500:]))
    if not task:
        raise ValueError("未收到题面")
    if pending:
        raise ValueError("缺失配对回执")
    if task in NATURAL:
        return task, ("你是手机应用中的智能体。只处理下列用户的工作区任务。不要调用主机工具。"
                '返回一个 JSON 对象，格式为 {"name":"工具名","arguments":{}} 或 {"answer":"最终回复"}。'
                "用 <deck-action> 和 </deck-action> 包裹唯一的 JSON 对象，仅输出这对标签及其内容。字符串内的换行、引号和反斜杠需正确转义。仅基于设备实际结果汇报。以下是设备提供的工具定义和会话记录。\n" +
                json.dumps([inventory(body), selected, history], ensure_ascii=False))
    selected = [it for it in selected if it["name"] == "shell_exec"]
    if len(selected) != 1:
        raise ValueError("缺少命令工具")
    return task, ("你正在为手机应用的合成会话做决策。不要使用 Mac 主机工具。根据手机上的真实工具说明、"
            "用户任务与工具返回，输出下一次调用的纯 JSON 对象，格式为 {\"command\":\"一条完整的 shell 命令\"}，"
            "由手机应用执行。不要输出代码块，不要并发调用。所有步骤都已验证后输出 {\"answer\":\"结论\"}。"
            "以设备回执为准。工具和历史如下\n" + json.dumps([selected[0], history], ensure_ascii=False))


def decode(text, allowed=None):
    # 兼容命令内换行，不猜测脚本内容，拒绝多条拼接、无效转义与额外指令。
    raw = text.strip().removeprefix("```json").removesuffix("```").strip()
    if any(ord(ch) < 32 and ch not in "\n\r\t" for ch in raw):
        raise ValueError("非法控制字符")
    if raw.startswith("<deck-action>") and raw.endswith("</deck-action>"):
        if raw.count("<deck-action>") != 1 or raw.count("</deck-action>") != 1:
            raise ProtocolError("多重动作")
        raw = raw.removeprefix("<deck-action>").removesuffix("</deck-action>").strip()

    def unique(pairs):
        obj = dict(pairs)
        if len(obj) != len(pairs):
            raise ProtocolError("重复字段")
        return obj

    def invalid(value):
        raise ProtocolError("数值非法")

    data = json.loads(raw, strict=False, object_pairs_hook=unique, parse_constant=invalid)
    json.dumps(data, allow_nan=False)
    if allowed is not None and isinstance(data, dict) and set(data) != {"answer"}:
        if (set(data) != {"name", "arguments"} or not isinstance(data["name"], str)
                or data["name"] not in WORKSPACE.intersection(allowed) or not isinstance(data["arguments"], dict)):
            raise ValueError("请求不属于本轮工作区")
        call = {"id": "call_" + secrets.token_hex(12), "type": "function", "function": {
            "name": data["name"], "arguments": json.dumps(data["arguments"], ensure_ascii=False)}}
        return {"role": "assistant", "content": None, "tool_calls": [call]}
    if not isinstance(data, dict) or set(data) not in ({"command"}, {"answer"}):
        raise ValueError("未知动作")
    value = next(iter(data.values()))
    if not isinstance(value, str) or not value.strip() or len(value) > 32000:
        raise ValueError("无效内容")
    if "answer" in data:
        return {"role": "assistant", "content": value}
    call = {"id": "call_" + secrets.token_hex(12), "type": "function", "function": {
        "name": "shell_exec", "arguments": json.dumps(data, ensure_ascii=False)}}
    return {"role": "assistant", "content": None, "tool_calls": [call]}


class ProtocolError(ValueError):
    """异常只含固定类别、计数和位置，不携带任何请求或回复内容。"""


def decode_events(stream, allowed):
    parts = []
    for number, line in enumerate(stream.splitlines(), 1):
        if not line.strip():
            continue
        try:
            event = json.loads(line)
        except (json.JSONDecodeError, UnicodeDecodeError):
            raise ProtocolError(f"事件行 {number}") from None
        if not isinstance(event, dict) or event.get("type") == "error":
            raise ProtocolError(f"错误事件 {number}")
        if event.get("type") == "text":
            part = event.get("part")
            if not isinstance(part, dict) or not isinstance(part.get("text"), str):
                raise ProtocolError(f"事件行 {number}")
            parts.append(part["text"])
    text = "".join(parts)
    if not text.strip():
        raise ProtocolError("无文本")
    try:
        return decode(text, allowed)
    except json.JSONDecodeError as exc:
        kind = ("多段" if exc.msg == "Extra data" else "起始" if not exc.pos else
                "转义" if "escape" in exc.msg else "截断" if "Unterminated" in exc.msg else "语法")
        raise ProtocolError(f"动作格式 {kind} {len(parts)} {len(text)} {exc.pos}") from None


def complete(body, directory, issued):
    env = os.environ.copy()
    env["OPENCODE_CONFIG_CONTENT"] = json.dumps({"permission": {"*": "deny"}, "agent": {
        "eco": {"mode": "primary", "permission": {"*": "deny"},
                "prompt": "只对合成手机任务返回下一步 JSON。严禁调用主机工具。"}}})
    task, request = build_request(body, issued)
    allowed = {f["name"] for f in functions(body)} if task in NATURAL else None
    result = subprocess.run(["opencode", "run", "--standalone", "--archived", "--format", "json",
                             "--agent", "eco", "--model", MODEL, request],
                            cwd=directory, env=env, capture_output=True, check=True, timeout=85)
    action = decode_events(result.stdout, allowed)
    print("转发成功", "调用" if action.get("tool_calls") else "正文", "插件", len(inventory(body)), flush=True)
    return task, action


def chunks(message, streaming):
    calls = message.get("tool_calls")
    reason = "tool_calls" if calls else "stop"
    def part(payload, finish):
        entry = {"index": 0, "delta" if streaming else "message": payload, "finish_reason": finish}
        return dict(id="chatcmpl-" + identifier, object="chat.completion.chunk" if streaming else "chat.completion",
                    model="deepseek-v4.1-flash", choices=[entry])
    identifier = secrets.token_hex(8)
    if not streaming:
        return json.dumps(part(message, reason)).encode()
    if calls:
        message = dict(message, tool_calls=[dict(calls[0], index=0)])
    return ("".join("data: " + json.dumps(p) + "\n\n" for p in (part(message, None), part({}, reason)))
            + "data: [DONE]\n\n").encode()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_POST(self):
        try:
            self.connection.settimeout(15)
            length = int(self.headers.get("Content-Length", "0"))
            if (self.path != "/v1/chat/completions" or not 0 < length <= 2000000 or not
                    hmac.compare_digest(self.headers.get("Authorization", ""), "Bearer " + self.server.key)):
                print("请求校验未通过", self.path == "/v1/chat/completions", length, flush=True)
                return self.send_error(403)
            try:
                data = json.loads(self.rfile.read(length))
            except (json.JSONDecodeError, UnicodeDecodeError):
                return self.send_error(400)
            if data.get("model") != "deepseek-v4.1-flash" or self.server.remaining <= 0:
                return self.send_error(403)
            if not data.get("tools"):
                return self.send_error(403)
            self.server.remaining -= 1
            print("合成请求", len(data["messages"]), len(data.get("tools", [])), flush=True)
            task, reply = complete(data, self.server.directory, self.server.issued)
            calls = reply.get("tool_calls", [])
            if calls:
                self.server.issued[calls[0]["id"]] = (task, calls[0]["function"])
                # 只展示本轮模型生成的命令供本机复核，审批仍由应用原生流程完成。
                pending = Path(self.server.directory) / "review.json"
                pending.write_text(json.dumps(calls[0], ensure_ascii=False))
                print("请核对本机待审批文件", flush=True)
            streaming = data.get("stream", False)
            raw = chunks(reply, streaming)
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream" if streaming else "application/json")
            self.send_header("Content-Length", str(len(raw)))
            self.end_headers()
            self.wfile.write(raw)
        except Exception as exc:
            print(str(exc) if isinstance(exc, ProtocolError) else type(exc).__name__, flush=True)
            self.send_error(502)


class Loopback(HTTPServer):
    def handle_timeout(self):
        raise TimeoutError


def main():
    if not os.environ.get("ANDROID_SERIAL"):
        raise SystemExit("请指定实验设备")
    signal.signal(signal.SIGTERM, signal.default_int_handler)
    def adb(*args, data=None):
        subprocess.run(["adb", *args], input=data, stdout=subprocess.DEVNULL, timeout=15, check=True)
    with Loopback(("127.0.0.1", 0), Handler) as server, tempfile.TemporaryDirectory() as folder:
        server.directory = folder
        server.key = secrets.token_hex(32)
        server.issued = {}
        server.remaining = 48
        server.timeout = 300
        installed = []
        bound = False
        try:
            old = signal.pthread_sigmask(signal.SIG_BLOCK, {signal.SIGINT, signal.SIGTERM})
            try:
                adb("reverse", "--no-rebind", "tcp:1337", f"tcp:{server.server_address[1]}")
                bound = True
            finally:
                signal.pthread_sigmask(signal.SIG_SETMASK, old)
            for host in HOSTS:
                installed.append(host)
                adb("shell", "-T", f"run-as {host} sh -c 'set -Ce; mkdir -p files; umask 077; "
                    "test ! -L files/session-gateway; cat > files/session-gateway'", data=server.key.encode())
            print(folder, flush=True)
            while server.remaining:
                server.handle_request()
        except (KeyboardInterrupt, TimeoutError):
            pass
        finally:
            errors = []
            if bound:
                try:
                    adb("reverse", "--remove", "tcp:1337")
                except (OSError, subprocess.SubprocessError):
                    errors.append("转发")
            for host in installed:
                try:
                    adb("shell", "-T", f"run-as {host} sh -c 'test ! -e files/session-gateway || "
                        "(cmp -s files/session-gateway && rm -f files/session-gateway)'", data=server.key.encode())
                except (OSError, subprocess.SubprocessError):
                    errors.append(host)
            if errors:
                raise RuntimeError("需核对回收：" + str(errors))


if __name__ == "__main__":
    main()
