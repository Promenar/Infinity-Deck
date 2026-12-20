package com.promenar.infinity.voice.hotword

import com.promenar.infinity.doctext.DocumentTextError
import com.promenar.infinity.doctext.DocumentTextException
import com.promenar.infinity.doctext.DocumentTextExtractor
import com.promenar.infinity.doctext.DocumentTextFormat
import com.promenar.infinity.doctext.DocumentTextLimits
import com.promenar.infinity.doctext.DocumentTextResult
import com.promenar.infinity.recording.contracts.RecordingHotwordDocumentReader
import java.io.File

/**
 * Infinity Voice 独立热词参考文档读取网关（零 Apache POI 依赖）：
 * - 直接桥接 `:core-doc-text-extract` 的 [DocumentTextExtractor]；
 * - 支持 `TXT / MD / CSV / TSV / JSON / HTML / PDF / DOCX`；
 * - 拒绝旧二进制 `.doc` 并返回明确可读的另存为 `.docx` 提示；
 * - 内置安全字符预算上限、NUL 字符清洗与大文件体积保护，供 `RecordingController` 直接调用。
 */
public class StandaloneHotwordSourceGateway(
    private val limits: DocumentTextLimits = DEFAULT_HOTWORD_DOCUMENT_LIMITS,
    private val hardMaxChars: Int = HARD_MAX_CHARS,
    private val extractor: DocumentTextExtractor = DocumentTextExtractor(limits = limits),
) : RecordingHotwordDocumentReader {

    init {
        require(hardMaxChars > 0) { "热词文档字符硬上限必须为正数" }
    }

    override suspend fun readText(file: File, maxChars: Int): String =
        extract(file = file, maxChars = maxChars).text

    /**
     * 提取文档文本并返回完整元数据（格式分类与是否发生字符预算截断）。
     */
    public suspend fun extract(
        file: File,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): DocumentTextResult {
        require(maxChars >= 0) { "maxChars 不能为负数" }
        val effectiveBudget = maxChars.coerceAtMost(hardMaxChars)
        val result = extractor.extract(file = file, maxChars = effectiveBudget)
        val sanitized = result.text.replace("\u0000", "")
        if (effectiveBudget > 0 && sanitized.isBlank()) {
            throw DocumentTextException(DocumentTextError.EMPTY_CONTENT, "资料没有可提取的正文")
        }
        return result.copy(
            text = sanitized,
            truncated = result.truncated || maxChars > hardMaxChars,
        )
    }

    /** 判断文件名是否属于受支持的热词导入扩展名（排除旧版 `.doc`）。 */
    public fun isSupportedFileName(fileName: String): Boolean {
        val format = DocumentTextFormat.fromFileName(fileName) ?: return false
        return format != DocumentTextFormat.LEGACY_DOC
    }

    public companion object {
        public const val DEFAULT_MAX_CHARS: Int = 80_000
        public const val HARD_MAX_CHARS: Int = 200_000

        /** 热词提取专用的审慎文件体积上限（文本/PDF 32 MiB、DOCX 24 MiB、HTML 4 MiB）。 */
        public val DEFAULT_HOTWORD_DOCUMENT_LIMITS: DocumentTextLimits = DocumentTextLimits(
            maxTextSourceBytes = 32L * 1024L * 1024L,
            maxHtmlSourceBytes = 4L * 1024L * 1024L,
            maxPdfSourceBytes = 32L * 1024L * 1024L,
        )
    }
}
