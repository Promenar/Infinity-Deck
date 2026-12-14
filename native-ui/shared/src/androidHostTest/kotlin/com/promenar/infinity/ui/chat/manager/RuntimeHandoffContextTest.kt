package com.promenar.infinity.ui.chat.manager

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.generation.RuntimeHostIdentity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.model.SessionRunMode
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Test

class RuntimeHandoffContextTest {
    private val android = TurnRuntimeSnapshot("phone-1", "Android 手机", "android", "linux", "private")
    private val mac = TurnRuntimeSnapshot("mac-1", "Mac", "macos", "desktop_seatbelt", "unavailable:项目")

    @Test fun `旧快照仍可解码且新快照只在模型输入中剥离内部字段`() {
        val legacy = "<turn_context>\n<snapshot_metadata>{\"stateRevision\":2,\"assistantMessageId\":\"a\"}</snapshot_metadata>\n</turn_context>"
        assertThat(turnContextMetadata(legacy)).isEqualTo(TurnContextMetadata(2, "a"))
        assertThat(turnContextForModel(legacy)).isEqualTo(legacy)
        assertThat(json.encodeToString(TurnContextMetadata(2, "a"))).doesNotContain("\"runtime\"")

        val body = "<runtime_handoff>\n上一轮在 Android\n</runtime_handoff>\n</turn_context>"
        val metadata = TurnContextMetadata(2, "a", runtime = android)
        for (configuration in listOf(null, TurnConfigurationSnapshot("私有配置", null))) {
            val stored = "<turn_context>\n<snapshot_metadata>${json.encodeToString(metadata.copy(configuration = configuration))}</snapshot_metadata>\n$body"
            assertThat(turnContextMetadata(stored)).isEqualTo(metadata.copy(configuration = configuration))
            val projected = requireNotNull(turnContextForModel(stored))
            assertThat(turnContextMetadata(projected)).isEqualTo(TurnContextMetadata(2, "a"))
            assertThat(projected).doesNotContain("phone-1")
            assertThat(projected).doesNotContain("私有配置")
            assertThat(projected).endsWith(body)
        }
    }

    @Test fun `快照结构不完整时仍从模型输入剥离内部字段`() {
        val body = "<runtime_handoff>\n续作\n</runtime_handoff>\n</turn_context>"
        val stored = """
            <turn_context>
            <snapshot_metadata>{"stateRevision":2,"assistantMessageId":"a","runtime":{"deviceId":"示例指纹"},"configuration":{"agentSystemPrompt":"内部配置","sessionCustomPrompt":null}}</snapshot_metadata>
        """.trimIndent() + "\n$body"
        assertThat(turnContextMetadata(stored)).isNull()
        val projected = requireNotNull(turnContextForModel(stored))
        assertThat(turnContextMetadata(projected)).isEqualTo(TurnContextMetadata(2, "a"))
        assertThat(projected).doesNotContain("示例指纹")
        assertThat(projected).doesNotContain("内部配置")
        assertThat(projected).endsWith(body)
    }

    @Test fun `模型输入保留可解析跨行头的正文并拒绝边界不可信的损坏块`() {
        val body = "\n<runtime_handoff>\n续作\n</runtime_handoff>\n</turn_context>"
        val multiline = """
            <turn_context>
            <snapshot_metadata>{
                "stateRevision":2,"assistantMessageId":"a",
                "configuration":{"agentSystemPrompt":"内部配置","sessionCustomPrompt":null}
            }</snapshot_metadata>
        """.trimIndent()
        val malformed = "<turn_context>\n<snapshot_metadata>{\"runtime\":{\"deviceId\":\"示例指纹\"}</snapshot_metadata>"
        val projected = requireNotNull(turnContextForModel(multiline + body))
        assertThat(turnContextMetadata(projected)).isEqualTo(TurnContextMetadata(2, "a"))
        assertThat(projected).doesNotContain("内部配置")
        assertThat(projected).endsWith(body)
        assertThat(turnContextForModel(malformed + body)).isNull()
        assertThat(turnContextForModel(malformed.removeSuffix("</snapshot_metadata>"))).isNull()
        val ambiguous = malformed + "\n\"configuration\":\"内部配置\"}</snapshot_metadata>$body"
        assertThat(turnContextForModel(ambiguous)).isNull()
        val invalidLiteral = """<turn_context>
            |<snapshot_metadata>{"stateRevision":2,"assistantMessageId":"a","runtime":{"deviceId":oops}}</snapshot_metadata>
            |"configuration":"内部配置"}</snapshot_metadata>
        """.trimMargin().trimEnd() + body
        assertThat(turnContextForModel(invalidLiteral)).isNull()
    }

    @Test fun `切换检测优先使用稳定标识并在标识缺失时回退到设备名`() {
        assertThat(detectRuntimeHandoff(null, android)).isNull()
        assertThat(detectRuntimeHandoff(android, null)).isNull()
        assertThat(detectRuntimeHandoff(null, null)).isNull()
        assertThat(detectRuntimeHandoff(android, android)).isNull()
        assertThat(detectRuntimeHandoff(android, android.copy(deviceLabel = "新设备名", workspaceState = "directory:项目"))).isNull()
        for ((from, to) in listOf(android to mac, mac to android)) {
            assertThat(detectRuntimeHandoff(from, to)).isEqualTo(RuntimeHandoff(from, to, true, true, true))
        }
        val sameIdOtherPlatform = android.copy(platform = "macos")
        assertThat(detectRuntimeHandoff(android, sameIdOtherPlatform))
            .isEqualTo(RuntimeHandoff(android, sameIdOtherPlatform, true, true, false))
        val secondPhone = android.copy(deviceId = "phone-2")
        assertThat(detectRuntimeHandoff(android, secondPhone))
            .isEqualTo(RuntimeHandoff(android, secondPhone, true, false, false))
        val builtin = android.copy(runMode = "builtin")
        for ((from, to) in listOf(android to builtin, builtin to android)) {
            assertThat(detectRuntimeHandoff(from, to)).isEqualTo(RuntimeHandoff(from, to, false, false, true))
        }
        val missingId = android.copy(deviceId = null, deviceLabel = "  android 手机 ")
        assertThat(detectRuntimeHandoff(missingId, android)).isNull()
        assertThat(detectRuntimeHandoff(android, missingId)).isNull()
        val unnamedId = missingId.copy(deviceId = "", deviceLabel = "另一台手机")
        assertThat(detectRuntimeHandoff(missingId, unnamedId))
            .isEqualTo(RuntimeHandoff(missingId, unnamedId, true, false, false))
    }

    @Test fun `宿主快照限制名称长度并避免将工作区路径和错误详情写入快照`() {
        val host = RuntimeHostIdentity("mac-1", "\u202E\r\n${"设备".repeat(30)}", "macos")
        val workspace = WorkspaceEntity("project", "project", "协作目录", "/private/path", 0)
        val snapshot = host.snapshot(SessionRunMode.LINUX, SessionWorkspace.Directory(workspace, File("/private/path")))
        assertThat(snapshot.deviceLabel).isEqualTo("设备".repeat(24))
        assertThat(snapshot.runMode).isEqualTo("desktop_seatbelt")
        assertThat(snapshot.workspaceState).isEqualTo("directory:协作目录")
        val unavailable = host.snapshot(null, SessionWorkspace.Unavailable(
            workspace.id, workspace.copy(displayName = "/private/path"), "读取 /private/path 失败",
        ))
        assertThat(unavailable.workspaceState).startsWith("unavailable:")
        assertThat(unavailable.workspaceState).doesNotContain("/private/path")
        assertThat(host.snapshot(null, null).workspaceState).isEqualTo("private")
        assertThat(RuntimeHostIdentity("phone-1", "", "android").snapshot(null, SessionWorkspace.Private))
            .isEqualTo(TurnRuntimeSnapshot("phone-1", "Android", "android", "builtin", "private"))
    }

    @Test fun `交接只出现在切换轮的时间和资料之间且不影响系统提示`() = runTest {
        val params = ContextBuilderParams(
            "s", "继续", assistantMsgId = "a",
            session = Session("s", "agent", options = SessionOptions(enableTimeInjection = true)),
            cachedRetrieval = ContextRetrieval("", emptyList(), "参考资料", emptyList(), null, "", emptyList()),
            currentRuntime = mac,
        )
        val builder = ContextBuilder()
        val first = builder.buildContext(params)
        val same = builder.buildContext(params.copy(previousRuntime = mac.copy(workspaceState = "private")))
        val handoff = builder.buildContext(params.copy(previousRuntime = android))
        assertThat(first.turnContext).doesNotContain("<runtime_handoff>")
        assertThat(same.turnContext).doesNotContain("<runtime_handoff>")
        assertThat(turnContextMetadata(first.turnContext)?.runtime).isEqualTo(mac)
        val block = handoff.turnContext
        assertThat(block).contains("Android 手机（android / linux）")
        assertThat(block).contains("Mac（macos / desktop_seatbelt）")
        assertThat(block).contains("当前工作区不可用（项目）")
        assertThat(block).contains("job_*")
        assertThat(block.indexOf("[System Time:")).isLessThan(block.indexOf("<runtime_handoff>"))
        assertThat(block.indexOf("</runtime_handoff>")).isLessThan(block.indexOf("## Reference Material"))
        assertThat(handoff.finalSystemPrompt).isEqualTo(first.finalSystemPrompt)
        assertThat(handoff.finalSystemPrompt).doesNotContain("Android 手机")
    }

    @Test fun `双平台静态规则约束历史环境和长期记忆的设备归属`() {
        for (desktop in listOf(false, true)) {
            val prompt = SystemPromptSections.runtimeEnvironment(modelId = null, isDesktop = desktop)
            assertThat(prompt).contains("多端实时同步")
            assertThat(prompt).contains("当前 Runtime Environment、Current Workspace 与本轮 <runtime_handoff>")
            assertThat(prompt).contains("按平台和设备标注归属")
            assertThat(prompt).contains("保留另一端环境的既有记忆")
            assertThat(SystemPromptSections.chatRuntimeEnvironment(null, isDesktop = desktop)).contains("多端实时同步")
        }
    }
}
