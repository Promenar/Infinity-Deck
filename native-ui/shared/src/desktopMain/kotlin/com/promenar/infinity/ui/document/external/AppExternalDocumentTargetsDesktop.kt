package com.promenar.infinity.ui.document.external

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.document.external.ExternalDocument
import com.promenar.infinity.data.document.external.ExternalDocumentInput
import com.promenar.infinity.data.document.external.ExternalDocumentSender
import com.promenar.infinity.data.document.external.ExternalMarkdown
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.ui.hub.defaultNewSessionModelId
import java.io.File
import java.io.IOException
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 桌面端外部文档目标数据源：
 * 资料库目录浏览、存在性校验与文档落盘统一对接 [DesktopAppGraph.ensureLibraryRoot]、
 * [DesktopAppGraph.indexedWorkspace] 与 [DesktopAppGraph.wave3] 索引协调器，
 * 与 Android 端共享 Room 索引资料库事实源。
 */
class DesktopExternalDocumentTargets(
    private val graph: DesktopAppGraph,
    @Suppress("UNUSED_PARAMETER")
    knowledgeRoot: File = graph.paths.dataDir.resolve(DESKTOP_KNOWLEDGE_ROOT_DIR),
) : ExternalDocumentTargets {
    override suspend fun knowledgeRootUuid(): String = graph.ensureLibraryRoot().uuid

    override suspend fun folders(parentUuid: String): List<ExternalDocumentFolder> = withContext(Dispatchers.IO) {
        val root = graph.ensureLibraryRoot()
        val targetParentUuid = parentUuid.ifBlank { root.uuid }
        val parent = if (targetParentUuid == root.uuid) {
            root
        } else {
            graph.indexedWorkspace.getByUuid(root.uuid, targetParentUuid) ?: return@withContext emptyList()
        }
        if (!isValidKnowledgeFolder(parent, root.uuid)) return@withContext emptyList()
        graph.indexedWorkspace.observeChildren(root.uuid, targetParentUuid).first()
            .filter { it.parentUuid == targetParentUuid && isValidKnowledgeFolder(it, root.uuid) }
            .sortedWith(compareBy<FileEntry> { it.name.lowercase() }.thenBy { it.name })
            .map { entry -> ExternalDocumentFolder(uuid = entry.uuid, name = entry.name, path = entry.materializedPath) }
    }

    override suspend fun folderExists(uuid: String): Boolean = withContext(Dispatchers.IO) {
        if (uuid.isBlank()) return@withContext false
        val root = graph.ensureLibraryRoot()
        val entry = if (uuid == root.uuid) {
            root
        } else {
            graph.indexedWorkspace.getByUuid(root.uuid, uuid) ?: return@withContext false
        }
        isValidKnowledgeFolder(entry, root.uuid)
    }

    override suspend fun sessions(): List<ExternalDocumentSessionChoice> = withContext(Dispatchers.IO) {
        graph.database.sessionDao().getAll()
            .filter { row ->
                row.id.isNotBlank() &&
                    row.id != GLOBAL_KNOWLEDGE_SESSION_ID &&
                    row.agentId != SYSTEM_AGENT_ID &&
                    row.agentId != THEATER_SENTINEL_AGENT_ID &&
                    row.sessionMode != THEATER_SESSION_MODE &&
                    (row.worktreeDirectory == null || File(row.worktreeDirectory).isDirectory)
            }
            .sortedWith(compareByDescending<SessionEntity> { it.updatedAt }.thenBy { it.id })
            .map { row -> ExternalDocumentSessionChoice(row.id, row.title, row.updatedAt) }
    }

    override suspend fun agents(): List<ExternalAgentChoice> =
        graph.agentRepository.observeAll().first().map { ExternalAgentChoice(it.id, it.name) }

    override suspend fun createSession(agentId: String): String? {
        val agent = runCatching { graph.agentRepository.observeById(agentId).first() }.getOrNull() ?: return null
        val modelId = agent.modelId.takeIf(String::isNotBlank) ?: defaultNewSessionModelId().orEmpty()
        return runCatching { graph.sessionRepository.create(agentId, modelId).id }.getOrNull()
    }

    /**
     * 将暂存外部文档原子写入 Room 索引资料库并触发索引：
     * 同名同内容复用已有文档，同名异内容自动追加序号避免覆盖，保存后在资料库页立即可见。
     */
    suspend fun saveToKnowledgeDirectory(
        document: ExternalDocument,
        folderUuid: String,
        workspaceRootUuid: String? = null,
    ): ExternalDocumentLibrarySaveResult = withContext(Dispatchers.IO) {
        try {
            val root = graph.ensureLibraryRoot()
            if (workspaceRootUuid != null && workspaceRootUuid != root.uuid) {
                return@withContext ExternalDocumentLibrarySaveResult.Failed("目标资料库根已变化")
            }
            val targetParentUuid = when {
                folderUuid.isBlank() || folderUuid == "/" -> root.uuid
                else -> folderUuid
            }
            val parent = if (targetParentUuid == root.uuid) {
                root
            } else {
                graph.indexedWorkspace.getByUuid(root.uuid, targetParentUuid)
                    ?.takeIf { isValidKnowledgeFolder(it, root.uuid) }
                    ?: return@withContext ExternalDocumentLibrarySaveResult.Failed("目标文件夹不存在或不可用")
            }
            val safeName = normalizeLibraryDocumentName(document.displayName)
                ?: return@withContext ExternalDocumentLibrarySaveResult.Failed("文档文件名无效")
            val sourcePath = document.file.toPath().toAbsolutePath().normalize()
            if (!Files.isRegularFile(sourcePath, NOFOLLOW_LINKS)) {
                return@withContext ExternalDocumentLibrarySaveResult.Failed("暂存外部文档不可读取")
            }
            val actualSize = Files.size(sourcePath)
            if (actualSize <= 0L) {
                return@withContext ExternalDocumentLibrarySaveResult.Failed("外部文档内容为空")
            }
            if (actualSize > MAX_LIBRARY_DOCUMENT_BYTES) {
                return@withContext ExternalDocumentLibrarySaveResult.Failed("外部文档超过大小上限")
            }
            val saved = createOrReuseLibraryDocument(
                root = root,
                parent = parent,
                requestedName = safeName,
                sourcePath = sourcePath,
                sizeBytes = actualSize,
                expectedSha256 = document.sha256,
            )
            ExternalDocumentLibrarySaveResult.Saved(
                documentId = saved.uuid,
                name = saved.name,
                path = saved.materializedPath,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            ExternalDocumentLibrarySaveResult.Failed(failure.message)
        }
    }

    private suspend fun createOrReuseLibraryDocument(
        root: FileEntry,
        parent: FileEntry,
        requestedName: String,
        sourcePath: Path,
        sizeBytes: Long,
        expectedSha256: String,
    ): FileEntry {
        repeat(MAX_NAME_ATTEMPTS) { collisionIndex ->
            val candidateName = collisionDocumentName(requestedName, collisionIndex)
            val targetPath = childMaterializedPath(parent.materializedPath, candidateName)
            val existing = graph.indexedWorkspace.getByMaterializedPath(root.uuid, targetPath)
            if (existing != null) {
                if (!existing.isDirectory && !existing.inRecycleBin &&
                    existing.hash.equals(expectedSha256, ignoreCase = true)
                ) {
                    scheduleLibraryIndexingIfNeeded(root.uuid, existing)
                    return existing
                }
                return@repeat
            }
            val created = try {
                graph.indexedWorkspace.createFileInWorkspaceStreaming(
                    workspaceRootUuid = root.uuid,
                    uuid = UUID.randomUUID().toString(),
                    name = candidateName,
                    mimeType = ExternalMarkdown.MARKDOWN_MIME,
                    parentUuid = parent.uuid,
                    materializedPath = targetPath,
                    maxBytes = sizeBytes,
                ) { output ->
                    Files.newInputStream(sourcePath, NOFOLLOW_LINKS).use { input ->
                        input.copyTo(output)
                    }
                }
            } catch (collision: ExternalFolderException) {
                if (collision.code == "CONFLICT") return@repeat
                throw collision
            } catch (collision: IllegalStateException) {
                if (graph.indexedWorkspace.getByMaterializedPath(root.uuid, targetPath) != null) return@repeat
                throw collision
            }
            if (created.sizeBytes <= 0L || !created.hash.equals(expectedSha256, ignoreCase = true)) {
                withContext(NonCancellable) {
                    runCatching { graph.indexedWorkspace.rollbackCreatedEntry(root.uuid, created.uuid) }
                }
                throw IOException("外部文档内容校验失败")
            }
            try {
                graph.indexedWorkspace.confirmCreatedEntry(root.uuid, created.uuid)
                scheduleLibraryIndexingIfNeeded(root.uuid, created)
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    runCatching { graph.indexedWorkspace.rollbackCreatedEntry(root.uuid, created.uuid) }
                }
                throw cancelled
            } catch (failure: Exception) {
                withContext(NonCancellable) {
                    runCatching { graph.indexedWorkspace.rollbackCreatedEntry(root.uuid, created.uuid) }
                }
                throw failure
            }
            return created
        }
        throw IllegalStateException("同名文件过多")
    }

    private suspend fun scheduleLibraryIndexingIfNeeded(
        workspaceRootUuid: String,
        entry: FileEntry,
    ) {
        if (!DocumentReferenceExtractor.supports(entry)) return
        val retrieval = RagConfigPersistence(
            graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME),
        ).loadRetrievalConfig()
        val vectorCurrent = entry.vectorizedAt?.let { it >= entry.updatedAt } == true
        val graphCurrent = !retrieval.enableKnowledgeGraph ||
            entry.kgExtractedAt?.let { it >= entry.updatedAt } == true
        if (vectorCurrent && graphCurrent) return
        graph.wave3.pendingDocumentIndexCoordinator.publish(
            FileIndexEvent.Changed(
                workspaceRootUuid = workspaceRootUuid,
                fileUuid = entry.uuid,
                contentHash = entry.hash,
                targetEpoch = entry.updatedAt.coerceAtLeast(1L),
            ),
        )
    }

    private fun isValidKnowledgeFolder(entry: FileEntry, rootUuid: String): Boolean =
        entry.isDirectory && !entry.inRecycleBin &&
            (entry.workspaceRootUuid.isBlank() || entry.workspaceRootUuid == rootUuid) &&
            entry.materializedPath.startsWith('/') &&
            entry.materializedPath.split('/').filter(String::isNotEmpty).none { segment ->
                segment == "." || segment == ".." || WorkspaceInternalPaths.isReservedName(segment)
            }

    private fun normalizeLibraryDocumentName(raw: String): String? {
        val name = raw.trim()
        if (
            name.isEmpty() ||
            name == "." ||
            name == ".." ||
            name.length > 255 ||
            name.any { it.isISOControl() } ||
            '/' in name ||
            '\\' in name ||
            WorkspaceInternalPaths.isReservedName(name)
        ) return null
        val stem = name.substringBeforeLast('.').uppercase()
        if (stem in WINDOWS_RESERVED || RESERVED_DEVICE.matches(stem)) return null
        return name
    }

    private fun collisionDocumentName(original: String, index: Int): String {
        if (index == 0) return original
        val dot = original.lastIndexOf('.').takeIf { it > 0 }
        val base = if (dot == null) original else original.substring(0, dot)
        val extension = if (dot == null) "" else original.substring(dot)
        return "$base ($index)$extension"
    }

    private fun childMaterializedPath(parentPath: String, name: String): String =
        if (parentPath == "/") "/$name" else "${parentPath.trimEnd('/')}/$name"

    private companion object {
        const val GLOBAL_KNOWLEDGE_SESSION_ID = "__infinity_rag_workspace__"
        const val SYSTEM_AGENT_ID = "__system__"
        const val MAX_LIBRARY_DOCUMENT_BYTES = 100L * 1024L * 1024L
        const val MAX_NAME_ATTEMPTS = 10_000
        val WINDOWS_RESERVED = setOf("CON", "PRN", "AUX", "NUL")
        val RESERVED_DEVICE = Regex("(?:COM|LPT)[1-9]")
    }
}

/** 桌面端外部文档查看器 ViewModel 工厂（默认复合同源收件箱与工作区附件保存器）。 */
fun desktopExternalDocumentViewModelFactory(
    graph: DesktopAppGraph,
    sender: ExternalDocumentSender = defaultDesktopExternalDocumentSender(graph),
    @Suppress("UNUSED_PARAMETER")
    knowledgeRoot: File = graph.paths.dataDir.resolve(DESKTOP_KNOWLEDGE_ROOT_DIR),
): ViewModelProvider.Factory {
    val targets = DesktopExternalDocumentTargets(graph, knowledgeRoot)
    return externalDocumentViewModelFactory(
        stagingDirectory = graph.paths.dataDir.resolve(EXTERNAL_DOCUMENT_DIRECTORY),
        librarySave = { document, workspaceRootUuid, folderUuid ->
            targets.saveToKnowledgeDirectory(document, folderUuid, workspaceRootUuid)
        },
        sender = sender,
        targets = targets,
        folderMemory = PreferencesExternalFolderMemory(graph.platformServices.preferences.open(FOLDER_MEMORY_PREFS)),
    )
}

private fun defaultDesktopExternalDocumentSender(graph: DesktopAppGraph): ExternalDocumentSender =
    ExternalDocumentSender(
        inbox = graph.composerDocumentInbox,
        saver = graph.wave2S2.documentWorkspaceSaver,
    )

/** 通过桌面系统文件选择器挑选外部 Markdown 文档，并以 NOFOLLOW_LINKS 安全句柄打开。 */
fun pickDesktopExternalDocumentInput(uiActions: PlatformUiActions): ExternalDocumentInput? {
    val picked = uiActions.pickFiles(
        mimeTypes = listOf(ExternalMarkdown.MARKDOWN_MIME, "text/plain"),
        allowMultiple = false,
    ).firstOrNull() ?: return null
    return openDesktopExternalDocumentInput(File(picked.pathOrUri), picked.displayName)
}

/** 从本地文件路径构造外部文档输入，拒绝符号链接逃逸与非普通文件。 */
fun openDesktopExternalDocumentInput(file: File, displayName: String? = file.name): ExternalDocumentInput {
    val normalized = file.toPath().toAbsolutePath().normalize()
    val size = runCatching { Files.size(normalized) }.getOrNull()
    return ExternalDocumentInput(
        displayName = displayName ?: file.name,
        declaredSizeBytes = size,
        open = {
            if (!Files.isRegularFile(normalized, NOFOLLOW_LINKS)) {
                throw IOException("文件不存在或为符号链接")
            }
            Channels.newInputStream(FileChannel.open(normalized, READ, NOFOLLOW_LINKS))
        },
    )
}

private const val DESKTOP_KNOWLEDGE_ROOT_DIR = "knowledge-documents"
