package com.promenar.infinity.doctext

import java.io.IOException
import java.util.Locale

/** 抽字支持的文档格式，按扩展名判定；DOC/DOCX 还会再按文件头复核。 */
public enum class DocumentTextFormat {
    PLAIN_TEXT,
    HTML,
    PDF,
    DOCX,
    LEGACY_DOC;

    public companion object {
        private val PLAIN_TEXT_EXTENSIONS = setOf("txt", "md", "markdown", "csv", "tsv", "json")

        /** 返回 null 表示不支持该扩展名。 */
        public fun fromFileName(name: String): DocumentTextFormat? =
            when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                in PLAIN_TEXT_EXTENSIONS -> PLAIN_TEXT
                "html", "htm" -> HTML
                "pdf" -> PDF
                "docx" -> DOCX
                "doc" -> LEGACY_DOC
                else -> null
            }
    }
}

/** 可由界面映射为本地化文案的失败分类。 */
public enum class DocumentTextError {
    FILE_NOT_FOUND,
    UNSUPPORTED_FORMAT,
    LEGACY_DOC_UNSUPPORTED,
    SOURCE_TOO_LARGE,
    TEXT_ENCODING_UNRECOGNIZED,
    HTML_LIMIT_EXCEEDED,
    PDF_NO_TEXT_LAYER,
    PDF_INVALID,
    PDF_UNAVAILABLE,
    DOCX_INVALID,
    DOCX_UNSAFE_XML,
    ARCHIVE_LIMIT_EXCEEDED,
    EMPTY_CONTENT,
}

/** 抽字失败；[message] 为可直接展示的中文说明，[error] 供界面做本地化映射。 */
public class DocumentTextException(
    public val error: DocumentTextError,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/** [truncated] 为 true 表示正文超过 maxChars，已在完整 Unicode 字符边界截断。 */
public data class DocumentTextResult(
    val text: String,
    val format: DocumentTextFormat,
    val truncated: Boolean,
)

/** 各格式的源文件体积上限。 */
public data class DocumentTextLimits(
    val maxTextSourceBytes: Long = 100L * 1024 * 1024,
    val maxHtmlSourceBytes: Long = 8L * 1024 * 1024,
    val maxPdfSourceBytes: Long = 100L * 1024 * 1024,
    val docx: DocxArchiveLimits = DocxArchiveLimits(),
) {
    init {
        require(maxTextSourceBytes > 0 && maxHtmlSourceBytes > 0 && maxPdfSourceBytes > 0) { "文档体积上限必须为正数" }
        require(maxHtmlSourceBytes <= Int.MAX_VALUE) { "HTML 体积上限不能超过 Int.MAX_VALUE" }
    }
}

/**
 * DOCX（ZIP）解压防线：源文件体积、条目数、单条目与总解压字节、压缩比与 XML 嵌套深度。
 *
 * 压缩比只在单条目解压量超过 [ratioGraceBytes] 后检查，避免小部件的高压缩比误判。
 */
public data class DocxArchiveLimits(
    val maxSourceBytes: Long = 50L * 1024 * 1024,
    val maxEntries: Int = 2_048,
    val maxEntryUncompressedBytes: Long = 32L * 1024 * 1024,
    val maxTotalUncompressedBytes: Long = 64L * 1024 * 1024,
    val maxCompressionRatio: Int = 100,
    val ratioGraceBytes: Long = 1L * 1024 * 1024,
    val maxXmlDepth: Int = 256,
) {
    init {
        require(maxSourceBytes > 0 && maxEntries > 0 && maxEntryUncompressedBytes > 0 && maxTotalUncompressedBytes > 0) {
            "DOCX 解压上限必须为正数"
        }
        require(maxCompressionRatio > 0 && ratioGraceBytes >= 0 && maxXmlDepth > 0) { "DOCX 压缩比与深度上限无效" }
    }
}

internal fun Long.toMiB(): Long = (this + 1024 * 1024 - 1) / (1024 * 1024)
