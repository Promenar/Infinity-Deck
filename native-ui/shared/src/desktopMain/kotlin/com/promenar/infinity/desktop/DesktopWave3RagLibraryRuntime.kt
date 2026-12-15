package com.promenar.infinity.desktop

import com.promenar.infinity.data.files.GraphStatePort
import com.promenar.infinity.data.files.platformGraphState
import com.promenar.infinity.data.knowledge.RoomKnowledgeCatalog
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.library.ask.DefaultLibraryAskService
import com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository
import com.promenar.infinity.data.library.ask.RoomLibraryAskBackend
import com.promenar.infinity.data.library.ask.streamLibraryAskAnswer
import com.promenar.infinity.data.library.runtime.LibraryKnowledgeModule
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.RoomLongTermMemoryAccess
import com.promenar.infinity.data.memory.RoomLongTermMemoryRepository
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.rag.DocumentIndexService
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.EmbeddingSetupHint
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.rag.GraphExtractor
import com.promenar.infinity.data.rag.GraphExtractorKnowledgeGraphCandidateBuilder
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.rag.ImageService
import com.promenar.infinity.data.rag.KeywordSearcher
import com.promenar.infinity.data.rag.KgExtractionBudget
import com.promenar.infinity.data.rag.KgExtractionSettings
import com.promenar.infinity.data.rag.KgModelLimits
import com.promenar.infinity.data.rag.KgRequestClient
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.rag.MemoryManagerRagAdapter
import com.promenar.infinity.data.rag.MicroGraphExtractor
import com.promenar.infinity.data.rag.MicroGraphKgAdapter
import com.promenar.infinity.data.rag.PendingDocumentIndexCoordinator
import com.promenar.infinity.data.rag.PersistentGraphKgProvider
import com.promenar.infinity.data.rag.PreferencesKgUsageStore
import com.promenar.infinity.data.rag.QueryRewriter
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.RerankClient
import com.promenar.infinity.data.rag.RoomConversationMemoryLifecycle
import com.promenar.infinity.data.rag.RoomDocumentArtifacts
import com.promenar.infinity.data.rag.RoomDocumentIndexService
import com.promenar.infinity.data.rag.RoomSessionGraphPort
import com.promenar.infinity.data.rag.RoomSessionGraphProcessor
import com.promenar.infinity.data.rag.RoomSessionGraphScheduler
import com.promenar.infinity.data.rag.RoomSessionStateProcessor
import com.promenar.infinity.data.rag.RoomSessionStateScheduler
import com.promenar.infinity.data.rag.SessionGraphStats
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.rag.WorkspaceDocumentIndexCandidateBuilder
import com.promenar.infinity.data.rag.resolveQueryRewriteModel
import com.promenar.infinity.data.remote.ModelHttp
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.ProtocolFactory
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.requireModelRoute
import com.promenar.infinity.data.repository.KnowledgeGraphRepository
import com.promenar.infinity.data.repository.VectorRepository
import com.promenar.infinity.data.repository.WorkspaceDeletionTransaction
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.library.LibraryAskService
import com.promenar.infinity.domain.library.LibraryKnowledgeSource
import com.promenar.infinity.domain.ports.LongTermMemoryPort
import com.promenar.infinity.domain.ports.MemorySearchPort
import com.promenar.infinity.domain.ports.WorkspaceIndexCleaner
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_ask_location_entity
import com.promenar.infinity.resources.library_ask_location_library
import com.promenar.infinity.resources.library_ask_location_memory
import com.promenar.infinity.resources.library_ask_location_workspace
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.RagProvider
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import java.nio.file.Files
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/**
 * 资料库、检索和索引的桌面装配入口。宿主管理数据库、提供商、会话准入和受控资料库根。
 * 每个数据库以一个运行时处理持久队列。关闭后可以用同一宿主重新创建，恢复任务并读取当前索引配置。
 */
class DesktopWave3RagLibraryRuntime private constructor(
    val vectorRepository: VectorRepository,
    val knowledgeGraphRepository: KnowledgeGraphRepository,
    val longTermMemoryRepository: RoomLongTermMemoryRepository,
    val longTermMemoryAccess: RoomLongTermMemoryAccess,
    val knowledgeCatalog: RoomKnowledgeCatalog,
    private val currentMemoryManager: () -> MemoryManager,
    val documentIndexService: DocumentIndexService,
    private val openIndexCoordinator: () -> PendingDocumentIndexCoordinator,
    val vectorizationQueue: VectorizationQueue,
    val libraryDocumentIndexer: LibraryDocumentIndexer,
    val libraryAskService: LibraryAskService,
    val libraryKnowledgeSource: LibraryKnowledgeSource,
    val workspaceIndexCleaner: WorkspaceIndexCleaner,
    val ragProvider: RagProvider,
    val kgProvider: KgProvider,
    val imageService: ImageService,
    val embeddingSetupHint: EmbeddingSetupHint,
    val sessionGraphPort: RoomSessionGraphPort,
    val sessionStateScheduler: RoomSessionStateScheduler,
    val conversationMemoryLifecycle: RoomConversationMemoryLifecycle,
    internal val sessionGraphScheduler: RoomSessionGraphScheduler,
    internal val embeddingSpaceKey: () -> String?,
    private val workspaceDeletion: WorkspaceDeletionTransaction,
    private val microGraph: MicroGraphExtractor,
    private val ownedHttp: HttpClient?,
) : AutoCloseable {
    val memoryManager: MemoryManager get() = currentMemoryManager()
    val memorySearchPort = MemorySearchPort { session, query -> currentMemoryManager().searchMemory(session, query) }
    val longTermMemoryPort: LongTermMemoryPort get() = longTermMemoryAccess
    internal val graphStatePort: GraphStatePort get() = platformGraphState

    private val stopped = AtomicBoolean()
    private val networkClosed = AtomicBoolean()
    @Volatile private var pendingIndex = openIndexCoordinator()
    val pendingDocumentIndexCoordinator get() = pendingIndex

    override fun close() = runBlocking(Dispatchers.IO) { closeDesktopResources({ stopWork() }, { closeNetwork() }) }

    /** 等待持久队列和即时图谱任务退出后，宿主才可关闭数据库。 */
    internal suspend fun stopWork() {
        if (stopped.compareAndSet(false, true)) closeWorkers(vectorizationQueue, microGraph)
    }

    internal suspend fun closeNetwork() {
        if (networkClosed.compareAndSet(false, true)) closeTransport(ownedHttp)
    }

    internal suspend fun deleteWorkspaceEntries(root: String, ids: List<String>) {
        val barrier = vectorizationQueue.acquireDeleteBarrier(root, ids)
        try {
            barrier.awaitReady()
            workspaceDeletion.delete(root, ids)
        } catch (failure: Throwable) {
            withContext(NonCancellable) { runCatching { barrier.abort() }.onFailure(failure::addSuppressed) }
            throw failure
        }
        withContext(NonCancellable) {
            closeDesktopResources({ barrier.commit() }, { pendingIndex.clearCommitted(root, ids) })
        }
    }

    internal suspend fun resumeAfterRestore() {
        pendingIndex = openIndexCoordinator()
        vectorizationQueue.resumeInterruptedTasks().getOrThrow()
    }

    companion object {
        suspend fun create(
            database: InfinityDatabase,
            paths: PlatformPaths,
            preferences: KeyValueStoreFactory,
            providerManager: ProviderManager,
            router: ProviderRequestRouter,
            sessionGate: SessionExecutionGate,
            ensureLibraryRoot: suspend () -> FileEntry,
            visibleMounts: suspend (String) -> List<ExternalMount>,
            liveSession: (String) -> Session? = { null },
            localEngine: LocalInferenceEngine? = null,
            httpClient: HttpClient? = null,
            protocolFactory: ((ResolvedProviderModel) -> LlmProtocol)? = null,
        ): DesktopWave3RagLibraryRuntime {
            var assembled: DesktopWave3RagLibraryRuntime? = null
            try {
                return withContext(Dispatchers.IO) {
                    Files.createDirectories(paths.cacheDir.toPath())
                    val labels = LibraryKnowledgeModule.localizedStrings()
                    val libraryLocation = getString(Res.string.library_ask_location_library)
                    val workspaceLocation = getString(Res.string.library_ask_location_workspace)
                    val memoryLocation = getString(Res.string.library_ask_location_memory)
                    val entityLocation = getString(Res.string.library_ask_location_entity)
                    val settings = preferences.open(LongTermMemoryPreferences.PREFERENCES_NAME)
                    val ragSettings = RagConfigPersistence(preferences.open(RagConfigPersistence.PREFERENCES_NAME))
                    val config = ragSettings.loadFullConfig()
                    fun loadConfig() = ragSettings.loadFullConfig(migrateLegacy = false)
                    fun kgSettings(config: RagConfiguration) = KgExtractionSettings.resolve(
                        config, providerManager.summaryModelId.value, providerManager.getMainConfiguredModelId(),
                    )
                    fun routedProtocol(route: ResolvedProviderModel, sessionId: String): LlmProtocol =
                        when {
                            protocolFactory != null -> router.createProtocol(route, sessionId, protocolFactory)
                            route.config.protocolType == ProtocolType.Local -> ProtocolFactory.create(
                                ProtocolType.Local, model = route.remoteModelId, localEngine = localEngine,
                            )
                            else -> router.createProtocol(route, sessionId)
                        }

                    val ownedHttp = if (httpClient == null) ModelHttp.client { install(HttpTimeout) } else null
                    val transport = httpClient ?: checkNotNull(ownedHttp)
                    var startedQueue: VectorizationQueue? = null
                    var startedMicroGraph: MicroGraphExtractor? = null
                    try {
                        val embedding = EmbeddingClient("", "", httpClient = transport, clientResolver = { client ->
                            val modelId = providerManager.embeddingModelId.value
                            EmbeddingClient(
                                "", "", httpClient = client, localEngine = localEngine,
                                modelRouteResolver = modelId.takeIf(String::isNotBlank)?.let { id ->
                                    { router.requireModelRoute(id) }
                                },
                                allowLocalFallback = modelId.isBlank(),
                            )
                        })
                        val vectorDao = database.vectorDao()
                        val nodeDao = database.kgNodeDao()
                        val edgeDao = database.kgEdgeDao()
                        val fileDao = database.fileEntryDao()
                        val taskDao = database.vectorizationTaskDao()
                        val store = VectorStore(vectorDao, nodeDao, edgeDao, database.kgEvidenceDao(), database)
                        val graphStore = GraphStore(database)
                        val memories = RoomLongTermMemoryRepository(database)
                        val memoryAccess = RoomLongTermMemoryAccess(database, settings, liveSession)
                        val rewrite = QueryRewriter(
                            modelRouteResolver = { selected ->
                                router.requireModelRoute(resolveQueryRewriteModel(
                                    selected, providerManager.summaryModelId.value, providerManager.getMainConfiguredModelId(),
                                ).orEmpty())
                            },
                            protocolFactory = { routedProtocol(it, "rag-query-rewrite") },
                        )
                        val keywordSearcher = KeywordSearcher(vectorDao)
                        val memoryLock = Any()
                        var cachedMemory: MemoryManager? = null
                        fun currentMemory(): MemoryManager = synchronized(memoryLock) {
                            val configuration = loadConfig()
                            val current = cachedMemory
                            if (current != null && current.ragConfig == configuration) {
                                return@synchronized current
                            }
                            // 调用方可跨检索复用同一个管理器，重排请求发出前再解析当前模型。
                            val rerank = RerankClient(
                                "", "", "", maxPerCall = configuration.rerankMaxPerCall, httpClient = transport,
                                modelRouteResolver = {
                                    val modelId = providerManager.rerankModelId.value
                                    check(modelId.isNotBlank()) { "尚未配置重排模型" }
                                    router.requireModelRoute(modelId)
                                },
                            )
                            val updated = MemoryManager(store, keywordSearcher, graphStore, embedding, rerank, rewrite, configuration)
                            cachedMemory = updated
                            updated
                        }
                        val kgRequests = KgRequestClient(
                            router = router,
                            protocolFactory = { route ->
                                protocolFactory?.invoke(route) ?: route.config.let { provider ->
                                    ProtocolFactory.create(
                                        provider.protocolType, provider.baseUrl, provider.apiKey, route.remoteModelId,
                                        provider.serviceAccountJson, provider.projectId, provider.location,
                                        localEngine = localEngine, useBuiltInProxy = provider.useBuiltInProxy,
                                        providerId = route.providerId,
                                    )
                                }
                            },
                            usageStore = PreferencesKgUsageStore(preferences.open("kg_usage")),
                        )
                        fun graphExtractor(configuration: RagConfiguration): GraphExtractor {
                            val extraction = kgSettings(configuration)
                            return GraphExtractor(
                                requestClient = kgRequests,
                                graphStore = graphStore,
                                modelId = extraction.modelId,
                                systemPrompt = extraction.systemPrompt,
                                chunkSize = configuration.kgWindowChars.coerceIn(2000, 128000),
                                timeoutMs = configuration.kgExtractionTimeoutSeconds.coerceIn(5, 300) * 1000L,
                                checkpointRoot = paths.cacheDir.resolve("kg_extraction_checkpoint"),
                                budgetRoot = paths.filesDir.resolve("kg_extraction_budgets"),
                                budget = KgExtractionBudget.from(configuration),
                                concurrency = configuration.kgConcurrency.coerceIn(1, 8),
                                gleaningPasses = configuration.kgGleaningPasses.coerceIn(0, 2),
                                modelLimits = {
                                    providerManager.providerModels.value.firstOrNull { it.id == extraction.modelId }
                                        ?.let { KgModelLimits(it.maxOutputTokens, it.contextLength) }
                                },
                            )
                        }
                        val graph = graphExtractor(config)
                        val documents = RoomDocumentIndexService(
                            database = database,
                            executionGate = sessionGate,
                            onDeleted = graph::clearCheckpoints,
                            candidateBuilder = WorkspaceDocumentIndexCandidateBuilder(
                                fileEntryDao = fileDao,
                                embeddingClient = embedding,
                                ragConfig = config,
                                checkpointRoot = paths.cacheDir.resolve("embedding_checkpoint"),
                                liveRagConfig = ::loadConfig,
                                liveGraphCandidate = { GraphExtractorKnowledgeGraphCandidateBuilder(graphExtractor(it)) },
                            ),
                        )
                        val stats = SessionGraphStats(preferences.open(SessionGraphStats.PREFERENCES_NAME))
                        val queue = VectorizationQueue(
                            vectorStore = store,
                            embeddingClient = embedding,
                            graphExtractor = graph,
                            vectorDao = vectorDao,
                            vectorizationTaskDao = taskDao,
                            ragConfig = config,
                            liveRagConfig = ::loadConfig,
                            fileEntryDao = fileDao,
                            documentIndexService = documents,
                            executionGate = sessionGate,
                            sessionGraph = RoomSessionGraphProcessor({ database }, { graphExtractor(loadConfig()) }, stats),
                            sessionState = RoomSessionStateProcessor(
                                databaseProvider = { database },
                                requestClient = { kgRequests },
                                embeddingClient = { embedding },
                                settings = {
                                    KgExtractionSettings.resolve(loadConfig().copy(kgExtractionModel = null),
                                        providerManager.summaryModelId.value, providerManager.getMainConfiguredModelId())
                                },
                                timeoutMs = { loadConfig().kgExtractionTimeoutSeconds.coerceIn(5, 300) * 1000L },
                                executionGate = sessionGate,
                                enabled = { loadConfig().memoryStateExtractionEnabled },
                            ),
                        ).also { startedQueue = it }
                        fun openIndexCoordinator() = PendingDocumentIndexCoordinator(
                            downstream = FileIndexEventSink(queue::publish),
                            resolveCurrentTarget = { target ->
                                fileDao.getActiveByUuid(target.workspaceRootUuid, target.fileUuid)?.let { entry ->
                                    target.copy(contentHash = entry.hash, targetEpoch = entry.updatedAt.coerceAtLeast(1))
                                }
                            },
                        )
                        val indexer = LibraryDocumentIndexer({ queue }, taskDao, fileDao, sessionGate) {
                            loadConfig().enableKnowledgeGraph
                        }
                        val library = LibraryKnowledgeModule.create(
                            database, ensureLibraryRoot, queue.state, paths.cacheDir, indexer, settings, ragSettings,
                            sessionGate, { graphExtractor(loadConfig()) }, providerManager::getMainConfiguredModelId,
                            { id -> providerManager.providerModels.value.firstOrNull { it.id == id }?.name }, labels,
                        )
                        val ask = DefaultLibraryAskService(RoomLibraryAskBackend(
                            database = database,
                            manager = providerManager,
                            preferences = settings,
                            embedding = { embedding },
                            embeddingSlotChanges = localEngine?.embeddingSlot?.map { Unit } ?: flowOf(Unit),
                            memoryManager = ::currentMemory,
                            memories = memories,
                            citations = RoomKnowledgeCitationRepository(database),
                            answerStream = { modelId, prompt ->
                                flow {
                                    val route = router.requireModelRoute(modelId)
                                    emitAll(streamLibraryAskAnswer(routedProtocol(route, "library-ask"), route.remoteModelId, prompt))
                                }
                            },
                            libraryLocation = { libraryLocation },
                            workspaceLocation = { String.format(Locale.getDefault(), workspaceLocation, it) },
                            memoryLocation = { memoryLocation },
                            entityLocation = { String.format(Locale.getDefault(), entityLocation, it) },
                        ))
                        val extraction = kgSettings(config)
                        val microGraph = MicroGraphExtractor(
                            kgRequests, graphStore, database.kgJitCacheDao(), extraction.modelId, extraction.systemPrompt,
                            executionGate = sessionGate, maxOutputTokens = config.kgRequestMaxOutputTokens,
                            liveConfiguration = {
                                val current = loadConfig()
                                val settings = kgSettings(current)
                                MicroGraphExtractor.Configuration(
                                    settings.modelId, settings.systemPrompt,
                                    current.kgExtractionTimeoutSeconds.coerceIn(5, 300) * 1000L, current.kgRequestMaxOutputTokens,
                                )
                            },
                        ).also { startedMicroGraph = it }
                        val artifacts = RoomDocumentArtifacts(database)
                        val graphEnabled = { loadConfig().kgSessionExtractionEnabled }
                        val sessionGraph = RoomSessionGraphScheduler({ database }, graphEnabled) { queue }
                        val sessionState = RoomSessionStateScheduler(
                            { database }, { loadConfig().memoryStateExtractionEnabled }, { queue },
                        )
                        val runtime = DesktopWave3RagLibraryRuntime(
                            vectorRepository = VectorRepository(vectorDao, embedding),
                            knowledgeGraphRepository = KnowledgeGraphRepository(nodeDao, edgeDao),
                            longTermMemoryRepository = memories,
                            longTermMemoryAccess = memoryAccess,
                            knowledgeCatalog = RoomKnowledgeCatalog(database, visibleMounts),
                            currentMemoryManager = ::currentMemory,
                            documentIndexService = documents,
                            openIndexCoordinator = ::openIndexCoordinator,
                            vectorizationQueue = queue,
                            libraryDocumentIndexer = indexer,
                            libraryAskService = ask,
                            libraryKnowledgeSource = library,
                            workspaceIndexCleaner = WorkspaceIndexCleaner { root, id, tags ->
                                database.runInDatabaseTransaction { artifacts.clear(root, id, tags) }
                            },
                            ragProvider = MemoryManagerRagAdapter(::currentMemory),
                            kgProvider = PersistentGraphKgProvider(graphStore, MicroGraphKgAdapter(microGraph), ::loadConfig),
                            imageService = ImageService(embedding, store, RecursiveCharacterTextSplitter(800, 100)),
                            embeddingSetupHint = EmbeddingSetupHint(preferences.open(EmbeddingSetupHint.PREFERENCES_NAME)),
                            sessionGraphPort = RoomSessionGraphPort({ database }, sessionGraph, stats, graphEnabled),
                            sessionStateScheduler = sessionState,
                            sessionGraphScheduler = sessionGraph,
                            conversationMemoryLifecycle = RoomConversationMemoryLifecycle(
                                { database },
                                { session, user, assistant, userId, assistantId ->
                                    currentMemory().addTurnToMemory(session, user, assistant, userId, assistantId)
                                },
                                sessionGraph = sessionGraph, sessionState = sessionState,
                            ),
                            embeddingSpaceKey = embedding::vectorSpaceKey,
                            workspaceDeletion = WorkspaceDeletionTransaction(database),
                            microGraph = microGraph,
                            ownedHttp = ownedHttp,
                        )
                        runtime.conversationMemoryLifecycle.purgeExpired()
                        queue.resumeInterruptedTasks().getOrThrow()
                        assembled = runtime
                        runtime
                    } catch (failure: Throwable) {
                        withContext(NonCancellable) {
                            runCatching {
                                closeDesktopResources(
                                    { closeWorkers(startedQueue, startedMicroGraph) }, { closeTransport(ownedHttp) },
                                )
                            }.exceptionOrNull()?.let(failure::addSuppressed)
                        }
                        throw failure
                    }
                }
            } catch (failure: Throwable) {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { assembled?.close() }.exceptionOrNull()?.let(failure::addSuppressed)
                }
                throw failure
            }
        }

        private suspend fun closeWorkers(
            queue: VectorizationQueue?,
            microGraph: MicroGraphExtractor?,
        ) {
            closeDesktopResources(
                { microGraph?.close() },
                { queue?.shutdownForReplacement() },
                { microGraph?.awaitClosed() },
            )
        }

        private suspend fun closeTransport(client: HttpClient?) {
            client?.close()
            client?.coroutineContext?.get(kotlinx.coroutines.Job)?.join()
        }
    }
}
