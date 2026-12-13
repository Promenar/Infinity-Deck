package com.promenar.infinity.data.library.runtime

import com.promenar.infinity.data.rag.DocumentFormatError
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_format_doc_invalid
import com.promenar.infinity.resources.library_format_pdf_no_text_layer
import com.promenar.infinity.resources.library_format_text_encoding_unrecognized
import com.promenar.infinity.resources.library_format_unsupported_format
import org.jetbrains.compose.resources.StringResource

/**
 * 索引失败的稳定错误码（`library.format.*`，由文档抽取写入队列 error）到说明文字资源的映射。
 * 资料页待处理列表、文档详情与资源管理器详情共用，未知内容返回 null，由调用方保留原文或通用文案。
 */
object LibraryFormatErrors {
    const val PDF_NO_TEXT_LAYER = "library.format.pdf_no_text_layer"
    const val TEXT_ENCODING_UNRECOGNIZED = "library.format.text_encoding_unrecognized"
    const val UNSUPPORTED_FORMAT = "library.format.unsupported_format"
    const val DOC_INVALID = "library.format.doc_invalid"

    /** 队列 error 字段写入的错误码。 */
    fun codeFor(error: DocumentFormatError): String = "library.format.${error.name.lowercase()}"

    fun resourceFor(error: String?): StringResource? = when (error?.trim()) {
        PDF_NO_TEXT_LAYER -> Res.string.library_format_pdf_no_text_layer
        TEXT_ENCODING_UNRECOGNIZED -> Res.string.library_format_text_encoding_unrecognized
        UNSUPPORTED_FORMAT -> Res.string.library_format_unsupported_format
        DOC_INVALID -> Res.string.library_format_doc_invalid
        else -> null
    }

    internal val resources: List<StringResource> = DocumentFormatError.entries.map { error ->
        checkNotNull(resourceFor(codeFor(error)))
    }
}
