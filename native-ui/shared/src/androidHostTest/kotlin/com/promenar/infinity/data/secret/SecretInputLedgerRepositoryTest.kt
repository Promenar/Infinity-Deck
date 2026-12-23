package com.promenar.infinity.data.secret

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.InteractiveInputReconciler
import com.promenar.infinity.domain.secret.*
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import com.promenar.infinity.domain.trigger.SystemTurnKind
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.ui.chat.manager.skills.RequestSecretSkill
import com.promenar.infinity.ui.chat.manager.skills.SecretRequestProtocol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], manifest = Config.NONE)
class SecretInputLedgerRepositoryTest {
    private lateinit var db: InfinityDatabase
    private lateinit var ledger: SecretInputLedgerRepository
    private var now = 100L
    private val writes = mutableListOf<ByteArray>()
    private val destinations = object : SecretDestinationWriter {
        override suspend fun describe(sessionId: String, destination: SecretDestination) = when (destination) {
            is SecretDestination.SshHost -> throw SecretIoFailure("SECRET_SSH_HOST_NOT_FOUND")
            is SecretDestination.ProviderApiKey -> throw SecretIoFailure("SECRET_PROVIDER_NOT_FOUND")
            is SecretDestination.JobInput -> throw SecretIoFailure("SECRET_JOB_NOT_FOUND")
            else -> SecretDestinationInfo("本会话环境变量", false, false)
        }
        override suspend fun write(sessionId: String, destination: SecretDestination, value: ByteArray, username: String?) {
            writes += value.copyOf()
        }
        override suspend fun satisfiedByGitHubLogin(destination: SecretDestination) = githubLoginSaved
    }
    private var githubLoginSaved = false
    private val call = ToolCall("secret", "request_secret", """{"purpose":"登录","kind":"token","destination":{"type":"session_env","name":"TEST_TOKEN"}}""")

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        ledger = SecretInputLedgerRepository(db, destinations, clock = { now })
        db.sessionDao().insert(SessionEntity(id = "s", agentId = "a", createdAt = 1, updatedAt = 1))
        db.messageDao().insert(Message(id = "u", role = MessageRole.USER, content = "处理任务", createdAt = 1).toEntity("s"))
        db.messageDao().insert(Message(id = "m", role = MessageRole.ASSISTANT, content = "", parentMessageId = "u", createdAt = 2).toEntity("s"))
    }
    @After fun cleanup() { db.close(); writes.forEach { it.fill(0) } }
    private suspend fun create(calls: List<ToolCall> = listOf(call)) = ledger.createBatch("s", "m", calls, RequestSecretSkill().toProtocolTool())

    @Test fun `校准恢复保密请求身份与去向且沿用历史时间`() = runBlocking {
        val expected = checkNotNull(create().pending)
        val entries = db.toolExecutionLedgerDao()
        val original = checkNotNull(entries.get("s", "m", call.id))
        entries.deleteBySession("s")

        InteractiveInputReconciler(db) { now }.reconcile()

        val rebuilt = checkNotNull(entries.get("s", "m", call.id))
        assertThat(rebuilt.copy(createdAt = original.createdAt)).isEqualTo(original)
        val restored = checkNotNull(ledger.pending("s"))
        assertThat(restored).isEqualTo(expected.copy(expiresAtMillis = 2L + SecretIoLimits.INPUT_TIMEOUT_MILLIS))
        assertThat(writes).isEmpty()
    }

    @Test fun `提交只持久化状态并复用提问续跑入口且清零输入`() = runBlocking {
        val pending = create().pending!!
        val value = "synthetic-credential-for-test".toCharArray()
        assertThat(ledger.submit(pending, value, null)).isInstanceOf(SecretInputOutcome.Saved::class.java)
        assertThat(value.all { it == '\u0000' }).isTrue()
        assertThat(writes.single().decodeToString()).isEqualTo("synthetic-credential-for-test")
        val resume = AskUserLedgerRepository(db).resumption("s")!!
        assertThat(resume.result.name).isEqualTo("request_secret")
        assertThat(resume.result.content).contains("saved")
        assertThat(AskUserLedgerRepository(db).consumeResumption("s", resume.assistant.id)).isTrue()
        db.openHelper.readableDatabase.query("SELECT content, tool_calls FROM messages").use { cursor ->
            while (cursor.moveToNext()) for (i in 0 until cursor.columnCount) {
                assertThat(cursor.getString(i).orEmpty()).doesNotContain("synthetic-credential-for-test")
            }
        }
        db.openHelper.readableDatabase.query("SELECT * FROM tool_execution_ledger").use { cursor ->
            while (cursor.moveToNext()) for (i in 0 until cursor.columnCount) {
                assertThat(cursor.getString(i).orEmpty()).doesNotContain("synthetic-credential-for-test")
            }
        }
    }

    @Test fun `浏览器登录GitHub只在已有登录凭据时结束请求且不写值`() = runBlocking {
        val pending = create().pending!!
        assertThat(ledger.completeWithGitHubLogin(pending)).isNull()
        assertThat(ledger.pending("s")).isEqualTo(pending)
        githubLoginSaved = true
        assertThat(ledger.completeWithGitHubLogin(pending)).isInstanceOf(SecretInputOutcome.Saved::class.java)
        assertThat(writes).isEmpty()
        assertThat(ledger.pending("s")).isNull()
        assertThat(AskUserLedgerRepository(db).resumption("s")!!.result.content).contains("saved")
        assertThat(ledger.completeWithGitHubLogin(pending)).isNull()
    }

    @Test fun `过期引用不写入并清零输入`() = runBlocking {
        val pending = create().pending!!
        assertThat(ledger.cancel(pending)).isEqualTo(SecretInputOutcome.Cancelled)
        val value = "synthetic".toCharArray()
        assertThat(ledger.submit(pending, value, null)).isNull()
        assertThat(value.all { it == '\u0000' }).isTrue()
        assertThat(writes).isEmpty()
    }

    @Test fun `同步取消后同轮拒绝且新用户轮次恢复申请`() = runBlocking {
        assertCancelledTurnRejected(async = false)
    }

    @Test fun `异步取消后同轮拒绝且新用户轮次恢复申请`() = runBlocking {
        assertCancelledTurnRejected(async = true)
    }

    private suspend fun assertCancelledTurnRejected(async: Boolean) {
        val request = if (async) call.copy(arguments = call.arguments.dropLast(1) + ""","wait":false}""") else call
        val pending = checkNotNull(create(listOf(request)).pending)
        assertThat(ledger.cancel(pending)).isEqualTo(SecretInputOutcome.Cancelled)
        val cancelledMessages = db.messageDao().getBySession("s")
        assertThat(hasCancelledSecretInputInCurrentTurn(cancelledMessages.map { it.toDomain() })).isTrue()
        assertThat(finishedSecretRequests(cancelledMessages).single().outcome).isEqualTo(SecretInputOutcome.Cancelled)
        if (!async) {
            val resume = checkNotNull(AskUserLedgerRepository(db).resumption("s"))
            assertThat(resume.result.content).isEqualTo("""{"type":"cancelled"}""")
            assertThat(AskUserLedgerRepository(db).consumeResumption("s", resume.assistant.id)).isTrue()
        } else {
            val outcome = cancelledMessages.single { it.name == "interactive_outcome" }
            now++
            val delivery = Message("delivery", MessageRole.USER, SystemTriggerMessage.compose(
                SystemTurnRequest("s", SystemTurnKind.SESSION_MESSAGE, "interactive:s", "用户交互结果",
                    outcome.content, deliveryIds = listOf(outcome.id), consumerAssistantId = "m"),
                java.time.OffsetDateTime.parse("2026-12-23T00:00:00Z"),
            ), name = SystemTriggerMessage.INTERACTIVE_DELIVERY_NAME, createdAt = now)
            db.messageDao().insert(delivery.toEntity("s"))
            assertThat(hasCancelledSecretInputInCurrentTurn(listOf(cancelledMessages.first().toDomain(), delivery))).isTrue()
            assertThat(hasCancelledSecretInputInCurrentTurn(db.messageDao().getBySession("s").map { it.toDomain() })).isTrue()
        }

        now += 10
        db.messageDao().insert(Message("retry", MessageRole.ASSISTANT, "", parentMessageId = "u", createdAt = now).toEntity("s"))
        val tool = RequestSecretSkill().toProtocolTool()
        for ((index, available) in listOf(tool, null).withIndex()) {
            now++
            val retry = request.copy(id = "retry-$index")
            val rejected = ledger.createBatch("s", "retry", listOf(retry), available)
            assertThat(rejected.pending).isNull()
            assertThat(rejected.messages.single().content).isEqualTo(SecretRequestProtocol.failure("SECRET_CANCELLED_IN_TURN"))
            assertThat(rejected.messages.single().content).contains("请勿重试")
            val entry = checkNotNull(db.toolExecutionLedgerDao().get("s", "retry", retry.id))
            assertThat(entry.status).isEqualTo(ToolLedgerStatus.FAILED)
            assertThat(entry.error).isEqualTo("SECRET_CANCELLED_IN_TURN")
            assertThat(db.sessionDao().getById("s")!!.loopStatus).isNotEqualTo("waiting_for_input")
        }
        assertThat(db.toolExecutionLedgerDao().getWaitingInteractions("s")).isEmpty()
        assertThat(ledger.pending("s")).isNull()

        now++
        db.messageDao().insert(Message("u2", MessageRole.USER, "新任务", createdAt = now).toEntity("s"))
        now++
        db.messageDao().insert(Message("m2", MessageRole.ASSISTANT, "", parentMessageId = "u2", createdAt = now).toEntity("s"))
        val nextMessages = db.messageDao().getBySession("s")
        assertThat(hasCancelledSecretInputInCurrentTurn(nextMessages.map { it.toDomain() })).isFalse()
        assertThat(hasCancelledSecretInputInTurn(nextMessages, "retry")).isTrue()
        assertThat(hasCancelledSecretInputInTurn(nextMessages, "m2")).isFalse()
        assertThat(ledger.createBatch("s", "m2", listOf(request.copy(id = "next")), tool).pending).isNotNull()
        assertThat(writes).isEmpty()
    }

    @Test fun `取消判定只识别保密输入的结构化取消回执`() {
        val user = Message("u", MessageRole.USER, "任务")
        val result = Message("r", MessageRole.TOOL, """{"type":"cancelled"}""", name = "request_secret")
        assertThat(hasCancelledSecretInputInCurrentTurn(listOf(user, result))).isTrue()
        listOf(
            result.copy(name = "ask_user"),
            result.copy(role = MessageRole.ASSISTANT),
            result.copy(content = """{"type":"expired"}"""),
            result.copy(content = """{"type":"saved","destination":"session_env"}"""),
            result.copy(content = "cancelled"),
            result.copy(content = SecretRequestProtocol.failure("SECRET_INPUT_UNAVAILABLE")),
            result.copy(role = MessageRole.SYSTEM, name = "interactive_outcome",
                content = """{"tool":"ask_user","result":{"type":"cancelled"}}"""),
            result.copy(role = MessageRole.SYSTEM, name = "interactive_outcome",
                content = """{"tool":"request_secret","result":"cancelled"}"""),
        ).forEach { assertThat(hasCancelledSecretInputInCurrentTurn(listOf(user, it))).isFalse() }
    }

    @Test fun `重建账本保留待输入并在期限后创建过期结果`() = runBlocking {
        val pending = create().pending!!
        assertThat(SecretInputLedgerRepository(db, destinations, clock = { now }).pending("s")).isEqualTo(pending)
        now = pending.expiresAtMillis
        ledger.expirePending()
        assertThat(ledger.pending("s")).isNull()
        assertThat(AskUserLedgerRepository(db).resumption("s")!!.result.content).contains("expired")
        assertThat(writes).isEmpty()
    }

    @Test fun `不存在的去向立即失败且无等待状态`() = runBlocking {
        listOf(
            """{"type":"ssh_host","hostId":"missing","field":"password"}""" to "SECRET_SSH_HOST_NOT_FOUND",
            """{"type":"provider_api_key","providerId":"missing"}""" to "SECRET_PROVIDER_NOT_FOUND",
            """{"type":"job_input","jobId":"missing"}""" to "SECRET_JOB_NOT_FOUND",
        ).forEachIndexed { index, (destination, error) ->
            val invalid = call.copy(id = "missing-$index", arguments = """{"purpose":"登录","destination":$destination}""")
            val result = create(listOf(invalid))
            assertThat(result.pending).isNull()
            assertThat(result.messages.single().content).contains(error)
        }
        assertThat(db.sessionDao().getById("s")!!.loopStatus).isNotEqualTo("waiting_for_input")
    }

    @Test fun `空值与超限失败保留等待且可重试`() = runBlocking {
        val pending = create().pending!!
        assertThat(ledger.submit(pending, CharArray(0), null)).isInstanceOf(SecretInputOutcome.Failed::class.java)
        val large = CharArray(SecretIoLimits.MAX_SECRET_BYTES + 1) { 'x' }
        assertThat(ledger.submit(pending, large, null)).isInstanceOf(SecretInputOutcome.Failed::class.java)
        assertThat(large.all { it == '\u0000' }).isTrue()
        assertThat(ledger.pending("s")).isEqualTo(pending)
        assertThat(writes).isEmpty()
    }

    @Test fun `同轮多个保密请求只接受第一个其它调用失败`() = runBlocking {
        val result = create(listOf(call, call.copy(id = "second"), ToolCall("other", "shell_exec", "{}")))
        assertThat(result.pending!!.toolCallId).isEqualTo("secret")
        assertThat(result.messages).hasSize(2)
        assertThat(writes).isEmpty()
    }

    @Test fun `ask_user批次优先且拒绝保密请求`() = runBlocking {
        val ask = ToolCall("ask", "ask_user", """{"questions":[{"header":"方案","question":"选择","options":[{"label":"甲"},{"label":"乙"}]}]}""")
        val result = AskUserLedgerRepository(db).createBatch("s", "m", listOf(call, ask), AskUserTool().toProtocolTool())
        assertThat(result.pending!!.toolCallId).isEqualTo("ask")
        assertThat(result.messages.single().content).contains("ASK_USER_BATCH_NOT_EXECUTED")
        assertThat(ledger.pending("s")).isNull()
    }

    @Test fun `参数规范严格拒绝未知字段空目的及非法槽位`() {
        assertThat(SecretRequestProtocol.decode(call.arguments)).isNotNull()
        listOf("{}", call.arguments.replace("登录", ""), call.arguments.replace("TEST_TOKEN", "bad-name"),
            call.arguments.replace("\"purpose\"", "\"unexpected\"")).forEach {
            assertThat(runCatching { SecretRequestProtocol.decode(it) }.isFailure).isTrue()
        }
    }

    @Test fun `删除会话后待输入消失且过期引用不会写入`() = runBlocking {
        val pending = create().pending!!
        AskUserLedgerRepository(db).cancel("s")
        assertThat(db.messageDao().getBySession("s").last { it.role == "tool" }.content).contains("cancelled")
        db.sessionDao().deleteById("s")
        assertThat(ledger.pending("s")).isNull()
        val value = "synthetic-deleted".toCharArray()
        assertThat(ledger.submit(pending, value, null)).isNull()
        assertThat(value.all { it == '\u0000' }).isTrue()
        assertThat(writes).isEmpty()
    }

    @Test fun `会话记录恢复已结束请求的回执且不含值`() = runBlocking {
        assertThat(ledger.observeHistory("s").first()).isEmpty()
        val pending = create().pending!!
        assertThat(ledger.observeHistory("s").first()).isEmpty()
        ledger.submit(pending, "synthetic-history-value".toCharArray(), null)
        val saved = ledger.observeHistory("s").first().single()
        assertThat(saved).isEqualTo(SecretInputRecord("s", "m", "secret", SecretInputOutcome.Saved("session_env"), "本会话环境变量", null))
        assertThat(saved.toString()).doesNotContain("synthetic-history-value")
    }

    @Test fun `去向不可用时回执退回参数描述且参数被拒的失败不进入回执`() = runBlocking {
        val calls = listOf(
            ToolCall("job", "request_secret", """{"purpose":"输入口令","destination":{"type":"job_input","jobId":"job-7"}}"""),
            ToolCall("git", "request_secret", """{"purpose":"登录","destination":{"type":"git_credential","host":"Git.Example.Invalid","username":"synthetic-user"}}"""),
            ToolCall("rejected", "request_secret", """{"purpose":"","destination":{"type":"session_env","name":"X"}}"""),
        )
        db.messageDao().insert(Message(id = "m2", role = MessageRole.ASSISTANT, content = "", parentMessageId = "u",
            toolCalls = calls, createdAt = 3).toEntity("s"))
        listOf("job" to """{"type":"expired"}""", "git" to """{"type":"cancelled"}""",
            "rejected" to SecretRequestProtocol.failure("SECRET_INVALID_ARGUMENTS")).forEachIndexed { index, (id, content) ->
            db.messageDao().insert(Message(id = "r$index", role = MessageRole.TOOL, content = content, toolCallId = id,
                name = "request_secret", parentMessageId = "m2", createdAt = 4L + index).toEntity("s"))
        }
        val history = ledger.observeHistory("s").first()
        assertThat(history.map { it.toolCallId to it.outcome }).containsExactly(
            "job" to SecretInputOutcome.Expired, "git" to SecretInputOutcome.Cancelled).inOrder()
        assertThat(history[0].destinationLabel).isEqualTo("后台任务 job-7 的终端")
        assertThat(history[1].username).isEqualTo("synthetic-user")
    }
    @Test fun `保密取消只处理本工具并复用阻塞配对`() = runBlocking {
        val pending = create().pending!!
        assertThat(ledger.cancelForSession("s").single().toolCallId).isEqualTo(pending.toolCallId)
        assertThat(ledger.cancelForSession("s")).isEmpty()
        val question = ToolCall("ask", "ask_user", """{"questions":[{"header":"方案","question":"选择","options":[{"label":"甲"},{"label":"乙"}]}]}""")
        val ask = AskUserLedgerRepository(db)
        val expected = ask.createBatch("s", "m", listOf(question), AskUserTool().toProtocolTool()).pending!!
        assertThat(ledger.cancelForSession("s")).isEmpty()
        assertThat(ask.pending("s")).isEqualTo(expected)
    }

    @Test fun `新保密请求创建中断不会关闭同会话旧异步请求`() = runBlocking {
        val async = call.copy(arguments = call.arguments.dropLast(1) + ""","wait":false}""")
        val existing = create(listOf(async)).pending!!
        assertThat(create(listOf(async.copy(id = "new-call"))).pending).isNull()
        assertThat(ledger.cancelForSession("s", existing.assistantMessageId, "new-call")).isEmpty()
        assertThat(ledger.pending("s")).isEqualTo(existing)
    }

    @Test fun `异步过期只写持久回传且重建可读取回执`() = runBlocking {
        val async = call.copy(arguments = call.arguments.dropLast(1) + ""","wait":false}""")
        assertThat(SecretRequestProtocol.decode(call.arguments).wait).isTrue()
        assertThat(runCatching { SecretRequestProtocol.decode(async.arguments.replace("false", "\"false\"")) }.isFailure).isTrue()
        val created = create(listOf(async))
        val pending = created.pending!!
        assertThat(pending.isAsync).isTrue()
        assertThat(created.messages.single().content).contains("pending")
        now = pending.expiresAtMillis
        ledger.expirePending()
        ledger.expirePending()
        val rebuilt = SecretInputLedgerRepository(db, destinations, clock = { now })
        assertThat(rebuilt.pending("s")).isNull()
        assertThat(rebuilt.observeHistory("s").first().single().outcome).isEqualTo(SecretInputOutcome.Expired)
        assertThat(db.messageDao().getBySession("s").filter { it.role == "tool" }).hasSize(1)
        assertThat(AskUserLedgerRepository(db).resumption("s")).isNull()
    }

    @Test fun `保密取消已回答阻塞请求保留唯一已保存结果`() = runBlocking {
        val pending = create().pending!!
        ledger.submit(pending, "synthetic".toCharArray(), null)
        val resume = AskUserLedgerRepository(db).resumption("s")!!
        assertThat(ledger.cancelForSession("s")).isEmpty()
        assertThat(AskUserLedgerRepository(db).resumption("s")).isNull()
        assertThat(db.messageDao().getById(resume.assistant.id)!!.status).isEqualTo("cancelled")
        assertThat(db.messageDao().getBySession("s").filter { it.role == "tool" }.single().id).isEqualTo(resume.result.id)
    }

}
