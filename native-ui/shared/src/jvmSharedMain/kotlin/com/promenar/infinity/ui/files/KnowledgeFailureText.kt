package com.promenar.infinity.ui.files

import androidx.compose.runtime.Composable
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_format_doc_invalid
import com.promenar.infinity.resources.library_format_pdf_no_text_layer
import com.promenar.infinity.resources.library_format_text_encoding_unrecognized
import com.promenar.infinity.resources.library_format_unsupported_format
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 索引失败稳定错误码（`library.format.*`）到本地化说明资源的纯数据映射，不依赖 Wave 3 资料模块。 */
private fun knowledgeFailureResource(reason: String): StringResource? = when (reason.trim()) {
    "library.format.pdf_no_text_layer" -> Res.string.library_format_pdf_no_text_layer
    "library.format.text_encoding_unrecognized" -> Res.string.library_format_text_encoding_unrecognized
    "library.format.unsupported_format" -> Res.string.library_format_unsupported_format
    "library.format.doc_invalid" -> Res.string.library_format_doc_invalid
    else -> null
}

/** 索引失败原因的显示文字：稳定错误码换成说明文字，其它原因原样显示。 */
@Composable
internal fun knowledgeFailureText(reason: String): String {
    val resource = knowledgeFailureResource(reason)
    return if (resource != null) stringResource(resource) else reason
}
