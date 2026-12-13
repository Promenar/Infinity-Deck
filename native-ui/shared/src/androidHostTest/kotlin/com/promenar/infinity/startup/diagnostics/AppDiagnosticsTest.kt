package com.promenar.infinity.startup.diagnostics

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StoryHostTrace
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.utils.InfinityLogger
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppDiagnosticsTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test fun `跨设备同步失败落盘及近期事件保留中文规则且排除私密细节`() = runTest {
        val directory = temporaryFolder.newFolder()
        AppDiagnostics.initialize(directory)
        val failure = com.promenar.infinity.data.backup.BackupValidationException(
            "制作项目快照无效", IllegalArgumentException("token=synthetic-hidden /private/project"),
        )
        InfinityLogger.diagnostic("cross_device_sync_failed", com.promenar.infinity.data.sync.engine.syncFailureFields(
            "receive_restore", com.promenar.infinity.data.sync.SyncError.RESTORE, failure,
        ) + ("password" to "token=synthetic-hidden"))
        val recent = AppDiagnostics.recent()
        assertThat(recent).contains("cross_device_sync_failed")
        assertThat(recent).contains("制作项目快照无效")
        assertThat(recent).contains("IllegalArgumentException")
        assertThat(recent).doesNotContain("synthetic-hidden")
        assertThat(recent).doesNotContain("/private/project")
        val shard = directory.resolve("diagnostics").listFiles().orEmpty().single { it.name.endsWith(".jsonl") }
        assertThat(shard.readText()).contains("制作项目快照无效")
        assertThat(shard.readText()).doesNotContain("synthetic-hidden")

        AppDiagnostics.initialize(temporaryFolder.newFolder())
        AppDiagnostics.initialize(directory)
        val dump = DiagnosticDump(debug = true, developerModeEnabled = { true }, exporter = { null })
        val rows = dump.lines(arrayOf("--recent", "--since", "0"))
        assertThat(rows.single()).contains("制作项目快照无效")
        assertThat(rows.single()).doesNotContain("synthetic-hidden")
        val reopened = AppDiagnostics.readRecentEvents(limit = 10).single()
        assertThat(reopened.fieldText("rule")).isEqualTo("制作项目快照无效")
        assertThat(reopened.fields.keys).containsExactly("stage", "code", "backupReason", "backupDetail", "exception", "rule", "cause")
    }

    @Test fun `同步回合落盘及近期事件保留严格类型的安全字段`() = runTest {
        AppDiagnostics.initialize(temporaryFolder.newFolder())
        AppDiagnostics.record("theater.sync_turn", mapOf(
            "sessionId" to "story-session", "operation" to "REGENERATE_SYNC_TURN",
            "outcome" to "FAILED", "segmentCount" to 2,
            "publicCount" to 1, "privateCount" to 1, "narratorCount" to 0, "hasWorldSettlement" to true,
            "playerText" to "合成私聊正文", "privateName" to "合成隐藏席位", "secret" to "合成秘密字段",
        ))
        val event = AppDiagnostics.readRecentEvents("story-session", limit = 1).single()
        assertThat(event.event).isEqualTo("theater.sync_turn")
        assertThat(event.fields.keys).containsExactly(
            "sessionId", "operation", "outcome", "segmentCount", "publicCount",
            "privateCount", "narratorCount", "hasWorldSettlement",
        )
        assertThat(event.fields["segmentCount"].toString()).isEqualTo("2")
        assertThat(event.fields["hasWorldSettlement"].toString()).isEqualTo("true")
        assertThat(event.toJsonLine()).doesNotContain("合成")
    }

    @Test fun `新鲜度检查的读取错误使用固定代码且不落盘异常内容`() = runTest {
        AppDiagnostics.initialize(temporaryFolder.newFolder())
        val trace = StoryHostTrace("story-session", StoryLiveStage.HOST_SETTLEMENT)
        val failure = IOException("原始数据库读取错误")
        try {
            trace.verifyFresh { throw failure }
        } catch (error: IOException) {
            assertThat(error).isSameInstanceAs(failure)
            trace.fail(error)
        }
        val event = AppDiagnostics.readEvents(sessionId = "story-session").single()
        assertThat(event.fieldText("outcome")).isEqualTo("FAILED")
        assertThat(event.fieldText("reasonCode")).isEqualTo("FRESHNESS_CHECK_FAILED")
        assertThat(event.toJsonLine()).doesNotContain("原始数据库读取错误")
    }

    @Test
    fun `结构化事件和异常共用诊断目录并为每行分配递增序号`() = runTest {
        AppDiagnostics.initialize(temporaryFolder.newFolder())
        InfinityLogger.diagnostic("llm.route", mapOf("sessionId" to "session-1", "providerId" to "openai"))
        InfinityLogger.logError("WorkspaceJournal", IllegalStateException("token=synthetic-hidden"))

        val lines = AppDiagnostics.recent().lineSequence().filter(String::isNotBlank).map {
            kotlinx.serialization.json.Json.parseToJsonElement(it).let { value ->
                value as kotlinx.serialization.json.JsonObject
            }
        }.toList()

        assertThat(lines.map { it["event"].toString() }).containsExactly("\"llm.route\"", "\"app.exception\"").inOrder()
        assertThat(lines.map { it["seq"].toString() }).containsExactly("1", "2").inOrder()
        assertThat(lines.toString()).doesNotContain("synthetic-hidden")
    }

    @Test
    fun `已处置问题的历史记录保留脱敏范围且不保存界面名称`() = runTest {
        AppDiagnostics.initialize(temporaryFolder.newFolder())
        val manager = com.promenar.infinity.startup.StartupIssueManager()
        val scopeId = "private-root-identifier"
        var broken = true
        manager.recover(com.promenar.infinity.startup.StartupStep.WORKSPACE_JOURNAL,
            com.promenar.infinity.startup.StartupIssueScope(com.promenar.infinity.startup.StartupScopeKind.WORKSPACE_ROOT,
                scopeId, "用户私密会话标题")) {
            check(!broken) { "移动类 journal 文件布局冲突" }
        }
        broken = false
        manager.resolve(manager.issues.value.single().id, com.promenar.infinity.startup.StartupIssueAction.RETRY)

        val recent = AppDiagnostics.recent()

        assertThat(manager.issues.value).isEmpty()
        assertThat(recent).contains("WORKSPACE_ROOT")
        assertThat(recent).contains(DiagnosticRedactor.safeIdentifier(scopeId))
        assertThat(recent).doesNotContain(scopeId)
        assertThat(recent).doesNotContain("用户私密会话标题")
    }

    @Test
    fun `日志错误调用进入私有诊断目录且recent等待先前的异步记录`() = runTest {
        val filesDirectory = temporaryFolder.newFolder()
        AppDiagnostics.initialize(filesDirectory)

        InfinityLogger.logError("private-message-tag", IllegalStateException("移动类 journal 文件布局冲突"))
        val recent = AppDiagnostics.recent()

        assertThat(java.io.File(filesDirectory, "diagnostics").isDirectory).isTrue()
        assertThat(recent).contains("移动类 journal 文件布局冲突")
        assertThat(recent).doesNotContain("private-message-tag")
        val output = ByteArrayOutputStream()
        AppDiagnostics.export(output, "private-issue-message")
        assertThat(output.toString(Charsets.UTF_8.name())).contains("移动类 journal 文件布局冲突")
        assertThat(output.toString(Charsets.UTF_8.name())).doesNotContain("private-issue-message")
    }

    @Test
    fun `file_op 事件通过白名单脱敏写入并保留结构字段`() = runTest {
        AppDiagnostics.initialize(temporaryFolder.newFolder())
        InfinityLogger.diagnostic(
            "file.op",
            mapOf(
                "sessionId" to "raw-session-secret",
                "toolName" to "search_files",
                "routeKind" to "LINUX",
                "status" to "error",
                "errorCode" to "ACCESS_DENIED",
                "content" to "用户文件内容不得泄露",
            ),
        )
        val events = AppDiagnostics.readEvents()
        val fileOp = events.single { it.event == "file.op" }
        assertThat(fileOp.fields["toolName"].toString()).isEqualTo("\"search_files\"")
        assertThat(fileOp.fields["routeKind"].toString()).isEqualTo("\"LINUX\"")
        assertThat(fileOp.fields["errorCode"].toString()).isEqualTo("\"ACCESS_DENIED\"")
        assertThat(fileOp.fields.containsKey("content")).isFalse()
        assertThat(fileOp.toJsonLine()).doesNotContain("用户文件内容不得泄露")
    }
}
