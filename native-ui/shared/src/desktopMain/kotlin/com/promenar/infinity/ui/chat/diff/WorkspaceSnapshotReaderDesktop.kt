package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.data.repository.WorkspaceContentTooLargeException
import com.promenar.infinity.data.repository.defaultWorkspaceContentFileOps
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import java.io.File
import java.io.InputStream
import java.nio.file.NoSuchFileException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

internal actual val defaultPrivateWorkspaceReader: PrivateWorkspaceReader = object : PrivateWorkspaceReader {
    private val ops = defaultWorkspaceContentFileOps()

    override suspend fun read(workspace: IWorkspaceRepository, rootUuid: String, path: String, maxBytes: Long): ByteArray =
        withContext(Dispatchers.IO) {
            val (rootPath, segments) = resolvePrivateTarget(workspace, rootUuid, path)
            ops.readLimited(rootPath, segments, maxBytes)
        }

    override suspend fun <T> readStream(
        workspace: IWorkspaceRepository,
        rootUuid: String,
        path: String,
        maxBytes: Long,
        consume: suspend (InputStream) -> T,
    ): T = withContext(Dispatchers.IO) {
        val (rootPath, segments) = resolvePrivateTarget(workspace, rootUuid, path)
        ops.readStreamLimited(rootPath, segments, maxBytes) { input ->
            runBlocking { consume(input) }
        }
    }

    private suspend fun resolvePrivateTarget(
        workspace: IWorkspaceRepository,
        rootUuid: String,
        path: String,
    ): Pair<java.nio.file.Path, List<String>> {
        val entry = workspace.getByMaterializedPath(rootUuid, path)
            ?: throw NoSuchFileException(path)
        val rootDir = entry.physicalRootPath.ifBlank {
            workspace.getByUuid(rootUuid, rootUuid)?.physicalRootPath.orEmpty()
        }
        require(rootDir.isNotBlank()) { "私有工作区缺少物理根目录" }
        val segments = entry.materializedPath.trim().replace('\\', '/').split('/').filter(String::isNotEmpty)
        require(segments.isNotEmpty()) { "私有工作区路径无效" }
        return File(rootDir).toPath().toRealPath() to segments
    }
}

internal actual fun isWorkspaceFileTooLargeException(failure: Throwable): Boolean =
    failure is WorkspaceContentTooLargeException
