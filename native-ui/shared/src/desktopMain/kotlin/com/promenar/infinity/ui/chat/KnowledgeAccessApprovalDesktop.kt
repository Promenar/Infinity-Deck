package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Immutable
@Serializable
actual data class KnowledgeAccessTargetItem(
    val rootUuid: String,
    val title: String,
    val documentCount: Int,
    val alias: String,
    val path: String,
    val readOnly: Boolean = true,
    val alreadyMounted: Boolean = false,
    val mountedId: String? = null,
    val mountedSourceType: String? = null,
    val mountedReadOnly: Boolean? = null,
)

@Serializable
private data class DesktopKnowledgeAccessPreview(
    val sessionId: String,
    val knowledgeBase: String? = null,
    val allowed: Boolean,
    val reason: String? = null,
    val knowledgeBases: List<KnowledgeAccessTargetItem> = emptyList(),
    val accessMode: String = "read_only",
)

private val desktopKnowledgeAccessJson = Json { ignoreUnknownKeys = true }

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
        desktopKnowledgeAccessJson.decodeFromString<DesktopKnowledgeAccessPreview>(executionTarget)
    }.getOrNull() ?: return null
    return KnowledgeAccessApproval(
        reason = reason?.trim()?.takeIf(String::isNotEmpty),
        targets = preview.knowledgeBases,
        allowed = preview.allowed,
        deniedReason = preview.reason?.takeIf { !preview.allowed && it.isNotBlank() },
        readWrite = preview.accessMode == KNOWLEDGE_ACCESS_MODE_READ_WRITE || preview.knowledgeBases.any { !it.readOnly },
    )
}
