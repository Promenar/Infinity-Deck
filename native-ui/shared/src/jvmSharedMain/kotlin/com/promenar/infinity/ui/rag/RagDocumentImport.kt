package com.promenar.infinity.ui.rag

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.KgExtractionEstimate
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PickedFile

/**
 * 跨端知识库文档导入条目。
 * [platformHandle] 供平台实现透传原生句柄（如 Android `Uri`），确保 SAF 权限与单测实例标识一致。
 */
data class RagImportRequestItem(
    val source: String,
    val displayName: String? = null,
    val mimeType: String? = null,
    val platformHandle: Any? = null,
)

data class RagImportBatchOutcome(
    val importedCount: Int,
    val failures: List<String> = emptyList(),
)

fun interface RagDocumentImporter {
    suspend fun importItems(
        items: List<RagImportRequestItem>,
        workspaceRootUuid: String,
        parentUuid: String,
    ): RagImportBatchOutcome
}

fun PickedFile.toRagImportRequestItem(): RagImportRequestItem = RagImportRequestItem(
    source = pathOrUri,
    displayName = displayName,
    mimeType = mimeType,
)

/**
 * 跨端知识库多文件选择器：
 * - Android 端使用 SAF `OpenMultipleDocuments`（预览或无 ActivityResultRegistry 时返回 null）；
 * - Desktop 端通过 `LocalPlatformUiActions.pickFiles(...)` 选择本机 PDF/Markdown/TXT/代码/Office 文档。
 */
@Composable
expect fun rememberRagDocumentPicker(
    onPicked: (List<RagImportRequestItem>) -> Unit,
): (() -> Unit)?

/**
 * [RagViewModel] 所需平台宿主能力：隔离 Android (`InfinityApplication`/SAF) 与 Desktop (`DesktopWave3RagLibraryRuntime`/本地文件导入)。
 */
interface RagViewModelHost {
    val ragSettingsPrefs: KeyValueStore
    val indexBaseline: IndexedChunkBaseline
    val sessionWorkspacesRootName: String
    val untitledSessionName: String
    val documentImporter: RagDocumentImporter

    fun sessionDaoOrNull(): SessionDao?
    fun fileEntryDaoOrNull(): FileEntryDao?

    fun createLibraryIndexer(graphEnabled: () -> Boolean): LibraryDocumentIndexer
    suspend fun awaitVectorizationQueue(): VectorizationQueue
    fun observeVectorizationQueueInstances(listener: (VectorizationQueue) -> Unit): AutoCloseable
    fun currentQueueState(): VectorizationQueue.QueueState

    suspend fun ensureGlobalKnowledgeRoot(): FileEntry
    suspend fun listAvailableRagWorkspaceRoots(): List<RagWorkspaceSource>
    suspend fun ensureRagWorkspaceRootForSession(sessionId: String): FileEntry

    suspend fun estimateKnowledgeGraph(
        entry: FileEntry,
        configuration: RagConfiguration,
    ): KgExtractionEstimate

    suspend fun formatDuplicateFileName(base: String): String
    fun onConfigSaved() = Unit
}
