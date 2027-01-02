package com.promenar.infinity.ui.chat.manager

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.domain.capability.PluginCapabilities
import com.promenar.infinity.domain.model.SessionRunMode
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PluginCapabilityPromptTest {
    @Test fun `仅内置智能体可见且工具续轮不沿用停用前的能力`() = runTest {
        var scans = 0
        val builder = ContextBuilder(pluginCapabilities = {
            scans++
            if (scans == 1) listOf(PluginCapabilities("sample", "1.0.0", listOf("do_work"), listOf("pkg_one")))
            else emptyList()
        })
        val params = ContextBuilderParams(
            sessionId = "s", content = "示例", assistantMsgId = "m",
            session = Session("s", "agent", runMode = SessionRunMode.BUILTIN, options = SessionOptions(toolsEnabled = true)),
            availableToolNames = setOf("python_exec"),
        )
        val first = builder.buildContext(params)
        assertThat(first.finalSystemPrompt).contains("pkg_one")
        assertThat(first.finalSystemPrompt).doesNotContain("do_work")
        val next = builder.buildContext(params.copy(cachedTurnContext = first.turnContext))
        assertThat(next.finalSystemPrompt).doesNotContain("pkg_one")
        builder.buildContext(params.copy(session = params.session.copy(runMode = SessionRunMode.LINUX)))
        builder.buildContext(params.copy(session = params.session.copy(runMode = null)))
        builder.buildContext(params.copy(session = params.session.copy(options = SessionOptions(toolsEnabled = false))))
        builder.buildContext(params.copy(availableToolNames = setOf("python_sandbox", "read_file")))
        assertThat(scans).isEqualTo(2)
    }

    @Test fun `依赖说明遵循环境且结构核验仅在有读取工具时出现`() {
        val linux = SystemPromptSections.LINUX_SHELL_GUIDANCE
        assertThat(linux).contains("python3 -m pip install --target .deps/py")
        assertThat(linux).doesNotContain("infinity_pip")
        for (mode in SessionRunMode.entries) {
            val full = SystemPromptSections.toolGuidance(setOf("read_file"), false, runMode = mode)
            assertThat(full).contains("inspect=true")
            assertThat(SystemPromptSections.toolGuidance(setOf("shell_exec"), false, runMode = mode))
                .doesNotContain("inspect=true")
        }
    }
}
