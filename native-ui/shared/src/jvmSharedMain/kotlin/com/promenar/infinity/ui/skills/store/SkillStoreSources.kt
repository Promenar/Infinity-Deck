package com.promenar.infinity.ui.skills.store

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.skills.store.SkillStoreSource
import com.promenar.infinity.data.skills.store.SourceStatus
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.skill_store_auto_check
import com.promenar.infinity.resources.skill_store_event_source_added
import com.promenar.infinity.resources.skill_store_last_checked
import com.promenar.infinity.resources.skill_store_never_checked
import com.promenar.infinity.resources.skill_store_skill_count
import com.promenar.infinity.resources.skill_store_source_add
import com.promenar.infinity.resources.skill_store_source_add_confirm
import com.promenar.infinity.resources.skill_store_source_address
import com.promenar.infinity.resources.skill_store_source_address_hint
import com.promenar.infinity.resources.skill_store_source_builtin
import com.promenar.infinity.resources.skill_store_source_installs_disabled
import com.promenar.infinity.resources.skill_store_source_loading
import com.promenar.infinity.resources.skill_store_source_remove
import com.promenar.infinity.resources.skill_store_source_remove_message
import com.promenar.infinity.resources.skill_store_source_remove_title
import com.promenar.infinity.resources.skill_store_sources
import com.promenar.infinity.resources.skill_store_sources_group
import com.promenar.infinity.resources.skill_store_updates_group
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPropertyRow
import com.promenar.infinity.ui.common.InfinityPropertySheet
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 目录来源页跨端入口：官方目录（内置不可移除）、第三方目录的添加与移除，以及自动检查更新。 */
@Composable
fun SkillStoreSourcesScreen(
    viewModel: SkillStoreViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val event by viewModel.event.collectAsState()
    val noticeController = LocalInfinityNoticeController.current
    val snackbarHost = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    var snackbarType by remember { mutableStateOf(SnackbarType.SUCCESS) }

    LaunchedEffect(event, noticeController) {
        val current = event ?: return@LaunchedEffect
        val message = when (current) {
            is SkillStoreEvent.SourceAdded -> getString(Res.string.skill_store_event_source_added)
            is SkillStoreEvent.Failed -> storeFailureMessage(current.failure, current.httpStatus)
            else -> null
        } ?: return@LaunchedEffect
        viewModel.consumeEvent()
        val isError = current is SkillStoreEvent.Failed
        if (noticeController != null) {
            noticeController.show(
                severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                message = message,
                source = InfinityNoticeSource.SKILLS,
            )
        } else {
            snackbarType = if (isError) SnackbarType.ERROR else SnackbarType.SUCCESS
            snackbarScope.launch { snackbarHost.showSnackbar(message) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        SkillStoreSourcesContent(
            sources = state.sources,
            autoCheck = state.autoCheck,
            lastCheckedAt = state.lastCheckedAt,
            actions = SkillStoreSourcesActions(
                onBack = onBack,
                onAdd = viewModel::addSource,
                onRemove = viewModel::removeSource,
                onAutoCheckChange = viewModel::setAutoCheck,
            ),
        )
        if (noticeController == null) {
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            ) { data -> InfinitySnackbar(InfinitySnackbarData(data.visuals.message, snackbarType)) }
        }
    }
}

class SkillStoreSourcesActions(
    val onBack: () -> Unit,
    val onAdd: (String) -> Unit,
    val onRemove: (String) -> Unit,
    val onAutoCheckChange: (Boolean) -> Unit,
)

@Composable
fun SkillStoreSourcesContent(
    sources: List<SkillStoreSource>,
    autoCheck: Boolean,
    lastCheckedAt: Long?,
    actions: SkillStoreSourcesActions,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<SkillStoreSource?>(null) }
    val displayLocale = rememberAppDisplayLocale()
    InfinitySettingsPageLayout(title = stringResource(Res.string.skill_store_sources), onBack = actions.onBack) { contentPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            InfinitySettingsSection(title = stringResource(Res.string.skill_store_sources_group)) {
                sources.forEach { source ->
                    SourceRow(source = source, onRemove = { removing = source })
                }
                InfinitySettingsItem(
                    icon = Icons.Rounded.Add,
                    title = stringResource(Res.string.skill_store_source_add),
                    titleColor = MaterialTheme.colorScheme.primary,
                    onClick = { adding = true },
                    modifier = Modifier.testTag("skill_store_source_add"),
                )
            }
            InfinitySettingsSection(title = stringResource(Res.string.skill_store_updates_group)) {
                SettingsToggle(
                    title = stringResource(Res.string.skill_store_auto_check),
                    checked = autoCheck,
                    onCheckedChange = actions.onAutoCheckChange,
                    switchModifier = Modifier.testTag("skill_store_auto_check"),
                )
                InfinityPropertySheet(Modifier.padding(vertical = InfinitySpacing.Small)) {
                    val lastCheckedLabel = if (lastCheckedAt != null) {
                        PlatformFormatters.formatRelativeTime(
                            timestampMillis = lastCheckedAt,
                            locale = displayLocale,
                        )
                    } else {
                        stringResource(Res.string.skill_store_never_checked)
                    }
                    InfinityPropertyRow(
                        label = stringResource(Res.string.skill_store_last_checked),
                        value = lastCheckedLabel,
                    )
                }
            }
        }
    }
    if (adding) {
        AddSourceDialog(
            onConfirm = { url ->
                adding = false
                actions.onAdd(url)
            },
            onDismiss = { adding = false },
        )
    }
    val removingSource = removing
    if (removingSource != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.skill_store_source_remove_title, sourceName(removingSource)),
            message = stringResource(Res.string.skill_store_source_remove_message),
            confirmText = stringResource(Res.string.skill_store_source_remove),
            onConfirm = {
                removing = null
                actions.onRemove(removingSource.url)
            },
            onCancel = { removing = null },
            isDestructive = true,
            confirmButtonModifier = Modifier.testTag("skill_store_source_remove_confirm"),
        )
    }
}

/** 一个目录：名称，副标题为主机、技能数与状态；第三方目录写明安装后停用，行尾可移除。 */
@Composable
private fun SourceRow(source: SkillStoreSource, onRemove: () -> Unit) {
    val segments = buildList {
        if (source.title != null || source.official) add(source.host)
        when (val status = source.status) {
            SourceStatus.Loading -> add(stringResource(Res.string.skill_store_source_loading))
            is SourceStatus.Failed -> add(storeFailureText(status.failure, status.httpStatus))
            SourceStatus.Idle, SourceStatus.Ready -> add(
                pluralStringResource(Res.plurals.skill_store_skill_count, source.skillCount, source.skillCount),
            )
        }
        if (!source.official) add(stringResource(Res.string.skill_store_source_installs_disabled))
    }
    // 目录行本身没有可打开的内容，用不可点按的行布局，避免点按反馈误导。
    InfinitySettingsRowLayout(
        title = sourceName(source),
        subtitleSegments = segments,
        modifier = Modifier.testTag("skill_store_source:${source.host}"),
        trailingContent = {
            when {
                source.status == SourceStatus.Loading -> InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                source.official -> Text(
                    stringResource(Res.string.skill_store_source_builtin),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                else -> InfinityIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(Res.string.skill_store_source_remove),
                    onClick = onRemove,
                    modifier = Modifier.testTag("skill_store_source_remove:${source.host}"),
                )
            }
        },
    )
}

@Composable
private fun AddSourceDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val trimmed = text.trim()
    InfinityConfirmDialog(
        title = stringResource(Res.string.skill_store_source_add),
        message = "",
        confirmText = stringResource(Res.string.skill_store_source_add_confirm),
        onConfirm = { onConfirm(trimmed) },
        onCancel = onDismiss,
        confirmEnabled = trimmed.isNotEmpty(),
        confirmButtonModifier = Modifier.testTag("skill_store_source_add_confirm"),
        content = {
            InfinityTextField(
                value = text,
                onValueChange = { text = it.take(2048) },
                textStyle = LocalTextStyle.current.forInput(),
                label = { Text(stringResource(Res.string.skill_store_source_address)) },
                placeholder = { Text(stringResource(Res.string.skill_store_source_address_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("skill_store_source_input"),
            )
        },
    )
}
