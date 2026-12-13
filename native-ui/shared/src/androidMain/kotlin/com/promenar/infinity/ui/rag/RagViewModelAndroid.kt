package com.promenar.infinity.ui.rag

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.ShareRequest
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.KeywordSearcher
import com.promenar.infinity.data.rag.KgExtractionEstimate
import com.promenar.infinity.data.rag.PendingDocumentIndexCoordinator
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.repository.KnowledgeGraphRepository
import com.promenar.infinity.data.repository.VectorRepository
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.IKnowledgeGraphRepository
import com.promenar.infinity.domain.repository.IVectorRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.share.core.SharedFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android 兼容构造入口：保留原 17 参构造签名与默认参数，保证 `RagViewModelTest` 与既有 Android 调用零断裂。
 */
fun RagViewModel(
    application: Application,
    workspaceRepository: IWorkspaceRepository,
    vectorRepository: IVectorRepository,
    kgRepository: IKnowledgeGraphRepository,
    fileOperationRepository: IFileOperationRepository,
    ragConfigPersistence: RagConfigPersistence,
    keywordSearcher: KeywordSearcher,
    injectedImporter: SharedFileImporter? = null,
    injectedRequestFactory: ((Uri, String) -> ShareRequest)? = null,
    injectedPendingIndexCoordinator: PendingDocumentIndexCoordinator? = null,
    injectedConfigSaver: ((RagConfiguration) -> Unit)? = null,
    injectedEnsureRagWorkspaceRoot: (suspend () -> FileEntry)? = null,
    injectedListRagWorkspaceRoots: (suspend () -> List<RagWorkspaceSource>)? = null,
    injectedEnsureRagWorkspaceRootForSession: (suspend (String) -> FileEntry)? = null,
    injectedCompositeWorkspaceRepository: IWorkspaceRepository? = null,
    injectedKgEstimator: (suspend (FileEntry) -> KgExtractionEstimate)? = null,
    injectedIndexBaseline: IndexedChunkBaseline? = null,
): RagViewModel {
    val app = application as InfinityApplication
    val host = AndroidRagViewModelHost(
        app = app,
        workspaceRepository = workspaceRepository,
        injectedImporter = injectedImporter,
        injectedRequestFactory = injectedRequestFactory,
        injectedEnsureRagWorkspaceRoot = injectedEnsureRagWorkspaceRoot,
        injectedListRagWorkspaceRoots = injectedListRagWorkspaceRoots,
        injectedEnsureRagWorkspaceRootForSession = injectedEnsureRagWorkspaceRootForSession,
        injectedKgEstimator = injectedKgEstimator,
        injectedIndexBaseline = injectedIndexBaseline,
    )
    return RagViewModel(
        workspaceRepository = workspaceRepository,
        vectorRepository = vectorRepository,
        kgRepository = kgRepository,
        fileOperationRepository = fileOperationRepository,
        ragConfigPersistence = ragConfigPersistence,
        keywordSearcher = keywordSearcher,
        host = host,
        injectedPendingIndexCoordinator = injectedPendingIndexCoordinator,
        injectedConfigSaver = injectedConfigSaver,
        injectedCompositeWorkspaceRepository = injectedCompositeWorkspaceRepository,
    )
}

/** Android SAF 兼容导入扩展：保留原 `importDocuments(uris, folderId)` 调用签名并透传原生 `Uri`。 */
fun RagViewModel.importDocuments(uris: List<Uri>, folderId: String? = null) {
    importLocalFiles(
        items = uris.map { uri ->
            RagImportRequestItem(
                source = uri.toString(),
                displayName = uri.lastPathSegment,
                platformHandle = uri,
            )
        },
        folderId = folderId,
    )
}

internal actual fun legacyRagViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        val app = application as InfinityApplication
        val vectorRepo = VectorRepository(
            vectorDao = app.database.vectorDao(),
            embeddingClient = app.embeddingClient,
        )
        val ragPrefs = app.getSharedPreferences(RagConfigPersistence.PREFERENCES_NAME, 0)
        RagViewModel(
            application = application,
            workspaceRepository = app.workspaceRepository,
            vectorRepository = vectorRepo,
            kgRepository = KnowledgeGraphRepository(
                kgNodeDao = app.database.kgNodeDao(),
                kgEdgeDao = app.database.kgEdgeDao(),
            ),
            fileOperationRepository = app.fileOperationRepository,
            ragConfigPersistence = RagConfigPersistence(ragPrefs),
            keywordSearcher = app.keywordSearcher,
            injectedPendingIndexCoordinator = app.pendingDocumentIndexCoordinator,
        )
    }
}

private class AndroidRagViewModelHost(
    private val app: InfinityApplication,
    workspaceRepository: IWorkspaceRepository,
    injectedImporter: SharedFileImporter?,
    injectedRequestFactory: ((Uri, String) -> ShareRequest)?,
    private val injectedEnsureRagWorkspaceRoot: (suspend () -> FileEntry)?,
    private val injectedListRagWorkspaceRoots: (suspend () -> List<RagWorkspaceSource>)?,
    private val injectedEnsureRagWorkspaceRootForSession: (suspend (String) -> FileEntry)?,
    private val injectedKgEstimator: (suspend (FileEntry) -> KgExtractionEstimate)?,
    injectedIndexBaseline: IndexedChunkBaseline?,
) : RagViewModelHost {

    override val ragSettingsPrefs: KeyValueStore =
        app.getSharedPreferences(RagConfigPersistence.PREFERENCES_NAME, 0)
            .asKeyValueStore(RagConfigPersistence.PREFERENCES_NAME)

    override val indexBaseline: IndexedChunkBaseline = injectedIndexBaseline
        ?: SharedPreferencesIndexedChunkBaseline(
            app.getSharedPreferences(SharedPreferencesIndexedChunkBaseline.PREFS_NAME, 0),
        )

    override val sessionWorkspacesRootName: String
        get() = app.getString(R.string.files_session_workspaces_title)

    override val untitledSessionName: String
        get() = app.getString(R.string.hub_session_untitled)

    override val documentImporter: RagDocumentImporter = AndroidRagDocumentImporter(
        app = app,
        workspaceRepository = workspaceRepository,
        injectedImporter = injectedImporter,
        injectedRequestFactory = injectedRequestFactory,
    )

    override fun sessionDaoOrNull(): SessionDao = app.database.sessionDao()

    override fun fileEntryDaoOrNull(): FileEntryDao = app.database.fileEntryDao()

    override fun createLibraryIndexer(graphEnabled: () -> Boolean): LibraryDocumentIndexer =
        LibraryDocumentIndexer(
            queue = app::awaitVectorizationQueue,
            taskDao = app.database.vectorizationTaskDao(),
            fileDao = app.database.fileEntryDao(),
            sessionGate = app.sessionExecutionGate,
            graphEnabled = graphEnabled,
        )

    override suspend fun awaitVectorizationQueue(): VectorizationQueue = app.awaitVectorizationQueue()

    override fun observeVectorizationQueueInstances(
        listener: (VectorizationQueue) -> Unit,
    ): AutoCloseable = app.observeVectorizationQueueInstances(listener)

    override fun currentQueueState(): VectorizationQueue.QueueState = app.vectorizationQueueState.value

    override suspend fun ensureGlobalKnowledgeRoot(): FileEntry =
        injectedEnsureRagWorkspaceRoot?.invoke() ?: app.globalKnowledgeWorkspaceProvisioner.ensureRoot()

    override suspend fun listAvailableRagWorkspaceRoots(): List<RagWorkspaceSource> =
        injectedListRagWorkspaceRoots?.invoke() ?: app.globalKnowledgeWorkspaceProvisioner.listAvailableRoots()

    override suspend fun ensureRagWorkspaceRootForSession(sessionId: String): FileEntry =
        injectedEnsureRagWorkspaceRootForSession?.invoke(sessionId)
            ?: app.globalKnowledgeWorkspaceProvisioner.ensureRoot(sessionId)

    override suspend fun estimateKnowledgeGraph(
        entry: FileEntry,
        configuration: RagConfiguration,
    ): KgExtractionEstimate {
        val customEstimator = injectedKgEstimator
        if (customEstimator != null) {
            return customEstimator(entry)
        }
        return withContext(Dispatchers.IO) {
            val text = DocumentReferenceExtractor(
                configuration.docChunkSize.coerceAtLeast(400),
                configuration.chunkOverlap.coerceIn(0, 200),
            ).extract(entry).graphText
            app.graphExtractor.estimate(text)
        }
    }

    override suspend fun formatDuplicateFileName(base: String): String =
        app.getString(R.string.rag_duplicate_file_name, base)

    override fun onConfigSaved() {
        app.rebuildMemoryManager()
        app.rebuildGraphExtractor()
    }
}
