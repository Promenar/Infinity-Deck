package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ToolErrorPresentationTest {
    @Test
    fun `结构化失败优先显示显式用户原因`() {
        val error = toolErrorPresentation(
            """{"user_message":"未找到命令 jq","guidance":"请安装 jq","missing_command":"jq","suggested_package":"jq","exit_code":127,"stderr":"sh: git: not found"}""",
        )
        assertThat(error.message).isEqualTo("未找到命令 jq")
        assertThat(error.details).isEqualTo("sh: git: not found")
        assertThat(error.agentGuidance).isEqualTo("请安装 jq")
        assertThat(error.missingCommand).isEqualTo("jq")
        assertThat(error.suggestedPackage).isEqualTo("jq")
    }

    @Test
    fun `结构化用户原因无需标签且过滤重复或空白模型提示`() {
        val repeated = toolErrorPresentation("""{"user_message":"已结束","guidance":"已结束"}""")
        val blank = toolErrorPresentation("""{"user_message":"已结束","guidance":"  "}""")
        assertThat(repeated.message).isEqualTo("已结束")
        assertThat(repeated.agentGuidance).isNull()
        assertThat(blank.agentGuidance).isNull()
    }

    @Test
    fun `历史缺命令记录根据输出还原中文原因`() {
        val mapped = toolErrorPresentation(
            """{"exit_code":127,"guidance":"Install the missing package.","stderr":"sh: /usr/bin/sqlite3: not found"}""",
        )
        val unknown = toolErrorPresentation("""{"exit_code":127,"stdout":"sh: mystery: not found"}""")
        assertThat(mapped.message).isEqualTo("未找到命令 sqlite3（可通过 apk add sqlite 安装）")
        assertThat(mapped.missingCommand).isEqualTo("sqlite3")
        assertThat(mapped.suggestedPackage).isEqualTo("sqlite")
        assertThat(mapped.agentGuidance).isEqualTo("Install the missing package.")
        assertThat(unknown.message).isEqualTo("未找到命令 mystery（可用 apk search 查找对应软件包）")
        assertThat(unknown.missingCommand).isEqualTo("mystery")
        assertThat(unknown.suggestedPackage).isNull()
        assertThat(unknown.agentGuidance).isNull()
    }

    @Test
    fun `历史超时停止和凭据失败的摘要过滤模型指令`() {
        val timeout = toolErrorPresentation(
            """{"error_code":"EXEC_TIMEOUT","guidance":"命令在 12 秒内未结束，已结束整个进程组；可增大 timeout_seconds。"}""",
        )
        val stopped = toolErrorPresentation(
            """{"error_code":"EXEC_STOPPED","guidance":"命令已被停止（job_stop、通知栏或聊天界面的停止），已结束整个进程组；不要自动重试。"}""",
        )
        val https = toolErrorPresentation(
            """{"exit_code":128,"guidance":"该 HTTPS 主机没有可用的已保存凭据。请让用户在设置中保存凭据。","stderr":"fatal: could not read Username for 'https://git.example.com': terminal prompts disabled"}""",
        )
        assertThat(timeout.message).isEqualTo("命令在 12 秒内未结束，已结束整个进程组。")
        assertThat(timeout.agentGuidance).isEqualTo("命令在 12 秒内未结束，已结束整个进程组；可增大 timeout_seconds。")
        assertThat(stopped.message).isEqualTo("命令已被停止，已结束整个进程组。")
        assertThat(stopped.agentGuidance).contains("不要自动重试")
        assertThat(https.message).isEqualTo("该 HTTPS 主机没有可用的已保存凭据，请在「设置 → 执行环境与连接 → Git 凭据」保存凭据或登录 GitHub。")
        assertThat(https.agentGuidance).contains("请让用户在设置中保存凭据")
    }

    @Test
    fun `历史运行环境提示只显示首条用户原因`() {
        val guidance = "This session is using Linux mode. Do not switch execution environments."
        val error = toolErrorPresentation("""{"guidance":"$guidance"}""")
        assertThat(error.message).isEqualTo("This session is using Linux mode.")
        assertThat(error.agentGuidance).isEqualTo(guidance)
    }

    @Test
    fun `结构化失败结果取错误码退出码作标签并分出输出细节`() {
        val error = toolErrorPresentation(
            """工具执行失败：{"error_code":"COMMAND_FAILED","guidance":"检查命令参数","exit_code":2,"timed_out":true,"stderr":"No such file"}""",
        )
        assertThat(error.tags).containsExactly("COMMAND_FAILED", "exit 2", "timed_out").inOrder()
        assertThat(error.message).isEqualTo("检查命令参数")
        assertThat(error.agentGuidance).isNull()
        assertThat(error.details).isEqualTo("No such file")
    }

    @Test
    fun `结构化结果只有输出时说明为空`() {
        val error = toolErrorPresentation("""工具执行失败：{"exit_code":1,"stdout":"a","stderr":"b"}""")
        assertThat(error.tags).containsExactly("exit 1")
        assertThat(error.message).isEmpty()
        assertThat(error.details).isEqualTo("b\na")
    }

    @Test
    fun `纯文本中嵌入的服务端错误体提取状态码错误码与说明`() {
        // 旧版生图失败记录：重复前缀且 JSON 被截断。
        val error = toolErrorPresentation(
            "工具执行失败：Image generation failed: Image generation failed (503): " +
                """{"error":{"code":"model_not_found","message":"No available channel for model default::sensenova-u1.5-lite (request id: 2026""",
        )
        assertThat(error.tags).containsExactly("HTTP 503", "model_not_found").inOrder()
        assertThat(error.message).isEqualTo("No available channel for model default::sensenova-u1.5-lite (request id: 2026")
        assertThat(error.details).isNull()
    }

    @Test
    fun `HTTP摘要格式取状态码与错误码作标签说明只保留服务端原文`() {
        val error = toolErrorPresentation("工具执行失败：Image generation failed (HTTP 503 · model_not_found): No available channel")
        assertThat(error.tags).containsExactly("HTTP 503", "model_not_found").inOrder()
        assertThat(error.message).isEqualTo("No available channel")
        assertThat(toolErrorPresentation("Image generation failed (HTTP 500)").tags).containsExactly("HTTP 500")
        assertThat(toolErrorPresentation("Image generation failed (HTTP 500)").message).isEqualTo("Image generation failed")
    }

    @Test
    fun `普通纯文本只去掉显示前缀`() {
        val error = toolErrorPresentation("工具执行失败：目标授权已失效，已安全终止。")
        assertThat(error.tags).isEmpty()
        assertThat(error.message).isEqualTo("目标授权已失效，已安全终止。")
        assertThat(toolErrorPresentation("连接被重置 (code 104)").message).isEqualTo("连接被重置 (code 104)")
    }

    @Test
    fun `不认识的JSON对象按原文显示`() {
        val raw = """{"foo":"bar"}"""
        assertThat(toolErrorPresentation(raw).message).isEqualTo(raw)
        assertThat(toolErrorPresentation(raw).tags).isEmpty()
    }
}
