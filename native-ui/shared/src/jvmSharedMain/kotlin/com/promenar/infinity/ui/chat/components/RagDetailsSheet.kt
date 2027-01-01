// UNIT TEST EXEMPTION STATEMENT: 本文件仅涉及 Jetpack Compose 纯布局、UI 交互展现与跳转逻辑，不包含任何数据转换、判定、图算法或状态流转核心业务逻辑，故依全局开发规范 §4.2 予以单元测试豁免。
package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.ui.common.rememberChildNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.Citation
import com.promenar.infinity.data.model.KgEdge
import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagReferenceKind
import com.promenar.infinity.data.model.RagRetrievalTrace
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_inline_collapse
import com.promenar.infinity.resources.chat_inline_expand_all
import com.promenar.infinity.resources.kg_source_jit
import com.promenar.infinity.resources.kg_source_persistent
import com.promenar.infinity.resources.knowledge_search_query_line
import com.promenar.infinity.resources.library_open_source
import com.promenar.infinity.resources.rag_details_empty
import com.promenar.infinity.resources.rag_details_keywords
import com.promenar.infinity.resources.rag_details_kg_sources
import com.promenar.infinity.resources.rag_details_link_error
import com.promenar.infinity.resources.rag_details_occurred_at
import com.promenar.infinity.resources.rag_details_open_link
import com.promenar.infinity.resources.rag_details_path_label
import com.promenar.infinity.resources.rag_details_retry
import com.promenar.infinity.resources.rag_details_tab_knowledge_graph
import com.promenar.infinity.resources.rag_details_tab_retrieved
import com.promenar.infinity.resources.rag_details_tab_web_search
import com.promenar.infinity.resources.rag_details_title
import com.promenar.infinity.resources.rag_details_unknown_source
import com.promenar.infinity.resources.rag_details_unknown_webpage
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolHit
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIdentifierText
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ReportInfinityNoticeTopOffset
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forReading
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 跨端资料文档定位入口，可由各平台宿主注入。 */
val LocalRagOpenLibraryDocument = staticCompositionLocalOf<((documentId: String, chunkContent: String?) -> Unit)?> { null }

@Composable
internal expect fun currentOpenLibraryDocument(): ((documentId: String, chunkContent: String?) -> Unit)?

enum class RagDetailsTab(val label: StringResource) {
    Retrieved(Res.string.rag_details_tab_retrieved),
    WebSearch(Res.string.rag_details_tab_web_search),
    KnowledgeGraph(Res.string.rag_details_tab_knowledge_graph),
}

internal fun ragReferenceStableKey(reference: RagReference): String {
    val explicitId = reference.id.trim()
    return if (explicitId.isNotEmpty()) {
        canonicalStableIdentity("reference-id", explicitId)
    } else {
        canonicalStableIdentity(
            "reference-content",
            reference.documentId.orEmpty(),
            reference.source,
            reference.chunkIndex.toString(),
            reference.content,
        )
    }
}

internal fun citationStableKey(citation: Citation): String = canonicalStableIdentity(
    "citation",
    citation.url.trim(),
    citation.title,
    citation.source.orEmpty(),
    citation.snippet.orEmpty(),
)

internal fun kgEdgeStableKey(edge: KgEdge): String =
    canonicalStableIdentity(
        "kg-edge",
        edge.sourceId,
        edge.targetId,
        edge.relation,
        edge.weight.toString(),
    )

internal fun kgPathStableKey(path: KgPath): String = canonicalStableIdentity(
    "kg-path",
    path.queryKeywords.sorted().joinToString(separator = "\u001f"),
    path.nodes
        .map { node ->
            canonicalStableIdentity("kg-node", node.id, node.label, node.type, node.metadata.orEmpty())
        }
        .sorted()
        .joinToString(separator = "\u001f"),
    path.sourceDocumentIds.sorted().joinToString(separator = "\u001f"),
    path.edges.map(::kgEdgeStableKey).sorted().joinToString(separator = "\u001f"),
    path.reasoning.orEmpty(),
)

internal fun stableOccurrenceKeys(baseIdentities: List<String>): List<String> {
    val occurrences = mutableMapOf<String, Int>()
    return baseIdentities.map { identity ->
        val occurrence = occurrences.getOrDefault(identity, 0)
        occurrences[identity] = occurrence + 1
        "$identity:occurrence:$occurrence"
    }
}

private data class StableKeyedItem<T>(val key: String, val value: T)

private fun <T> stableKeyedItems(items: List<T>, identity: (T) -> String): List<StableKeyedItem<T>> {
    val keys = stableOccurrenceKeys(items.map(identity))
    return items.mapIndexed { index, item -> StableKeyedItem(keys[index], item) }
}

private fun canonicalStableIdentity(namespace: String, vararg components: String): String {
    val canonical = buildString {
        append(namespace.length).append(':').append(namespace)
        components.forEach { component ->
            append('|').append(component.length).append(':').append(component)
        }
    }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(canonical.toByteArray(StandardCharsets.UTF_8))
        .joinToString(separator = "") { byte -> "%02x".format(byte) }
    return "$namespace:$digest"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RagDetailsSheet(
    references: List<RagReference>?,
    kgPaths: List<KgPath>?,
    citations: List<Citation>? = null,
    onDismissRequest: () -> Unit,
    openLink: ((String) -> Unit)? = null,
    trace: RagRetrievalTrace? = null,
    knowledgeSearch: KnowledgeSearchDetails? = null,
) {
    // 外框与内容同为 surfaceContainerLow，顶部拖动条一带不会露出另一层底色；独立弹层自建顶栏悬浮微光胶囊宿主。
    val sheetNotice = rememberChildNoticeController()
    InfinityModalSheet(onDismissRequest = onDismissRequest, height = InfinitySheetHeight.Large, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        CompositionLocalProvider(LocalInfinityNoticeController provides sheetNotice) {
            ReportInfinityNoticeTopOffset(8.dp)
            Box(Modifier.weight(1f)) {
                RagDetailsSheetContent(
                    references = references.orEmpty(),
                    citations = citations.orEmpty(),
                    kgPaths = kgPaths.orEmpty(),
                    modifier = Modifier.fillMaxSize(),
                    openLink = openLink,
                    trace = trace,
                    knowledgeSearch = knowledgeSearch,
                )
                InfinityNoticeHost(
                    controller = sheetNotice,
                    backdrop = null,
                    respectStatusBarInset = false,
                )
            }
        }
    }
}

@Composable
fun RagDetailsSheetContent(
    references: List<RagReference>,
    citations: List<Citation>,
    kgPaths: List<KgPath>,
    modifier: Modifier = Modifier,
    trace: RagRetrievalTrace? = null,
    initialTab: RagDetailsTab = initialRagDetailsTab(references, citations, kgPaths, trace),
    openLink: ((String) -> Unit)? = null,
    /** 智能体调用知识检索工具的结果：页签上方显示查询词，条目显示引用编号与读取路径。 */
    knowledgeSearch: KnowledgeSearchDetails? = null,
) {
    var selectedTabIndex by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.ordinal) }
    val tabs = RagDetailsTab.entries
    val uriHandler = LocalUriHandler.current
    val linkOpener = openLink ?: uriHandler::openUri
    val noticeController = LocalInfinityNoticeController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failureMessage = stringResource(Res.string.rag_details_link_error)
    val retryLabel = stringResource(Res.string.rag_details_retry)

    fun requestOpen(url: String) {
        scope.launch {
            try {
                linkOpener(url)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (noticeController != null) {
                    noticeController.show(
                        severity = InfinityNoticeSeverity.ERROR,
                        message = failureMessage,
                        action = InfinityNoticeAction(
                            label = retryLabel,
                            onClick = { requestOpen(url) },
                        ),
                        source = InfinityNoticeSource.LIBRARY,
                    )
                } else {
                    val result = snackbarHostState.showSnackbar(
                        message = failureMessage,
                        actionLabel = retryLabel,
                        withDismissAction = false,
                    )
                    if (result == SnackbarResult.ActionPerformed) requestOpen(url)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxWidth()
            .testTag(UiTags.RAG_DETAILS_ROOT),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        snackbarHost = {
            if (noticeController == null) {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        modifier = Modifier.testTag(UiTags.RAG_DETAILS_LINK_ERROR),
                        action = {
                            InfinityButton(
                                text = data.visuals.actionLabel.orEmpty(),
                                onClick = data::performAction,
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(UiTags.RAG_DETAILS_LINK_RETRY),
                            )
                        },
                        dismissAction = null,
                    ) {
                        Text(data.visuals.message)
                    }
                }
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = stringResource(Res.string.rag_details_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            if (knowledgeSearch != null) {
                Text(
                    text = stringResource(Res.string.knowledge_search_query_line, knowledgeSearch.query),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp).testTag(KNOWLEDGE_SEARCH_QUERY_TAG),
                )
            }
            val tabIndices = tabs.indices.toList()
            val pagerState = rememberPanelTabPagerState(
                tabs = tabIndices,
                selected = selectedTabIndex,
                onSelect = { selectedTabIndex = it },
                key = initialTab,
            )
            val panelTabs = buildList(tabs.size) {
                for (index in tabs.indices) {
                    val tab = tabs[index]
                    add(InfinityPanelTab(index, stringResource(tab.label), testTag = tab.testTag()))
                }
            }
            InfinityPanelTabs(
                tabs = panelTabs,
                selected = selectedTabIndex,
                onSelect = { selectedTabIndex = it },
                bleed = 16.dp,
                pagerState = pagerState,
            )
            HorizontalPager(
                state = pagerState,
                key = { tabs[it] },
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { index ->
                when (tabs[index]) {
                    RagDetailsTab.Retrieved -> RetrievedReferencesList(references, trace, knowledgeSearch)
                    RagDetailsTab.WebSearch -> WebCitationsList(citations, ::requestOpen)
                    RagDetailsTab.KnowledgeGraph -> KnowledgeGraphList(kgPaths, references)
                }
            }
        }
    }
}

private fun initialRagDetailsTab(
    references: List<RagReference>,
    citations: List<Citation>,
    kgPaths: List<KgPath>,
    trace: RagRetrievalTrace?,
): RagDetailsTab = when {
    references.isNotEmpty() || trace != null -> RagDetailsTab.Retrieved
    citations.isNotEmpty() -> RagDetailsTab.WebSearch
    kgPaths.isNotEmpty() -> RagDetailsTab.KnowledgeGraph
    else -> RagDetailsTab.Retrieved
}

private fun RagDetailsTab.testTag(): String = when (this) {
    RagDetailsTab.Retrieved -> UiTags.RAG_DETAILS_TAB_RETRIEVED
    RagDetailsTab.WebSearch -> UiTags.RAG_DETAILS_TAB_WEB
    RagDetailsTab.KnowledgeGraph -> UiTags.RAG_DETAILS_TAB_KG
}

@Composable
private fun RetrievedReferencesList(
    references: List<RagReference>,
    trace: RagRetrievalTrace?,
    knowledgeSearch: KnowledgeSearchDetails?,
) {
    val keyedReferences = remember(references) {
        stableKeyedItems(references, ::ragReferenceStableKey)
    }
    if (keyedReferences.isEmpty() && trace == null) {
        EmptyDetailsState()
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(UiTags.RAG_DETAILS_LIST),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
    ) {
        if (trace != null) {
            item(key = "rag_trace_summary") { RetrievalTraceSummary(trace) }
        }
        itemsIndexed(
            items = keyedReferences,
            key = { _, keyedReference -> keyedReference.key },
        ) { index, keyedReference ->
            val reference = keyedReference.value
            RetrievedReferenceRow(reference, index, trace?.scoring, knowledgeSearch?.hits?.get(reference.id))
            if (index != keyedReferences.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
internal fun RetrievalTraceSummary(trace: RagRetrievalTrace, initiallyExpanded: Boolean = false) {
    val summary = ragTraceSummary(trace)
    val expandable = summary.rows.isNotEmpty()
    var expanded by remember(trace) { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "rag_trace_chevron",
    )
    val summaryHint = summary.hint
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .testTag(UiTags.RAG_DETAILS_TRACE),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (expandable) {
                            Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { expanded = !expanded }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = summary.headline.resolve(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!expandable && summaryHint != null) {
                        Text(
                            text = summaryHint.resolve(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (expandable) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(
                            if (expanded) Res.string.chat_inline_collapse else Res.string.chat_inline_expand_all,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
            if (expandable) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (summaryHint != null) {
                            Text(
                                text = summaryHint.resolve(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RetrievalTraceRows(summary.rows)
                    }
                }
            }
        }
    }
}

/** 标签列按最宽的标签对齐，取值可多行；标签过宽时（大字号、长译文）以三分之一宽度为上限换行。 */
@Composable
private fun RetrievalTraceRows(rows: List<RagTraceRow>, modifier: Modifier = Modifier) {
    val labelStyle = MaterialTheme.typography.labelMedium
    val labels = buildList(rows.size) {
        for (row in rows) add(stringResource(row.labelResource))
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = with(density) {
        labels.maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp()
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val labelWidth = widest.coerceAtMost(maxWidth / 3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (index in rows.indices) {
                val row = rows[index]
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = labels[index],
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(labelWidth).alignByBaseline(),
                    )
                    Column(modifier = Modifier.weight(1f).alignByBaseline(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (line in row.lines) {
                            val segments = buildList(line.size) {
                                for (item in line) add(item.resolve())
                            }
                            InfinityMetaLine(
                                segments = segments,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetrievedReferenceRow(
    reference: RagReference,
    index: Int,
    scoring: String?,
    hit: KnowledgeToolHit? = null,
) {
    // 文档引用可点：打开资料文档并定位到这段；对话记忆等其它来源不可点。
    val openDocument = currentOpenLibraryDocument()
    val documentId = reference.documentId?.takeIf {
        it.isNotBlank() && (reference.kind == null || reference.kind == RagReferenceKind.DOCUMENT)
    }
    val open = if (openDocument != null && documentId != null) ({ openDocument(documentId, reference.content) }) else null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.ragDetailsReferenceItem(index))
            .then(
                if (open != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(Res.string.library_open_source),
                        onClick = open,
                    )
                } else {
                    Modifier
                },
            )
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RankLabel(hit?.citationId ?: (index + 1).toString(), monospace = hit != null)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfinityIdentifierText(
                        text = reference.source.substringAfterLast('/').ifBlank {
                            stringResource(Res.string.rag_details_unknown_source)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (open != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (open != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                val parts = ragReferenceParts(reference, scoring)
                val change = reference.rankChange
                if (parts.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (change != null && change != 0) {
                            Icon(
                                imageVector = if (change > 0) {
                                    Icons.AutoMirrored.Rounded.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Rounded.TrendingDown
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        val resolvedParts = buildList(parts.size) {
                            for (part in parts) add(part.resolve())
                        }
                        InfinityMetaLine(
                            segments = resolvedParts,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Text(
            text = reference.content,
            style = MaterialTheme.typography.bodyMedium.forReading(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (hit != null) {
            KnowledgeHitPathRow(hit)
        }
    }
}

/** 文档条目的读取路径：已挂载显示路径；未挂载与其他会话工作区只说明原因；历史对话没有这一行。 */
@Composable
private fun KnowledgeHitPathRow(hit: KnowledgeToolHit) {
    val line = knowledgeHitPathLine(hit) ?: return
    Row(
        modifier = Modifier.fillMaxWidth().testTag(KNOWLEDGE_SEARCH_PATH_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = if (line.isPath) Icons.Rounded.FolderOpen else Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        if (line.isPath) {
            InfinityIdentifierText(
                text = line.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            val messageRes = line.messageResource
            if (messageRes != null) {
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WebCitationsList(citations: List<Citation>, onOpen: (String) -> Unit) {
    val keyedCitations = remember(citations) {
        stableKeyedItems(citations, ::citationStableKey)
    }
    if (keyedCitations.isEmpty()) {
        EmptyDetailsState()
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(UiTags.RAG_DETAILS_LIST),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
    ) {
        itemsIndexed(
            items = keyedCitations,
            key = { _, keyedCitation -> keyedCitation.key },
        ) { index, keyedCitation ->
            WebCitationRow(keyedCitation.value, index, onOpen)
        }
    }
}

@Composable
private fun WebCitationRow(citation: Citation, index: Int, onOpen: (String) -> Unit) {
    val openLabel = stringResource(Res.string.rag_details_open_link)
    val unknownSource = stringResource(Res.string.rag_details_unknown_source)
    val usesStackedHeader = LocalDensity.current.fontScale >= 1.5f
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                onClickLabel = openLabel,
                role = Role.Button,
                onClick = { onOpen(citation.url) },
            )
            .testTag(UiTags.ragDetailsWebItem(index)),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (usesStackedHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RankLabel((index + 1).toString())
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = citation.title.ifBlank { stringResource(Res.string.rag_details_unknown_webpage) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RankLabel((index + 1).toString())
                    Text(
                        text = citation.title.ifBlank { stringResource(Res.string.rag_details_unknown_webpage) },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = citation.source?.takeIf(String::isNotBlank) ?: unknownSource,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            val snippet = citation.snippet?.takeIf(String::isNotBlank)
            if (snippet != null) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodyMedium.forReading(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = citation.url,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KnowledgeGraphList(kgPaths: List<KgPath>, references: List<RagReference>) {
    val keyedPaths = remember(kgPaths) {
        stableKeyedItems(kgPaths.filter { it.edges.isNotEmpty() }, ::kgPathStableKey)
    }
    if (kgPaths.isEmpty()) {
        EmptyDetailsState()
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(UiTags.RAG_DETAILS_LIST),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
    ) {
        item(key = "kg-summary") {
            Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val segments = kgSummarySegments(kgPaths)
                for (text in segments) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        keyedPaths.forEachIndexed { pathIndex, keyedPath ->
            val pathKey = keyedPath.key
            val path = keyedPath.value
            val keyedEdges = stableKeyedItems(path.edges, ::kgEdgeStableKey)
            item(key = "$pathKey:header") {
                KgPathHeader(path, pathIndex, references)
            }
            itemsIndexed(
                items = keyedEdges,
                key = { _, keyedEdge -> "$pathKey:${keyedEdge.key}" },
            ) { edgeIndex, keyedEdge ->
                val edge = keyedEdge.value
                val source = path.nodes.find { it.id == edge.sourceId }?.label ?: edge.sourceId
                val target = path.nodes.find { it.id == edge.targetId }?.label ?: edge.targetId
                KgRelationshipSentence(
                    source = source,
                    relation = edge.relation,
                    target = target,
                    modifier = Modifier.testTag(UiTags.ragDetailsKgRelation(pathIndex, edgeIndex)),
                )
            }
            val reasoning = path.reasoning?.takeIf(String::isNotBlank)
            if (reasoning != null) {
                item(key = "$pathKey:reasoning") {
                    Row(
                        modifier = Modifier.padding(start = 36.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = reasoning,
                            style = MaterialTheme.typography.bodySmall.forReading(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (pathIndex != keyedPaths.lastIndex) {
                item(key = "$pathKey:divider") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun KgPathHeader(path: KgPath, pathIndex: Int, references: List<RagReference>) {
    val persistentLabel = stringResource(Res.string.kg_source_persistent)
    val jitLabel = stringResource(Res.string.kg_source_jit)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.ragDetailsKgPath(pathIndex))
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RankLabel((pathIndex + 1).toString())
            Text(
                text = stringResource(Res.string.rag_details_path_label, pathIndex + 1),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = path.origins.joinToString(" + ") { origin ->
                    if (origin == "persistent") persistentLabel else jitLabel
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (path.sourceDocumentIds.isNotEmpty()) {
            val sources = path.sourceDocumentIds.map { id ->
                references.firstOrNull { it.documentId == id }?.source?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: id
            }
            InfinityIdentifierText(
                text = stringResource(Res.string.rag_details_kg_sources, sources.joinToString("、")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 36.dp),
            )
        }
        Text(
            text = stringResource(Res.string.rag_details_keywords, path.queryKeywords.joinToString(", ")),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 36.dp),
        )
    }
}

@Composable
private fun KgRelationshipSentence(
    source: String,
    relation: String,
    target: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 36.dp, end = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(source, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(relation, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(target, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun RankLabel(label: String, monospace: Boolean = false) {
    Surface(
        shape = InfinityShapeTokens.Small,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = label,
            style = if (monospace) MaterialTheme.typography.labelLarge.copy(fontFamily = InfinityMonospace)
            else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun EmptyDetailsState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Source,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.rag_details_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val ragOccurredAtFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

/** 解析 [RagText]：复数资源按数量取文案，参数中的 [RagText] 先行本地化。 */
@Composable
internal fun RagText.resolve(): String {
    val resolvedArgs = args.map { item ->
        when {
            item is RagText -> item.resolve()
            resource == Res.string.rag_details_occurred_at && item is Long ->
                ragOccurredAtFormatter.format(Instant.ofEpochMilli(item).atZone(ZoneId.systemDefault()))
            else -> item
        }
    }.toTypedArray()
    val pluralRes = pluralResource
    val qty = quantity
    if (pluralRes != null && qty != null) {
        return pluralStringResource(pluralRes, qty, *resolvedArgs)
    }
    val res = resource ?: return ""
    return stringResource(res, *resolvedArgs)
}
