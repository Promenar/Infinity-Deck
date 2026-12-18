package com.promenar.infinity.recording.host

import com.promenar.infinity.data.library.LibraryExtractedDocumentReader
import com.promenar.infinity.data.library.LibraryTextReader
import com.promenar.infinity.data.library.toDocumentBody
import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.KgNodeDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.DocumentTextEncoding
import com.promenar.infinity.data.rag.OfflineHtmlDocumentExtractor
import com.promenar.infinity.recording.RecordingHotwordPolicy
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidate
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateCategory
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateSource
import com.promenar.infinity.recording.contracts.RecordingHotwordDocumentReader
import com.promenar.infinity.recording.contracts.RecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.contracts.RecordingKnowledgeDocumentSummary
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val PDF_MAX_BYTES = 100L * 1024 * 1024
private const val WORD_MAX_BYTES = 50L * 1024 * 1024
private const val HTML_MAX_BYTES = 32L * 1024 * 1024
private val TEXT_EXTENSIONS = setOf("txt", "md", "markdown", "csv", "tsv", "json")
private val HTML_EXTENSIONS = setOf("html", "htm")
private val EXTRACTED_MIME_TYPES = mapOf(
    "pdf" to "application/pdf",
    "docx" to DocumentReferenceExtractor.DOCX_MIME,
    "doc" to DocumentReferenceExtractor.DOC_MIME,
)

internal class InfinityRecordingHotwordDocumentReader : RecordingHotwordDocumentReader {
    override suspend fun readText(file: File, maxChars: Int): String = withContext(Dispatchers.IO) {
        require(maxChars >= 0)
        if (!file.isFile) throw IOException("资料文件不存在")
        val extension = file.extension.lowercase(Locale.ROOT)
        val text = when (extension) {
            in EXTRACTED_MIME_TYPES -> {
                requireSourceSize(file, if (extension == "pdf") PDF_MAX_BYTES else WORD_MAX_BYTES)
                val source = file.canonicalFile
                val entry = FileEntry(
                    uuid = source.name, parentUuid = null, name = source.name, hash = "",
                    mimeType = EXTRACTED_MIME_TYPES.getValue(extension), sizeBytes = source.length(),
                    physicalRootPath = source.parentFile.path, materializedPath = "/${source.name}",
                    createdAt = 0, updatedAt = source.lastModified(),
                )
                val budget = ((maxChars.toLong() + 1) * 4).coerceAtMost(DocumentReferenceExtractor.MAX_EXTRACTED_UTF8_BYTES)
                DocumentReferenceExtractor(1024, 0, budget).extract(entry).graphText
            }
            in HTML_EXTENSIONS -> {
                requireSourceSize(file, HTML_MAX_BYTES)
                val html = readTextPrefix(file, HTML_MAX_BYTES.toInt() + 1)
                requireSourceSize(file, HTML_MAX_BYTES)
                if (html.length > HTML_MAX_BYTES) throw IOException("HTML 文件超过大小上限")
                OfflineHtmlDocumentExtractor.extract(html)
            }
            in TEXT_EXTENSIONS -> readTextPrefix(file, maxChars)
            else -> throw IOException("不支持的热词资料文件类型")
        }
        boundedText(text, maxChars).also {
            if (it.isBlank()) throw IOException("资料没有可提取的正文")
        }
    }

    private fun requireSourceSize(file: File, maxBytes: Long) {
        if (file.length() > maxBytes) throw IOException("资料文件超过大小上限")
    }

    private fun readTextPrefix(file: File, maxChars: Int): String = DocumentTextEncoding.open(file).use { reader ->
        val text = StringBuilder()
        val buffer = CharArray(8192)
        // 为 BOM 和可能跨过截断边界的 Unicode 代理对预留字符。
        val target = maxChars.toLong() + 2
        while (text.length < target) {
            val count = reader.read(buffer, 0, minOf(buffer.size.toLong(), target - text.length).toInt())
            if (count < 0) break
            if (count > 0) text.append(buffer, 0, count)
        }
        boundedText(text.toString(), maxChars)
    }
}

internal class InfinityRecordingHotwordKnowledgeSource(
    private val fileDao: () -> FileEntryDao,
    private val kgNodeDao: () -> KgNodeDao,
    private val ensureRoot: suspend () -> FileEntry,
    private val cacheDirectory: () -> File,
) : RecordingHotwordKnowledgeSource {
    override suspend fun listDocuments(): List<RecordingKnowledgeDocumentSummary> = withContext(Dispatchers.IO) {
        val root = ensureRoot()
        val graph = kgNodeDao()
        fileDao().observeLibraryFiles(root.uuid).first()
            .filter(::supportsHotwords)
            .take(100)
            .map { entry ->
                val count = graph.getLibraryDocumentEntityNames(entry.uuid).size
                RecordingKnowledgeDocumentSummary(
                    id = entry.uuid,
                    title = entry.name,
                    subtitle = if (count > 0) "含 ${count} 个图谱实体" else "",
                    fileTypeLabel = entry.hotwordExtension().uppercase(Locale.ROOT),
                    kgEntityCount = count,
                )
            }
    }

    override suspend fun loadGraphEntities(documentIds: List<String>?): List<RecordingHotwordCandidate> =
        withContext(Dispatchers.IO) {
            // 等待宿主恢复完成后再获取 DAO，避免在启动恢复期间读取图谱。
            ensureRoot()
            val graph = kgNodeDao()
            val nodes = if (documentIds.isNullOrEmpty()) graph.getAll() else graph.getByDocIds(documentIds)
            nodes.mapNotNull { node ->
                val word = node.name.trim()
                if (!validGraphWord(word)) return@mapNotNull null
                RecordingHotwordCandidate(
                    text = word,
                    category = when (node.type.trim().lowercase(Locale.ROOT)) {
                        "person", "organization", "org" -> RecordingHotwordCandidateCategory.PERSON_ORG
                        "location", "place", "project" -> RecordingHotwordCandidateCategory.PLACE_PROJECT
                        "concept", "item", "term", "acronym", "technology" -> RecordingHotwordCandidateCategory.TERM_ACRONYM
                        else -> RecordingHotwordCandidateCategory.GENERAL
                    },
                    source = RecordingHotwordCandidateSource.KNOWLEDGE_GRAPH,
                    selected = true,
                )
            }.distinctBy { it.text.lowercase(Locale.ROOT) }
        }

    override suspend fun readDocumentsText(documentIds: List<String>, maxChars: Int): String = withContext(Dispatchers.IO) {
        require(maxChars >= 0)
        val root = ensureRoot()
        val dao = fileDao()
        val textReader = LibraryTextReader(dao, ensureRoot)
        val extractedReader by lazy { LibraryExtractedDocumentReader(dao, ensureRoot, cacheDirectory()) }
        val result = StringBuilder()
        for (id in documentIds.distinct()) {
            currentCoroutineContext().ensureActive()
            val separator = if (result.isEmpty()) "" else "\n\n"
            val remaining = maxChars - result.length - separator.length
            if (remaining <= 0) break
            val text = try {
                val entry = dao.getActiveByUuid(root.uuid, id)?.takeIf(::supportsHotwords) ?: continue
                val extension = entry.hotwordExtension()
                val content = when (extension) {
                    in EXTRACTED_MIME_TYPES -> extractedReader.read(entry, remaining).text
                    in HTML_EXTENSIONS -> {
                        if (entry.sizeBytes > HTML_MAX_BYTES) throw IOException("HTML 文件超过大小上限")
                        // HTML 先提取正文，再按剩余字符预算截断。
                        val markup = textReader.read(root.uuid, id, 16 * 1024 * 1024).text
                        OfflineHtmlDocumentExtractor.extract(markup)
                    }
                    else -> textReader.read(root.uuid, id, remaining).text
                }
                boundedText(content, remaining)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 个别资料不可读时继续处理其他已选资料。
                continue
            }
            if (text.isBlank()) continue
            result.append(separator).append(text)
        }
        result.toString().also {
            if (it.isBlank()) throw IOException("所选资料没有可提取的正文")
        }
    }
}

private fun FileEntry.hotwordExtension(): String = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

private fun supportsHotwords(entry: FileEntry): Boolean =
    !entry.isDirectory && !entry.inRecycleBin && entry.hotwordExtension().let {
        it in TEXT_EXTENSIONS || it in HTML_EXTENSIONS || it in EXTRACTED_MIME_TYPES
    }

private val graphSentencePunctuation = Regex("""[。！？!?…；;]|\.(?=\s|$)""")
private val graphUrl = Regex("""(?i)(?:https?://|www\.)""")

private fun validGraphWord(word: String): Boolean =
    word.length in 1..RecordingHotwordPolicy.MAX_LENGTH && word.any(Char::isLetter) &&
        word.none(Char::isISOControl) && !graphSentencePunctuation.containsMatchIn(word) && !graphUrl.containsMatchIn(word)

private fun boundedText(text: String, maxChars: Int): String {
    val content = text.removePrefix("\uFEFF")
    if ('\u0000' in content) throw IOException("资料文件不是文本")
    return toDocumentBody(content, maxChars, markdown = false, extracted = false).text
}
