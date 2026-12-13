package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolResult
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource

actual typealias KnowledgeSearchStepData = KnowledgeToolResult

private val desktopKnowledgeSearchJson = Json { ignoreUnknownKeys = true }

internal actual fun KnowledgeSearchStepData.toDetails(): KnowledgeSearchDetails =
    KnowledgeSearchDetails(query = query, hits = results.associateBy { it.referenceId })

internal actual fun KnowledgeSearchStepData.stepReferences(): List<RagReference> = references

internal actual fun KnowledgeSearchStepData.stepKgPaths(): List<KgPath> = kgPaths

internal actual fun parseKnowledgeSearchData(raw: String?): KnowledgeSearchStepData? =
    raw?.takeIf(String::isNotBlank)?.let {
        runCatching { desktopKnowledgeSearchJson.decodeFromString<KnowledgeToolResult>(it) }.getOrNull()
    }

internal actual fun platformKnowledgeHitPathMessageRes(resource: StringResource?): Int = 0
