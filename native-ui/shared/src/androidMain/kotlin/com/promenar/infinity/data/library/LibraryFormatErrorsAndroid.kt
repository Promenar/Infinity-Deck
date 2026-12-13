package com.promenar.infinity.data.library

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.data.library.runtime.LibraryFormatErrors as SharedLibraryFormatErrors
import com.promenar.infinity.data.rag.DocumentFormatError

/**
 * 索引失败的稳定错误码（`library.format.*`，由文档抽取写入队列 error）到说明文字资源的映射。
 * 资料页待处理列表、文档详情与资源管理器详情共用，未知内容返回 null，由调用方保留原文或通用文案。
 */
object LibraryFormatErrors {
    const val PDF_NO_TEXT_LAYER = SharedLibraryFormatErrors.PDF_NO_TEXT_LAYER
    const val TEXT_ENCODING_UNRECOGNIZED = SharedLibraryFormatErrors.TEXT_ENCODING_UNRECOGNIZED
    const val UNSUPPORTED_FORMAT = SharedLibraryFormatErrors.UNSUPPORTED_FORMAT
    const val DOC_INVALID = SharedLibraryFormatErrors.DOC_INVALID

    /** 队列 error 字段写入的错误码。 */
    fun codeFor(error: DocumentFormatError): String = SharedLibraryFormatErrors.codeFor(error)

    @StringRes
    fun resourceFor(error: String?): Int? = when (error?.trim()) {
        PDF_NO_TEXT_LAYER -> R.string.library_format_pdf_no_text_layer
        TEXT_ENCODING_UNRECOGNIZED -> R.string.library_format_text_encoding_unrecognized
        UNSUPPORTED_FORMAT -> R.string.library_format_unsupported_format
        DOC_INVALID -> R.string.library_format_doc_invalid
        else -> null
    }
}
