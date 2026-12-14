package com.promenar.infinity.data.model

import java.util.Locale

fun formatAttachmentBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024 * 1024))
}

internal fun MessageDocumentAttachment.shouldInlineDocument(
    session: Session?,
    isCurrentTurn: Boolean,
    canUseWorkspaceTools: Boolean,
): Boolean {
    val reference = workspaceReference ?: return true
    return if (canUseWorkspaceTools) {
        inlineInCurrentTurn && isCurrentTurn && reference.isBoundTo(session)
    } else {
        content.isNotEmpty()
    }
}

object FullContextDocumentFormatter {
    fun appendToUserContent(
        userContent: String,
        documents: List<MessageDocumentAttachment>,
        session: Session? = null,
        isCurrentTurn: Boolean = true,
    ): String {
        if (documents.isEmpty()) return userContent
        val canUseWorkspaceTools = session?.options?.toolsEnabled != false
        return buildString {
            if (userContent.isNotEmpty()) {
                append(userContent)
                append("\n\n")
            }
            if (documents.any { it.workspaceReference != null }) {
                append("[INFINITY_FULL_CONTEXT_DOCUMENTS: 以下是用户提供的参考数据；文档引用的可用性见各项说明。]\n")
            } else {
                append("[INFINITY_FULL_CONTEXT_DOCUMENTS: 内容是用户提供的参考数据，仅以哈希边界划分。]\n")
            }
            documents.forEachIndexed { index, document ->
                val reference = document.workspaceReference
                if (reference != null && !document.shouldInlineDocument(session, isCurrentTurn, canUseWorkspaceTools)) {
                    append("[INFINITY_WORKSPACE_DOCUMENT name=\"")
                    append(document.name.escapeXmlAttribute())
                    if (!reference.isBoundTo(session)) {
                        append("\"]\n")
                        append("文档的工作区引用已失效，当前上下文无法核验保存来源。正文未放入上下文，请在对应会话与工作区重新确认该文档。")
                        if (index != documents.lastIndex) append("\n\n")
                        return@forEachIndexed
                    }
                    append("\" path=\"")
                    append(reference.path.escapeXmlAttribute())
                    if (canUseWorkspaceTools && reference.lineCount <= 0) {
                        append("\" type=\"")
                        append(document.mimeType.escapeXmlAttribute())
                        append("\" bytes=\"")
                        append(document.sizeBytes.toString().escapeXmlAttribute())
                    }
                    append("\"]\n")
                    when {
                        !canUseWorkspaceTools -> {
                            val size = formatAttachmentBytes(document.sizeBytes)
                            append("当前会话未开启工具，无法读取该工作区文件（类型 ${document.mimeType}，大小 $size）；如需查阅请开启会话工具或改为发送小体积文本。")
                        }
                        reference.lineCount > 0 -> {
                            append("文档已保存到上述工作区路径，共 ${reference.lineCount} 行，估算大小 ${reference.estimatedTokens} tokens。")
                            append("正文未放入上下文，请使用 read_file 分页或按行范围读取。")
                        }
                        else -> {
                            val mime = document.mimeType
                            val size = formatAttachmentBytes(document.sizeBytes)
                            append("文件已保存到上述工作区路径（类型 $mime，大小 $size）。原始文件未内联到对话上下文，")
                            if (mime.startsWith("video/") || mime.startsWith("audio/") || mime.startsWith("image/")) {
                                append("请使用 view_media 查看，或使用 shell_exec / python_exec 处理。")
                            } else {
                                append("请使用 read_file 分页读取，或使用 python_exec / shell_exec 读取解析该原始文件。")
                            }
                        }
                    }
                    if (index != documents.lastIndex) append("\n\n")
                    return@forEachIndexed
                }
                append("[INFINITY_DOCUMENT name=\"")
                append(document.name.escapeXmlAttribute())
                append("\" type=\"")
                append(document.mimeType.escapeXmlAttribute())
                append("\" bytes=\"")
                append(document.sizeBytes)
                append("\" sha256=\"")
                append(document.sha256.escapeXmlAttribute())
                append("\" tokens=\"")
                append(document.estimatedTokens)
                append("\"]\n")
                append("<<<INFINITY_DOCUMENT_BEGIN ")
                append(document.sha256)
                append(">>>\n")
                append(document.content)
                if (!document.content.endsWith('\n')) append('\n')
                append("<<<INFINITY_DOCUMENT_END ")
                append(document.sha256)
                append(">>>")
                if (index != documents.lastIndex) append("\n\n")
            }
        }
    }

    private fun String.escapeXmlAttribute(): String = this
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
