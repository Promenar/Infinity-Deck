package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.R
import com.promenar.infinity.data.knowledge.KnowledgeDocumentLocationKind
import com.promenar.infinity.data.knowledge.KnowledgeSearchData
import com.promenar.infinity.data.knowledge.KnowledgeSearchHit
import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.knowledge_search_path_snippet_only
import com.promenar.infinity.resources.knowledge_search_path_unmounted
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolHit
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolLocationKind
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource

actual typealias KnowledgeSearchStepData = KnowledgeSearchData

private val androidKnowledgeSearchJson = Json { ignoreUnknownKeys = true }

/** Android 兼容转换：将 `data.knowledge` 层的 [KnowledgeSearchHit] 映射为跨端 [KnowledgeToolHit]。 */
internal fun KnowledgeSearchHit.toToolHit(): KnowledgeToolHit = KnowledgeToolHit(
    referenceId = referenceId,
    citationId = citationId,
    alreadyInContext = alreadyInContext,
    pathType = pathType?.let { kind ->
        when (kind) {
            KnowledgeDocumentLocationKind.WORKSPACE -> KnowledgeToolLocationKind.WORKSPACE
            KnowledgeDocumentLocationKind.KNOWLEDGE_BASE_MOUNTED -> KnowledgeToolLocationKind.KNOWLEDGE_BASE_MOUNTED
            KnowledgeDocumentLocationKind.KNOWLEDGE_BASE_UNMOUNTED -> KnowledgeToolLocationKind.KNOWLEDGE_BASE_UNMOUNTED
            KnowledgeDocumentLocationKind.SNIPPET_ONLY -> KnowledgeToolLocationKind.SNIPPET_ONLY
        }
    },
    path = path,
    requiresAccess = requiresAccess,
)

internal actual fun KnowledgeSearchStepData.toDetails(): KnowledgeSearchDetails =
    KnowledgeSearchDetails(query = query, hits = results.associate { it.referenceId to it.toToolHit() })

internal actual fun KnowledgeSearchStepData.stepReferences(): List<RagReference> = references

internal actual fun KnowledgeSearchStepData.stepKgPaths(): List<KgPath> = kgPaths

internal actual fun parseKnowledgeSearchData(raw: String?): KnowledgeSearchStepData? =
    raw?.takeIf(String::isNotBlank)?.let {
        runCatching { androidKnowledgeSearchJson.decodeFromString<KnowledgeSearchData>(it) }.getOrNull()
    }

internal actual fun platformKnowledgeHitPathMessageRes(resource: StringResource?): Int = when (resource) {
    Res.string.knowledge_search_path_unmounted -> R.string.knowledge_search_path_unmounted
    Res.string.knowledge_search_path_snippet_only -> R.string.knowledge_search_path_snippet_only
    else -> 0
}

internal fun knowledgeHitPathLine(hit: KnowledgeSearchHit): KnowledgeHitPathLine? =
    knowledgeHitPathLine(hit.toToolHit())
