package com.promenar.infinity.data.rag

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.AgentRetrievalMode
import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.generation.DefaultChatGenerationContentStrategy
import com.promenar.infinity.data.generation.DefaultChatGenerationRuntime
import com.promenar.infinity.data.generation.DefaultSessionToolResolver
import com.promenar.infinity.data.knowledge.KnowledgeCatalogSource
import com.promenar.infinity.data.knowledge.KnowledgeSearchData
import com.promenar.infinity.data.knowledge.KnowledgeTurnState
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.dao.VectorDao
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagRetrievalTrace
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolToolFunction
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.session.EditedUserMessagePayload
import com.promenar.infinity.domain.generation.GenerationPreparationOutcome
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.GenerationSnapshot
import com.promenar.infinity.domain.generation.GenerationTerminalStatus
import com.promenar.infinity.domain.generation.GenerationToolCall
import com.promenar.infinity.domain.generation.GenerationToolDecision
import com.promenar.infinity.domain.ports.MemorySearchPort
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.ContextBuilderParams
import com.promenar.infinity.ui.chat.manager.KgContextResult
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.SkillRegistry
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeSearchSkill
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.nio.ByteBuffer
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@OptIn(ExperimentalCoroutinesApi::class)
class RegenerateMemoryIsolationTest {
    private lateinit var db: InfinityDatabase
    private lateinit var graph: GraphStore
    private lateinit var memory: MemoryManager
    private lateinit var rag: MemoryManagerRagAdapter
    private lateinit var kg: PersistentGraphKgProvider
    private val now = Instant.parse("2026-12-15T12:00:00Z").toEpochMilli()
    private val yesterday = now - 86_400_000
    private val options = RagOptions(enableMemory = true, enableDocs = false, enableKnowledgeGraph = true)
    private val config = RagConfiguration(
        enableHybridSearch = true, enableQueryRewrite = false, enableRerank = false,
        memoryThreshold = 0.5f, memoryLimit = 10, rerankTopK = 20, kgJitFallbackEnabled = false,
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        graph = GraphStore(db)
        val embedding = mockk<EmbeddingClient> {
            every { isConfigured } returns true
            every { hasLocalFallback } returns false
            coEvery { embedQuery(any()) } returns (floatArrayOf(1f, 0f) to null)
        }
        memory = MemoryManager(VectorStore(db.vectorDao(), db.kgNodeDao(), db.kgEdgeDao(), db.kgEvidenceDao()),
            KeywordSearcher(db.vectorDao()), graph, embedding, ragConfig = config, clock = { now }, zone = { ZoneOffset.UTC })
        rag = MemoryManagerRagAdapter(memory)
        kg = PersistentGraphKgProvider(graph, noJit()) { config }
    }

    @After fun tearDown() = db.close()

    @Test fun `单轮重生成隔离向量全文状态和时间召回，取消后原数据恢复可读`() = runTest {
        createSession()
        turn(1, yesterday)
        vector("semantic", "memory", "语义记忆", "u1", "a1")
        vector("event", "summary", "事件摘要", "u1", "a1", extra = ""","kind":"event"""")
        vector("lexical", "memory", "needle 纯关键词命中", "u1", null, similar = false)
        vector("timeline", "memory", "只在时段内召回", null, "a1", similar = false)
        state(1)
        relation("旧关系", KgScope(sessionId = SESSION, messageId = "a1"))

        val before = retrieve("needle")
        assertThat(before.references.map { it.id }).containsExactly("semantic", "event", "lexical", "state1")
        assertThat(retrieve(RECALL_QUERY).references.map { it.id }).contains("timeline")
        assertThat(db.vectorDao().searchFtsConversationBySession("needle", SESSION).map { it.id }).containsExactly("lexical")
        val excluded = setOf("u1", "a1")
        for (query in listOf("needle", RECALL_QUERY)) {
            val hidden = retrieve(query, excluded)
            assertThat(hidden.trace?.outcome).isEqualTo(RagRetrievalTrace.OUTCOME_EMPTY)
            assertThat(hidden.context).isEmpty()
            assertThat(hidden.references).isEmpty()
        }
        val session = session()
        val params = ContextBuilderParams(
            sessionId = SESSION,
            content = "needle",
            assistantMsgId = "new",
            session = session,
            ragOptions = options,
        )
        val builder = ContextBuilder(ragProvider = rag, kgProvider = kg)
        assertThat(builder.buildContext(params).turnContext).contains("旧关系")
        val context = builder.buildContext(params.copy(excludedMessageIds = excluded))
        assertThat(context.turnContext).doesNotContain("Retrieved Context")
        assertThat(context.turnContext).doesNotContain("Knowledge Graph Relations")
        assertThat(context.ragReferences).isEmpty()
        assertThat(context.kgPaths).isEmpty()

        assertThat(db.messageDao().getById("a1")).isNotNull()
        assertThat(db.vectorDao().getById("lexical")?.stale).isEqualTo(false)
        assertThat(retrieve("needle").references).isEqualTo(before.references)
        assertThat(kg.retrieveContext("needle", SESSION, emptyList(), options).context).contains("旧关系")
    }

    @Test fun `从第二轮重生成时保留第一轮，状态回落至保留轮次`() = runTest {
        createSession()
        for (number in 1..3) {
            turn(number, yesterday + number * 10_000L)
            vector("memory$number", "memory", "needle 记忆$number", "u$number", "a$number")
            vector("event$number", "summary", "needle 事件$number", "u$number", "a$number")
            state(number)
        }
        vector("tool", "memory", "needle 工具结果", null, "t2")
        val excluded = setOf("u2", "a2", "t2", "u3", "a3", "t3")
        assertThat(retrieve("needle").references.map { it.id }).contains("state3")
        assertThat(retrieve(RECALL_QUERY, excluded).references.map { it.id }).containsExactly("memory1", "event1", "state1")
        assertThat(retrieve("needle", excluded).references.map { it.id }).containsExactly("memory1", "event1", "state1")

        val failingFts = object : VectorDao by db.vectorDao() {
            override suspend fun searchFtsConversationBySession(query: String, sessionId: String): List<VectorEntity> =
                error("模拟全文索引不可用")
        }
        for (dao in listOf(db.vectorDao(), failingFts)) {
            val searcher = KeywordSearcher(dao)
            assertThat(searcher.searchScoped("needle", 20, ConversationReach.Session(SESSION), null).map { it.id })
                .containsAtLeast("memory2", "event3", "tool")
            assertThat(searcher.searchScoped("needle", 20, ConversationReach.Session(SESSION), null,
                excludedMessageIds = excluded).map { it.id }).containsExactly("memory1", "event1")
        }
    }

    @Test fun `图谱过滤种子和边证据，保留文档与其他轮次并恢复原权重`() = runTest {
        createSession()
        turn(1, yesterday)
        turn(2, yesterday + 10_000)
        val documentId = "document-fixture"
        val keep = KgScope(sessionId = SESSION, messageId = "a1")
        val replace = KgScope(sessionId = SESSION, messageId = "t2")
        relation("保留关系", keep, weight = 0.2)
        relation("保留关系", replace, weight = 0.9)
        relation("被替换关系", replace, target = "staleonly")
        relation("文档关系", KgScope(docId = documentId))
        val store = GraphRetrievalStore(db)
        val scope = KgRetrievalScope(SESSION, documentIds = listOf(documentId))
        val excluded = setOf("u2", "a2", "t2")
        val isolated = scope.copy(excludedMessageIds = excluded)
        val paths = store.retrieve("needle", isolated).paths
        assertThat(paths.map { it.edges.single().relation }).containsExactly("保留关系", "文档关系")
        val retained = paths.single { it.edges.single().relation == "保留关系" }
        assertThat(retained.evidenceCount).isEqualTo(1)
        assertThat(retained.edges.single().weight).isEqualTo(0.2)
        assertThat(paths.single { it.sourceDocumentIds.isNotEmpty() }.sourceDocumentIds).containsExactly(documentId)
        assertThat(store.retrieve("staleonly", isolated).seedCount).isEqualTo(0)
        assertThat(store.retrieve("staleonly", scope).seedCount).isEqualTo(1)
        val restored = store.retrieve("needle", scope).paths.single { it.edges.single().relation == "保留关系" }
        assertThat(restored.evidenceCount).isEqualTo(2)
        assertThat(restored.edges.single().weight).isEqualTo(0.9)
    }

    @Test fun `联合即时图谱缺少轮次归属时屏蔽整组，独立文档证据继续可见`() = runTest {
        createSession()
        turn(1, yesterday)
        val memorySource = KgScope(sessionId = SESSION, taskId = "joint")
        val documentSource = memorySource.copy(docId = "joint-doc")
        relation("联合即时关系", memorySource, sourceType = "jit")
        relation("联合即时关系", documentSource, sourceType = "jit")
        relation("独立文档关系", KgScope(docId = "joint-doc"))
        val store = GraphRetrievalStore(db)
        val scope = KgRetrievalScope(SESSION, documentIds = listOf("joint-doc"))
        val excluded = scope.copy(excludedMessageIds = setOf("u1", "a1"))
        assertThat(store.retrieve("needle", excluded).paths.map { it.edges.single().relation }).containsExactly("独立文档关系")
        assertThat(store.retrieve("needle", scope).paths.map { it.edges.single().relation })
            .containsExactly("独立文档关系", "联合即时关系")
    }

    @Test fun `即时抽取只接收未被替换的召回片段`() = runTest {
        createSession()
        turn(1, yesterday)
        turn(2, yesterday + 10_000)
        vector("keep", "memory", "保留片段", "u1", "a1")
        vector("replace", "memory", "替换片段", "u2", null)
        val references = listOf(RagReference("keep", "保留片段"), RagReference("replace", "替换片段"))
        var input = emptyList<RagReference>()
        val jit = object : KgProvider {
            override suspend fun extractContext(query: String, sessionId: String, topKResults: List<RagReference>): KgContextResult {
                input = topKResults
                return KgContextResult("")
            }
        }
        val provider = PersistentGraphKgProvider(graph, jit) { config.copy(kgJitFallbackEnabled = true) }
        provider.retrieveWithScope("needle", SESSION, references, options, scope = null,
            forTool = false, excludedMessageIds = setOf("u2", "a2"))
        assertThat(input.map { it.id }).containsExactly("keep")
    }

    @Test fun `运行时准备和主动检索隔离旧回复，取消后知识工具恢复原命中`() = runTest {
        createSession()
        turn(1, yesterday)
        message("new", "assistant", "", now, "u1")
        vector("old-user-anchor", "memory", "needle 旧记忆", "u1", null)
        relation("旧工具关系", KgScope(sessionId = SESSION, messageId = "t1"))

        val store = ChatStore().apply { upsertSession(session()) }
        val catalog = mockk<KnowledgeCatalogSource> { coEvery { documentLocation(any(), any()) } returns null }
        val skill = KnowledgeSearchSkill({ store.getSession(it) },
            { AgentRetrievalConfig(retrievalMode = AgentRetrievalMode.BOTH) }, catalog, rag, kg, KnowledgeTurnState())
        val args = buildJsonObject { put("query", "needle") }
        val callContext = object : SkillExecutionContext {
            override val sessionId = SESSION
            override val agentId = "agent"
            override val workspaceRootUuid = "root"
            override val workspacePath: String? = null
            override val assistantMessageId = "new"
            override val toolStepId = "lookup"
        }
        var toolResult: KnowledgeSearchData? = null
        val executor = mockk<ToolExecutor>()
        val memoryPort: MemorySearchPort = memory
        coEvery { executor.executeTools(any(), any(), any(), any(), any(), any(), any()) } coAnswers {
            assertThat(arg<Set<String>>(3)).containsExactly("lookup")
            toolResult = json.decodeFromString<KnowledgeSearchData>(requireNotNull(skill.execute(args, callContext).data))
            assertThat(memoryPort.searchMemory(session(), "needle")).isEmpty()
        }
        val fixture = runtime(backgroundScope, store, executor)
        val request = request(setOf("a1", "t1"))
        fixture.runtime.prepare(request)
        assertThat(fixture.runtime.buildContext(request)).isEqualTo(GenerationPreparationOutcome.Ready)
        assertThat(fixture.runtime.knownToolNames(request)).contains("knowledge_search")
        val turnContext = requireNotNull(store.getSession(SESSION)?.messages?.first { it.id == "u1" }?.turnContext)
        assertThat(turnContext).doesNotContain("旧记忆")
        assertThat(turnContext).doesNotContain("旧工具关系")

        val decision = fixture.runtime.handleTools(request, listOf(GenerationToolCall("lookup", skill.name, args.toString())))
        assertThat(decision).isEqualTo(GenerationToolDecision.CONTINUE)
        val isolated = requireNotNull(toolResult)
        assertThat(isolated.references).isEmpty()
        assertThat(isolated.kgPaths).isEmpty()
        assertThat(db.messageDao().getById("t1")).isNotNull()
        fixture.runtime.cancelBeforeStart(request)
        assertThat(db.messageDao().getById("new")).isNull()
        assertThat(db.messageDao().getById("a1")).isNotNull()
        val after = json.decodeFromString<KnowledgeSearchData>(requireNotNull(skill.execute(args, callContext).data))
        assertThat(after.references.map { it.id }).containsExactly("old-user-anchor")
        assertThat(after.kgPaths.map { it.edges.single().relation }).containsExactly("旧工具关系")
    }

    @Test fun `编辑复用用户ID即使删除集为空也隔离旧来源，普通续轮保留读取`() = runTest {
        createSession()
        message("u1", "user", "needle", yesterday)
        message("new", "assistant", "", now, "u1")
        vector("user-only", "memory", "needle 原用户记忆", "u1", null)
        val initial = session()
        val check = runtime(backgroundScope, ChatStore().apply { upsertSession(initial) })
        val original = request(emptySet())
        check.runtime.prepare(original)
        assertThat(check.runtime.buildContext(original)).isEqualTo(GenerationPreparationOutcome.Ready)
        assertThat(db.messageDao().getById("u1")?.turnContext).contains("原用户记忆")

        val stored = session()
        val edited = runtime(backgroundScope, ChatStore().apply { upsertSession(stored) })
        edited.messages.stageUserMessageEditForRegeneration(SESSION, "u1", EditedUserMessagePayload("needle 编辑"))
        val resend = original.copy(userContent = "needle 编辑")
        edited.runtime.prepare(resend)
        assertThat(edited.runtime.buildContext(resend)).isEqualTo(GenerationPreparationOutcome.Ready)
        assertThat(db.messageDao().getById("u1")?.turnContext).doesNotContain("原用户记忆")
        edited.runtime.markTerminal(resend, GenerationTerminalStatus.ERROR, GenerationSnapshot(), IllegalStateException("模拟生成失败"))
        assertThat(db.messageDao().getById("u1")?.content).isEqualTo("needle")
        assertThat(db.messageDao().getById("new")).isNull()
        assertThat(retrieve("needle").references.map { it.id }).containsExactly("user-only")
    }

    private suspend fun createSession() {
        db.sessionDao().insert(SessionEntity(SESSION, "agent", createdAt = yesterday, updatedAt = now))
    }

    private fun sessions() = SessionRepository(db.sessionDao(), db.messageDao())

    private suspend fun session(): Session =
        requireNotNull(sessions().getById(SESSION)).copy(modelId = "local-model", ragOptions = options)

    private suspend fun message(id: String, role: String, content: String, at: Long, parent: String? = null) =
        db.messageDao().insert(MessageEntity(id, SESSION, role, content, createdAt = at, parentMessageId = parent))

    private suspend fun turn(number: Int, at: Long) {
        message("u$number", "user", "needle", at)
        message("a$number", "assistant", "旧回复$number", at + 1, "u$number")
        message("t$number", "tool", "旧工具结果$number", at + 2, "a$number")
    }

    private suspend fun vector(id: String, type: String, content: String, start: String?, end: String?,
        similar: Boolean = true, extra: String = "") {
        val embedding = ByteBuffer.allocate(8).putFloat(if (similar) 1f else 0f).putFloat(if (similar) 0f else 1f).array()
        db.vectorDao().insert(VectorEntity(id, sessionId = SESSION, content = content, embedding = embedding,
            metadata = """{"type":"$type"$extra}""", startMessageId = start, endMessageId = end, createdAt = yesterday))
    }

    private suspend fun state(number: Int) = vector("state$number", "state", "用户 · 编辑器: 版本$number",
        "u$number", "a$number", extra = ""","key":"用户 编辑器","subject":"用户","attribute":"编辑器","value":"版本$number"""")

    private suspend fun relation(
        name: String, scope: KgScope, weight: Double = 0.5, target: String = "target", sourceType: String = "full",
    ) {
        val collection = KgCollectionRepository.sessionCollectionId(SESSION)
        KgCollectionRepository(db).ensureSessionCollectionIfNeeded(SESSION, collection)
        val from = graph.upsertNode("needle", scope = scope, sourceType = sourceType, collectionId = collection)
        val to = graph.upsertNode(target, scope = scope, sourceType = sourceType, collectionId = collection)
        graph.createEdge(from, to, name, scope = scope, weight = weight, sourceType = sourceType, collectionId = collection)
    }

    private suspend fun retrieve(query: String, excluded: Set<String> = emptySet()) =
        memory.retrieveContext(query, SESSION, MemoryManager.RetrieveOptions(enableDocs = false, excludedMessageIds = excluded))

    private fun request(excluded: Set<String>) = GenerationRequest(SESSION, "new", "u1", "needle", emptyList(),
        GenerationRuntimePolicy.BACKGROUND_ALLOWED, messageIdsToReplace = excluded)

    private fun noJit() = object : KgProvider {
        override suspend fun extractContext(query: String, sessionId: String, topKResults: List<RagReference>): KgContextResult? =
            error("此用例不触发即时抽取")
    }

    private data class RuntimeFixture(val runtime: DefaultChatGenerationRuntime, val messages: MessageManager)

    private fun runtime(scope: CoroutineScope, store: ChatStore, executor: ToolExecutor = mockk()): RuntimeFixture {
        val settings = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("regen-memory-isolation", Context.MODE_PRIVATE)
        val sessions = sessions()
        val messages = MessageManager(store, MessageRepository(db.messageDao()), sessions, scope)
        val provider = mockk<LlmProvider>()
        val registry = mockk<SkillRegistry> {
            every { getAllTools(any()) } returns listOf(ProtocolTool(
                function = ProtocolToolFunction("knowledge_search", "检索", """{"type":"object","properties":{"query":{"type":"string"}}}"""),
                risk = ToolRisk.SAFE_READ, runtimeToolId = "knowledge_search", sourceId = "builtin",
            ))
        }
        val router = mockk<ProviderRequestRouter> {
            every { resolve("local-model") } returns ProviderResolution.Success(ResolvedProviderModel(
                "local-model", "local-model", "local", "本地",
                UnifiedProviderConfig(ProtocolType.Local, "", "", "local-model"),
            ))
        }
        return RuntimeFixture(DefaultChatGenerationRuntime(
            settings = settings, applicationScope = scope, store = store,
            agentRepository = mockk<IAgentRepository> { coEvery { getById(any()) } returns null },
            configResolver = AgentConfigResolver(settings), routeGate = ChatProviderRouteGate(router),
            contextBuilder = ContextBuilder(ragProvider = rag, kgProvider = kg), messageManager = messages,
            localProviderFactory = { provider }, provider = provider, toolLedger = mockk(relaxed = true),
            toolExecutor = executor, postProcessor = mockk(relaxed = true), memoryManager = memory,
            summaryManager = mockk(relaxed = true), sessionManager = SessionManager(store, sessions),
            contentStrategy = DefaultChatGenerationContentStrategy(settings, registry,
                DefaultSessionToolResolver(settings, registry, knowledgeSearchAllowed = { true })),
            ui = mockk(relaxed = true),
        ), messages)
    }

    private companion object {
        const val SESSION = "regenerate-session"
        const val RECALL_QUERY = "昨天我们聊了什么"
    }
}
