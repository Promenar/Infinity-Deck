"""专用侧载测试会话的临时协议适配。只支持已登记的合成题面与逐条人工确认。"""
import hmac
import json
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


def prompt(body, issued=None):
    selected = [it["function"] for it in body.get("tools", [])
                if it.get("function", {}).get("name") == "shell_exec"]
    if len(selected) != 1:
        raise ValueError("缺少命令工具")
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
                history.append(dict(role=role, calls=[issued[key][1]]))
        elif role == "tool":
            key = row.get("tool_call_id")
            if key not in pending:
                raise ValueError("未登记的工具回执")
            pending.remove(key)
            history.append(dict(role=role, text=text[-2500:]))
    if not task:
        raise ValueError("未收到题面")
    return ("你正在为手机应用的合成会话做决策。不要使用 Mac 主机工具。根据手机上的真实工具说明、"
            "用户任务与工具返回，输出下一次调用的纯 JSON 对象，格式为 {\"command\":\"一条完整的 shell 命令\"}，"
            "由手机应用执行。不要输出代码块，不要并发调用。所有步骤都已验证后输出 {\"answer\":\"结论\"}。"
            "以设备回执为准。工具和历史如下\n" + json.dumps([selected[0], history], ensure_ascii=False))


def decode(text):
    data = json.loads(text.strip().removeprefix("```json").removesuffix("```").strip())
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


def complete(body, directory, issued):
    env = os.environ.copy()
    env["OPENCODE_CONFIG_CONTENT"] = json.dumps({"permission": {"*": "deny"}, "agent": {
        "eco": {"mode": "primary", "permission": {"*": "deny"},
                "prompt": "只对合成手机任务返回下一步 JSON。严禁调用主机工具。"}}})
    result = subprocess.run(["opencode", "run", "--standalone", "--archived", "--format", "json",
                             "--agent", "eco", "--model", MODEL, prompt(body, issued)],
                            cwd=directory, env=env, capture_output=True, check=True, timeout=85)
    events = (json.loads(line) for line in result.stdout.splitlines() if line.strip())
    return decode("".join(e["part"]["text"] for e in events if e["type"] == "text"))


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
            data = json.loads(self.rfile.read(length))
            if data.get("model") != "deepseek-v4.1-flash" or self.server.remaining <= 0:
                return self.send_error(403)
            if not data.get("tools"):
                return self.send_error(403)
            self.server.remaining -= 1
            print("合成请求", len(data["messages"]), len(data.get("tools", [])), flush=True)
            reply = complete(data, self.server.directory, self.server.issued)
            calls = reply.get("tool_calls", [])
            if calls:
                task = next(t for t in TASKS if t in prompt(data, self.server.issued))
                self.server.issued[calls[0]["id"]] = (task, calls[0]["function"]["arguments"])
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
            print(type(exc).__name__, flush=True)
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
