package com.promenar.infinity.ui.keychain

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.domain.keychain.KeychainAction
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.keychain.KeychainDeleteResult
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.domain.keychain.KeychainUsage
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.keychain_auth_copy
import com.promenar.infinity.resources.keychain_auth_reveal
import com.promenar.infinity.resources.keychain_copied
import com.promenar.infinity.resources.keychain_copy
import com.promenar.infinity.resources.keychain_delete
import com.promenar.infinity.resources.keychain_delete_failed
import com.promenar.infinity.resources.keychain_delete_in_use
import com.promenar.infinity.resources.keychain_delete_message
import com.promenar.infinity.resources.keychain_delete_title
import com.promenar.infinity.resources.keychain_deleted
import com.promenar.infinity.resources.keychain_edit
import com.promenar.infinity.resources.keychain_edit_in_settings
import com.promenar.infinity.resources.keychain_export_excluded
import com.promenar.infinity.resources.keychain_git_via_github
import com.promenar.infinity.resources.keychain_git_via_token
import com.promenar.infinity.resources.keychain_hide
import com.promenar.infinity.resources.keychain_hide_countdown
import com.promenar.infinity.resources.keychain_more
import com.promenar.infinity.resources.keychain_prop_category
import com.promenar.infinity.resources.keychain_prop_edit_in
import com.promenar.infinity.resources.keychain_prop_export
import com.promenar.infinity.resources.keychain_prop_git_source
import com.promenar.infinity.resources.keychain_prop_note
import com.promenar.infinity.resources.keychain_prop_origin
import com.promenar.infinity.resources.keychain_prop_status
import com.promenar.infinity.resources.keychain_prop_updated
import com.promenar.infinity.resources.keychain_prop_url
import com.promenar.infinity.resources.keychain_prop_username
import com.promenar.infinity.resources.keychain_relogin
import com.promenar.infinity.resources.keychain_relogin_github
import com.promenar.infinity.resources.keychain_replace_token
import com.promenar.infinity.resources.keychain_reveal
import com.promenar.infinity.resources.keychain_section_usage
import com.promenar.infinity.resources.keychain_status_ok
import com.promenar.infinity.resources.keychain_status_rejected_login
import com.promenar.infinity.resources.keychain_status_rejected_token
import com.promenar.infinity.resources.keychain_sub_git_rejected_login
import com.promenar.infinity.resources.keychain_sub_git_rejected_token
import com.promenar.infinity.resources.keychain_title
import com.promenar.infinity.resources.keychain_usage_context_keychain
import com.promenar.infinity.resources.keychain_usage_empty
import com.promenar.infinity.resources.keychain_value_api_key
import com.promenar.infinity.resources.keychain_value_missing
import com.promenar.infinity.resources.keychain_value_vertex
import com.promenar.infinity.ui.chat.rememberSecretAuthenticator
import com.promenar.infinity.ui.chat.rememberSensitiveClipboardCopy
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPropertyRow
import com.promenar.infinity.ui.common.InfinityPropertySheet
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.settings.GitCredentialSettingsViewModel
import com.promenar.infinity.ui.settings.openGitHubVerification
import com.promenar.infinity.ui.settings.rememberGitCredentialSettingsViewModelFactory
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 验证后显示的值保留的秒数。 */
internal const val KEYCHAIN_REVEAL_SECONDS = 30

/** 一个值分量在页面上的状态：[revealed] 为 null 表示遮罩。 */
internal data class KeychainValueState(val valueRef: String, val label: String?, val revealed: String?)

internal data class KeychainDetailState(
    val item: KeychainItem,
    val values: List<KeychainValueState> = emptyList(),
    val secondsLeft: Int = 0,
    val usage: List<KeychainUsage>? = null,
)

internal data class KeychainDetailActions(
    val onBack: () -> Unit = {},
    val onReveal: (valueRef: String) -> Unit = {},
    val onHide: () -> Unit = {},
    val onCopy: (valueRef: String) -> Unit = {},
    val onEdit: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onReplaceToken: () -> Unit = {},
    val onReloginGitHub: () -> Unit = {},
    val onOpenSettings: (KeychainSettingsLink) -> Unit = {},
)

@Composable
fun KeychainEntryScreen(
    ref: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenSettings: (KeychainSettingsLink) -> Unit,
) {
    val keychainFactory = rememberKeychainViewModelFactory()
    val gitFactory = rememberGitCredentialSettingsViewModelFactory()
    if (keychainFactory == null || gitFactory == null) {
        InfinitySettingsPageLayout(title = stringResource(Res.string.keychain_title), onBack = onBack) {}
        return
    }
    val viewModel: KeychainViewModel = viewModel(factory = keychainFactory)
    val gitViewModel: GitCredentialSettingsViewModel = viewModel(factory = gitFactory)
    val uiActions = LocalPlatformUiActions.current
    val copySensitive = rememberSensitiveClipboardCopy()
    val lifecycleOwner = LocalLifecycleOwner.current
    val items by viewModel.items.collectAsState()
    val git by gitViewModel.state.collectAsState()
    val item = items?.firstOrNull { it.ref == ref }
    val usage by remember(ref) { viewModel.usage(ref) }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current
    val snackbar = remember { SnackbarHostState() }
    val authenticator = rememberSecretAuthenticator()
    // 显示中的值：分量引用 → 字符数组；隐藏、到期、离开页面或切到后台时清零。
    var revealed by remember { mutableStateOf<Map<String, CharArray>>(emptyMap()) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var gitEditor by remember { mutableStateOf<KeychainGitEditor?>(null) }
    var everLoaded by remember { mutableStateOf(false) }

    fun hideAll() {
        revealed.values.forEach { it.fill('\u0000') }
        revealed = emptyMap()
        secondsLeft = 0
    }
    fun notify(message: String, severity: InfinityNoticeSeverity = InfinityNoticeSeverity.SUCCESS) {
        if (noticeController != null) {
            noticeController.show(severity, message, source = InfinityNoticeSource.KEYCHAIN)
        } else {
            scope.launch { snackbar.showSnackbar(message) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                hideAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            hideAll()
        }
    }
    LaunchedEffect(revealed.isNotEmpty()) {
        if (revealed.isEmpty()) return@LaunchedEffect
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
        hideAll()
    }
    // 条目被删除或在别处移除后退出详情。
    LaunchedEffect(items, item) {
        if (item != null) everLoaded = true
        else if (items != null && everLoaded) onBack()
    }

    val missing = stringResource(Res.string.keychain_value_missing)
    val copied = stringResource(Res.string.keychain_copied)
    val deleteFailed = stringResource(Res.string.keychain_delete_failed)
    if (item == null) {
        InfinitySettingsPageLayout(title = stringResource(Res.string.keychain_title), onBack = onBack) {}
        return
    }
    if (item.category == KeychainCategory.SSH_KEY) {
        KeychainSshKeyEntry(item, usage, viewModel, onBack)
        return
    }
    val revealSubtitle = stringResource(Res.string.keychain_auth_reveal, item.name)
    val copySubtitle = stringResource(Res.string.keychain_auth_copy, item.name)
    val deletedMessage = stringResource(Res.string.keychain_deleted, item.name)
    val inUseTemplate = stringResource(Res.string.keychain_delete_in_use, "%s")

    Box(Modifier.fillMaxSize()) {
        KeychainDetailContent(
            state = KeychainDetailState(
                item = item,
                values = keychainValueStates(item, revealed),
                secondsLeft = secondsLeft,
                usage = usage,
            ),
            actions = KeychainDetailActions(
                onBack = onBack,
                onReveal = { valueRef ->
                    authenticator.authenticate(revealSubtitle, onSuccess = {
                        scope.launch {
                            val chars = viewModel.readValue(item.ref, valueRef, KeychainAction.REVEAL)
                            if (chars == null) notify(missing, InfinityNoticeSeverity.ERROR) else {
                                revealed[valueRef]?.fill('\u0000')
                                revealed = revealed + (valueRef to chars)
                                secondsLeft = KEYCHAIN_REVEAL_SECONDS
                            }
                        }
                    }, onError = { notify(it, InfinityNoticeSeverity.ERROR) })
                },
                onHide = ::hideAll,
                onCopy = { valueRef ->
                    val shown = revealed[valueRef]
                    if (shown != null) {
                        copySensitive(item.name, shown)
                        scope.launch { viewModel.recordUsage(item.ref, KeychainAction.COPY) }
                        notify(copied, InfinityNoticeSeverity.SUCCESS)
                    } else {
                        authenticator.authenticate(copySubtitle, onSuccess = {
                            scope.launch {
                                val chars = viewModel.readValue(item.ref, valueRef, KeychainAction.COPY)
                                if (chars == null) notify(missing, InfinityNoticeSeverity.ERROR) else {
                                    try { copySensitive(item.name, chars) } finally { chars.fill('\u0000') }
                                    notify(copied, InfinityNoticeSeverity.SUCCESS)
                                }
                            }
                        }, onError = { notify(it, InfinityNoticeSeverity.ERROR) })
                    }
                },
                onEdit = { onEdit(item.ref) },
                onDelete = { confirmDelete = true },
                onReplaceToken = { item.gitHost()?.let { gitEditor = KeychainGitEditor.ReplaceToken(it, item.username.orEmpty()) } },
                onReloginGitHub = gitViewModel::startGitHubLogin,
                onOpenSettings = onOpenSettings,
            ),
        )
        if (noticeController == null) {
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { data ->
                InfinitySnackbar(InfinitySnackbarData(data.visuals.message, SnackbarType.SUCCESS))
            }
        }
    }

    if (confirmDelete) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.keychain_delete_title, item.name),
            message = stringResource(Res.string.keychain_delete_message),
            confirmText = stringResource(Res.string.keychain_delete),
            isDestructive = true,
            onCancel = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                hideAll()
                val host = item.gitHost()
                if (host != null) {
                    gitViewModel.delete(host)
                    notify(deletedMessage, InfinityNoticeSeverity.SUCCESS)
                } else scope.launch {
                    when (val result = viewModel.delete(item.ref)) {
                        KeychainDeleteResult.Deleted, KeychainDeleteResult.NotFound -> notify(deletedMessage, InfinityNoticeSeverity.SUCCESS)
                        is KeychainDeleteResult.InUse -> notify(
                            inUseTemplate.replace("%s", result.hosts.joinToString("、") { it.alias }),
                            InfinityNoticeSeverity.WARNING,
                        )
                        null -> notify(deleteFailed, InfinityNoticeSeverity.ERROR)
                    }
                }
            },
        )
    }
    KeychainGitSheets(
        git = git,
        editor = gitEditor,
        onDismissEditor = { gitEditor = null },
        onSave = gitViewModel::save,
        onStartGitHubLogin = gitViewModel::startGitHubLogin,
        onCloseGitHubLogin = gitViewModel::closeGitHubLogin,
        onOpenGitHubVerification = { uri, code -> openGitHubVerification(uiActions, uri, code) },
    )
}

@Composable
private fun KeychainItem.visibleSettingsLink(): KeychainSettingsLink? {
    val link = settingsLink() ?: return null
    if (link == KeychainSettingsLink.TAILSCALE && !LocalPlatformCapabilities.current.supportsBuiltInTailscale) {
        return null
    }
    return link
}

@Composable
private fun keychainValueStates(item: KeychainItem, revealed: Map<String, CharArray>): List<KeychainValueState> {
    if (!item.hasRevealableValue()) return emptyList()
    val refs = item.valueRefs()
    val apiKey = stringResource(Res.string.keychain_value_api_key)
    val vertex = stringResource(Res.string.keychain_value_vertex)
    return refs.map { valueRef ->
        val label = when {
            item.category != KeychainCategory.PROVIDER -> null
            isVertexValueRef(valueRef) -> vertex
            else -> apiKey
        }
        KeychainValueState(valueRef, label, revealed[valueRef]?.let(::String))
    }
}

/** 钥匙串条目详情：值（验证后显示与复制）、属性、Git 状态、使用记录；右上角编辑与更多操作。 */
@Composable
internal fun KeychainDetailContent(state: KeychainDetailState, actions: KeychainDetailActions, modifier: Modifier = Modifier) {
    val item = state.item
    InfinitySettingsPageLayout(
        title = item.name,
        onBack = actions.onBack,
        modifier = modifier,
        actions = { KeychainDetailActionsMenu(item, actions) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().testTag("keychain_detail"), contentPadding = padding) {
            if (item.gitRejected) {
                item(key = "rejected") { KeychainGitRejectedBanner(item, actions) }
            }
            if (state.values.isNotEmpty()) {
                item(key = "values") {
                    Column(
                        Modifier.padding(bottom = InfinitySpacing.SectionGap),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        state.values.forEach { value -> KeychainValueBox(value, state.secondsLeft, actions) }
                    }
                }
            }
            item(key = "properties") { KeychainProperties(item, actions) }
            item(key = "usage") { KeychainUsageSection(state.usage) }
        }
    }
}

@Composable
private fun KeychainDetailActionsMenu(item: KeychainItem, actions: KeychainDetailActions) {
    if (item.editableInKeychain()) {
        InfinityIconButton(
            icon = Icons.Rounded.Edit,
            contentDescription = stringResource(Res.string.keychain_edit),
            onClick = actions.onEdit,
            modifier = Modifier.testTag("keychain_detail_edit"),
        )
    }
    val link = item.visibleSettingsLink()
    val deletable = item.editableInKeychain() || item.category == KeychainCategory.GIT
    if (!deletable && link == null) return
    var open by remember { mutableStateOf(false) }
    Box {
        InfinityIconButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = stringResource(Res.string.keychain_more),
            onClick = { open = true },
            modifier = Modifier.testTag("keychain_detail_more"),
        )
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (item.category == KeychainCategory.GIT) {
                if (item.gitFromGitHubLogin) {
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.keychain_relogin_github)) },
                        onClick = { open = false; actions.onReloginGitHub() },
                    )
                } else {
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.keychain_replace_token)) },
                        onClick = { open = false; actions.onReplaceToken() },
                    )
                }
            }
            if (link != null) {
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.keychain_edit_in_settings)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    onClick = { open = false; actions.onOpenSettings(link) },
                )
            }
            if (deletable) {
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.keychain_delete)) },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                    destructive = true,
                    onClick = { open = false; actions.onDelete() },
                    modifier = Modifier.testTag("keychain_detail_delete"),
                )
            }
        }
    }
}

@Composable
private fun KeychainGitRejectedBanner(item: KeychainItem, actions: KeychainDetailActions) {
    InfinityStatusStrip(
        kind = InfinityStatusKind.Warning,
        message = stringResource(
            if (item.gitFromGitHubLogin) Res.string.keychain_sub_git_rejected_login else Res.string.keychain_sub_git_rejected_token,
        ),
        modifier = Modifier.padding(bottom = InfinitySpacing.SectionGap),
        action = {
            InfinityStripActionButton(
                text = stringResource(if (item.gitFromGitHubLogin) Res.string.keychain_relogin else Res.string.keychain_replace_token),
                onClick = if (item.gitFromGitHubLogin) actions.onReloginGitHub else actions.onReplaceToken,
                emphasized = true,
                modifier = Modifier.testTag("keychain_git_fix"),
            )
        },
    )
}

@Composable
private fun KeychainValueBox(value: KeychainValueState, secondsLeft: Int, actions: KeychainDetailActions) {
    val shown = value.revealed
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, InfinityShapeTokens.Large)
            .padding(InfinitySpacing.Large)
            .testTag("keychain_value_${value.valueRef}"),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        val label = value.label
        if (label != null) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = shown ?: KEYCHAIN_MASK,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (shown == null) 1 else 6,
        )
        if (shown != null) {
            Text(
                stringResource(Res.string.keychain_hide_countdown, secondsLeft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfinityPillRow {
            if (shown == null) {
                InfinityPillButton(
                    text = stringResource(Res.string.keychain_reveal),
                    icon = Icons.Rounded.Visibility,
                    onClick = { actions.onReveal(value.valueRef) },
                    compact = true,
                    modifier = Modifier.testTag("keychain_reveal"),
                )
            } else {
                InfinityPillButton(
                    text = stringResource(Res.string.keychain_hide),
                    icon = Icons.Rounded.VisibilityOff,
                    onClick = actions.onHide,
                    compact = true,
                    modifier = Modifier.testTag("keychain_hide"),
                )
            }
            InfinityPillButton(
                text = stringResource(Res.string.keychain_copy),
                icon = Icons.Rounded.ContentCopy,
                onClick = { actions.onCopy(value.valueRef) },
                compact = true,
                modifier = Modifier.testTag("keychain_copy"),
            )
        }
    }
}

private const val KEYCHAIN_MASK = "••••••••••••••••"

@Composable
private fun KeychainProperties(item: KeychainItem, actions: KeychainDetailActions) {
    val link = item.visibleSettingsLink()
    InfinitySettingsGroup {
        InfinityPropertySheet(Modifier.padding(vertical = InfinitySpacing.Small)) {
            InfinityPropertyRow(stringResource(Res.string.keychain_prop_category), keychainCategoryName(item.category))
            val username = item.username
            if (username != null) {
                InfinityPropertyRow(stringResource(Res.string.keychain_prop_username), username)
            }
            val url = item.url
            if (url != null) {
                InfinityPropertyRow(stringResource(Res.string.keychain_prop_url), url)
            }
            if (item.category == KeychainCategory.GIT) {
                InfinityPropertyRow(
                    stringResource(Res.string.keychain_prop_git_source),
                    stringResource(if (item.gitFromGitHubLogin) Res.string.keychain_git_via_github else Res.string.keychain_git_via_token),
                )
                InfinityPropertyRow(
                    label = stringResource(Res.string.keychain_prop_status),
                    value = stringResource(
                        when {
                            !item.gitRejected -> Res.string.keychain_status_ok
                            item.gitFromGitHubLogin -> Res.string.keychain_status_rejected_login
                            else -> Res.string.keychain_status_rejected_token
                        },
                    ),
                    valueColor = if (item.gitRejected) MaterialTheme.infinityDomainColors.warning else null,
                )
            }
            val note = item.note
            if (note != null) {
                InfinityPropertyRow(stringResource(Res.string.keychain_prop_note), note)
            }
            val origin = item.origin
            if (origin != null) {
                InfinityPropertyRow(stringResource(Res.string.keychain_prop_origin), keychainOriginLabel(origin))
            }
            if (item.updatedAt > 0) InfinityPropertyRow(stringResource(Res.string.keychain_prop_updated), keychainDate(item.updatedAt))
            if (item.excludedFromExport()) {
                InfinityPropertyRow(stringResource(Res.string.keychain_prop_export), stringResource(Res.string.keychain_export_excluded))
            }
            if (link != null) {
                InfinityPropertyRow(
                    label = stringResource(Res.string.keychain_prop_edit_in),
                    value = keychainLinkLabel(link),
                    onClick = { actions.onOpenSettings(link) },
                    modifier = Modifier.testTag("keychain_detail_link"),
                )
            }
        }
    }
}

@Composable
internal fun KeychainUsageSection(usage: List<KeychainUsage>?) {
    if (usage == null) return
    val keychainContext = stringResource(Res.string.keychain_usage_context_keychain)
    InfinitySettingsSection(title = stringResource(Res.string.keychain_section_usage)) {
        if (usage.isEmpty()) {
            Text(
                stringResource(Res.string.keychain_usage_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Large),
            )
        }
        usage.take(USAGE_LIMIT).forEach { record ->
            InfinitySettingsRowLayout(
                title = keychainActionLabel(record.action),
                subtitleSegments = listOfNotNull(
                    record.context?.let { if (it == KEYCHAIN_USAGE_CONTEXT) keychainContext else it },
                    keychainDateTime(record.at),
                ),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            )
        }
    }
}

private const val USAGE_LIMIT = 20
