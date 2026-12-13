package com.promenar.infinity.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.files.ExplorerSearchHit
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus
import com.promenar.infinity.domain.files.ExplorerSearchSnapshot
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.library.AskErrorCode
import com.promenar.infinity.domain.library.AskHit
import com.promenar.infinity.domain.library.AskHitKind
import com.promenar.infinity.domain.library.AskMatch
import com.promenar.infinity.domain.library.AskMode
import com.promenar.infinity.domain.library.AskScope
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_search_failed
import com.promenar.infinity.resources.explorer_search_files_title
import com.promenar.infinity.resources.explorer_search_hit_count
import com.promenar.infinity.resources.explorer_search_include_remote
import com.promenar.infinity.resources.explorer_search_no_file_hits
import com.promenar.infinity.resources.explorer_search_revoked
import com.promenar.infinity.resources.explorer_search_searching
import com.promenar.infinity.resources.explorer_search_skipped_remote
import com.promenar.infinity.resources.explorer_search_timed_out
import com.promenar.infinity.resources.explorer_search_truncated
import com.promenar.infinity.resources.library_ask_answer_basis
import com.promenar.infinity.resources.library_ask_answer_model
import com.promenar.infinity.resources.library_ask_answer_model_plain
import com.promenar.infinity.resources.library_ask_answer_title
import com.promenar.infinity.resources.library_ask_answering
import com.promenar.infinity.resources.library_ask_copy
import com.promenar.infinity.resources.library_ask_failed_embedding
import com.promenar.infinity.resources.library_ask_failed_model
import com.promenar.infinity.resources.library_ask_failed_network
import com.promenar.infinity.resources.library_ask_failed_unknown
import com.promenar.infinity.resources.library_ask_filter_all
import com.promenar.infinity.resources.library_ask_filter_documents
import com.promenar.infinity.resources.library_ask_filter_graph
import com.promenar.infinity.resources.library_ask_filter_memories
import com.promenar.infinity.resources.library_ask_hint
import com.promenar.infinity.resources.library_ask_keyword_body
import com.promenar.infinity.resources.library_ask_keyword_title
import com.promenar.infinity.resources.library_ask_kind_document
import com.promenar.infinity.resources.library_ask_kind_entity
import com.promenar.infinity.resources.library_ask_kind_memory
import com.promenar.infinity.resources.library_ask_match_both
import com.promenar.infinity.resources.library_ask_match_keyword
import com.promenar.infinity.resources.library_ask_match_semantic
import com.promenar.infinity.resources.library_ask_no_answer_tip
import com.promenar.infinity.resources.library_ask_no_quick_body
import com.promenar.infinity.resources.library_ask_no_results
import com.promenar.infinity.resources.library_ask_regenerate
import com.promenar.infinity.resources.library_ask_retrieving
import com.promenar.infinity.resources.library_ask_retry
import com.promenar.infinity.resources.library_ask_scope
import com.promenar.infinity.resources.library_ask_scope_all
import com.promenar.infinity.resources.library_ask_scope_library
import com.promenar.infinity.resources.library_ask_set_embedding
import com.promenar.infinity.resources.library_ask_set_quick
import com.promenar.infinity.resources.library_view_all
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LoadingSize
import com.promenar.infinity.ui.files.FileTypeBadge
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * 问资料结果页：输入中列出本机关键词结果；按搜索键后显示“资料里的答案”（或降级说明）与混排的检索结果。
 * 答案里的编号可点，滚到并选中对应结果；点文档结果打开文档页并定位命中段落。
 */

/** 问资料页需要的回调；预览与截图测试直接传入假状态。 */
internal class LibraryAskActions(
    val onSubmit: () -> Unit,
    val onRegenerate: () -> Unit,
    val onFilter: (AskHitKind?) -> Unit,
    val onScope: (AskScope) -> Unit,
    val onSelect: (Int?) -> Unit,
    val onOpenHit: (AskHit) -> Unit,
    val onOpenSettings: () -> Unit,
    val onCopy: (String) -> Unit,
    val onToggleIncludeRemoteFiles: () -> Unit = {},
    val onOpenFileHit: (ExplorerSearchHit) -> Unit = {},
)

@Composable
internal fun LibraryAskContent(host: LibraryPageHost, padding: PaddingValues) {
    val vm = host.askViewModel
    val state by vm.state.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val uiActions = LocalPlatformUiActions.current
    val actions = remember(vm, host, uiActions) {
        LibraryAskActions(
            onSubmit = vm::submit,
            onRegenerate = vm::regenerate,
            onFilter = vm::setFilter,
            onScope = vm::setScope,
            onSelect = vm::selectHit,
            onOpenHit = { hit -> openAskHit(hit, host) },
            onOpenSettings = { host.onNavigateToSecondary(NavDestinations.DEFAULT_MODELS) },
            // 系统自带复制提示，这里不再弹提示。
            onCopy = { text -> uiActions.copyToClipboard(text) },
            onToggleIncludeRemoteFiles = vm::toggleIncludeRemoteFiles,
            onOpenFileHit = { hit -> openExplorerFileHit(hit, host) },
        )
    }
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (!host.navigator.twoPane) {
            LibraryAskField(
                query = state.query,
                onQueryChange = host.ask.onQueryChange,
                onSearch = actions.onSubmit,
                modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Small),
                focusOnEnter = host.ask.focusOnEnter,
            )
        }
        LibraryAskResults(state, mode, actions, bottomPadding = padding.calculateBottomPadding(), modifier = Modifier.weight(1f))
    }
}

private fun openAskHit(hit: AskHit, host: LibraryPageHost) {
    when (hit.kind) {
        AskHitKind.DOCUMENT -> hit.documentId?.let { host.navigator.push(LibraryPageKeys.document(it)) }
        AskHitKind.MEMORY -> host.navigator.push(LibraryPageKeys.MEMORY)
        AskHitKind.ENTITY -> host.navigator.push(LibraryPageKeys.GRAPH)
    }
}

private fun openExplorerFileHit(hit: ExplorerSearchHit, host: LibraryPageHost) {
    val key = if (hit.item.isDirectory) {
        LibraryPageKeys.browse(hit.item.ref)
    } else {
        LibraryPageKeys.browseFile(hit.locationId, hit.parentPath, hit.item.ref.path)
    }
    host.navigator.openSection(key)
}

@Composable
internal fun LibraryAskResults(
    state: AskUiState,
    mode: AskMode?,
    actions: LibraryAskActions,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val showBlankHint = state.query.isBlank() && state.phase == AskPhase.TYPING
    AnimatedContent(
        targetState = showBlankHint,
        transitionSpec = { InfinityMotion.fadeThrough() },
        modifier = modifier.fillMaxSize(),
        label = "library_ask_stage",
    ) { blankHint ->
        if (blankHint) {
            Box(Modifier.fillMaxSize()) {
                Text(
                    stringResource(Res.string.library_ask_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal + InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
                )
            }
        } else {
            val listed = state.listedHits
            val shown = listed.withIndex().filter { state.filter == null || it.value.kind == state.filter }
            val listState = rememberLazyListState()
            val showAnswerCard = state.phase != AskPhase.TYPING
            val fileSearchSnapshot = state.fileSearch
            val showFileSearch = fileSearchSnapshot != null && state.query.isNotBlank()
            // 头部条目数：答案卡（仅提交后）+ 筛选行 + 全空间文件结果卡（有搜索快照时）。
            val headerCount = (if (showAnswerCard) 2 else 1) + (if (showFileSearch) 1 else 0)
            LaunchedEffect(state.selectedHit) {
                val selected = state.selectedHit ?: return@LaunchedEffect
                val position = shown.indexOfFirst { it.index == selected }
                if (position >= 0) listState.animateScrollToItem(headerCount + position, scrollOffset = -48)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag(LibraryTags.page("ask_results")),
                state = listState,
                contentPadding = PaddingValues(top = InfinitySpacing.XSmall, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                if (showAnswerCard) {
                    item(key = "head") {
                        Box(Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal).animateItem()) {
                            AskAnswerCard(state, actions)
                        }
                    }
                }
                item(key = "filters") { Box(Modifier.animateItem()) { AskFilterRow(state, listed, actions) } }
                if (showFileSearch && fileSearchSnapshot != null) {
                    item(key = "explorer_file_search") {
                        ExplorerFileSearchSection(
                            snapshot = fileSearchSnapshot,
                            includeRemote = state.includeRemoteFiles,
                            onToggleIncludeRemote = actions.onToggleIncludeRemoteFiles,
                            onOpenHit = actions.onOpenFileHit,
                            modifier = Modifier.animateItem().padding(horizontal = InfinitySpacing.ScreenHorizontal),
                        )
                    }
                }
                val hasFileHits = fileSearchSnapshot?.allHits?.isNotEmpty() == true || fileSearchSnapshot?.running == true
                if (shown.isEmpty() && !hasFileHits && state.phase != AskPhase.RETRIEVING && (state.phase != AskPhase.TYPING || state.query.isNotBlank())) {
                    item(key = "empty") {
                        Text(
                            stringResource(Res.string.library_ask_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.animateItem().padding(horizontal = InfinitySpacing.ScreenHorizontal + InfinitySpacing.Large, vertical = InfinitySpacing.Small),
                        )
                    }
                }
                shown.forEach { (index, hit) ->
                    item(key = "hit:${hit.key}") {
                        AskHitCard(
                            number = index + 1,
                            hit = hit,
                            selected = state.selectedHit == index,
                            onOpen = { actions.onOpenHit(hit) },
                            modifier = Modifier.animateItem().padding(horizontal = InfinitySpacing.ScreenHorizontal),
                        )
                    }
                }
            }
        }
    }
}

/** 答案卡：检索中、作答中、完成、失败与两种降级说明共用一张卡。 */
@Composable
private fun AskAnswerCard(state: AskUiState, actions: LibraryAskActions) {
    val scheme = MaterialTheme.colorScheme
    val degraded = state.mode == AskMode.NO_QUICK_MODEL || state.mode == AskMode.KEYWORD_ONLY
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (degraded) scheme.surfaceContainerLow else scheme.secondaryContainer.copy(alpha = 0.55f),
        border = if (degraded) BorderStroke(1.dp, scheme.outlineVariant) else null,
        modifier = Modifier.fillMaxWidth().testTag(LibraryTags.page("ask_answer")),
    ) {
        Column(
            Modifier.animateContentSize(InfinityMotion.contentSizeSpec()).padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            when {
                state.mode == AskMode.KEYWORD_ONLY -> DegradedBody(
                    title = stringResource(Res.string.library_ask_keyword_title),
                    body = stringResource(Res.string.library_ask_keyword_body),
                    action = stringResource(Res.string.library_ask_set_embedding),
                    onAction = actions.onOpenSettings,
                )
                state.mode == AskMode.NO_QUICK_MODEL -> DegradedBody(
                    title = stringResource(Res.string.library_ask_answer_title),
                    body = stringResource(Res.string.library_ask_no_quick_body),
                    action = stringResource(Res.string.library_ask_set_quick),
                    onAction = actions.onOpenSettings,
                )
                else -> AnswerBody(state, actions)
            }
        }
    }
}

@Composable
private fun DegradedBody(title: String, body: String, action: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(body, style = MaterialTheme.typography.bodySmall)
        }
        InfinityButton(
            text = action,
            onClick = onAction,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Compact,
        )
    }
}

private enum class AskBodyStage {
    RETRIEVING,
    STARTING,
    STREAMING,
    FAILED,
    DONE,
}

@Composable
private fun AnswerBody(state: AskUiState, actions: LibraryAskActions) {
    val scheme = MaterialTheme.colorScheme
    // 标题与所用模型分两行：模型名采用单行渐隐横滑，大字号下不折两行也不截断。
    Column {
        Text(
            stringResource(Res.string.library_ask_answer_title),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val modelLabel = state.modelLabel
        val model = if (modelLabel != null) {
            stringResource(Res.string.library_ask_answer_model, modelLabel)
        } else {
            stringResource(Res.string.library_ask_answer_model_plain)
        }
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            Text(model, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
    val stage = when (state.phase) {
        AskPhase.RETRIEVING -> AskBodyStage.RETRIEVING
        AskPhase.ANSWERING -> if (state.answer.isEmpty()) AskBodyStage.STARTING else AskBodyStage.STREAMING
        AskPhase.FAILED -> AskBodyStage.FAILED
        AskPhase.DONE, AskPhase.TYPING -> AskBodyStage.DONE
    }
    AnimatedContent(
        targetState = stage,
        transitionSpec = { InfinityMotion.fadeThrough() },
        label = "library_ask_answer_body",
    ) { currentStage ->
        Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
            when (currentStage) {
                AskBodyStage.RETRIEVING -> {
                    Text(stringResource(Res.string.library_ask_retrieving), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    InfinityLinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Medium))
                }
                AskBodyStage.STARTING -> {
                    Text(stringResource(Res.string.library_ask_answering), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    InfinityLinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Medium))
                }
                AskBodyStage.STREAMING -> {
                    AnswerText(state.answer + " ▍", state.hits.size, actions.onSelect)
                    Spacer(Modifier.size(InfinitySpacing.Small))
                }
                AskBodyStage.FAILED -> {
                    if (state.answer.isNotEmpty()) AnswerText(state.answer, state.hits.size, actions.onSelect)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        Text(
                            askErrorText(state.error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.library_ask_retry),
                            onClick = actions.onRegenerate,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }
                AskBodyStage.DONE -> {
                    if (state.answer.isNotBlank()) AnswerText(state.answer, state.hits.size, actions.onSelect)
                    if (state.noAnswer || state.hits.isEmpty()) {
                        Text(stringResource(Res.string.library_ask_no_answer_tip), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    AnswerFooter(state, actions)
                }
            }
        }
    }
}

@Composable
private fun AnswerFooter(state: AskUiState, actions: LibraryAskActions) {
    val scheme = MaterialTheme.colorScheme
    val cited = state.citedHitIndexes.size
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cited > 0) {
            Text(
                pluralStringResource(Res.plurals.library_ask_answer_basis, cited, cited),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (state.answer.isNotBlank()) {
            AnswerAction(Icons.Rounded.ContentCopy, stringResource(Res.string.library_ask_copy)) { actions.onCopy(stripCitations(state.answer)) }
        }
        AnswerAction(Icons.Rounded.Refresh, stringResource(Res.string.library_ask_regenerate), actions.onRegenerate)
    }
}

@Composable
private fun AnswerAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    InfinityButton(
        text = label,
        onClick = onClick,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Compact,
        icon = icon,
    )
}

/** 答案正文：`[n]` 换成可点的编号；越界编号不显示。 */
@Composable
private fun AnswerText(text: String, hitCount: Int, onSelect: (Int?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val chip = SpanStyle(background = scheme.primary.copy(alpha = 0.16f), color = scheme.primary, fontWeight = FontWeight.SemiBold)
    val annotated = remember(text, hitCount, chip) { citationAnnotated(plainAnswer(text), hitCount, chip, onSelect) }
    Text(annotated, style = MaterialTheme.typography.bodyLarge.forReading(), color = scheme.onSurface)
}

private val CitationPattern = Regex("""\[(\d{1,2})]""")

internal fun citationAnnotated(text: String, hitCount: Int, chip: SpanStyle, onSelect: (Int?) -> Unit): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    CitationPattern.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val number = match.groupValues[1].toInt()
        if (number in 1..hitCount) {
            withLink(LinkAnnotation.Clickable("cite:$number", TextLinkStyles(style = chip)) { onSelect(number - 1) }) {
                withStyle(chip) { append(" $number ") }
            }
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

/** 复制与朗读用的纯文本：去掉 `[n]` 编号与 Markdown 标记。 */
internal fun stripCitations(text: String): String = plainAnswer(text).replace(Regex("""[ \t]*\[\d{1,2}]"""), "").replace(Regex(" {2,}"), " ").trim()

private val BoldMarker = Regex("""\*\*(.+?)\*\*""")
private val CodeMarker = Regex("""`([^`\n]+)`""")
private val HeadingMarker = Regex("""(?m)^#{1,6}\s+""")

/** 答案按纯文本显示：模型仍写了 Markdown 时去掉粗体、行内代码与标题标记，保留文字。 */
internal fun plainAnswer(text: String): String = text
    .replace(BoldMarker) { it.groupValues[1] }
    .replace(CodeMarker) { it.groupValues[1] }
    .replace(HeadingMarker, "")

@Composable
private fun askErrorText(code: AskErrorCode?): String = stringResource(
    when (code) {
        AskErrorCode.EMBEDDING_FAILED -> Res.string.library_ask_failed_embedding
        AskErrorCode.MODEL_FAILED -> Res.string.library_ask_failed_model
        AskErrorCode.NETWORK -> Res.string.library_ask_failed_network
        else -> Res.string.library_ask_failed_unknown
    },
)

@Composable
private fun AskFilterRow(state: AskUiState, listed: List<AskHit>, actions: LibraryAskActions) {
    val counts = listed.groupingBy { it.kind }.eachCount()
    val docCount = counts[AskHitKind.DOCUMENT]
    val memCount = counts[AskHitKind.MEMORY]
    val entityCount = counts[AskHitKind.ENTITY]
    val segments = mutableListOf<InfinitySegment<AskHitKind?>>()
    segments.add(InfinitySegment(null, stringResource(Res.string.library_ask_filter_all, listed.size)))
    if (docCount != null) {
        segments.add(InfinitySegment(AskHitKind.DOCUMENT, stringResource(Res.string.library_ask_filter_documents, docCount)))
    }
    if (memCount != null) {
        segments.add(InfinitySegment(AskHitKind.MEMORY, stringResource(Res.string.library_ask_filter_memories, memCount)))
    }
    if (entityCount != null) {
        segments.add(InfinitySegment(AskHitKind.ENTITY, stringResource(Res.string.library_ask_filter_graph, entityCount)))
    }
    Column {
        AnimatedVisibility(
            visible = listed.isNotEmpty() && segments.size > 2,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            InfinitySegmentedControl(
                segments = segments,
                selected = state.filter,
                onSelect = actions.onFilter,
                compact = true,
                contentPadding = PaddingValues(horizontal = InfinitySpacing.ScreenHorizontal),
            )
        }
        AskScopeButton(state.scope, actions.onScope)
    }
}

@Composable
private fun AskScopeButton(scope: AskScope, onScope: (AskScope) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = scopeLabel(scope)
    Box(Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal)) {
        InfinityButton(
            text = stringResource(Res.string.library_ask_scope, label),
            onClick = { open = true },
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            trailingIcon = Icons.Rounded.ArrowDropDown,
        )
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(AskScope.AllIndexed, AskScope.Library).forEach { option ->
                InfinityMenuItem(
                    text = { Text(scopeLabel(option)) },
                    onClick = {
                        open = false
                        onScope(option)
                    },
                    selected = option == scope,
                )
            }
        }
    }
}

@Composable
private fun scopeLabel(scope: AskScope): String = when (scope) {
    AskScope.AllIndexed -> stringResource(Res.string.library_ask_scope_all)
    AskScope.Library -> stringResource(Res.string.library_ask_scope_library)
    is AskScope.Workspace -> scope.title
}

@Composable
internal fun AskHitCard(number: Int, hit: AskHit, selected: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val kindLabel = stringResource(
        when (hit.kind) {
            AskHitKind.DOCUMENT -> Res.string.library_ask_kind_document
            AskHitKind.MEMORY -> Res.string.library_ask_kind_memory
            AskHitKind.ENTITY -> Res.string.library_ask_kind_entity
        },
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (selected) scheme.secondaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Surface(shape = CircleShape, color = scheme.primary.copy(alpha = 0.14f), modifier = Modifier.size(22.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(number.toString(), style = MaterialTheme.typography.labelSmall, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
                Icon(kindIcon(hit.kind), contentDescription = kindLabel, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                InfinityScrollingLine(Modifier.weight(1f)) {
                    Text(hit.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                MatchTag(hit)
                InfinityScrollingLine(Modifier.weight(1f), alignEnd = true) {
                    Text(hit.location, style = MaterialTheme.typography.labelSmall, color = scheme.outline, maxLines = 1, softWrap = false)
                }
            }
            val highlight = SpanStyle(background = scheme.tertiaryContainer, color = scheme.onTertiaryContainer)
            val snippet = remember(hit.snippet, hit.highlightTerms, highlight) { highlightTerms(hit.snippet, hit.highlightTerms, highlight) }
            Text(snippet, style = MaterialTheme.typography.bodyMedium.forReading(), color = scheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun kindIcon(kind: AskHitKind): ImageVector = when (kind) {
    AskHitKind.DOCUMENT -> Icons.Rounded.Description
    AskHitKind.MEMORY -> Icons.Rounded.Psychology
    AskHitKind.ENTITY -> Icons.Rounded.Hub
}

@Composable
private fun MatchTag(hit: AskHit) {
    val scheme = MaterialTheme.colorScheme
    val (label, container, content) = when (hit.match) {
        AskMatch.BOTH -> Triple(stringResource(Res.string.library_ask_match_both), scheme.primary.copy(alpha = 0.14f), scheme.primary)
        AskMatch.SEMANTIC -> Triple(
            stringResource(Res.string.library_ask_match_semantic),
            scheme.tertiary.copy(alpha = 0.14f),
            scheme.tertiary,
        )
        AskMatch.KEYWORD -> Triple(stringResource(Res.string.library_ask_match_keyword), scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
    Surface(shape = MaterialTheme.shapes.small, color = container) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** 摘录高亮：命中词逐一加底色，不区分大小写。 */
internal fun highlightTerms(text: String, terms: List<String>, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(text)
    terms.filter { it.isNotBlank() }.forEach { term ->
        var from = 0
        while (true) {
            val at = text.indexOf(term, from, ignoreCase = true)
            if (at < 0) break
            addStyle(style, at, at + term.length)
            from = at + term.length
        }
    }
}

/** 全空间并发流式文件名检索结果卡：展示即时命中的跨空间文件、各范围状态胶囊与远程主机显式开关。 */
@Composable
private fun ExplorerFileSearchSection(
    snapshot: ExplorerSearchSnapshot,
    includeRemote: Boolean,
    onToggleIncludeRemote: () -> Unit,
    onOpenHit: (ExplorerSearchHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val hits = snapshot.allHits
    val hasRemoteScope = snapshot.scopes.any { it.storageKind == FileLocationStorageKind.SFTP_REMOTE }
    var expanded by remember(snapshot.query.text, includeRemote) { mutableStateOf(false) }
    val visibleHits = if (expanded) hits else hits.take(6)

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth().testTag("explorer_file_search_card"),
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(InfinityMotion.contentSizeSpec())
                .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(Res.string.explorer_search_files_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (snapshot.running) {
                    InfinityLoadingIndicator(size = LoadingSize.SMALL)
                    Text(
                        text = stringResource(Res.string.explorer_search_searching),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else if (hits.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.explorer_search_hit_count, hits.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            val statusChips = mutableListOf<Pair<String, ProductionTone>>()
            if (snapshot.scopes.any { it.status == ExplorerSearchScopeStatus.SKIPPED_REMOTE }) {
                statusChips.add(stringResource(Res.string.explorer_search_skipped_remote) to ProductionTone.NEUTRAL)
            }
            for (scope in snapshot.scopes) {
                when (scope.status) {
                    ExplorerSearchScopeStatus.TRUNCATED -> statusChips.add(
                        stringResource(Res.string.explorer_search_truncated, scope.locationTitle) to ProductionTone.WARNING,
                    )
                    ExplorerSearchScopeStatus.TIMED_OUT -> statusChips.add(
                        stringResource(Res.string.explorer_search_timed_out, scope.locationTitle) to ProductionTone.WARNING,
                    )
                    ExplorerSearchScopeStatus.REVOKED -> statusChips.add(
                        stringResource(Res.string.explorer_search_revoked, scope.locationTitle) to ProductionTone.ERROR,
                    )
                    ExplorerSearchScopeStatus.FAILED -> statusChips.add(
                        stringResource(Res.string.explorer_search_failed, scope.locationTitle) to ProductionTone.ERROR,
                    )
                    else -> Unit
                }
            }

            if (hasRemoteScope || statusChips.isNotEmpty()) {
                InfinityTagScrollRow(spacing = 6.dp) {
                    if (hasRemoteScope) {
                        InfinityFilterChip(
                            selected = includeRemote,
                            onClick = onToggleIncludeRemote,
                            label = {
                                Text(
                                    text = stringResource(Res.string.explorer_search_include_remote),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("explorer_search_include_remote"),
                        )
                    }
                    statusChips.forEach { (label, tone) ->
                        ProductionStatusChip(text = label, tone = tone)
                    }
                }
            }

            if (visibleHits.isEmpty() && !snapshot.running) {
                Text(
                    text = stringResource(Res.string.explorer_search_no_file_hits),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    visibleHits.forEach { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { onOpenHit(hit) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FileTypeBadge(hit.item, size = 32.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = hit.item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                                    InfinityMetaLine(
                                        segments = listOf(hit.locationTitle, hit.parentPath),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                if (hits.size > 6 && !expanded) {
                    InfinityButton(
                        text = stringResource(Res.string.library_view_all),
                        onClick = { expanded = true },
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
        }
    }
}
