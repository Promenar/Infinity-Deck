package com.promenar.infinity.ui.chat

import androidx.compose.runtime.*
import com.promenar.infinity.domain.files.*
import com.promenar.infinity.ui.chat.components.ResourceExplorerWorkspaceMode
import com.promenar.infinity.ui.workspace.SessionWorkspaceUi
import kotlinx.coroutines.*

// 仅把独立的末尾 @ 词视为引用。邮箱、已插入的引号路径、绝对路径均不触发。
internal fun referenceQuery(text: String): String? {
    val start = text.indexOfLast { it.isWhitespace() } + 1
    if (text.getOrNull(start) != '@' || text.length - start > 512) return null
    val query = text.substring(start + 1)
    return query.takeUnless { it.startsWith('/') || it.any { c -> c in "\\:\"@" || c.isISOControl() } ||
        it.split('/').any { part -> part == "." || part == ".." } }
}

internal fun validReferencePath(path: String) =
    !com.promenar.infinity.utils.SensitiveDataRedactor.isSensitivePath("/$path") &&
    path.none { it.isISOControl() || it in "\\\"" } &&
        path.split('/').none { it.isEmpty() || it.startsWith('.') }

internal fun insertReference(text: String, path: String): String {
    val query = referenceQuery(text) ?: return text
    if (!validReferencePath(path)) return text
    val quoted = if (path.any { it.isWhitespace() }) "\"$path\"" else path
    return text.dropLast(query.length) + quoted + " "
}

internal fun rankReferences(items: List<FileItem>, id: String, query: String): List<FileItem> {
    val matches = Array(4) { mutableListOf<FileItem>() }
    val seen = hashSetOf<String>()
    for (item in items) {
        val path = item.ref.path.removePrefix("/")
        if (item.ref.locationId != id || item.isDirectory || !validReferencePath(path) || !seen.add(path)) continue
        val name = path.substringAfterLast('/')
        val rank = when {
            query.isEmpty() || name.equals(query, true) -> 0
            name.startsWith(query, true) -> 1
            name.contains(query, true) -> 2
            path.contains(query, true) -> 3
            else -> continue
        }
        matches[rank] += item
    }
    return matches.asSequence().flatten().take(80).toList()
}

internal fun sourceLineValid(text: FilePreview.Text, line: Int): Boolean =
    line > 0 && !text.truncated && text.content.isNotEmpty() &&
        text.content.lineSequence().drop(line - 1).firstOrNull() != null

internal data class WorkspaceSource(val ref: FileRef, val lines: List<String>, val line: Int)

// 每次重新核对当前会话授权的主目录，目录变更时不转到私有空间或外部挂载。
internal class WorkbenchFiles(
    private val services: FileManagerServices,
    private val sessionId: String,
    private val workspace: SessionWorkspaceUi?,
) {
    var linked by mutableStateOf<WorkspaceSource?>(null)

    private suspend fun location(): String? {
        val mode = when (val w = workspace) {
            SessionWorkspaceUi.Private -> ResourceExplorerWorkspaceMode.Private
            is SessionWorkspaceUi.Directory -> ResourceExplorerWorkspaceMode.Directory(w.workspaceId,w.name,w.kind)
            else -> return null
        }
        return repositoryLocationId(sessionId, mode, services.locations.currentSessionLocations(sessionId))
    }

    suspend fun find(query: String): List<FileItem> = withContext(Dispatchers.IO) {
        val id = location() ?: return@withContext emptyList()
        val folder = query.substringBeforeLast('/', "")
        if (folder.isNotEmpty() && !validReferencePath(folder)) return@withContext emptyList()
        val start = if (folder.isEmpty()) "/" else "/$folder"
        val pending = ArrayDeque<String>()
        pending.add(start)
        val rows = ArrayList<FileItem>()
        var budget = 48
        // 目录逐层读取，查询被替换时及时取消。明确输入目录可以直接缩小范围。
        while (pending.isNotEmpty() && budget-- > 0 && rows.size < 6000) {
            ensureActive()
            val here = pending.removeFirst()
            val children = try { services.operations.list(id, here) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { continue }
            for (item in children) {
                val ref = item.ref
                if (ref.locationId != id || !validReferencePath(ref.path.removePrefix("/")) ||
                    ref.path.substringBeforeLast('/',"").ifEmpty { "/" } != here) continue
                if (item.isDirectory) {
                    if (pending.size < 48 && item.name !in ignoredFolders) pending.add(ref.path)
                } else if (rows.size < 6000) rows.add(item)
            }
            if (rows.size >= 80 && query.isEmpty()) break
        }
        rankReferences(rows,id,query)
    }

    suspend fun source(path: String, line: Int): WorkspaceSource? = withContext(Dispatchers.IO) {
        if (!validReferencePath(path) || line <= 0) return@withContext null
        val ref = repositoryFileRef(location(),path) ?: return@withContext null
        val item = services.operations.stat(ref) ?: return@withContext null
        if (item.ref != ref || item.isDirectory || item.sizeBytes > 524288L) return@withContext null
        val preview = services.operations.preview(ref,524288) as? FilePreview.Text ?: return@withContext null
        if (!sourceLineValid(preview,line) || location() != ref.locationId) return@withContext null
        WorkspaceSource(ref,preview.content.lines(),line)
    }

    suspend fun checkedSource(path: String, line: Int): WorkspaceSource? =
        try { source(path,line) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    private companion object {
        val ignoredFolders = setOf("build","node_modules","target","__pycache__")
    }
}

internal val LocalWorkbenchFiles = staticCompositionLocalOf<WorkbenchFiles?> { null }
