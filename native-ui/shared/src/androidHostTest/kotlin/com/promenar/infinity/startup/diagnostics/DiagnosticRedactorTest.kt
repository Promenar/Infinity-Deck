package com.promenar.infinity.startup.diagnostics

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

class DiagnosticRedactorTest {
    @Test fun `跨端目录清理诊断只导出动作和计数`() {
        val allowed = mapOf(
            "action" to JsonPrimitive("清理跨端遗留外部工作区"),
            "cleanedCount" to JsonPrimitive(3),
        )
        val safe = DiagnosticRedactor.projectStructuredFields(
            "realtime_sync.event", allowed + ("workspacePath" to JsonPrimitive("/storage/emulated/0/W1B")),
        )
        assertThat(safe).containsExactlyEntriesIn(allowed)
    }

    @Test fun `运行环境交接诊断只暴露平台模式和换机标志`() {
        val event = "generation.runtime_handoff"
        val fields = mapOf(
            "fromPlatform" to JsonPrimitive("macos"),
            "toPlatform" to JsonPrimitive("android"),
            "fromRunMode" to JsonPrimitive("desktop_seatbelt"),
            "toRunMode" to JsonPrimitive("linux"),
            "deviceChanged" to JsonPrimitive(true),
        )
        val safe = DiagnosticRedactor.projectStructuredFields(event, fields + mapOf(
            "deviceId" to JsonPrimitive("synthetic-device"),
            "deviceLabel" to JsonPrimitive("synthetic-host"),
            "workspaceState" to JsonPrimitive("/private/path"),
            "prompt" to JsonPrimitive("合成提示词"),
        ))
        assertThat(safe).containsExactlyEntriesIn(fields)
        assertThat(DiagnosticRedactor.projectStructuredFields(event, safe, projected = true)).isEqualTo(safe)
        assertThat(DiagnosticRedactor.projectStructuredFields(event, fields + mapOf(
            "fromPlatform" to JsonPrimitive("synthetic-host"),
            "fromRunMode" to JsonPrimitive("/private/path"),
            "deviceChanged" to JsonPrimitive("true"),
        )).keys).containsExactly("toPlatform", "toRunMode")
    }

    @Test fun `跨设备同步失败仅投影已登记阶段枚举异常名和规则`() {
        val event = "cross_device_sync_failed"
        val fields = mapOf(
            "stage" to JsonPrimitive("receive_restore"), "code" to JsonPrimitive("RESTORE"),
            "backupReason" to JsonPrimitive("CAPACITY_EXCEEDED"), "backupDetail" to JsonPrimitive("-"),
            "exception" to JsonPrimitive("BackupValidationException"), "cause" to JsonPrimitive("IllegalArgumentException"),
            "rule" to JsonPrimitive("制作项目快照无效"),
        )
        val safe = DiagnosticRedactor.projectStructuredFields(event, fields)
        assertThat(safe).containsExactlyEntriesIn(fields)
        assertThat(DiagnosticRedactor.projectStructuredFields(event, safe, projected = true)).isEqualTo(safe)

        val forged = DiagnosticRedactor.projectStructuredFields(event, mapOf(
            "stage" to JsonPrimitive("receive_private"), "code" to JsonPrimitive("RESTORE_PRIVATE"),
            "backupReason" to JsonPrimitive("privateTokenValue"), "backupDetail" to JsonPrimitive(7),
            "exception" to JsonPrimitive("com.example.IOException"), "cause" to JsonPrimitive("SyntheticCredentialException"),
            "rule" to JsonPrimitive("制作项目快照无效：/private/synthetic/path"),
            "password" to JsonPrimitive("token=synthetic-secret"),
        ))
        val absent = JsonPrimitive("-")
        assertThat(forged).containsExactlyEntriesIn(mapOf("exception" to absent, "cause" to absent, "rule" to absent))
        val unknownRule = DiagnosticRedactor.projectStructuredFields(event, fields +
            ("rule" to JsonPrimitive("未登记的中文备份错误")))
        assertThat(unknownRule["rule"]).isEqualTo(absent)
    }

    @Test fun `剧场重试诊断仅导出类型化重试状态`() {
        val fields = mapOf(
            "sessionId" to JsonPrimitive("房间"),
            "stage" to JsonPrimitive("PRIVATE_HOST"),
            "failureCode" to JsonPrimitive("TIMEOUT"),
            "attempt" to JsonPrimitive(2),
            "delayMs" to JsonPrimitive(2_000),
            "speakerName" to JsonPrimitive("私聊对象"),
            "content" to JsonPrimitive("私聊原文"),
        )
        val safe = DiagnosticRedactor.projectStructuredFields("theater.host_retry", fields)
        assertThat(safe.keys).containsExactly("sessionId", "stage", "failureCode", "attempt", "delayMs")
        assertThat(safe["failureCode"]).isEqualTo(JsonPrimitive("TIMEOUT"))
        val forged = DiagnosticRedactor.projectStructuredFields("theater.host_retry", fields +
            ("failureCode" to JsonPrimitive("私聊原文")) + ("attempt" to JsonPrimitive(3)))
        assertThat(forged.containsKey("failureCode")).isFalse()
        assertThat(forged.containsKey("attempt")).isFalse()
    }

    @Test fun `同步回合诊断只保留关联标识、计数、布尔值和固定枚举`() {
        val event = "theater.sync_turn"
        val fields = mapOf(
            "sessionId" to JsonPrimitive("story-session"), "operation" to JsonPrimitive("SYNC_TURN"),
            "outcome" to JsonPrimitive("COMPLETED"), "segmentCount" to JsonPrimitive(3),
            "publicCount" to JsonPrimitive(1), "privateCount" to JsonPrimitive(2),
            "narratorCount" to JsonPrimitive(0), "hasWorldSettlement" to JsonPrimitive(true),
        )
        val privateFields = mapOf(
            "content" to JsonPrimitive("玩家正文样本"), "audience" to JsonPrimitive("隐藏角色样本"),
            "arguments" to JsonPrimitive("秘密字段样本"), "messageId" to JsonPrimitive("private-message-id"),
        )
        assertThat(DiagnosticRedactor.isTheaterEvent(event)).isTrue()
        assertThat(DiagnosticRedactor.projectStructuredFields(event, fields + privateFields))
            .containsExactlyEntriesIn(fields)
        assertThat(DiagnosticRedactor.projectStructuredFields(event, mapOf(
            "operation" to JsonPrimitive("private-operation"),
            "outcome" to JsonPrimitive("private-error"),
            "segmentCount" to JsonPrimitive(-1),
            "publicCount" to JsonPrimitive("1"),
            "privateCount" to JsonPrimitive(Int.MAX_VALUE.toLong() + 1),
            "narratorCount" to JsonArray(emptyList()),
            "hasWorldSettlement" to JsonPrimitive("true"),
        ))).isEmpty()
    }

    @Test fun `主持诊断只允许固定事件字段和严格标量`() {
        val privateFields = mapOf(
            "content" to "剧场私密正文", "playerInput" to "玩家秘密口令", "thinking" to "幕后思考",
            "worldbook" to "私密世界书", "arguments" to """{"value":"私密参数"}""",
            "receipt" to "工具完整回执", "dice" to "99721", "stateValue" to "98989",
            "participantId" to "seat-private-119", "audience" to "private-audience",
            "callId" to "provider-call-private", "exception" to "原始异常消息",
        ).mapValues { JsonPrimitive(it.value) }
        val common = mapOf("sessionId" to JsonPrimitive("story-session"), "stage" to JsonPrimitive("HOST_PLANNING"))
        val valid = mapOf(
            "theater.host_round" to (common + mapOf("round" to JsonPrimitive(1), "toolCallCount" to JsonPrimitive(2),
                "elapsedMs" to JsonPrimitive(30), "completed" to JsonPrimitive(true))),
            "theater.host_tool_result" to (common + mapOf("round" to JsonPrimitive(1), "toolName" to JsonPrimitive("roll_dice"),
                "outcome" to JsonPrimitive("REJECTED"), "reasonCode" to JsonPrimitive("SECRET_DICE_REQUIRED"))),
            "theater.host_outcome" to (common + mapOf("requests" to JsonPrimitive(2), "repairs" to JsonPrimitive(1),
                "outcome" to JsonPrimitive("FALLBACK_NARRATOR"), "reasonCode" to JsonPrimitive("NO_PROGRESS"))),
        )
        for ((event, fields) in valid) {
            val projected = DiagnosticRedactor.projectStructuredFields(event, fields + privateFields)
            assertThat(projected.keys).containsExactlyElementsIn(fields.keys)
            for (secret in privateFields.values) assertThat(projected.toString()).doesNotContain(secret.content)
        }
        val malformed = DiagnosticRedactor.projectStructuredFields("theater.host_tool_result", common + mapOf(
            "stage" to JsonPrimitive("seat-private-119"), "round" to JsonPrimitive("99721"),
            "toolName" to JsonPrimitive("provider-call-private"), "outcome" to JsonArray(emptyList()),
            "reasonCode" to JsonPrimitive("raw_exception_ASCII"),
        ))
        assertThat(malformed.keys).containsExactly("sessionId", "toolName")
        assertThat(malformed["toolName"]).isEqualTo(JsonPrimitive("UNKNOWN_TOOL"))
    }

    @Test fun `互动纠偏与补位只保留固定诊断枚举`() {
        val common = mapOf("stage" to JsonPrimitive("HOST_PLANNING"))
        val correction = common + mapOf("toolName" to JsonPrimitive("propose_next_speakers"),
            "outcome" to JsonPrimitive("REJECTED"), "reasonCode" to JsonPrimitive("PRESENT_INTERACTION_UNSCHEDULED"))
        val fallback = common + mapOf("outcome" to JsonPrimitive("FALLBACK_CHARACTER"), "reasonCode" to JsonPrimitive("PLAN_ACCEPTED"))
        val privateFields = mapOf("skip_present_reason" to JsonPrimitive("未公开动机"), "candidateNames" to JsonPrimitive("隐藏姓名"))
        assertThat(DiagnosticRedactor.projectStructuredFields("theater.host_tool_result", correction + privateFields))
            .containsExactlyEntriesIn(correction)
        assertThat(DiagnosticRedactor.projectStructuredFields("theater.host_outcome", fallback + privateFields))
            .containsExactlyEntriesIn(fallback)
    }

    @Test fun `剧场所有阶段及第七次收口严格验证标量和枚举`() {
        for (stage in listOf("HOST_PLANNING", "HOST_SETTLEMENT", "CHARACTER", "NARRATOR", "PRIVATE_HOST", "COMPACTION")) {
            val round = if (stage == "HOST_PLANNING") 6 else 7
            val fields = mapOf("stage" to JsonPrimitive(stage), "round" to JsonPrimitive(round),
                "textOnly" to JsonPrimitive(true))
            assertThat(DiagnosticRedactor.projectStructuredFields("theater.host_round", fields))
                .containsExactlyEntriesIn(fields)
        }
        val malformed = mapOf("round" to JsonPrimitive(1_000), "textOnly" to JsonPrimitive("true"),
            "stage" to JsonPrimitive("PRIVATE_HOST raw"), "completed" to JsonPrimitive("false"))
        assertThat(DiagnosticRedactor.projectStructuredFields("theater.host_round", malformed)).isEmpty()
    }

    @Test
    fun `凭据与各种正文形态默认整段省略`() {
        val privateValues = listOf(
            "Authorization: Bearer eyJ-secret-jwt",
            "Proxy-Authorization: Basic dXNlcjpwYXNzd29yZA==",
            "Cookie: session=private-cookie; user=private-user",
            "Set-Cookie: session=private-cookie",
            "api_key=sk-proj-private-openai-key",
            "x-api-key: sk-ant-private-anthropic-key",
            "token=ghp_private-github-token",
            "AKIAABCDEFGHIJKLMNOP",
            "AIzaSyPrivateGoogleKey1234567890",
            "https://user:private-password@example.com/path?api_key=private-query#private-fragment",
            "{\"headers\":{\"Authorization\":\"private-header\"},\"body\":{\"nested\":[\"private-body\"]}}",
            "{\"message\":\"private-user-message\",\"response\":\"private-response\",\"content\":\"private-file-content\"}",
            "/data/user/0/com.promenar.infinity/files/private-absolute-name.txt",
            "/Users/private-user/private-file.txt",
            "C:\\Users\\private-user\\private-file.txt",
            "纯文本用户消息没有任何敏感字段标识",
            "PlainAlphanumericPrivateSecret123456",
            "多字节正文🔐".repeat(10_000),
        )

        privateValues.forEach { value ->
            assertThat(DiagnosticRedactor.redact(value)).isEqualTo("[内容已隐藏]")
        }
    }

    @Test
    fun `只保留完整匹配的固定安全恢复消息`() {
        val safeMessage = "移动类 journal 文件布局冲突"

        val fixedReasons = listOf(
            safeMessage, "PREPARED journal 文件布局冲突", "DB_COMMITTED journal 同时存在 source 与 target",
            "工作区 tombstone 恢复存在冲突", "多个工作区根记录指向同一规范物理目录",
            "多个 Session 指向同一规范工作区根", "工作区根不能是符号链接", "会话工作区绑定已变化",
            "会话根身份或路径不一致", "会话根路径不一致", "工作区数据库父子关系不一致",
            "会话 journal 或数据库状态发生变化，未完成安全放弃",
            com.promenar.infinity.data.repository.LEGACY_ROOT_UNVERIFIED, "工作区根在身份格式迁移前发生变化",
            "文件 journal 在身份格式迁移期间发生变化", "工作区新旧身份的私有区同时存在，拒绝合并",
        )
        fixedReasons.forEach { reason ->
            assertThat(DiagnosticRedactor.redact(reason)).isEqualTo(reason)
            assertThat(DiagnosticRedactor.redact("$reason private-body")).isEqualTo("[内容已隐藏]")
        }
        assertThat(DiagnosticRedactor.redact("$safeMessage private-body")).isEqualTo("[内容已隐藏]")
        assertThat(DiagnosticRedactor.redact("private-body\n$safeMessage")).isEqualTo("[内容已隐藏]")
        assertThat(DiagnosticRedactor.summary(IllegalStateException(safeMessage)))
            .isEqualTo("IllegalStateException: 移动类 journal 文件布局冲突")
    }

    @Test
    fun `异常摘要保留类型但不展开异常正文或cause正文`() {
        val error = IllegalStateException("private-body", java.io.IOException("private-cause"))

        assertThat(DiagnosticRedactor.summary(error)).isEqualTo("IllegalStateException: [内容已隐藏]")
        assertThat(DiagnosticRedactor.safeIdentifier("private-body"))
            .doesNotContain("private-body")
        assertThat(DiagnosticRedactor.safeIdentifier("private-body"))
            .isEqualTo(DiagnosticRedactor.safeIdentifier("private-body"))
        assertThat(DiagnosticRedactor.safeIdentifier("private-body"))
            .isNotEqualTo(DiagnosticRedactor.safeIdentifier("other-body"))
    }

    @Test
    fun `包装异常保留脱敏后的原因链与原因调用位置`() {
        val root = identityMismatch()
        val io = java.io.IOException("/data/user/0/com.promenar.infinity/files/private-name.txt", root)
        val wrapper = IllegalStateException("创建 ownership 维护清理失败", io)

        val event = DiagnosticRedactor.sanitize(DiagnosticRedactor.snapshot("WORKSPACE_JOURNAL", wrapper))

        assertThat(event.summary).isEqualTo("IllegalStateException: 创建 ownership 维护清理失败")
        assertThat(event.causes.map { it.summary }).containsExactly(
            "IOException: [内容已隐藏]",
            "SecurityException: 工作区根身份与数据库认领不一致",
        ).inOrder()
        assertThat(event.causes.last().frames).isNotEmpty()
        assertThat(event.toString()).doesNotContain("private-name")
    }

    @Test
    fun `系统调用失败只保留函数名与errno描述`() {
        assertThat(DiagnosticRedactor.summary(java.io.IOException("open failed: EACCES (Permission denied)")))
            .isEqualTo("IOException: open failed: EACCES (Permission denied)")
        assertThat(DiagnosticRedactor.summary(java.io.IOException("/sdcard/a.txt: open failed: ENOENT (No such file or directory)")))
            .isEqualTo("IOException: [内容已隐藏]")
    }

    @Test
    fun `链接错误保留实际子类且严格摘要省略正文`() {
        val errors = listOf(
            NoSuchMethodError("内部方法详细信息") to "NoSuchMethodError",
            NoClassDefFoundError("内部类详细信息") to "NoClassDefFoundError",
            IncompatibleClassChangeError("内部类详细信息") to "IncompatibleClassChangeError",
            object : LinkageError("内部类详细信息") {} to "LinkageError",
        )
        errors.forEach { (error, type) ->
            val event = DiagnosticRedactor.sanitize(DiagnosticRedactor.snapshot("TOOL_LEDGER", error))
            assertThat(event.exceptionType).isEqualTo(type)
            assertThat(event.summary).isEqualTo("$type: [内容已隐藏]")
        }
    }

    @Test
    fun `原因链有上限且不会因循环引用死循环`() {
        val first = IllegalStateException("a")
        val second = IllegalStateException("b", first)
        first.initCause(second)
        val deep = (1..10).fold(IllegalStateException("root") as Throwable) { cause, _ -> IllegalStateException("x", cause) }

        assertThat(DiagnosticRedactor.snapshot("WORKSPACE_JOURNAL", second).causes).hasSize(1)
        assertThat(DiagnosticRedactor.snapshot("WORKSPACE_JOURNAL", deep).causes).hasSize(4)
    }

    @Test
    fun `后台任务诊断事件只保留白名单元字段并丢弃命令正文与秘密`() {
        val started = DiagnosticRedactor.projectStructuredFields(
            "job.start",
            mapOf(
                "sessionId" to kotlinx.serialization.json.JsonPrimitive("s1"),
                "runner" to kotlinx.serialization.json.JsonPrimitive("LINUX"),
                "background" to kotlinx.serialization.json.JsonPrimitive(true),
                "maxRuntimeMinutes" to kotlinx.serialization.json.JsonPrimitive(120),
                "foregroundState" to kotlinx.serialization.json.JsonPrimitive("STARTED"),
                "command" to kotlinx.serialization.json.JsonPrimitive("codex login --secret sk-123"),
            ),
        )
        assertThat(started["runner"]?.toString()).isEqualTo("\"LINUX\"")
        assertThat(started["background"]?.toString()).isEqualTo("true")
        assertThat(started["maxRuntimeMinutes"]?.toString()).isEqualTo("120")
        assertThat(started["foregroundState"]?.toString()).isEqualTo("\"STARTED\"")
        assertThat(started["command"]).isNull()

        val ended = DiagnosticRedactor.projectStructuredFields(
            "job.end",
            mapOf(
                "sessionId" to kotlinx.serialization.json.JsonPrimitive("s1"),
                "runner" to kotlinx.serialization.json.JsonPrimitive("LINUX"),
                "state" to kotlinx.serialization.json.JsonPrimitive("EXITED"),
                "exitCode" to kotlinx.serialization.json.JsonPrimitive(0),
                "timedOut" to kotlinx.serialization.json.JsonPrimitive(false),
                "stoppedByUser" to kotlinx.serialization.json.JsonPrimitive(false),
                "killedExternally" to kotlinx.serialization.json.JsonPrimitive(false),
                "maxRuntimeMinutes" to kotlinx.serialization.json.JsonPrimitive(120),
                "elapsedMs" to kotlinx.serialization.json.JsonPrimitive(81234),
                "memoryPressureCancelled" to kotlinx.serialization.json.JsonPrimitive(true),
                "forkEnosys" to kotlinx.serialization.json.JsonPrimitive("/data/local/private/model.gguf"),
                "peakMemoryMb" to kotlinx.serialization.json.JsonPrimitive(960),
                "stdout" to kotlinx.serialization.json.JsonPrimitive("Bearer secret-token"),
            ),
        )
        assertThat(ended["state"]?.toString()).isEqualTo("\"EXITED\"")
        assertThat(ended["exitCode"]?.toString()).isEqualTo("0")
        assertThat(ended["timedOut"]?.toString()).isEqualTo("false")
        assertThat(ended["stoppedByUser"]?.toString()).isEqualTo("false")
        assertThat(ended["killedExternally"]?.toString()).isEqualTo("false")
        assertThat(ended["elapsedMs"]?.toString()).isEqualTo("81234")
        assertThat(ended["memoryPressureCancelled"]?.toString()).isEqualTo("true")
        assertThat(ended["forkEnosys"]).isNull()
        assertThat(ended["peakMemoryMb"]?.toString()).isEqualTo("960")
        assertThat(ended["stdout"]).isNull()
    }

    @Test
    fun `快速预检保持safeLabel与引用格式判定精确无漏放行`() {
        // 合法高频结构化标签。
        listOf(
            "prepare_ms", "first_byte_ms", "first_text_ms", "openai",
            "provider::model", "END_TURN", "x-opencode-session", "session-1",
            "550e8400-e29b-41d4-a716-44665544abcd", "gpt-4.1-mini",
        ).forEach { value ->
            assertThat(DiagnosticRedactor.safeLabel(value)).isEqualTo(value)
        }

        // 凭据、纯长数字（含 UUID 末段 12 位纯数字）、32 位不透明串、斜杠开头路径与非法字符必须被拒绝。
        listOf(
            "",
            "/etc/passwd",
            "sk-live-secret",
            "GHP_mixed_token",
            "https://example.invalid/v1",
            "user:pass@example.invalid",
            "api_key=abc",
            "token:abc",
            "1234567890",
            "550e8400-e29b-41d4-a716-446655440000",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ012345",
            "contains space",
            "a".repeat(161),
        ).forEach { value ->
            assertThat(DiagnosticRedactor.safeLabel(value)).isNull()
        }

        // 引用格式精确校验。
        assertThat(DiagnosticRedactor.isReference("~ref-0123456789abcdef0123456789abcdef")).isTrue()
        assertThat(DiagnosticRedactor.isReference("~ref-0123456789ABCDEF0123456789abcdef")).isFalse()
        assertThat(DiagnosticRedactor.isReference("~ref-0123456789abcdef")).isFalse()
        assertThat(DiagnosticRedactor.isReference("ref-0123456789abcdef0123456789abcdef")).isFalse()
    }

    private fun identityMismatch() = SecurityException("工作区根身份与数据库认领不一致")
}
