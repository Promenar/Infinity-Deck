package com.promenar.infinity.ui.memory

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.data.memory.LongTermMemory
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_badge_new
import com.promenar.infinity.resources.library_memory_manage
import com.promenar.infinity.resources.library_memory_manage_desc
import com.promenar.infinity.resources.library_memory_manage_section
import com.promenar.infinity.resources.ltm_count
import com.promenar.infinity.resources.ltm_delete
import com.promenar.infinity.resources.ltm_deleted
import com.promenar.infinity.resources.ltm_edit_title
import com.promenar.infinity.resources.ltm_empty
import com.promenar.infinity.resources.ltm_enabled
import com.promenar.infinity.resources.ltm_enabled_desc
import com.promenar.infinity.resources.ltm_field_content
import com.promenar.infinity.resources.ltm_field_title
import com.promenar.infinity.resources.ltm_group_title
import com.promenar.infinity.resources.ltm_kind_feedback
import com.promenar.infinity.resources.ltm_kind_feedback_short
import com.promenar.infinity.resources.ltm_kind_project
import com.promenar.infinity.resources.ltm_kind_project_short
import com.promenar.infinity.resources.ltm_kind_reference
import com.promenar.infinity.resources.ltm_kind_reference_short
import com.promenar.infinity.resources.ltm_kind_user
import com.promenar.infinity.resources.ltm_kind_user_short
import com.promenar.infinity.resources.ltm_save
import com.promenar.infinity.resources.ltm_save_failed
import com.promenar.infinity.resources.ltm_search_empty
import com.promenar.infinity.resources.ltm_search_placeholder
import com.promenar.infinity.resources.ltm_section_switch
import com.promenar.infinity.resources.ltm_source
import com.promenar.infinity.resources.ltm_source_session
import com.promenar.infinity.resources.ltm_switch_footer
import com.promenar.infinity.resources.ltm_title
import com.promenar.infinity.resources.ltm_undo
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPageSearch
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 长期记忆的标题与正文上限，与数据层校验一致。 */
internal const val LONG_TERM_MEMORY_TITLE_MAX = 80
internal const val LONG_TERM_MEMORY_CONTENT_MAX = 2000
internal const val LONG_TERM_MEMORY_LIMIT = 200

internal val LongTermMemoryKind.labelResource: StringResource
    get() = when (this) {
        LongTermMemoryKind.USER -> Res.string.ltm_kind_user
        LongTermMemoryKind.FEEDBACK -> Res.string.ltm_kind_feedback
        LongTermMemoryKind.PROJECT -> Res.string.ltm_kind_project
        LongTermMemoryKind.REFERENCE -> Res.string.ltm_kind_reference
    }

private val LongTermMemoryKind.shortLabelResource: StringResource
    get() = when (this) {
        LongTermMemoryKind.USER -> Res.string.ltm_kind_user_short
        LongTermMemoryKind.FEEDBACK -> Res.string.ltm_kind_feedback_short
        LongTermMemoryKind.PROJECT -> Res.string.ltm_kind_project_short
        LongTermMemoryKind.REFERENCE -> Res.string.ltm_kind_reference_short
    }

@Composable
internal expect fun formatLongTermMemoryRelativeDay(timeMs: Long, nowMs: Long): String

@Composable
internal expect fun formatLongTermMemoryCreatedTime(timeMs: Long): String

@Composable
fun LongTermMemoryScreen(
    viewModel: LongTermMemoryViewModel,
    onNavigateBack: () -> Unit,
    /** 给出时（设置入口）只显示总开关与“在资料中管理”，记忆列表在资料页。 */
    onOpenLibrary: (() -> Unit)? = null,
) {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val noticeController = LocalInfinityNoticeController.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val deletedMessage = stringResource(Res.string.ltm_deleted)
    val undoLabel = stringResource(Res.string.ltm_undo)
    val saveFailed = stringResource(Res.string.ltm_save_failed)
    LaunchedEffect(notice, noticeController) {
        when (val current = notice) {
            is LongTermMemoryNotice.Deleted -> {
                viewModel.consumeNotice()
                if (noticeController != null) {
                    noticeController.show(
                        severity = InfinityNoticeSeverity.INFO,
                        message = deletedMessage,
                        action = InfinityNoticeAction(
                            label = undoLabel,
                            onClick = { viewModel.undoDelete(current.memory) },
                        ),
                        source = InfinityNoticeSource.MEMORY,
                    )
                } else {
                    val result = snackbar.showSnackbar(deletedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(current.memory)
                }
            }
            is LongTermMemoryNotice.SaveFailed -> {
                viewModel.consumeNotice()
                val text = current.message.ifBlank { saveFailed }
                if (noticeController != null) {
                    noticeController.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.MEMORY)
                } else {
                    snackbar.showSnackbar(text)
                }
            }
            null -> Unit
        }
    }

    if (onOpenLibrary != null) {
        LongTermMemorySwitchPage(
            enabled = enabled,
            onEnabledChange = viewModel::setEnabled,
            onNavigateBack = onNavigateBack,
            onOpenLibrary = onOpenLibrary,
        )
        return
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.ltm_title),
        onBack = onNavigateBack,
        search = InfinityPageSearch(
            query = query,
            active = searchActive,
            onQueryChange = viewModel::setQuery,
            onActiveChange = { searchActive = it },
            placeholder = stringResource(Res.string.ltm_search_placeholder),
        ),
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            LongTermMemoryContent(
                enabled = enabled,
                items = items,
                query = query,
                onEnabledChange = viewModel::setEnabled,
                onOpen = { editingId = it.id },
                contentPadding = padding,
            )
            if (noticeController == null) {
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
        }
    }

    val editing = items.firstOrNull { it.memory.id == editingId }
    if (editingId != null && editing == null) editingId = null
    if (editing != null) {
        val source by produceState<LongTermMemorySourceLabel?>(null, editing.memory.id) {
            value = viewModel.sourceLabel(editing.memory, editing.agentName)
        }
        LongTermMemoryEditSheet(
            memory = editing.memory,
            source = source,
            onDismiss = { editingId = null },
            onSave = { kind, title, content ->
                scope.launch { if (viewModel.save(editing.memory, kind, title, content)) editingId = null }
            },
            onDelete = {
                editingId = null
                viewModel.delete(editing.memory)
            },
        )
    }
}

@Composable
internal fun LongTermMemoryContent(
    enabled: Boolean,
    items: List<LongTermMemoryListItem>,
    query: String,
    onEnabledChange: (Boolean) -> Unit,
    onOpen: (LongTermMemory) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis(),
    /** 资料页里总开关留在设置，这里不重复显示。 */
    showToggle: Boolean = true,
    /** 近 7 天新增且未看过的记忆，行内标“新”。 */
    newIds: Set<String> = emptySet(),
) {
    val groups = remember(items, query) { groupLongTermMemories(items, query) }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(UiTags.LTM_LIST),
        contentPadding = contentPadding,
    ) {
        if (showToggle) item(key = "toggle") {
            InfinitySettingsSection(
                title = stringResource(Res.string.ltm_section_switch),
                footer = stringResource(Res.string.ltm_switch_footer),
            ) {
                SettingsToggle(
                    title = stringResource(Res.string.ltm_enabled),
                    description = stringResource(Res.string.ltm_enabled_desc),
                    checked = enabled,
                    icon = Icons.Rounded.Bookmarks,
                    onCheckedChange = onEnabledChange,
                    modifier = Modifier.testTag(UiTags.LTM_ENABLED),
                )
            }
        }
        if (groups.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(if (query.isBlank()) Res.string.ltm_empty else Res.string.ltm_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Large),
                )
            }
        }
        groups.forEach { (kind, group) ->
            item(key = "group-${kind.name}") {
                val animationsEnabled = rememberAnimationsEnabled()
                InfinitySettingsSection(
                    title = stringResource(Res.string.ltm_group_title, stringResource(kind.labelResource), group.size),
                    modifier = Modifier.animateItem(
                        fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                        placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                        fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                    ),
                ) {
                    Column(
                        if (animationsEnabled) {
                            Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                        } else {
                            Modifier
                        },
                    ) {
                        group.forEach { item ->
                            LongTermMemoryRow(item, nowMs, isNew = item.memory.id in newIds, onClick = { onOpen(item.memory) })
                        }
                    }
                }
            }
        }
        if (items.isNotEmpty()) {
            item(key = "count") {
                Text(
                    text = pluralStringResource(Res.plurals.ltm_count, items.size, items.size, LONG_TERM_MEMORY_LIMIT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                )
            }
        }
    }
}

@Composable
private fun LongTermMemoryRow(item: LongTermMemoryListItem, nowMs: Long, isNew: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Medium)
            .testTag(UiTags.ltmItem(item.memory.id)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
                Text(
                    item.memory.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (isNew) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        stringResource(Res.string.library_badge_new),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        // 正文摘要保持 T4 多行阅读，顶部标题与底部元信息行严格单行不参差。
        Text(
            item.memory.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            InfinityMetaLine(
                listOfNotNull(item.agentName, formatLongTermMemoryRelativeDay(item.memory.updatedAt, nowMs)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LongTermMemoryEditSheet(
    memory: LongTermMemory,
    source: LongTermMemorySourceLabel?,
    onDismiss: () -> Unit,
    onSave: (LongTermMemoryKind, String, String) -> Unit,
    onDelete: () -> Unit,
) {
    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Content) {
        LongTermMemoryEditForm(memory, source, onSave, onDelete)
    }
}

@Composable
internal fun LongTermMemoryEditForm(
    memory: LongTermMemory,
    source: LongTermMemorySourceLabel?,
    onSave: (LongTermMemoryKind, String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var kind by rememberSaveable(memory.id) { mutableStateOf(memory.kind) }
    var title by rememberSaveable(memory.id) { mutableStateOf(memory.title) }
    var content by rememberSaveable(memory.id) { mutableStateOf(memory.content) }
    val valid = title.isNotBlank() && content.isNotBlank() &&
        title.trim().length <= LONG_TERM_MEMORY_TITLE_MAX && content.trim().length <= LONG_TERM_MEMORY_CONTENT_MAX
    val changed = kind != memory.kind || title.trim() != memory.title || content.trim() != memory.content
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.ScreenHorizontal)
            .padding(bottom = InfinitySpacing.Large),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Text(stringResource(Res.string.ltm_edit_title), style = MaterialTheme.typography.titleLarge)
        InfinitySegmentedControl(
            segments = LongTermMemoryKind.entries.map {
                InfinitySegment(it, stringResource(it.shortLabelResource), tag = UiTags.ltmKind(it.name))
            },
            selected = kind,
            onSelect = { kind = it },
        )
        InfinityTextField(
            value = title,
            onValueChange = { title = it.take(LONG_TERM_MEMORY_TITLE_MAX) },
            label = { Text(stringResource(Res.string.ltm_field_title)) },
            textStyle = LocalTextStyle.current.forInput(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(UiTags.LTM_EDIT_TITLE),
        )
        InfinityTextField(
            value = content,
            onValueChange = { content = it.take(LONG_TERM_MEMORY_CONTENT_MAX) },
            label = { Text(stringResource(Res.string.ltm_field_content)) },
            textStyle = LocalTextStyle.current.forInput(),
            minLines = 3,
            maxLines = 8,
            supportingText = { Text("${content.length} / $LONG_TERM_MEMORY_CONTENT_MAX") },
            modifier = Modifier.fillMaxWidth().testTag(UiTags.LTM_EDIT_CONTENT),
        )
        if (source != null) {
            InfinityMetaLine(
                segments = sourceSegments(memory, source),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
            InfinityPillButton(
                text = stringResource(Res.string.ltm_delete),
                onClick = onDelete,
                tone = InfinityPillTone.DANGER,
                modifier = Modifier.testTag(UiTags.LTM_EDIT_DELETE),
            )
            InfinityPillButton(
                text = stringResource(Res.string.ltm_save),
                onClick = { onSave(kind, title.trim(), content.trim()) },
                tone = InfinityPillTone.PRIMARY,
                enabled = valid && changed,
                modifier = Modifier.testTag(UiTags.LTM_EDIT_SAVE),
            )
        }
    }
}

/** 来源分段：“来自”前缀并入第一段，其余为会话与时间。 */
@Composable
private fun sourceSegments(memory: LongTermMemory, source: LongTermMemorySourceLabel): List<String> {
    val time = formatLongTermMemoryCreatedTime(memory.createdAt)
    val sessionTitle = source.sessionTitle?.takeIf(String::isNotBlank)
    val sessionSegment = if (sessionTitle != null) {
        stringResource(Res.string.ltm_source_session, sessionTitle)
    } else {
        null
    }
    val parts = listOfNotNull(
        source.agentName,
        sessionSegment,
        time,
    )
    return listOf(stringResource(Res.string.ltm_source, parts.first())) + parts.drop(1)
}

/** 设置里的长期记忆：只留总开关，查看与编辑在资料页。 */
@Composable
private fun LongTermMemorySwitchPage(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    InfinitySettingsPageLayout(title = stringResource(Res.string.ltm_title), onBack = onNavigateBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag(UiTags.LTM_LIST),
            contentPadding = padding,
        ) {
            item(key = "toggle") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.ltm_section_switch),
                    ordinal = 1,
                    footer = stringResource(Res.string.ltm_switch_footer),
                ) {
                    SettingsToggle(
                        title = stringResource(Res.string.ltm_enabled),
                        description = stringResource(Res.string.ltm_enabled_desc),
                        checked = enabled,
                        icon = Icons.Rounded.Bookmarks,
                        onCheckedChange = onEnabledChange,
                        modifier = Modifier.testTag(UiTags.LTM_ENABLED),
                    )
                }
            }
            item(key = "manage") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.library_memory_manage_section),
                    ordinal = 2,
                ) {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.library_memory_manage),
                        subtitle = stringResource(Res.string.library_memory_manage_desc),
                        onClick = onOpenLibrary,
                        showChevron = true,
                        modifier = Modifier.testTag(UiTags.LTM_OPEN_LIBRARY),
                    )
                }
            }
        }
    }
}
