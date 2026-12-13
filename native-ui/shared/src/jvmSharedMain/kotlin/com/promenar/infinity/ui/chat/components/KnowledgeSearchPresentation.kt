package com.promenar.infinity.ui.chat.components

import androidx.compose.runtime.Immutable
import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.knowledge_search_path_snippet_only
import com.promenar.infinity.resources.knowledge_search_path_unmounted
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolHit
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolLocationKind
import org.jetbrains.compose.resources.StringResource

/** 平台侧知识检索结构化结果；Android 端直接映射为 `KnowledgeSearchData`，Desktop 端映射为 `KnowledgeToolResult`。 */
expect class KnowledgeSearchStepData

/** 检索详情中知识检索工具的补充信息：查询词，以及按引用 id 对应的编号与读取路径。 */
@Immutable
data class KnowledgeSearchDetails(
    val query: String,
    val hits: Map<String, KnowledgeToolHit>,
)

internal expect fun KnowledgeSearchStepData.toDetails(): KnowledgeSearchDetails

internal expect fun KnowledgeSearchStepData.stepReferences(): List<RagReference>

internal expect fun KnowledgeSearchStepData.stepKgPaths(): List<KgPath>

/** 工具结果的结构化数据；超出预算时 data 为空、旧版本或损坏的数据解析失败，均返回 null 由界面降级。 */
internal expect fun parseKnowledgeSearchData(raw: String?): KnowledgeSearchStepData?

internal expect fun platformKnowledgeHitPathMessageRes(resource: StringResource?): Int

/** 读取路径行：[isPath] 为 true 时 [text] 是可读取的路径，否则 [messageResource] 说明为什么不能读取全文。 */
internal data class KnowledgeHitPathLine(
    val isPath: Boolean,
    val text: String = "",
    val messageResource: StringResource? = null,
) {
    /** Android 兼容成员属性：供跨包既有单测读取 `@StringRes Int`，不参与 `equals`/`copy`。 */
    internal val messageRes: Int
        get() = platformKnowledgeHitPathMessageRes(messageResource)
}

internal fun knowledgeHitPathLine(hit: KnowledgeToolHit): KnowledgeHitPathLine? = when (hit.pathType) {
    null -> null
    KnowledgeToolLocationKind.WORKSPACE, KnowledgeToolLocationKind.KNOWLEDGE_BASE_MOUNTED ->
        hit.path?.takeIf(String::isNotBlank)?.let { KnowledgeHitPathLine(isPath = true, text = it) }
    KnowledgeToolLocationKind.KNOWLEDGE_BASE_UNMOUNTED ->
        KnowledgeHitPathLine(isPath = false, messageResource = Res.string.knowledge_search_path_unmounted)
    KnowledgeToolLocationKind.SNIPPET_ONLY ->
        KnowledgeHitPathLine(isPath = false, messageResource = Res.string.knowledge_search_path_snippet_only)
}

internal const val KNOWLEDGE_SEARCH_QUERY_TAG = "RAG_DETAILS_KNOWLEDGE_QUERY"
internal const val KNOWLEDGE_SEARCH_PATH_TAG = "RAG_DETAILS_KNOWLEDGE_PATH"
