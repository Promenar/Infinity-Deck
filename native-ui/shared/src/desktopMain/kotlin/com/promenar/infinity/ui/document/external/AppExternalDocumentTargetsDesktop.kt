package com.promenar.infinity.ui.document.external

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.document.external.ExternalDocument
import com.promenar.infinity.data.document.external.ExternalDocumentInput
import com.promenar.infinity.data.document.external.ExternalDocumentSender
import com.promenar.infinity.data.document.external.ExternalMarkdown
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.ui.hub.defaultNewSessionModelId
import java.io.File
import java.io.IOException
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.READ
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 桌面端外部文档目标数据源：目录浏览与落盘基于 [DesktopExternalFolderBackend]，会话与助手来自 [DesktopAppGraph]。 */
class DesktopExternalDocumentTargets(
    private val graph: DesktopAppGraph,
    private val knowledgeRoot: File = graph.paths.dataDir.resolve(DESKTOP_KNOWLEDGE_ROOT_DIR),
) : ExternalDocumentTargets {
    private val backend: DesktopExternalFolderBackend
        get() {
            Files.createDirectories(knowledgeRoot.toPath())
            return graph.desktopExternalFolderBackend(knowledgeRoot)
        }

    override suspend fun knowledgeRootUuid(): String = withContext(Dispatchers.IO) {
        Files.createDirectories(knowledgeRoot.toPath())
        "/"
    }

    override suspend fun folders(parentUuid: String): List<ExternalDocumentFolder> = withContext(Dispatchers.IO) {
        val dirPath = ExternalFolderPaths.normalize(parentUuid.ifBlank { "/" })
        backend.list(dirPath)
            .filter { it.isDirectory }
            .map { entry -> ExternalDocumentFolder(uuid = entry.path, name = entry.name, path = entry.path) }
    }

    override suspend fun folderExists(uuid: String): Boolean = withContext(Dispatchers.IO) {
        val dirPath = runCatching { ExternalFolderPaths.normalize(uuid) }.getOrNull() ?: return@withContext false
        if (dirPath == "/") return@withContext true
        runCatching { backend.stat(dirPath)?.isDirectory == true }.getOrDefault(false)
    }

    override suspend fun sessions(): List<ExternalDocumentSessionChoice> = withContext(Dispatchers.IO) {
        graph.database.sessionDao().getAll()
            .filter { it.sessionMode != "theater" }
            .sortedByDescending { it.updatedAt }
            .map { row -> ExternalDocumentSessionChoice(row.id, row.title, row.updatedAt) }
    }

    override suspend fun agents(): List<ExternalAgentChoice> =
        graph.agentRepository.observeAll().first().map { ExternalAgentChoice(it.id, it.name) }

    override suspend fun createSession(agentId: String): String? {
        val agent = runCatching { graph.agentRepository.observeById(agentId).first() }.getOrNull() ?: return null
        val modelId = agent.modelId.takeIf(String::isNotBlank) ?: defaultNewSessionModelId().orEmpty()
        return runCatching { graph.sessionRepository.create(agentId, modelId).id }.getOrNull()
    }

    /** 将暂存外部文档原子写入桌面知识库目录，同名时自动追加序号避免覆盖已有文档。 */
    suspend fun saveToKnowledgeDirectory(
        document: ExternalDocument,
        folderPath: String,
    ): ExternalDocumentLibrarySaveResult = withContext(Dispatchers.IO) {
        try {
            val activeBackend = backend
            val parent = ExternalFolderPaths.normalize(folderPath.ifBlank { "/" }).trimEnd('/')
            val targetName = uniqueDocumentName(activeBackend, parent, document.displayName)
            val targetPath = if (parent.isEmpty()) "/$targetName" else "$parent/$targetName"
            val bytes = document.file.readBytes()
            val saved = activeBackend.write(targetPath, bytes, expectedSha256 = null, createOnly = true)
            ExternalDocumentLibrarySaveResult.Saved(
                documentId = saved.path,
                name = saved.name,
                path = saved.path,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            ExternalDocumentLibrarySaveResult.Failed(failure.message)
        }
    }

    private suspend fun uniqueDocumentName(
        activeBackend: DesktopExternalFolderBackend,
        parent: String,
        rawName: String,
    ): String {
        val base = rawName.substringBeforeLast('.', rawName).ifBlank { "document" }
        val ext = rawName.substringAfterLast('.', "").takeIf(String::isNotBlank)
        var candidate = if (ext == null) base else "$base.$ext"
        var index = 1
        while (activeBackend.stat(if (parent.isEmpty()) "/$candidate" else "$parent/$candidate") != null) {
            candidate = if (ext == null) "$base ($index)" else "$base ($index).$ext"
            index++
        }
        return candidate
    }
}

/** 桌面端外部文档查看器 ViewModel 工厂。 */
fun desktopExternalDocumentViewModelFactory(
    graph: DesktopAppGraph,
    sender: ExternalDocumentSender,
    knowledgeRoot: File = graph.paths.dataDir.resolve(DESKTOP_KNOWLEDGE_ROOT_DIR),
): ViewModelProvider.Factory {
    val targets = DesktopExternalDocumentTargets(graph, knowledgeRoot)
    return externalDocumentViewModelFactory(
        stagingDirectory = graph.paths.dataDir.resolve(EXTERNAL_DOCUMENT_DIRECTORY),
        librarySave = { document, _, folderUuid -> targets.saveToKnowledgeDirectory(document, folderUuid) },
        sender = sender,
        targets = targets,
        folderMemory = PreferencesExternalFolderMemory(graph.platformServices.preferences.open(FOLDER_MEMORY_PREFS)),
    )
}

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
