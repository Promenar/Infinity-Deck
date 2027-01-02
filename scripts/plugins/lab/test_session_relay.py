import unittest
import session_relay as relay


class SessionRelayTest(unittest.TestCase):
    def test_only_our_task(self):
        for req in [{}, {"messages":[{"role":"user","content":"other"}]}]:
            with self.assertRaises(ValueError):
                relay.prompt(req)
        cmd = "pip install --target vendor demo"
        reply = relay.decode('{"command":"'+cmd+'"}')
        self.assertEqual(reply["tool_calls"][0]["function"]["name"], "shell_exec")
        with self.assertRaises(ValueError):
            relay.decode('{"command":"ls","function":"secret_tool"}')

    def test_no_system_text_or_unrelated_tool_is_sent(self):
        data={"messages":[{"role":"system","content":"private"},
                          {"role":"user","content":relay.TASKS[0]}],
              "tools":[{"function":{"name":"shell_exec","description":"visible"}},
                       {"function":{"name":"secret_tool","description":"private"}}]}
        rendered = relay.prompt(data)
        self.assertNotIn("private",rendered)
        self.assertIn("visible",rendered)

    def test_spliced_task_rejected(self):
        data={"messages":[{"role":"user","content":"用 Python 把 Markdown 表格转为 HTML。仅用 shell_exec"}],
              "tools":[{"function":{"name":"shell_exec"}}]}
        with self.assertRaises(ValueError):
            relay.prompt(data)

    def test_only_matched_receipt_from_same_task(self):
        data = {"messages": [
            {"role": "user", "content": "临时前缀\n" + relay.TASKS[0]},
            {"role": "assistant", "tool_calls": [{"id": "selected"}]},
            {"role": "tool", "tool_call_id": "selected", "content": "结果样本"}],
            "tools": [{"function": {"name": "shell_exec"}}]}
        issued = {"selected": (relay.TASKS[0], '{"command":"pwd"}')}
        value = relay.prompt(data, issued)
        self.assertIn("结果样本", value)
        self.assertNotIn("临时前缀", value)
        with self.assertRaises(ValueError):
            relay.prompt(data, {"selected": (relay.TASKS[1], "{}")})
        data["messages"][-1]["tool_call_id"] = "other"
        with self.assertRaises(ValueError):
            relay.prompt(data, issued)

    def test_natural_choice(self):
        task = relay.NATURAL[0]
        tools = [{"function": {"name": n}} for n in ["write_file", "shell_exec", "secret_tool"]]
        text = relay.prompt({"messages": [{"role": "user", "content": task}], "tools": tools})
        self.assertIn("write_file", text)
        self.assertNotIn("secret_tool", text)
        for field in ("安装", "命令", "依赖", "软件包", "Python", "node", "shell"):
            self.assertNotIn(field, task)
        self.assertNotIn("一条完整的 shell 命令", text)
        with self.assertRaises(ValueError):
            relay.decode('{"name":"secret_tool","arguments":{}}', {"write_file"})
        with self.assertRaises(ValueError):
            relay.decode('{"command":"pwd"}', {"write_file"})
        self.assertEqual(relay.decode('{"name":"write_file","arguments":{"path":"a"}}',
                                      {"write_file"})["tool_calls"][0]["function"]["name"], "write_file")

    def test_task_binding_ignores_tool_text(self):
        data = {"messages": [{"role": "user", "content": relay.NATURAL[1]}],
                "tools": [{"function": {"name": "shell_exec", "description": relay.TASKS[0]}}]}
        self.assertEqual(relay.build_request(data)[0], relay.NATURAL[1])

    def test_one_reply_with_literal_newlines(self):
        import json
        result = relay.decode('{"name":"python_exec","arguments":{"code":"a=1\nprint(a)"}}', {"python_exec"})
        args = result["tool_calls"][0]["function"]["arguments"]
        self.assertEqual(json.loads(args)["code"], "a=1\nprint(a)")
        with self.assertRaises(ValueError):
            relay.decode('{"answer":"x"} {"answer":"y"}', {"python_exec"})

    def test_cli_event_frames(self):
        import json
        pieces = ['{"name":"read_', 'file","arguments":{"path":"x"}}']
        def events(parts):
            return b"\n".join(json.dumps({"type":"text","part":{"text":p}}).encode() for p in parts)
        calls = relay.decode_events(events(pieces), {"read_file"})
        self.assertEqual(calls["tool_calls"][0]["function"]["name"], "read_file")
        for bad, reason in [(b"", "无文本"), (b'{"type":"error"}', "错误事件"),
                            (b'{', "事件行"), (events(['{"answer":"a"}', '{"answer":"b"}']), "动作格式"),
                            (events(['{"answer":"private\\q"}']), "动作格式")]:
            with self.assertRaisesRegex(relay.ProtocolError, reason) as ctx:
                relay.decode_events(bad, {"read_file"})
            self.assertNotIn("private", str(ctx.exception))

    def test_history_arguments_are_not_quoted_twice(self):
        import json
        task = relay.NATURAL[0]
        body = {"tools": [{"function": {"name": "read_file"}}], "messages": [
            {"role":"user","content":task}, {"role":"assistant","tool_calls":[{"id":"abc"}]},
            {"role":"tool","tool_call_id":"abc","content":"ok"}]}
        call = {"name":"read_file", "arguments":json.dumps({"path":"x"})}
        text = relay.prompt(body, {"abc":(task,call)})
        self.assertIn('"arguments": {"path": "x"}', text)

class BoundaryTest(unittest.TestCase):
    def test_framed_action_is_unique(self):
        import json
        def parse(text):
            return relay.decode_events(json.dumps({"type":"text","part":{"text":text}}).encode(), {"read_file"})
        one = '<deck-action>{"answer":"done"}</deck-action>'
        self.assertEqual(parse(one)["content"], "done")
        for malformed in (one+one, "prefix"+one, '{"answer":"a","answer":"b"}',
                          '{"name":"read_file","arguments":{"p":NaN}}'):
            with self.assertRaises(relay.ProtocolError):
                parse(malformed)

    def test_only_registered_capabilities(self):
        marker = "- 已启用的内置插件（版本指插件，按需验证实际功能）："
        data = {"tools":[{"function":{"name":"read_file"}}], "messages":[
                {"role":"system","content":marker+"\n  - science@1.2.0 Python=numpy,PIL\nchanged-private"},
                {"role":"user","content":relay.NATURAL[0]}]}
        prompt=relay.prompt(data)
        self.assertIn("science@1.2.0 Python=numpy,PIL", prompt)
        self.assertNotIn("changed-private", prompt)

class WorkflowTests(unittest.TestCase):
    def test_business_requirements_only(self):
        for name in ('daily.xlsx', 'memo.docx', 'sales.svg'):
            question, = [item for item in relay.NATURAL if name in item]
            self.assertNotRegex(question, 'shell_exec|python|npm|pip|技能|插件|依赖|工具|openpyxl')
            body = {'tools':[{'function':{'name':'read_file'}}], 'messages':[{'role':'user','content':question}]}
            self.assertIn(question, relay.prompt(body))
