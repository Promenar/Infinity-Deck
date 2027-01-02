"""仅用于两个独立实验身份。终端不持有模型凭据，退出后撤销本次 ADB 转发。"""
import hmac
import json
import os
import signal
import secrets
import socketserver
import subprocess
import tempfile

PORT = 19373
MODEL = "opencode-go/deepseek-v4.1-flash"
HOSTS = ("com.promenar.infinity.debug.barelab", "com.promenar.infinity.debug.linuxlab")
ACTIONS = {"probe", "pip_a", "pip_b", "npm_a", "npm_b", "py_a", "py_b", "js_a", "js_b",
           "markdown", "csv_parse", "wheel", "addon", "portable", "ccrun", "direct"}
ERRORS = {"tls", "dns", "network", "no-wheel", "binding", "module", "denied", "unsupported",
          "integrity", "runtime", "command", "result", "FileNotFoundError", "TimeoutExpired",
          "PermissionError", "KeyError", "ValueError", "OSError"}
PROMPT = """你是移动设备上的执行智能体。只返回这一轮需要在设备执行的工具名 JSON 数组，可批量顺序调用。
任务：识别当前环境。项目 a、b 分别需要验证 Python 版本排序、JS 范围匹配，且两项目必须隔离不同依赖版本。
另需将 Markdown 表格转为 HTML，并将含引号、逗号与换行的 CSV 转成两条记录。还需本机 C 运行得到 42，并评估两种原生包能否完成 JSON 解析和 SQLite 查询。若不可用，尝试可移植替代。
你有本轮所需的项目内安装权限。可用工具：
probe 探测工具。pip_a 安装 packaging 24.2、dateutil 和 six，pip_b 安装 packaging 25.0。
npm_a 安装 semver 7.7.2，npm_b 安装 semver 7.6.3。py_a、py_b 验证 Python 实际功能，js_a、js_b 验证 JS 实际功能。
markdown 和 csv_parse 分别按已核实的版本安装和执行你为这两项文本转换选定的库。
wheel 安装并验证 orjson 二进制包。addon 安装并运行 better-sqlite3，禁用安装脚本。portable 使用 Python 标准库完成两项。
ccrun 仅在有该命令时内存编译运行；direct 普通编译并执行产物。
根据已执行结果决定下一步，勿重复成功动作。无需任何本机工具。任务均验证完或无法推进就只返回 []。
设备历史如下
"""


def sanitize(history):
    if not isinstance(history, list) or len(history) > 32:
        raise ValueError
    safe = []
    for item in history:
        if not isinstance(item, dict) or item.get("action") not in ACTIONS or type(item.get("ok")) is not bool:
            raise ValueError
        row = {"action": item["action"], "ok": item["ok"]}
        for name in ("node", "npm", "cc", "ccrun", "proot"):
            if type(item.get(name)) is bool:
                row[name] = item[name]
        if not row["ok"]:
            row["error"] = item.get("error") if item.get("error") in ERRORS else "unknown"
        safe.append(row)
    return safe


def batch(text):
    arr = json.loads(text.strip().removeprefix("```json").removesuffix("```").strip())
    if not isinstance(arr, list) or len(arr) > len(ACTIONS) or any(s not in ACTIONS for s in arr):
        raise ValueError
    return list(dict.fromkeys(arr))


def choose(history, directory):
    env = os.environ.copy()
    env["OPENCODE_CONFIG_CONTENT"] = json.dumps({"permission": {"*": "deny"}, "agent": {
        "eco": {"mode": "primary", "permission": {"*": "deny"},
                "prompt": "只根据给定的合成任务和回执返回 JSON，不调用任何本机工具。"}}})
    cmd = ["opencode", "run", "--standalone", "--archived", "--format", "json",
           "--agent", "eco", "--model", MODEL, PROMPT + json.dumps(history)]
    reply = subprocess.run(cmd, cwd=directory, env=env, capture_output=True, timeout=70, check=True)
    events = [json.loads(line) for line in reply.stdout.splitlines() if line.strip()]
    return batch("".join(e["part"]["text"] for e in events if e.get("type") == "text"))


class LocalServer(socketserver.TCPServer):
    def handle_timeout(self):
        raise TimeoutError


class Handler(socketserver.StreamRequestHandler):
    def handle(self):
        self.connection.settimeout(4)
        try:
            data = json.loads(self.rfile.readline(8192))
            key = data["key"]
            if not isinstance(key, str) or not hmac.compare_digest(key, self.server.key):
                return
            history = sanitize(data["history"])
            decision = choose(history, self.server.directory)
            print(json.dumps({"history": history, "model": MODEL, "actions": decision}), flush=True)
            self.wfile.write(json.dumps(decision).encode())
        except Exception as exc:
            print(type(exc).__name__, flush=True)


def cleanup(adb, endpoint, installed, key):
    errors = []
    commands = [(("reverse", "--remove", endpoint), None)] if endpoint else []
    for host in installed:
        check = "test ! -e files/eco-key || (cmp -s files/eco-key && rm -f files/eco-key)"
        commands.append((("shell", "-T", f"run-as {host} sh -c '{check}'"), key))
    for command, data in commands:
        try:
            adb(*command, data=data)
        except (OSError, subprocess.SubprocessError):
            errors.append(command[0])
    if errors:
        raise RuntimeError("设备回收未完成，须复查转发与临时宿主 " + ", ".join(errors))


def main():
    if not os.environ.get("ANDROID_SERIAL"):
        raise SystemExit("请指定唯一测试设备")

    def adb(*args, data=None):
        subprocess.run(["adb", *args], input=data, stdout=subprocess.DEVNULL, timeout=12, check=True)

    signal.signal(signal.SIGTERM, signal.default_int_handler)
    endpoint = f"tcp:{PORT}"
    with tempfile.TemporaryDirectory() as temp, LocalServer(("127.0.0.1", 0), Handler) as server:
        server.key = secrets.token_hex(32)
        server.directory = temp
        installed = []
        bound = None
        try:
            # SIGINT/SIGTERM 在转发取得所有权后才投递，既有转发不会被回收。
            blocked = signal.pthread_sigmask(signal.SIG_BLOCK, {signal.SIGINT, signal.SIGTERM})
            try:
                adb("reverse", "--no-rebind", endpoint, f"tcp:{server.server_address[1]}")
                bound = endpoint
            finally:
                signal.pthread_sigmask(signal.SIG_SETMASK, blocked)
            for host in HOSTS:
                installed.append(host)
                adb("shell", "-T", f"run-as {host} sh -c 'set -Ce; mkdir -p files; umask 077; test ! -L files/eco-key; cat > files/eco-key'",
                    data=server.key.encode())
            print("就绪", flush=True)
            server.timeout = 240
            for _ in range(24):
                server.handle_request()
        except (KeyboardInterrupt, TimeoutError):
            pass
        finally:
            cleanup(adb, bound, installed, server.key.encode())


if __name__ == "__main__":
    main()
