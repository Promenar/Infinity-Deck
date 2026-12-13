package com.promenar.infinity.ui.rag

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.GraphExtractor
import com.promenar.infinity.data.rag.KeywordSearcher
import com.promenar.infinity.data.rag.KgExtractionBudget
import com.promenar.infinity.data.rag.KgExtractionEstimate
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.desktop.DesktopWave3RagLibraryRuntime
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.rag_duplicate_file_name
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

internal actual fun legacyRagViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 RagViewModel.factory(runtime, database, workspaceRepository, fileOperationRepository, preferences, filesDir) 装配")

/**
 * Desktop 装配工厂：直接对接 [DesktopWave3RagLibraryRuntime]、[RagWorkspaceProvisioner] 与本地流式文档导入管线。
 */
fun RagViewModel.Companion.factory(
    runtime: DesktopWave3RagLibraryRuntime,
    database: InfinityDatabase,
    workspaceRepository: IWorkspaceRepository,
    fileOperationRepository: IFileOperationRepository,
    preferences: KeyValueStoreFactory,
    filesDir: File,
    sessionGate: SessionExecutionGate? = null,
    sessionWorkspacesRootName: String = "会话工作区",
    untitledSessionName: String = "未命名会话",
    onConfigSaved: () -> Unit = {},
): ViewModelProvider.Factory {
    val ragPrefs = preferences.open(RagConfigPersistence.PREFERENCES_NAME)
    val host = DesktopRagViewModelHost(
        runtime = runtime,
        database = database,
        workspaceRepository = workspaceRepository,
        preferences = preferences,
        ragSettingsPrefs = ragPrefs,
        filesDir = filesDir,
        sessionGate = sessionGate,
        sessionWorkspacesRootName = sessionWorkspacesRootName,
        untitledSessionName = untitledSessionName,
        onConfigSavedCallback = onConfigSaved,
    )
    return factory(
        workspaceRepository = workspaceRepository,
        vectorRepository = runtime.vectorRepository,
        kgRepository = runtime.knowledgeGraphRepository,
        fileOperationRepository = fileOperationRepository,
        ragConfigPersistence = RagConfigPersistence(ragPrefs),
        keywordSearcher = KeywordSearcher(database.vectorDao()),
        host = host,
        pendingIndexCoordinator = runtime.pendingDocumentIndexCoordinator,
    )
}

private class DesktopRagViewModelHost(
    private val runtime: DesktopWave3RagLibraryRuntime,
    private val database: InfinityDatabase,
    private val workspaceRepository: IWorkspaceRepository,
    preferences: KeyValueStoreFactory,
    override val ragSettingsPrefs: KeyValueStore,
    filesDir: File,
    private val sessionGate: SessionExecutionGate?,
    override val sessionWorkspacesRootName: String,
    override val untitledSessionName: String,
    private val onConfigSavedCallback: () -> Unit,
) : RagViewModelHost {

    private val provisioner = RagWorkspaceProvisioner(
        filesDir = filesDir,
        database = database,
        workspaceRepository = workspaceRepository,
    )

    @Volatile
    private var activeLibraryIndexer: LibraryDocumentIndexer? = null

    override val indexBaseline: IndexedChunkBaseline = KeyValueIndexedChunkBaseline(
        preferences.open(KeyValueIndexedChunkBaseline.PREFS_NAME),
    )

    override val documentImporter: RagDocumentImporter = DesktopRagDocumentImporter(
        workspaceRepository = workspaceRepository,
        libraryIndexerProvider = {
            activeLibraryIndexer ?: if (sessionGate != null) {
                LibraryDocumentIndexer(
                    queue = { runtime.vectorizationQueue },
                    taskDao = database.vectorizationTaskDao(),
                    fileDao = database.fileEntryDao(),
                    sessionGate = sessionGate,
                    graphEnabled = {
                        RagConfigPersistence(ragSettingsPrefs).loadRetrievalConfig().enableKnowledgeGraph
                    },
                )
            } else {
                runtime.libraryDocumentIndexer
            }
        },
    )

    override fun sessionDaoOrNull(): SessionDao = database.sessionDao()

    override fun fileEntryDaoOrNull(): FileEntryDao = database.fileEntryDao()

    override fun createLibraryIndexer(graphEnabled: () -> Boolean): LibraryDocumentIndexer {
        val indexer = if (sessionGate != null) {
            LibraryDocumentIndexer(
                queue = { runtime.vectorizationQueue },
                taskDao = database.vectorizationTaskDao(),
                fileDao = database.fileEntryDao(),
                sessionGate = sessionGate,
                graphEnabled = graphEnabled,
            )
        } else {
            runtime.libraryDocumentIndexer
        }
        activeLibraryIndexer = indexer
        return indexer
    }

    override suspend fun awaitVectorizationQueue(): VectorizationQueue = runtime.vectorizationQueue

    override fun observeVectorizationQueueInstances(
        listener: (VectorizationQueue) -> Unit,
    ): AutoCloseable {
        listener(runtime.vectorizationQueue)
        return AutoCloseable { }
    }

    override fun currentQueueState(): VectorizationQueue.QueueState = runtime.vectorizationQueue.state.value

    override suspend fun ensureGlobalKnowledgeRoot(): FileEntry = provisioner.ensureRoot()

    override suspend fun listAvailableRagWorkspaceRoots(): List<RagWorkspaceSource> =
        provisioner.listAvailableRoots()

    override suspend fun ensureRagWorkspaceRootForSession(sessionId: String): FileEntry =
        provisioner.ensureRoot(sessionId)

    override suspend fun estimateKnowledgeGraph(
        entry: FileEntry,
        configuration: RagConfiguration,
    ): KgExtractionEstimate = withContext(Dispatchers.IO) {
        val text = DocumentReferenceExtractor(
            configuration.docChunkSize.coerceAtLeast(400),
            configuration.chunkOverlap.coerceIn(0, 200),
        ).extract(entry).graphText
        KgExtractionBudget.from(configuration).estimate(
            text = text,
            windowChars = configuration.kgWindowChars.coerceIn(2000, 128000),
            gleaningPasses = configuration.kgGleaningPasses.coerceIn(0, 2),
            systemPrompt = configuration.kgExtractionPrompt?.takeIf { it.isNotBlank() }
                ?: GraphExtractor.DEFAULT_KG_PROMPT,
        )
    }

    override suspend fun formatDuplicateFileName(base: String): String =
        runCatching { getString(Res.string.rag_duplicate_file_name, base) }
            .getOrDefault("$base - Copy")

    override fun onConfigSaved() {
        onConfigSavedCallback()
    }
}
