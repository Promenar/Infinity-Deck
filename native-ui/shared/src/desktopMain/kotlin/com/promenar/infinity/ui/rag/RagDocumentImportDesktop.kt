package com.promenar.infinity.ui.rag

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.DocumentFormatException
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.DocumentTextEncoding
import com.promenar.infinity.data.repository.WorkspaceFileTooLargeException
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.MimeTypes
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.rag_import_unknown_error
import com.promenar.infinity.resources.rag_import_unknown_file
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

private val DESKTOP_RAG_PICKER_MIME_TYPES = listOf(
    "text/*",
    "application/pdf",
    "application/json",
    "application/xml",
    "application/yaml",
    DocumentReferenceExtractor.DOC_MIME,
    DocumentReferenceExtractor.DOCX_MIME,
)

@Composable
actual fun rememberRagDocumentPicker(
    onPicked: (List<RagImportRequestItem>) -> Unit,
): (() -> Unit)? {
    val uiActions = LocalPlatformUiActions.current
    if (uiActions === NoopPlatformUiActions) return null
    val scope = rememberCoroutineScope()
    return remember(uiActions, scope, onPicked) {
        {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    uiActions.pickFiles(
                        mimeTypes = DESKTOP_RAG_PICKER_MIME_TYPES,
                        allowMultiple = true,
                    )
                }
                if (picked.isNotEmpty()) {
                    onPicked(picked.map { it.toRagImportRequestItem() })
                }
            }
        }
    }
}

/**
 * Desktop 端知识库文档导入器：
 * 以有界流式方式校验并写入本机 PDF/DOCX/DOC/HTML/Markdown/TXT/代码文档至工作区，
 * 随后经 [LibraryDocumentIndexer] 进入真实向量化与知识图谱队列；入队失败时回滚已建条目。
 */
internal class DesktopRagDocumentImporter(
    private val workspaceRepository: IWorkspaceRepository,
    private val libraryIndexerProvider: () -> LibraryDocumentIndexer,
) : RagDocumentImporter {

    override suspend fun importItems(
        items: List<RagImportRequestItem>,
        workspaceRootUuid: String,
        parentUuid: String,
    ): RagImportBatchOutcome = withContext(Dispatchers.IO) {
        val unknownFile = runCatching { getString(Res.string.rag_import_unknown_file) }.getOrDefault("Unknown file")
        val unknownError = runCatching { getString(Res.string.rag_import_unknown_error) }.getOrDefault("Unknown error")

        if (workspaceRootUuid.isBlank() || parentUuid.isBlank()) {
            return@withContext RagImportBatchOutcome(
                importedCount = 0,
                failures = items.map { "${it.displayName ?: unknownFile} (TargetRequired)" },
            )
        }
        val target = resolveTarget(workspaceRootUuid, parentUuid)
            ?: return@withContext RagImportBatchOutcome(
                importedCount = 0,
                failures = items.map { "${it.displayName ?: unknownFile} (TargetRequired)" },
            )

        var importedCount = 0
        var acceptedBytes = 0L
        val failures = mutableListOf<String>()

        for (item in items) {
            val file = resolveLocalFile(item.source)
            val rawName = item.displayName?.takeIf { it.isNotBlank() }
                ?: file?.name?.takeIf { it.isNotBlank() }
                ?: unknownFile

            if (file == null || !file.isFile || !file.canRead()) {
                failures += "$rawName (ReadFailed)"
                continue
            }

            val safeName = normalizeFileName(rawName)
            if (safeName == null) {
                failures += "$rawName (InvalidName)"
                continue
            }

            val sizeBytes = file.length()
            if (sizeBytes <= 0L) {
                failures += "$safeName (EmptyFile)"
                continue
            }

            val resolvedMime = resolveIndexableMime(item.mimeType, safeName)
            if (resolvedMime == null) {
                failures += "$safeName (UnsupportedMime)"
                continue
            }

            val formatLimit = formatSizeLimit(resolvedMime)
            if (sizeBytes > formatLimit) {
                failures += "$safeName (ItemTooLarge)"
                continue
            }
            if (acceptedBytes > MAX_BATCH_BYTES - sizeBytes) {
                failures += "$safeName (BatchTooLarge)"
                continue
            }

            try {
                val itemLimit = minOf(formatLimit, MAX_BATCH_BYTES - acceptedBytes)
                var validatedDigest: ByteArray? = null
                if (!validateFileContent(file, safeName, resolvedMime, itemLimit) { digest ->
                        validatedDigest = digest
                    }
                ) {
                    failures += "$safeName (MimeMismatch)"
                    continue
                }

                val createdEntry = createWithStableName(
                    workspaceRootUuid = workspaceRootUuid,
                    parentUuid = target.uuid,
                    parentPath = target.materializedPath,
                    requestedName = safeName,
                    mimeType = resolvedMime,
                    maxBytes = itemLimit,
                ) { output ->
                    file.inputStream().buffered().use { input ->
                        val digest = MessageDigest.getInstance("SHA-256")
                        DigestInputStream(input, digest).copyTo(output, DEFAULT_BUFFER_SIZE)
                        val expected = validatedDigest
                        if (expected != null && !expected.contentEquals(digest.digest())) {
                            throw IOException("导入期间源文件内容发生变化")
                        }
                    }
                }

                if (createdEntry.sizeBytes <= 0L) {
                    workspaceRepository.rollbackCreatedEntry(workspaceRootUuid, createdEntry.uuid)
                    failures += "$safeName (EmptyFile)"
                    continue
                }

                acceptedBytes += createdEntry.sizeBytes
                try {
                    libraryIndexerProvider().enqueue(workspaceRootUuid, createdEntry)
                    workspaceRepository.confirmCreatedEntry(workspaceRootUuid, createdEntry.uuid)
                    importedCount += 1
                } catch (cancelled: CancellationException) {
                    try {
                        withContext(NonCancellable) {
                            workspaceRepository.rollbackCreatedEntry(workspaceRootUuid, createdEntry.uuid)
                        }
                    } catch (cleanupFailure: Exception) {
                        cancelled.addSuppressed(cleanupFailure)
                    }
                    throw cancelled
                } catch (failure: Exception) {
                    try {
                        workspaceRepository.rollbackCreatedEntry(workspaceRootUuid, createdEntry.uuid)
                        acceptedBytes -= createdEntry.sizeBytes
                    } catch (cleanupFailure: Exception) {
                        failure.addSuppressed(cleanupFailure)
                    }
                    failures += "$safeName - ${failure.message?.take(80) ?: unknownError}"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DocumentFormatException) {
                failures += "$safeName (MimeMismatch)"
            } catch (_: WorkspaceFileTooLargeException) {
                failures += if (acceptedBytes > 0L) "$safeName (BatchTooLarge)" else "$safeName (ItemTooLarge)"
            } catch (_: SecurityException) {
                failures += "$safeName (PermissionDenied)"
            } catch (failure: Exception) {
                failures += "$safeName - ${failure.message?.take(80) ?: unknownError}"
            }
        }

        RagImportBatchOutcome(
            importedCount = importedCount,
            failures = failures,
        )
    }

    private suspend fun resolveTarget(workspaceRootUuid: String, parentUuid: String): ImportTarget? {
        if (parentUuid == workspaceRootUuid) return ImportTarget(parentUuid, "/")
        val entry = try {
            workspaceRepository.getByUuid(workspaceRootUuid, parentUuid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return null
        } ?: return null
        if (!entry.isDirectory || entry.inRecycleBin ||
            (entry.workspaceRootUuid.isNotBlank() && entry.workspaceRootUuid != workspaceRootUuid) ||
            !isSafeParentPath(entry.materializedPath)
        ) {
            return null
        }
        return ImportTarget(entry.uuid, entry.materializedPath)
    }

    private suspend fun createWithStableName(
        workspaceRootUuid: String,
        parentUuid: String,
        parentPath: String,
        requestedName: String,
        mimeType: String,
        maxBytes: Long,
        writer: (java.io.OutputStream) -> Unit,
    ): FileEntry {
        repeat(MAX_NAME_ATTEMPTS) { collisionIndex ->
            val name = collisionName(requestedName, collisionIndex)
            val path = childPath(parentPath, name)
            if (workspaceRepository.getByMaterializedPath(workspaceRootUuid, path) != null) {
                return@repeat
            }
            try {
                return workspaceRepository.createFileInWorkspaceStreaming(
                    workspaceRootUuid = workspaceRootUuid,
                    uuid = UUID.randomUUID().toString(),
                    name = name,
                    mimeType = mimeType,
                    parentUuid = parentUuid,
                    materializedPath = path,
                    maxBytes = maxBytes,
                    writer = writer,
                )
            } catch (collision: IllegalStateException) {
                if (workspaceRepository.getByMaterializedPath(workspaceRootUuid, path) == null) {
                    throw collision
                }
            }
        }
        throw IllegalStateException("同名文件过多")
    }

    private fun validateFileContent(
        file: File,
        safeName: String,
        resolvedMime: String,
        limitBytes: Long,
        onTextDigest: (ByteArray) -> Unit,
    ): Boolean = when (resolvedMime) {
        "application/pdf" -> {
            safeName.endsWith(".pdf", ignoreCase = true) && hasHeader(file, PDF_MAGIC)
        }
        DocumentReferenceExtractor.DOC_MIME -> {
            safeName.endsWith(".doc", ignoreCase = true) && hasHeader(file, DOC_OLE_MAGIC)
        }
        DocumentReferenceExtractor.DOCX_MIME -> {
            safeName.endsWith(".docx", ignoreCase = true) && isValidDocxArchive(file)
        }
        else -> {
            var digestBytes: ByteArray? = null
            DocumentTextEncoding.detect { check ->
                file.inputStream().buffered().use { raw ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val limited = BoundedInputStream(raw, limitBytes)
                    val valid = check(DigestInputStream(limited, digest))
                    digestBytes = digest.digest()
                    valid
                }
            }
            digestBytes?.let(onTextDigest)
            true
        }
    }

    private fun hasHeader(file: File, magic: ByteArray): Boolean {
        val header = ByteArray(magic.size)
        var readTotal = 0
        file.inputStream().use { input ->
            while (readTotal < magic.size) {
                val count = input.read(header, readTotal, magic.size - readTotal)
                if (count < 0) return false
                readTotal += count
            }
        }
        return header.contentEquals(magic)
    }

    private fun isValidDocxArchive(file: File): Boolean {
        var hasContentTypes = false
        var hasWordDocument = false
        var entries = 0
        var expandedBytes = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        return try {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries += 1
                    if (entries > MAX_DOCX_ENTRIES) return false
                    when (entry.name) {
                        "[Content_Types].xml" -> hasContentTypes = true
                        "word/document.xml" -> hasWordDocument = true
                    }
                    while (true) {
                        val remaining = MAX_DOCX_EXPANDED_BYTES - expandedBytes
                        val count = zip.read(buffer, 0, minOf(buffer.size.toLong(), remaining + 1).toInt())
                        if (count < 0) break
                        if (count == 0) return false
                        expandedBytes += count
                        if (expandedBytes > MAX_DOCX_EXPANDED_BYTES) return false
                    }
                }
            }
            hasContentTypes && hasWordDocument
        } catch (_: IOException) {
            false
        }
    }

    private class BoundedInputStream(
        input: InputStream,
        private val limitBytes: Long,
    ) : FilterInputStream(input) {
        private var consumed = 0L

        override fun read(): Int {
            val value = super.read()
            if (value >= 0 && ++consumed > limitBytes) {
                throw WorkspaceFileTooLargeException(limitBytes)
            }
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = super.read(buffer, offset, length)
            if (count > 0) {
                consumed += count
                if (consumed > limitBytes) {
                    throw WorkspaceFileTooLargeException(limitBytes)
                }
            }
            return count
        }
    }

    private data class ImportTarget(val uuid: String, val materializedPath: String)

    companion object {
        private const val MAX_ITEM_BYTES = 100L * 1024 * 1024
        private const val MAX_BATCH_BYTES = 100L * 1024 * 1024
        private const val MAX_DOCX_BYTES = 50L * 1024 * 1024
        private const val MAX_DOCX_EXPANDED_BYTES = 64L * 1024 * 1024
        private const val MAX_DOCX_ENTRIES = 2_048
        private const val MAX_NAME_ATTEMPTS = 10_000
        private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
        private val DOC_OLE_MAGIC = byteArrayOf(
            0xd0.toByte(),
            0xcf.toByte(),
            0x11,
            0xe0.toByte(),
            0xa1.toByte(),
            0xb1.toByte(),
            0x1a,
            0xe1.toByte(),
        )
        private val WINDOWS_RESERVED = setOf("CON", "PRN", "AUX", "NUL")
        private val RESERVED_DEVICE = Regex("(?:COM|LPT)[1-9]")
        private val CODE_AND_CONFIG_TEXT_MIMES = setOf(
            "application/xml",
            "application/yaml",
            "application/x-yaml",
            "application/javascript",
            "application/typescript",
            "application/x-sh",
            "application/sql",
            "application/toml",
        )

        private fun resolveLocalFile(source: String): File? {
            val trimmed = source.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith("file:", ignoreCase = true)) {
                return runCatching { File(URI(trimmed)) }.getOrNull()
            }
            return File(trimmed)
        }

        private fun normalizeFileName(raw: String): String? {
            val name = raw.trim()
            if (name.isEmpty() || name == "." || name == ".." || name.length > 255 ||
                name.any { it.isISOControl() } || '/' in name || '\\' in name ||
                WorkspaceInternalPaths.isReservedName(name)
            ) {
                return null
            }
            val stem = name.substringBeforeLast('.').uppercase(Locale.ROOT)
            if (stem in WINDOWS_RESERVED || RESERVED_DEVICE.matches(stem)) return null
            return name
        }

        private fun collisionName(original: String, index: Int): String {
            if (index == 0) return original
            val dot = original.lastIndexOf('.').takeIf { it > 0 }
            val base = if (dot == null) original else original.substring(0, dot)
            val extension = if (dot == null) "" else original.substring(dot)
            return "$base ($index)$extension"
        }

        private fun childPath(parentPath: String, name: String): String =
            if (parentPath == "/") "/$name" else "${parentPath.trimEnd('/')}/$name"

        private fun isSafeParentPath(path: String): Boolean =
            path.startsWith('/') && path.split('/').none {
                it == "." || it == ".." || WorkspaceInternalPaths.isReservedName(it)
            }

        private fun formatSizeLimit(mimeType: String): Long = when (mimeType) {
            DocumentReferenceExtractor.DOCX_MIME, DocumentReferenceExtractor.DOC_MIME -> MAX_DOCX_BYTES
            DocumentReferenceExtractor.HTML_MIME -> DocumentReferenceExtractor.MAX_HTML_SOURCE_BYTES
            else -> MAX_ITEM_BYTES
        }

        /**
         * 将声明/扩展名 MIME 映射为 [DocumentReferenceExtractor] 可安全索引的标准类型；
         * 代码与配置文件（如 .ts/.js/.css/.yaml/.xml/.kt/.py）统一按 `text/plain` 校验编码后入库索引。
         */
        private fun resolveIndexableMime(declaredMime: String?, fileName: String): String? {
            val normalized = declaredMime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
                ?.takeIf { it.isNotEmpty() && it != "application/octet-stream" }
            val byExtension = MimeTypes.fromFileName(fileName)?.lowercase(Locale.ROOT)
            val candidate = byExtension ?: normalized ?: return null
            return when {
                candidate in DocumentReferenceExtractor.SUPPORTED_MIME_TYPES -> candidate
                candidate.startsWith("text/") || candidate in CODE_AND_CONFIG_TEXT_MIMES -> "text/plain"
                else -> null
            }
        }
    }
}
