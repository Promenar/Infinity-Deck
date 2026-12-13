package com.promenar.infinity.ui.rag

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.rag.KgCollectionArticle
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.data.rag.KgEntitySources
import com.promenar.infinity.data.rag.KgNode
import com.promenar.infinity.data.rag.KgSessionOption
import com.promenar.infinity.data.rag.KgSessionTurn
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_entity_close
import com.promenar.infinity.resources.kg_entity_history
import com.promenar.infinity.resources.kg_entity_meta
import com.promenar.infinity.resources.kg_entity_open_conversation
import com.promenar.infinity.resources.kg_entity_relations
import com.promenar.infinity.resources.kg_entity_session_turns
import com.promenar.infinity.resources.kg_entity_sources
import com.promenar.infinity.resources.kg_entity_sources_failed
import com.promenar.infinity.resources.kg_extraction_scope_note
import com.promenar.infinity.resources.kg_graph_search_empty
import com.promenar.infinity.resources.kg_graph_search_failed
import com.promenar.infinity.resources.kg_graph_searching
import com.promenar.infinity.resources.kg_history_at
import com.promenar.infinity.resources.kg_history_flashback
import com.promenar.infinity.resources.kg_history_range
import com.promenar.infinity.resources.kg_history_since
import com.promenar.infinity.resources.kg_session_option_meta
import com.promenar.infinity.resources.kg_session_options_empty
import com.promenar.infinity.resources.kg_session_options_load_failed
import com.promenar.infinity.resources.kg_session_untitled
import com.promenar.infinity.resources.kg_spaces_shared_collection_title
import com.promenar.infinity.resources.kg_timeline_as_of
import com.promenar.infinity.resources.kg_timeline_hint
import com.promenar.infinity.resources.kg_timeline_latest
import com.promenar.infinity.resources.kg_turn_cd
import com.promenar.infinity.resources.kg_turn_selected
import com.promenar.infinity.resources.kg_turn_show_all
import com.promenar.infinity.resources.kg_turns_all
import com.promenar.infinity.resources.kg_type_filter_chip
import com.promenar.infinity.resources.kg_view_document
import com.promenar.infinity.resources.kg_view_global
import com.promenar.infinity.resources.kg_view_session
import com.promenar.infinity.resources.ks_graph_page_option_meta
import com.promenar.infinity.resources.ks_graph_page_options_empty
import com.promenar.infinity.ui.common.InfinityChip
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.bettboxListGroup
import com.promenar.infinity.ui.rag.canvas.KgEntityKind
import com.promenar.infinity.ui.rag.canvas.kgEntityPalette
import com.promenar.infinity.ui.rag.canvas.of
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 实体头像：与画布节点同一语言，类型色描边、淡色底、类型图标。 */
@Composable
internal fun KgEntityAvatar(kind: KgEntityKind, size: Dp, modifier: Modifier = Modifier) {
    val color = kgEntityPalette().of(kind)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.5.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
internal fun KnowledgeGraphModeSelector(
    viewMode: KgViewMode,
    onModeSelected: (KgViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = listOf(
        KgViewMode.GLOBAL to stringResource(Res.string.kg_view_global),
        KgViewMode.DOCUMENT to stringResource(Res.string.kg_view_document),
        KgViewMode.SESSION to stringResource(Res.string.kg_view_session),
    )
    InfinityPanelTabs(
        tabs = modes.map { (mode, label) -> InfinityPanelTab(mode, label, testTag = UiTags.kgMode(mode.name)) },
        selected = viewMode,
        onSelect = onModeSelected,
        modifier = modifier,
        contentInset = InfinitySpacing.Large,
    )
}

/** 范围行：当前图谱、文档或会话的选择入口与规模说明。 */
@Composable
internal fun KnowledgeGraphScopeRow(
    viewMode: KgViewMode,
    scopeLabel: String,
    meta: List<String>,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        val icon: ImageVector = when (viewMode) {
            // 与会话设置“知识图谱”分区同一图标：这里选的是一张图谱（合集、单篇或通用知识）。
            KgViewMode.GLOBAL -> Icons.Rounded.Hub
            KgViewMode.DOCUMENT -> Icons.Rounded.Description
            KgViewMode.SESSION -> Icons.Rounded.ChatBubbleOutline
        }
        val pickable = true
        Surface(
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = Color.Transparent,
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .then(
                    if (pickable) {
                        Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(role = Role.Button, onClick = onPick)
                            .testTag(
                                when (viewMode) {
                                    KgViewMode.GLOBAL -> UiTags.KG_COLLECTION_SELECTOR
                                    KgViewMode.DOCUMENT -> UiTags.KG_DOCUMENT_SELECTOR
                                    KgViewMode.SESSION -> UiTags.KG_SESSION_SELECTOR
                                },
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .padding(horizontal = InfinitySpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = scopeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pickable) {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        InfinityMetaLine(
            segments = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 类型筛选：只列出当前图谱里出现的类型，多选；未选任何类型时全部显示。 */
@Composable
internal fun KnowledgeGraphTypeFilterRow(
    counts: Map<KgEntityKind, Int>,
    selected: Set<KgEntityKind>,
    onToggle: (KgEntityKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = kgEntityPalette()
    val kinds = KgEntityKind.entries.filter { (counts[it] ?: 0) > 0 }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        contentPadding = PaddingValues(horizontal = InfinitySpacing.Large),
    ) {
        items(kinds, key = { it.name }) { kind ->
            val color = palette.of(kind)
            val isOn = kind in selected
            InfinityChip(
                label = stringResource(Res.string.kg_type_filter_chip, stringResource(kind.label), counts[kind] ?: 0),
                onClick = { onToggle(kind) },
                selected = isOn,
                leading = { Icon(kind.icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag(UiTags.kgTypeFilter(kind.name)),
            )
        }
    }
}

/** 会话轮次条：柱高表示该轮抽出的实体数，点一轮聚焦它，再点或“看全部”取消。 */
@Composable
internal fun KnowledgeGraphTurnStrip(
    turns: List<KgSessionTurn>,
    selectedTurnId: String?,
    onSelectTurn: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = turns.firstOrNull { it.messageId == selectedTurnId }
    val maxCount = turns.maxOfOrNull { it.nodeIds.size }?.coerceAtLeast(1) ?: 1
    val listState = rememberLazyListState()
    LaunchedEffect(turns.size) {
        // 最近的轮次最常被查看，打开时滚到末尾。
        if (turns.isNotEmpty()) listState.scrollToItem(turns.lastIndex)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag(UiTags.KG_TURN_STRIP),
    ) {
        Column(modifier = Modifier.padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityScrollingLine(Modifier.weight(1f)) {
                    Text(
                        text = if (selected == null) {
                            stringResource(Res.string.kg_turns_all)
                        } else {
                            stringResource(Res.string.kg_turn_selected, selected.turnNumber, selected.nodeIds.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (selected != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.kg_turn_show_all),
                        onClick = { onSelectTurn(null) },
                        compact = true,
                    )
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gap = 4.dp
                // 轮次少时铺满宽度；多时保持最小可点宽度并横向滚动。
                val itemWidth = ((maxWidth - gap * (turns.size - 1)) / turns.size.coerceAtLeast(1)).coerceIn(24.dp, 56.dp)
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                ) {
                    items(turns, key = { it.messageId }) { turn ->
                        val isOn = turn.messageId == selectedTurnId
                        val barColor = when {
                            isOn -> MaterialTheme.colorScheme.primary
                            selectedTurnId == null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        val description = stringResource(Res.string.kg_turn_cd, turn.turnNumber, turn.nodeIds.size)
                        Column(
                            modifier = Modifier
                                .width(itemWidth)
                                .height(InfinitySpacing.MinimumTouchTarget + 8.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .selectable(selected = isOn, role = Role.Tab, onClick = { onSelectTurn(turn.messageId) })
                                .clearAndSetSemantics {
                                    contentDescription = description
                                    this.selected = isOn
                                    role = Role.Tab
                                }
                                .testTag(UiTags.kgTurn(turn.messageId)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp + 26.dp * (turn.nodeIds.size.toFloat() / maxCount))
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(barColor),
                            )
                            Text(
                                text = turn.turnNumber.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.padding(top = InfinitySpacing.Small),
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(Res.string.kg_extraction_scope_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 一条与选中实体相连的关系；[outgoing] 表示选中实体是关系起点。 */
internal data class KgRelationItem(
    val otherId: String,
    val otherName: String,
    val otherKind: KgEntityKind,
    val relation: String,
    val outgoing: Boolean,
)

/** 选中实体的详情面板：来源文档、出现的会话轮次与关系，点关系跳到对应实体。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KnowledgeGraphEntityPanel(
    name: String,
    kind: KgEntityKind,
    detail: KgEntityDetail,
    /** 画布中与它相连的关系总数；[relations] 只取前若干条展示。 */
    relationCount: Int,
    relations: List<KgRelationItem>,
    onClose: () -> Unit,
    onOpenSession: (String) -> Unit,
    onPickEntity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge.copy(
            bottomStart = MaterialTheme.shapes.extraSmall.bottomStart,
            bottomEnd = MaterialTheme.shapes.extraSmall.bottomEnd,
        ),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(UiTags.KG_ENTITY_DETAIL),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Medium, bottom = InfinitySpacing.Large),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KgEntityAvatar(kind, 40.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = InfinitySpacing.Medium),
                ) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(Res.string.kg_entity_meta, stringResource(kind.label), relationCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.kg_entity_close),
                    onClick = onClose,
                )
            }
            KgPanelSectionLabel(Res.string.kg_entity_sources)
            val sources = detail.sources
            when {
                detail.isLoading -> InfinityCircularProgressIndicator(
                    modifier = Modifier
                        .padding(vertical = InfinitySpacing.Small)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                )
                detail.failed || sources == null -> Text(
                    stringResource(Res.string.kg_entity_sources_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                else -> KgEntitySourceRows(sources, onOpenSession)
            }
            if (relations.isNotEmpty()) {
                KgPanelSectionLabel(Res.string.kg_entity_relations)
                relations.forEach { item -> KgRelationRow(item, onPickEntity) }
            }
            if (detail.history.isNotEmpty()) {
                KgPanelSectionLabel(Res.string.kg_entity_history)
                detail.history.forEach { line -> KgHistoryRow(line) }
            }
        }
    }
}

/**
 * 状态变化一行：左侧圆点标出时间点（当前有效为主色、已结束为浅色、倒叙为第三色），
 * 关系词用主色突出，与上方“关系”标签同一套强调方式；篇目区间在下方小字说明。
 */
@Composable
private fun KgHistoryRow(line: KgEntityHistoryLine) {
    val range = when {
        line.flashback -> stringResource(Res.string.kg_history_flashback, line.startOrdinal)
        line.endOrdinal == null -> stringResource(Res.string.kg_history_since, line.startOrdinal)
        line.endOrdinal == line.startOrdinal -> stringResource(Res.string.kg_history_at, line.startOrdinal)
        else -> stringResource(Res.string.kg_history_range, line.startOrdinal, line.endOrdinal)
    }
    val colors = MaterialTheme.colorScheme
    val active = line.endOrdinal == null && !line.flashback
    val marker = when {
        line.flashback -> colors.tertiary
        active -> colors.primary
        else -> colors.outlineVariant
    }
    val textColor = if (active || line.flashback) colors.onSurface else colors.onSurfaceVariant
    val relationStyle = SpanStyle(color = if (active) colors.primary else textColor, fontWeight = FontWeight.Medium)
    Row(Modifier.fillMaxWidth().padding(end = InfinitySpacing.Small, bottom = InfinitySpacing.Small)) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(8.dp)
                .background(marker, CircleShape),
        )
        Column(Modifier.weight(1f).padding(start = InfinitySpacing.Medium)) {
            Text(
                buildAnnotatedString {
                    append(line.source)
                    append("  ")
                    withStyle(relationStyle) { append(line.relation) }
                    append("  →  ")
                    append(line.target)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
            )
            Text(range, style = MaterialTheme.typography.labelSmall, color = colors.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * 合集时间轴：刻度为篇目顺序，松手后按所选篇目末尾读取图谱；滑到最后一篇即最新。
 * 拖动中只更新标签，避免每个刻度都重新加载画布。
 */
@Composable
internal fun KnowledgeGraphTimelineRow(
    ticks: List<KgCollectionArticle>,
    asOfOrdinal: Int?,
    onCommit: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = ticks.first().ordinal
    val last = ticks.last().ordinal
    var position by remember(asOfOrdinal, first, last) { mutableFloatStateOf((asOfOrdinal ?: last).coerceIn(first, last).toFloat()) }
    val shown = position.roundToInt().coerceIn(first, last)
    val title = ticks.firstOrNull { it.ordinal == shown }?.title.orEmpty()
    Column(modifier.fillMaxWidth().testTag(UiTags.KG_TIMELINE)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (shown == last) stringResource(Res.string.kg_timeline_latest, ticks.size)
                else stringResource(Res.string.kg_timeline_as_of, shown, title),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(Res.string.kg_timeline_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Slider(
            value = position,
            onValueChange = { position = it },
            onValueChangeFinished = { onCommit(position.roundToInt().takeIf { it < last }) },
            valueRange = first.toFloat()..last.toFloat(),
            steps = (last - first - 1).coerceAtLeast(0),
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Composable
private fun KgPanelSectionLabel(label: StringResource) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = InfinitySpacing.Medium, bottom = InfinitySpacing.XSmall),
    )
}

@Composable
private fun KgEntitySourceRows(sources: KgEntitySources, onOpenSession: (String) -> Unit) {
    sources.documents.forEach { document ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.RowSingleLineHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(document.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
            }
        }
    }
    // 同一会话的多轮合并成一行，轮次升序列出。
    val untitled = stringResource(Res.string.kg_session_untitled)
    sources.sessionTurns.groupBy { it.sessionId }.forEach { (sessionId, refs) ->
        val title = refs.first().sessionTitle.ifBlank { untitled }
        val turnList = refs.map { it.turnNumber }.distinct().sorted().joinToString("、")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.RowSingleLineHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.kg_entity_session_turns, title, turnList),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(Res.string.kg_entity_open_conversation),
                onClick = { onOpenSession(sessionId) },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KgRelationRow(item: KgRelationItem, onPickEntity: (String) -> Unit) {
    val color = kgEntityPalette().of(item.otherKind)
    // 每条关系占一行：关系词、方向、对方实体；点按定位到对方实体。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button) { onPickEntity(item.otherId) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (item.relation.isNotBlank()) {
            Text(
                item.relation,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Icon(
            if (item.outgoing) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(item.otherKind.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color)
        Text(
            item.otherName,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** 顶栏搜索的结果下拉：选中后在画布中定位该实体。 */
@Composable
internal fun KnowledgeGraphSearchResults(
    results: List<KgNode>,
    isSearching: Boolean,
    failed: Boolean,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        val phase = when {
            isSearching -> KgSearchPhase.Searching
            failed -> KgSearchPhase.Failed
            results.isEmpty() -> KgSearchPhase.Empty
            else -> KgSearchPhase.Results
        }
        AnimatedContent(targetState = phase, transitionSpec = { InfinityMotion.fadeThrough() }, label = "kg_search_phase") { shown ->
            when (shown) {
                KgSearchPhase.Searching -> KgSearchMessage(stringResource(Res.string.kg_graph_searching))
                KgSearchPhase.Failed -> KgSearchMessage(stringResource(Res.string.kg_graph_search_failed), MaterialTheme.colorScheme.error)
                KgSearchPhase.Empty -> KgSearchMessage(stringResource(Res.string.kg_graph_search_empty))
                KgSearchPhase.Results -> LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(results, key = { it.id }) { entity ->
                        val kind = KgEntityKind.of(entity.type)
                        ListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = InfinitySpacing.RowSingleLineHeight)
                                .clickable(role = Role.Button) { onPick(entity.id) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { KgEntityAvatar(kind, 32.dp) },
                            headlineContent = {
                                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                    Text(entity.name, maxLines = 1, softWrap = false)
                                }
                            },
                            trailingContent = {
                                Text(
                                    stringResource(kind.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class KgSearchPhase { Searching, Failed, Empty, Results }

@Composable
private fun KgSearchMessage(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.padding(InfinitySpacing.Large))
}

/** 画布区的说明态：需要选文档或会话、尚无会话图谱、图谱为空。 */
@Composable
internal fun KnowledgeGraphCanvasMessage(
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.height(InfinitySpacing.Medium))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            InfinityPillButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.padding(top = InfinitySpacing.Small),
            )
        }
    }
}

/** 图谱视角的图谱列表：作品图谱与通用知识图谱，单选。 */
@Composable
internal fun KnowledgeGraphCollectionOptionsContent(
    options: List<KgCollectionSummary>,
    selectedCollectionId: String?,
    onSelect: (String) -> Unit,
) {
    val sharedTitle = stringResource(Res.string.kg_spaces_shared_collection_title)
    ProvideGroupedPress {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .bettboxListGroup()
                .selectableGroup(),
        ) {
            if (options.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.ks_graph_page_options_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .testTag(UiTags.KG_COLLECTION_OPTIONS_EMPTY)
                            .padding(InfinitySpacing.Large),
                    )
                }
            } else {
                items(options, key = { it.id }) { option ->
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = InfinitySpacing.RowTwoLineHeight)
                            .selectable(
                                selected = option.id == selectedCollectionId,
                                role = Role.RadioButton,
                                onClick = { onSelect(option.id) },
                            )
                            .testTag(UiTags.kgCollectionOption(option.id)),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(kgCollectionTitle(option, sharedTitle), maxLines = 1, softWrap = false)
                            }
                        },
                        supportingContent = {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    stringResource(Res.string.ks_graph_page_option_meta, option.documentCount, option.nodeCount),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        },
                        trailingContent = if (option.id == selectedCollectionId) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

/** 图谱显示名：通用知识图谱用本地化名称，作品图谱用文件夹名。 */
internal fun kgCollectionTitle(option: KgCollectionSummary, sharedTitle: String): String =
    if (option.kind == "shared") sharedTitle else option.title.ifBlank { option.rootRef.orEmpty().substringAfterLast('/') }

@Composable
internal fun KnowledgeGraphSessionOptionsContent(
    options: List<KgSessionOption>,
    selectedSessionId: String?,
    loadError: KgDocumentOptionsError?,
    onRetry: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val untitled = stringResource(Res.string.kg_session_untitled)
    ProvideGroupedPress {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .bettboxListGroup()
                .selectableGroup(),
        ) {
            when {
                loadError != null -> item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(UiTags.KG_SESSION_OPTIONS_ERROR)
                            .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
                    ) {
                        Text(
                            text = stringResource(Res.string.kg_session_options_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (loadError.canRetry) {
                            InfinityRetryButton(onClick = onRetry, modifier = Modifier.padding(top = InfinitySpacing.Small))
                        }
                    }
                }
                options.isEmpty() -> item {
                    Text(
                        text = stringResource(Res.string.kg_session_options_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .testTag(UiTags.KG_SESSION_OPTIONS_EMPTY)
                            .padding(InfinitySpacing.Large),
                    )
                }
                else -> items(options, key = { it.sessionId }) { option ->
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = InfinitySpacing.RowTwoLineHeight)
                            .selectable(
                                selected = option.sessionId == selectedSessionId,
                                role = Role.RadioButton,
                                onClick = { onSelect(option.sessionId) },
                            )
                            .testTag(UiTags.kgSessionOption(option.sessionId)),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(option.title.ifBlank { untitled }, maxLines = 1, softWrap = false)
                            }
                        },
                        supportingContent = {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    stringResource(Res.string.kg_session_option_meta, option.turnCount, option.entityCount),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** 与选中实体相连的关系列表，供详情面板使用。 */
internal fun kgRelationItems(
    selectedId: String,
    nodes: List<GraphNode>,
    edges: List<GraphEdge>,
    limit: Int = 12,
): List<KgRelationItem> {
    val byId = nodes.associateBy { it.id }
    return edges.asSequence()
        .filter { it.sourceId == selectedId || it.targetId == selectedId }
        .mapNotNull { edge ->
            val outgoing = edge.sourceId == selectedId
            val other = byId[if (outgoing) edge.targetId else edge.sourceId] ?: return@mapNotNull null
            KgRelationItem(other.id, other.label, KgEntityKind.of(other.type), edge.relation, outgoing)
        }
        .distinctBy { Triple(it.otherId, it.relation, it.outgoing) }
        .take(limit)
        .toList()
}

/** 当前图谱中各类型的实体数。 */
internal fun kgTypeCounts(nodes: List<GraphNode>): Map<KgEntityKind, Int> =
    nodes.groupingBy { KgEntityKind.of(it.type) }.eachCount()
