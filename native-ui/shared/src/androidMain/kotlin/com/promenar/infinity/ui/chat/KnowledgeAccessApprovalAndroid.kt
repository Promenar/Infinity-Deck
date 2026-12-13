package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.knowledge.KNOWLEDGE_READ_WRITE
import com.promenar.infinity.data.knowledge.KnowledgeAccessPreview
import com.promenar.infinity.data.knowledge.KnowledgeAccessTarget
import kotlinx.serialization.json.Json

actual typealias KnowledgeAccessTargetItem = KnowledgeAccessTarget

private val androidKnowledgeAccessJson = Json { ignoreUnknownKeys = true }

internal actual fun KnowledgeAccessTargetItem.toDisplay(): KnowledgeAccessTargetDisplay =
    KnowledgeAccessTargetDisplay(
        title = title,
        documentCount = documentCount,
        path = path,
        readOnly = readOnly,
        alreadyMounted = alreadyMounted,
    )

internal actual fun decodeKnowledgeAccessApproval(
    executionTarget: String,
    reason: String?,
): KnowledgeAccessApproval? {
    val preview = runCatching {
        androidKnowledgeAccessJson.decodeFromString<KnowledgeAccessPreview>(executionTarget)
    }.getOrNull() ?: return null
    return KnowledgeAccessApproval(
        reason = reason?.trim()?.takeIf(String::isNotEmpty),
        targets = preview.knowledgeBases,
        allowed = preview.allowed,
        deniedReason = preview.reason?.takeIf { !preview.allowed && it.isNotBlank() },
        readWrite = preview.accessMode == KNOWLEDGE_READ_WRITE || preview.knowledgeBases.any { !it.readOnly },
    )
}
