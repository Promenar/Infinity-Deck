package com.promenar.infinity.ui.rag

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_accessibility_title
import com.promenar.infinity.resources.kg_graph_displayed_count
import com.promenar.infinity.resources.kg_graph_expand_entity
import com.promenar.infinity.resources.kg_graph_expand_neighbors
import com.promenar.infinity.resources.kg_nodes_section
import com.promenar.infinity.resources.kg_relation_description
import com.promenar.infinity.resources.kg_relations_section
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KnowledgeGraphAccessibilitySheet(
    nodes: List<GraphNode>,
    edges: List<GraphEdge>,
    onDismiss: () -> Unit,
    totalNodeCount: Int = nodes.size,
    canExpand: Boolean = true,
    onExpandNode: ((String) -> Unit)? = null,
) {
    val nodesById = remember(nodes) { nodes.associateBy { it.id } }
    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Large,
        modifier = Modifier.testTag(UiTags.KG_ACCESSIBILITY_LIST),
    ) {
        Text(
            text = stringResource(Res.string.kg_accessibility_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = InfinitySpacing.ScreenHorizontal,
                    vertical = InfinitySpacing.Medium,
                ),
        )
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            item {
                Text(
                    stringResource(Res.string.kg_graph_displayed_count, nodes.size, totalNodeCount),
                    modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal),
                )
            }
            item {
                Text(
                    text = stringResource(Res.string.kg_nodes_section),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(
                        horizontal = InfinitySpacing.ScreenHorizontal,
                        vertical = InfinitySpacing.Small,
                    ),
                )
            }
            items(nodes, key = { "node:${it.id}" }) { node ->
                ListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = InfinitySpacing.RowTwoLineHeight)
                        .semantics { contentDescription = "${node.label}, ${node.type}" },
                    headlineContent = {
                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                            Text(node.label, maxLines = 1, softWrap = false)
                        }
                    },
                    supportingContent = {
                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                            Text(node.type, maxLines = 1, softWrap = false)
                        }
                    },
                    trailingContent = if (onExpandNode == null) null else {
                        {
                            val description = stringResource(Res.string.kg_graph_expand_entity, node.label)
                            InfinityPillButton(
                                text = stringResource(Res.string.kg_graph_expand_neighbors),
                                onClick = { onExpandNode(node.id) },
                                enabled = canExpand,
                                compact = true,
                                modifier = Modifier.semantics { contentDescription = description },
                            )
                        }
                    },
                )
            }
            item {
                Text(
                    text = stringResource(Res.string.kg_relations_section),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(
                        horizontal = InfinitySpacing.ScreenHorizontal,
                        vertical = InfinitySpacing.Small,
                    ),
                )
            }
            itemsIndexed(
                items = edges,
                key = { index, edge ->
                    "edge:$index:${edge.sourceId}:${edge.targetId}:${edge.relation}"
                },
            ) { index, edge ->
                val source = nodesById[edge.sourceId]?.label ?: edge.sourceId
                val target = nodesById[edge.targetId]?.label ?: edge.targetId
                val relationDescription = stringResource(
                    Res.string.kg_relation_description,
                    source,
                    edge.relation,
                    target,
                )
                ListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = InfinitySpacing.RowSingleLineHeight)
                        .semantics { contentDescription = relationDescription }
                        .testTag(
                            UiTags.KG_ACCESSIBILITY_RELATION_PREFIX +
                                "$index:${edge.sourceId}-${edge.targetId}",
                        ),
                    headlineContent = {
                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                            Text(relationDescription, maxLines = 1, softWrap = false)
                        }
                    },
                )
            }
        }
    }
}
