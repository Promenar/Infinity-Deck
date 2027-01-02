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
