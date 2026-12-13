package com.promenar.infinity.data.files

import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteStatement
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.domain.files.FileGraphState
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.MimeTypes
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes

internal actual fun platformFileManager(context: LegacyContext): FileManagerPlatform = object : FileManagerPlatform {
    override val cacheDir: File get() = context.services.paths.cacheDir

    override fun importMetadata(uri: String): FileImportMetadata {
        val file = sourcePath(uri)
        return FileImportMetadata(file.fileName.toString(), Files.size(file))
    }

    override fun openImport(uri: String) = Channels.newInputStream(FileChannel.open(sourcePath(uri), READ, NOFOLLOW_LINKS))
    override fun share(file: File, name: String?): String = file.toURI().toASCIIString()

    private fun sourcePath(raw: String): Path {
        val uri = URI(raw)
        require(uri.scheme == "file" && uri.authority == null) { "仅支持本地文件" }
        val path = Path.of(uri).toAbsolutePath().normalize()
        var current = requireNotNull(path.root)
        for (part in path) {
            current = current.resolve(part)
            val attributes = Files.readAttributes(current, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (attributes.isSymbolicLink) throw IOException("本地文件路径经过符号链接")
        }
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw IOException("本地文件不存在")
        return path
    }
}

internal actual fun platformDocumentAuthority(uri: String): String? = runCatching { URI(uri).authority }.getOrNull()

internal actual fun platformIndexableFile(mimeType: String?, name: String): Boolean =
    mimeType in DocumentReferenceExtractor.SUPPORTED_MIME_TYPES ||
        MimeTypes.fromFileName(name) in DocumentReferenceExtractor.SUPPORTED_MIME_TYPES

internal actual val platformGraphState: GraphStatePort = object : GraphStatePort {
    override fun state(extractedAt: Long?, updatedAt: Long, error: String?): FileGraphState = when {
        error == "kg.confirmation_required" -> FileGraphState.CONFIRMATION_REQUIRED
        error?.startsWith("kg.budget.") == true -> FileGraphState.PARTIAL
        error?.startsWith("kg.failed") == true -> FileGraphState.FAILED
        extractedAt != null && extractedAt >= updatedAt -> FileGraphState.EXTRACTED
        else -> FileGraphState.NOT_EXTRACTED
    }

    override fun isGraphIssue(error: String?): Boolean =
        error == "kg.confirmation_required" || error?.startsWith("kg.failed") == true ||
            error?.startsWith("kg.budget.") == true
}

internal actual fun platformResourceRegistrySql(database: InfinityDatabase): ResourceRegistrySql =
    object : ResourceRegistrySql {
        override suspend fun execSql(sqlText: String, vararg args: Any?) {
            database.useWriterConnection { connection ->
                connection.usePrepared(sqlText) { statement ->
                    args.forEachIndexed { offset, value ->
                        val index = offset + 1
                        when (value) {
                            null -> statement.bindNull(index)
                            is Number -> statement.bindLong(index, value.toLong())
                            is String -> statement.bindText(index, value)
                            else -> error("统一资源登记 SQL 参数无效")
                        }
                    }
                    statement.step()
                }
            }
        }

        override suspend fun <T> queryList(sqlText: String, row: (SQLiteStatement) -> T): List<T> =
            database.useWriterConnection { connection ->
                connection.usePrepared(sqlText) { statement ->
                    buildList { while (statement.step()) add(row(statement)) }
                }
            }
    }

internal actual fun platformIndexableSnapshot(mimeType: String): Boolean =
    mimeType in DocumentReferenceExtractor.SUPPORTED_MIME_TYPES
