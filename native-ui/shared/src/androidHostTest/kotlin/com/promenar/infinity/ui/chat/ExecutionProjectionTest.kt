package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import com.promenar.infinity.domain.trigger.SystemTurnKind
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import java.time.OffsetDateTime
import org.junit.Test

class ExecutionProjectionTest {
    private val question = Message("q", MessageRole.USER, "查目录", createdAt = 1)
    private val call = ToolCall("c", "shell_exec", """{"command":"ls","title":"列出目录"}""")
    private val step = ExecutionStep("s", "tool_call", call.name, call.arguments, call.id, timestamp = 10)
    private val assistant = Message("a", MessageRole.ASSISTANT, "", toolCalls = listOf(call),
        executionSteps = listOf(step), createdAt = 5)
    private fun receipt(parent: String?, content: String) = Message(
        "r-$parent", MessageRole.TOOL, content, parentMessageId = parent, name = call.name,
        toolCallId = call.id, createdAt = 30,
    )
    private val job = BackgroundJob("job-1", "session", BackgroundJobRunner.SHELL, "ls",
        BackgroundJobState.RUNNING, null, 11, null, 30, BackgroundJobExitAction.NONE, null, "job:job-1")
    private fun entry(status: ToolLedgerStatus) = ToolExecutionLedgerEntity(
        "session", "a", "c", call.name, call.name, "", "", true, status, createdAt = 8, updatedAt = 31,
    )

    @Test fun `同一调用的三种来源合并但跨消息复用的调用编号独立`() {
        val failed = """工具执行失败：{"exit_code":7,"stderr":"未找到"}"""
        val response = ExecutionStep("res_s", "error", content = failed, timestamp = 25)
        val rows = projectExecutions(listOf(
            question.copy(name = SessionMessageStore.WAKE_MESSAGE_NAME, id = "hidden"),
            question, assistant.copy(executionSteps = listOf(step, response)),
            question.copy(name = SessionMessageStore.RECORD_MESSAGE_NAME, id = "record"),
            question.copy(id = "q2"), assistant.copy(id = "a2", executionSteps = null),
            receipt(null, """{"exit_code":0,"stdout":"ok"}"""), receipt("a", failed),
        ), emptyList(), emptyList(), false)
        assertThat(rows.map { it.id }.distinct()).hasSize(2)
        val first = rows.single { it.turn == 1 }
        assertThat(first.userMessageId).isEqualTo("q")
        assertThat(first.exitCode).isEqualTo(7)
        assertThat(first.output).isEqualTo("未找到")
        assertThat(first.duration).isEqualTo(15L)
        assertThat(first.status).isEqualTo(ExecutionStatus.FAILED)
        assertThat(rows.single { it.turn == 2 }.status).isEqualTo(ExecutionStatus.DONE)
    }

    @Test fun `前台作业通过步骤归并让出后用同一标识但终态服从真实退出码`() {
        val before = projectExecutions(listOf(question, assistant), listOf(job.copy(originStepId = step.id)),
            emptyList(), true, activeKeys = setOf(step.id)).single()
        assertThat(before.liveKey).isEqualTo(step.id)
        assertThat(before.background).isFalse()
        val message = receipt("a", """{"state":"running","job_id":"job-1"}""")
        val after = projectExecutions(listOf(question, assistant, message),
            listOf(job.copy(state = BackgroundJobState.EXITED, exitCode = 9, endedAtMillis = 60)),
            emptyList(), false, listOf(entry(ToolLedgerStatus.SUCCEEDED))).single()
        assertThat(after.id).isEqualTo(before.id)
        assertThat(after.background).isTrue()
        assertThat(after.job?.id).isEqualTo(job.id)
        assertThat(after.status).isEqualTo(ExecutionStatus.FAILED)
        assertThat(after.exitCode).isEqualTo(9)
        assertThat(after.liveKey).isNull()
        assertThat(after.duration).isEqualTo(49L)
    }

    @Test fun `没有可靠关联的作业和工具结果不继承最近提问`() {
        val rows = projectExecutions(listOf(question, assistant, receipt("missing", """{"exit_code":0}""")),
            listOf(job), emptyList(), false)
        assertThat(rows.single { it.job != null }.turn).isNull()
        assertThat(rows.single { it.userMessageId == "q" }.status).isEqualTo(ExecutionStatus.INTERRUPTED)
        assertThat(rows.none { it.turn != null && it.status == ExecutionStatus.DONE }).isTrue()
    }

    @Test fun `等待授权拒绝取消超时与缺少回执均不伪造成功或退出码`() {
        val pending = assistant.copy(pendingApprovalToolIds = listOf(call.id), executionSteps = null)
        fun status(result: String) = projectExecutions(listOf(question, pending, receipt("a", result)),
            emptyList(), emptyList(), false).single()
        assertThat(status("用户未授权").status).isEqualTo(ExecutionStatus.REJECTED)
        assertThat(status("工具审批已超时。").status).isEqualTo(ExecutionStatus.TIMEOUT)
        assertThat(status("工具执行已取消。").status).isEqualTo(ExecutionStatus.CANCELLED)
        assertThat(status("用户未授权").exitCode).isNull()
        assertThat(projectExecutions(listOf(pending), emptyList(), emptyList(), false).single().status)
            .isEqualTo(ExecutionStatus.WAITING)
        for ((state, expected) in mapOf(ToolLedgerStatus.APPROVED to ExecutionStatus.QUEUED,
            ToolLedgerStatus.RUNNING to ExecutionStatus.RUNNING, ToolLedgerStatus.REJECTED to ExecutionStatus.REJECTED)) {
            val row = projectExecutions(listOf(pending), emptyList(), emptyList(), false, listOf(entry(state))).single()
            assertThat(row.status).isEqualTo(expected)
            assertThat(row.liveKey).isNull()
        }
    }

    @Test fun `配置禁用和运行时权限拒绝没有账本时也不能算成功`() {
        val msg = assistant.copy(toolCalls = listOf(ToolCall("c", "read_file", "{}")), executionSteps = null)
        for (result in listOf(receipt("a", "disabled").copy(id = "tool_shield_1"),
            receipt("a", "blocked").copy(id = "diagnostic_rejected_1"), receipt("a", "ACCESS_DENIED：权限不足"))) {
            val rows = projectExecutions(listOf(msg, result.copy(name = "read_file")), emptyList(), emptyList(), false)
            assertThat(rows.single().status).isEqualTo(ExecutionStatus.REJECTED)
        }
    }

    @Test fun `敏感调用不输出参数正文结果或实时键`() {
        val marker = "sensitiveFixture"
        for ((name, args) in listOf("show_secret" to "{}", "request_secret" to "{}",
            "shell_exec" to """{"capture_secret":{},"command":"$marker"}""",
            "shell_exec" to """{"command":"ls","password":"$marker"}""",
            "shell_exec" to "{broken", "read_file" to """{"path":"$marker"}""")) {
            val msg = assistant.copy(toolCalls = listOf(ToolCall("c", name, args)),
                executionSteps = listOf(step.copy(toolName = name, toolArgs = args)))
            val result = receipt("a", """{"exit_code":0,"stdout":"$marker"}""").copy(name = name)
            val rows = projectExecutions(listOf(msg, result), emptyList(), emptyList(), false)
            assertThat(rows.toString()).doesNotContain(marker)
            assertThat(rows.all { it.output == null }).isTrue()
        }
        assertThat(executionText("TOKEN=$marker")).doesNotContain(marker)
    }

    @Test fun `控制作业的工具回执不会认领它查询的作业`() {
        val request = assistant.copy(toolCalls = listOf(ToolCall("c", "job_status", """{"job_id":"job-1"}""")),
            executionSteps = null)
        val result = receipt("a", """{"state":"running","job_id":"job-1","runner":"shell"}""")
            .copy(name = "job_status")
        val rows = projectExecutions(listOf(request, result), listOf(job), emptyList(), false)
        assertThat(rows).hasSize(2)
        assertThat(rows.single { it.job == null }.status).isEqualTo(ExecutionStatus.DONE)
        assertThat(rows.single { it.job != null }.status).isEqualTo(ExecutionStatus.RUNNING)
    }

    @Test fun `恶意或不完整的回执不能宣告成功或触发输出`() {
        val failed = receipt("a", """{"exit_code":0,"stdout":"sensitiveFixture"}""").copy(id = "secret_result_1")
        val rows = projectExecutions(listOf(assistant, failed), emptyList(), emptyList(), false)
        assertThat(rows.toString()).doesNotContain("sensitiveFixture")
        val body = """{"timed_out":true,"exit_code":0}"""
        val timed = projectExecutions(listOf(assistant, receipt("a", body)), emptyList(), emptyList(), false)
        assertThat(timed.single().status).isEqualTo(ExecutionStatus.TIMEOUT)
        val noCode = projectExecutions(listOf(assistant, receipt("a", "{}")), emptyList(), emptyList(), false)
        assertThat(noCode.single().status).isEqualTo(ExecutionStatus.UNKNOWN)
        val command = """{"command":"cat .env"}"""
        val unsafe = assistant.copy(toolCalls = listOf(call.copy(arguments = command)),
            executionSteps = listOf(step.copy(toolArgs = command)))
        val output = receipt("a", """{"exit_code":0,"stdout":"sensitiveFixture"}""")
        assertThat(projectExecutions(listOf(unsafe, output), emptyList(), emptyList(), false).toString())
            .doesNotContain("sensitiveFixture")
    }

    @Test fun `Git 以独立参数保存且普通工具只返回名称`() {
        val git = ToolCall("g", "git_exec", """{"args":["status","--short"]}""")
        val request = assistant.copy(toolCalls = listOf(git), executionSteps = null)
        val row = projectExecutions(listOf(request), emptyList(), emptyList(), true).single()
        assertThat(row.command).isEqualTo("git status --short")
        assertThat(row.status).isEqualTo(ExecutionStatus.QUEUED)
    }

    @Test fun `定时触发历史与计划各自独立且没有计划正文`() {
        val task = ScheduledTask("t", "session", "定时检查", "privatePrompt", ScheduleTrigger.Interval(5),
            false, false, true, 500, 1, null, null, 1, ScheduleRunResult.COMPLETED, 0)
        val trigger = question.copy(name = SystemTriggerMessage.MESSAGE_NAME, content = SystemTriggerMessage.compose(
            SystemTurnRequest("session", SystemTurnKind.SCHEDULE, task.id, task.name, task.prompt),
            OffsetDateTime.parse("2026-01-01T10:00:00Z")))
        val rows = projectExecutions(listOf(trigger, assistant), emptyList(), listOf(task), true)
        assertThat(rows).hasSize(2)
        assertThat(rows.all { it.timed }).isTrue()
        assertThat(rows.single { it.schedule != null }.status).isEqualTo(ExecutionStatus.SCHEDULED)
        assertThat(rows.toString()).doesNotContain(task.prompt)
        assertThat(projectExecutions(emptyList(), emptyList(), listOf(task.copy(enabled = false)), false).single().status)
            .isEqualTo(ExecutionStatus.PAUSED)
    }

    @Test fun `摘要投影跳过大段输出脱敏同时保持计数状态标题与隐私过滤一致`() {
        val cache = ExecutionProjectionCache(maxEntries = 16)
        val okCall = ToolCall("c-ok", "shell_exec", """{"command":"ls -la","title":"列出文件"}""")
        val okStep = ExecutionStep("s-ok", "tool_call", okCall.name, okCall.arguments, okCall.id, timestamp = 10)
        val secretCall = ToolCall("c-sec", "show_secret", "{}")
        val secretStep = ExecutionStep("s-sec", "tool_call", secretCall.name, secretCall.arguments, secretCall.id, timestamp = 20)
        val msg = Message(
            id = "a-summary",
            role = MessageRole.ASSISTANT,
            content = "",
            toolCalls = listOf(okCall, secretCall),
            executionSteps = listOf(okStep, secretStep),
            createdAt = 5,
        )
        val okReceipt = Message(
            id = "r-ok",
            role = MessageRole.TOOL,
            content = """{"exit_code":0,"stdout":"line1\nline2"}""",
            parentMessageId = "a-summary",
            name = "shell_exec",
            toolCallId = "c-ok",
            createdAt = 30,
        )
        val messages = listOf(question, msg, okReceipt)

        val summaryRows = projectExecutions(messages, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.SUMMARY, cache = cache)
        val fullRows = projectExecutions(messages, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.FULL, cache = cache)

        assertThat(summaryRows).hasSize(1)
        assertThat(fullRows).hasSize(1)
        assertThat(summaryRows.single().id).isEqualTo(fullRows.single().id)
        assertThat(summaryRows.single().title).isEqualTo(fullRows.single().title)
        assertThat(summaryRows.single().status).isEqualTo(fullRows.single().status)
        assertThat(summaryRows.single().turn).isEqualTo(fullRows.single().turn)
        assertThat(summaryRows.single().output).isNull()
        assertThat(fullRows.single().output).isEqualTo("line1\nline2")
    }

    @Test fun `ExecutionProjectionCache 命中复用已脱敏行并在内容变化或超出上限时失效淘汰`() {
        val cache = ExecutionProjectionCache(maxEntries = 2)
        val messages = listOf(question, assistant, receipt("a", """{"exit_code":0,"stdout":"cached"}"""))

        val first = projectExecutions(messages, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.FULL, cache = cache)
        val second = projectExecutions(messages, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.FULL, cache = cache)
        assertThat(second.single()).isSameInstanceAs(first.single())
        assertThat(cache.size()).isEqualTo(1)

        // 内容变化后签名失效，重新投影出新输出。
        val updated = listOf(question, assistant, receipt("a", """{"exit_code":0,"stdout":"changed"}"""))
        val third = projectExecutions(updated, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.FULL, cache = cache)
        assertThat(third.single().output).isEqualTo("changed")
        assertThat(cache.size()).isEqualTo(2)

        // 超过 maxEntries=2 时按 LRU 淘汰最久未用条目。
        val another = listOf(question, assistant, receipt("a", """{"exit_code":0,"stdout":"evict"}"""))
        projectExecutions(another, emptyList(), emptyList(), false, mode = ExecutionProjectionMode.FULL, cache = cache)
        assertThat(cache.size()).isEqualTo(2)
    }
}
