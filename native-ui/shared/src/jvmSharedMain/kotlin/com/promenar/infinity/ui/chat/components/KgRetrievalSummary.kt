package com.promenar.infinity.ui.chat.components

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.local.db.KgIdentity
import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_hit_summary
import com.promenar.infinity.resources.kg_source_jit
import com.promenar.infinity.resources.kg_source_persistent
import com.promenar.infinity.resources.kg_trimmed_summary
import org.jetbrains.compose.resources.stringResource

/** 实体按业务身份统计，避免不同路径中的局部节点 ID 重复或碰撞。 */
internal fun kgEntityCount(paths: List<KgPath>): Int = paths.flatMap { path ->
    val used = path.edges.flatMap { listOf(it.sourceId, it.targetId) }.toSet()
    path.nodes.filter { it.id in used }
}.map { KgIdentity.normalize(it.label) to KgIdentity.normalize(it.type) }.distinct().size

@Composable
internal fun kgSummarySegments(paths: List<KgPath>): List<String> {
    if (paths.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    val nonEmpty = paths.filter { it.edges.isNotEmpty() }
    result.add(stringResource(Res.string.kg_hit_summary, kgEntityCount(nonEmpty), nonEmpty.size))
    val sources = listOf("persistent" to Res.string.kg_source_persistent, "jit" to Res.string.kg_source_jit)
    for ((origin, label) in sources) {
        val selected = nonEmpty.filter { origin in it.origins }
        if (selected.isNotEmpty()) {
            result.add(stringResource(label) + ": " + stringResource(Res.string.kg_hit_summary, kgEntityCount(selected), selected.size))
        }
    }
    val omitted = paths.maxOfOrNull { it.omittedPathCount } ?: 0
    if (omitted > 0) result.add(stringResource(Res.string.kg_trimmed_summary, omitted))
    return result
}
