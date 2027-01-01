@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.IExternalFolderManager
import com.promenar.infinity.domain.storage.SftpRemoteDirEntry
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.domain.storage.SftpRemoteProbeResult
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.fm_back
import com.promenar.infinity.resources.fm_cancel
import com.promenar.infinity.resources.fm_retry
import com.promenar.infinity.resources.fm_up_level
import com.promenar.infinity.resources.library_location_action_remove_list
import com.promenar.infinity.resources.library_remote_readonly
import com.promenar.infinity.resources.library_workspace_unlink_confirm
import com.promenar.infinity.resources.library_workspace_unlink_title
import com.promenar.infinity.resources.sftp_mount_alias_label
import com.promenar.infinity.resources.sftp_mount_alias_supporting
import com.promenar.infinity.resources.sftp_mount_browse_remote
import com.promenar.infinity.resources.sftp_mount_browser_empty
import com.promenar.infinity.resources.sftp_mount_browser_title
import com.promenar.infinity.resources.sftp_mount_browser_use_here
import com.promenar.infinity.resources.sftp_mount_host_pinned
import com.promenar.infinity.resources.sftp_mount_host_tofu
import com.promenar.infinity.resources.sftp_mount_mode_rw_short
import com.promenar.infinity.resources.sftp_mount_no_hosts
import com.promenar.infinity.resources.sftp_mount_no_hosts_desc
import com.promenar.infinity.resources.sftp_mount_notice_saved
import com.promenar.infinity.resources.sftp_mount_open_ssh_settings
import com.promenar.infinity.resources.sftp_mount_probe_caps_readonly
import com.promenar.infinity.resources.sftp_mount_probe_caps_writable
import com.promenar.infinity.resources.sftp_mount_probe_failed
import com.promenar.infinity.resources.sftp_mount_probe_ok
import com.promenar.infinity.resources.sftp_mount_remote_path_label
import com.promenar.infinity.resources.sftp_mount_save
import com.promenar.infinity.resources.sftp_mount_saving
import com.promenar.infinity.resources.sftp_mount_section_host
import com.promenar.infinity.resources.sftp_mount_section_host_footer
import com.promenar.infinity.resources.sftp_mount_section_path
import com.promenar.infinity.resources.sftp_mount_section_permission
import com.promenar.infinity.resources.sftp_mount_section_permission_footer
import com.promenar.infinity.resources.sftp_mount_sheet_add_title
import com.promenar.infinity.resources.sftp_mount_sheet_edit_title
import com.promenar.infinity.resources.sftp_mount_test_connection
import com.promenar.infinity.resources.sftp_mount_testing
import com.promenar.infinity.resources.sftp_mount_unlink_message
import com.promenar.infinity.ui.chat.components.isGeneratedMountAlias
import com.promenar.infinity.ui.chat.components.mountAliasFromFolderName
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 添加或编辑资料库 SFTP 远程目录的底部全高表单面板。 */
@Composable
internal fun SftpMountSheet(
    sshHostStore: SshHostStore,
    externalFolderManager: IExternalFolderManager,
    editingMount: ExternalMount? = null,
    existingAliases: Collection<String> = emptyList(),
    onOpenSshSettings: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val hosts by remember(sshHostStore) { sshHostStore.observeHosts() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val noticeController = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()

    val editingSpec = remember(editingMount?.id, editingMount?.sourceId) {
        editingMount?.let { SftpRemoteMountSpec.decode(it.sourceId) }
    }
    var selectedHostAlias by rememberSaveable(editingMount?.id) {
        mutableStateOf(editingSpec?.hostAlias.orEmpty())
    }
    var remotePath by rememberSaveable(editingMount?.id) {
        mutableStateOf(editingSpec?.rootPath ?: "/")
    }
    var mountAlias by rememberSaveable(editingMount?.id) {
        mutableStateOf(editingMount?.alias ?: "")
    }
    var aliasCustomized by rememberSaveable(editingMount?.id) {
        mutableStateOf(editingMount != null)
    }
    var readOnly by rememberSaveable(editingMount?.id) {
        mutableStateOf(editingMount?.readOnly ?: true)
    }
    var browsingRemote by rememberSaveable(editingMount?.id) { mutableStateOf(false) }
    var probing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<SftpRemoteProbeResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmRemoveOpen by rememberSaveable(editingMount?.id) { mutableStateOf(false) }

    LaunchedEffect(hosts) {
        if (selectedHostAlias.isBlank() && hosts.isNotEmpty()) {
            selectedHostAlias = hosts.first().alias
        }
    }

    val otherAliases = remember(existingAliases, editingMount?.alias) {
        existingAliases.filterNot { it == editingMount?.alias }
    }
    val applySuggestedAlias: (String) -> Unit = { path ->
        if (!aliasCustomized || mountAlias.isBlank() || isGeneratedMountAlias(mountAlias)) {
            val segment = path.trim().trimEnd('/').substringAfterLast('/')
            val suggested = if (segment.isNotBlank()) {
                mountAliasFromFolderName(segment, otherAliases)
            } else {
                selectedHostAlias.takeIf { it.isNotBlank() }?.let { mountAliasFromFolderName(it, otherAliases) }
            }
            if (suggested != null) mountAlias = suggested
        }
    }

    val savedNoticeText = stringResource(Res.string.sftp_mount_notice_saved)
    val probeFailedFallback = stringResource(Res.string.sftp_mount_probe_failed)

    InfinityBottomSheet(
        show = true,
        onDismiss = { if (!saving) onDismiss() },
        height = InfinitySheetHeight.Large,
        dismissEnabled = !saving,
        dragGesturesEnabled = false,
    ) {
        BackHandler(enabled = browsingRemote) {
            browsingRemote = false
        }
        AnimatedContent(
            targetState = browsingRemote,
            transitionSpec = { hierarchicalTransition { if (it) 1 else 0 } },
            label = "sftp_mount_sheet_page",
        ) { inBrowser ->
            if (inBrowser) {
                SftpRemoteDirectoryBrowser(
                    hostAlias = selectedHostAlias,
                    initialPath = remotePath.ifBlank { "/" },
                    onListDirs = { path -> externalFolderManager.browseSftpDirectories(selectedHostAlias, path) },
                    onBack = { browsingRemote = false },
                    onSelectPath = { picked ->
                        remotePath = picked
                        probeResult = null
                        errorMessage = null
                        applySuggestedAlias(picked)
                        browsingRemote = false
                    },
                )
            } else {
                SftpMountFormBody(
                    editing = editingMount != null,
                    hosts = hosts,
                    selectedHostAlias = selectedHostAlias,
                    remotePath = remotePath,
                    mountAlias = mountAlias,
                    readOnly = readOnly,
                    probing = probing,
                    saving = saving,
                    probeResult = probeResult,
                    errorMessage = errorMessage,
                    onBack = { if (!saving) onDismiss() },
                    onSelectHost = { alias ->
                        selectedHostAlias = alias
                        probeResult = null
                        errorMessage = null
                        applySuggestedAlias(remotePath)
                    },
                    onOpenSshSettings = {
                        onDismiss()
                        onOpenSshSettings()
                    },
                    onRemotePathChange = { next ->
                        remotePath = next
                        probeResult = null
                        errorMessage = null
                        applySuggestedAlias(next)
                    },
                    onAliasChange = { next ->
                        mountAlias = next
                        aliasCustomized = next.isNotBlank()
                        errorMessage = null
                    },
                    onReadOnlyChange = { readOnly = it },
                    onBrowseRemote = {
                        errorMessage = null
                        browsingRemote = true
                    },
                    onProbe = {
                        if (probing || saving || selectedHostAlias.isBlank() || remotePath.isBlank()) return@SftpMountFormBody
                        probing = true
                        errorMessage = null
                        probeResult = null
                        scope.launch {
                            try {
                                val res = externalFolderManager.probeSftpRemote(selectedHostAlias, remotePath.trim())
                                probeResult = res
                                if (!res.reachable) {
                                    errorMessage = res.errorMessage ?: res.errorCode ?: probeFailedFallback
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                errorMessage = error.message ?: probeFailedFallback
                            } finally {
                                probing = false
                            }
                        }
                    },
                    onRequestRemove = if (editingMount != null && onRemove != null) {
                        { confirmRemoveOpen = true }
                    } else {
                        null
                    },
                    onSave = {
                        if (saving || selectedHostAlias.isBlank() || remotePath.isBlank() || mountAlias.isBlank()) return@SftpMountFormBody
                        saving = true
                        errorMessage = null
                        scope.launch {
                            try {
                                val spec = SftpRemoteMountSpec(selectedHostAlias.trim(), remotePath.trim()).normalized()
                                if (editingMount != null) {
                                    externalFolderManager.updateSftpRemote(
                                        mountId = editingMount.id,
                                        alias = mountAlias.trim(),
                                        spec = spec,
                                        readOnly = readOnly,
                                    )
                                } else {
                                    externalFolderManager.addSftpRemote(
                                        alias = mountAlias.trim(),
                                        sessionId = ExternalMountPaths.LIBRARY_SCOPE,
                                        spec = spec,
                                        readOnly = readOnly,
                                    )
                                }
                                noticeController?.show(InfinityNoticeSeverity.SUCCESS, savedNoticeText, source = InfinityNoticeSource.SSH)
                                onDismiss()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                errorMessage = error.message ?: error.javaClass.simpleName
                            } finally {
                                saving = false
                            }
                        }
                    },
                )
            }
        }
    }
    if (confirmRemoveOpen && editingMount != null && onRemove != null) {
        val displayTitle = editingMount.alias.ifBlank { mountAlias.trim() }
        val displayPath = editingSpec?.let { "${it.hostAlias}:${it.rootPath}" }
            ?: selectedHostAlias.takeIf { it.isNotBlank() }?.let { "$it:${remotePath.trim()}" }
        val nonBlankPath = displayPath?.takeIf { it.isNotBlank() }
        val pathContent: (@Composable () -> Unit)? = if (nonBlankPath != null) {
            { LocationPathChip(nonBlankPath) }
        } else {
            null
        }
        InfinityConfirmDialog(
            title = stringResource(Res.string.library_workspace_unlink_title),
            message = stringResource(Res.string.sftp_mount_unlink_message, displayTitle),
            confirmText = stringResource(Res.string.library_workspace_unlink_confirm),
            cancelText = stringResource(Res.string.fm_cancel),
            isDestructive = true,
            icon = Icons.Rounded.LinkOff,
            onConfirm = {
                confirmRemoveOpen = false
                onRemove()
                onDismiss()
            },
            onCancel = { confirmRemoveOpen = false },
            content = pathContent,
        )
    }
}

@Composable
private fun SftpMountFormBody(
    editing: Boolean,
    hosts: List<SshHost>,
    selectedHostAlias: String,
    remotePath: String,
    mountAlias: String,
    readOnly: Boolean,
    probing: Boolean,
    saving: Boolean,
    probeResult: SftpRemoteProbeResult?,
    errorMessage: String?,
    onBack: () -> Unit,
    onSelectHost: (String) -> Unit,
    onOpenSshSettings: () -> Unit,
    onRemotePathChange: (String) -> Unit,
    onAliasChange: (String) -> Unit,
    onReadOnlyChange: (Boolean) -> Unit,
    onBrowseRemote: () -> Unit,
    onProbe: () -> Unit,
    onRequestRemove: (() -> Unit)? = null,
    onSave: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val busy = probing || saving
    val validHost = selectedHostAlias.isNotBlank() && hosts.any { it.alias == selectedHostAlias }
    val validPath = remember(remotePath) {
        runCatching { SftpRemoteMountSpec.canonicalPath(remotePath.trim()) }.isSuccess
    }
    val validAlias = remember(mountAlias) {
        runCatching { ExternalMountPaths.validateAlias(mountAlias.trim()) }.isSuccess
    }
    val canProbe = !busy && validHost && validPath
    val canSave = !busy && validHost && validPath && validAlias
    val scrollState = rememberScrollState()

    LaunchedEffect(probeResult, errorMessage) {
        if (probeResult != null || !errorMessage.isNullOrBlank()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Column(Modifier.fillMaxSize().testTag("sftp_mount_sheet_form")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(Res.string.fm_back),
                onClick = onBack,
                enabled = !saving,
                tint = scheme.onSurface,
            )
            Text(
                text = stringResource(if (editing) Res.string.sftp_mount_sheet_edit_title else Res.string.sftp_mount_sheet_add_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            // 1. 选择 SSH 主机（直接复用设置 -> SSH）
            InfinitySettingsSection(
                title = stringResource(Res.string.sftp_mount_section_host),
                footer = stringResource(Res.string.sftp_mount_section_host_footer),
                typographicFooter = true,
            ) {
                if (hosts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(InfinitySpacing.Large),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        Text(
                            text = stringResource(Res.string.sftp_mount_no_hosts),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.sftp_mount_no_hosts_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        InfinityPillButton(
                            text = stringResource(Res.string.sftp_mount_open_ssh_settings),
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenSshSettings,
                            tone = InfinityPillTone.PRIMARY,
                            compact = true,
                        )
                    }
                } else {
                    var hostMenuOpen by remember { mutableStateOf(false) }
                    val selectedHost = hosts.firstOrNull { it.alias == selectedHostAlias } ?: hosts.first()
                    val selectedPinned = !selectedHost.trustedFingerprint.isNullOrBlank()
                    val menuExpanded = hostMenuOpen && !busy
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Dns,
                        title = selectedHost.alias,
                        subtitle = "${selectedHost.username}@${selectedHost.hostname}:${selectedHost.port}",
                        subtitleIsIdentifier = true,
                        enabled = !busy,
                        onClick = { hostMenuOpen = true },
                        modifier = Modifier
                            .infinityMenuHost(active = menuExpanded)
                            .semantics { stateDescription = selectedHost.alias }
                            .testTag("sftp_mount_host_picker"),
                        trailingContent = {
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ProductionStatusChip(
                                        text = stringResource(
                                            if (selectedPinned) Res.string.sftp_mount_host_pinned else Res.string.sftp_mount_host_tofu,
                                        ),
                                        tone = if (selectedPinned) ProductionTone.INFO else ProductionTone.NEUTRAL,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                InfinityDropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { hostMenuOpen = false },
                                    alignToAnchorEnd = true,
                                    maxWidth = 280.dp,
                                ) {
                                    hosts.forEach { host ->
                                        val pinned = !host.trustedFingerprint.isNullOrBlank()
                                        InfinityMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Dns,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            text = {
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = host.alias,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        ProductionStatusChip(
                                                            text = stringResource(
                                                                if (pinned) Res.string.sftp_mount_host_pinned else Res.string.sftp_mount_host_tofu,
                                                            ),
                                                            tone = if (pinned) ProductionTone.INFO else ProductionTone.NEUTRAL,
                                                        )
                                                    }
                                                    Text(
                                                        text = "${host.username}@${host.hostname}:${host.port}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                                                        color = scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            },
                                            selected = host.alias == selectedHostAlias,
                                            modifier = Modifier.testTag("sftp_mount_host_${host.alias}"),
                                            onClick = {
                                                hostMenuOpen = false
                                                onSelectHost(host.alias)
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }

            // 2. 远端根目录与别名
            Column(
                modifier = Modifier.padding(bottom = InfinitySpacing.SectionGap),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    SettingsSectionHeader(
                        title = stringResource(Res.string.sftp_mount_section_path),
                        titleStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityPillButton(
                        text = stringResource(Res.string.sftp_mount_browse_remote),
                        icon = Icons.Rounded.FolderOpen,
                        onClick = onBrowseRemote,
                        enabled = !busy && validHost,
                        tone = InfinityPillTone.NEUTRAL,
                        compact = true,
                        modifier = Modifier.testTag("sftp_mount_browse_remote"),
                    )
                }
                InfinityTextField(
                    value = remotePath,
                    onValueChange = onRemotePathChange,
                    label = { Text(stringResource(Res.string.sftp_mount_remote_path_label)) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace).forInput(),
                    singleLine = true,
                    enabled = !busy,
                    isError = remotePath.isNotBlank() && !validPath,
                    modifier = Modifier.fillMaxWidth().testTag("sftp_mount_remote_path"),
                )
                InfinityTextField(
                    value = mountAlias,
                    onValueChange = onAliasChange,
                    label = { Text(stringResource(Res.string.sftp_mount_alias_label)) },
                    supportingText = {
                        Text(
                            stringResource(
                                Res.string.sftp_mount_alias_supporting,
                                mountAlias.trim().ifBlank { "alias" },
                            ),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                    singleLine = true,
                    enabled = !busy,
                    isError = mountAlias.isNotBlank() && !validAlias,
                    modifier = Modifier.fillMaxWidth().testTag("sftp_mount_alias"),
                )
            }

            // 3. 访问权限（新建默认只读，单行 2 态分段控件）
            Column(
                modifier = Modifier.padding(bottom = InfinitySpacing.SectionGap),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                SettingsSectionHeader(
                    title = stringResource(Res.string.sftp_mount_section_permission),
                    titleStyle = MaterialTheme.typography.labelMedium,
                )
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(
                            value = true,
                            label = stringResource(Res.string.library_remote_readonly),
                            tag = "sftp_mount_mode_readonly",
                            leading = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        ),
                        InfinitySegment(
                            value = false,
                            label = stringResource(Res.string.sftp_mount_mode_rw_short),
                            tag = "sftp_mount_mode_rw",
                            leading = { Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        ),
                    ),
                    selected = readOnly,
                    onSelect = onReadOnlyChange,
                    enabled = !busy,
                    fillWidth = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sftp_mount_permission_segmented"),
                )
                Text(
                    text = stringResource(Res.string.sftp_mount_section_permission_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // 4. 连通性探测结果或错误提示
            if (probeResult != null && probeResult.reachable) {
                val capSegments = listOf(
                    stringResource(if (probeResult.writable) Res.string.sftp_mount_probe_caps_writable else Res.string.sftp_mount_probe_caps_readonly),
                )
                Surface(
                    shape = InfinityShapeTokens.Large,
                    color = domain.successContainer.copy(alpha = 0.35f),
                    border = BorderStroke(0.75.dp, domain.success.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("sftp_mount_probe_success"),
                ) {
                    Row(
                        modifier = Modifier.padding(InfinitySpacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = domain.success, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(Res.string.sftp_mount_probe_ok, probeResult.latencyMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurface,
                            )
                            InfinityMetaLine(
                                segments = capSegments,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 3,
                            )
                        }
                    }
                }
            } else if (!errorMessage.isNullOrBlank()) {
                InfinityStatusStrip(
                    kind = InfinityStatusKind.Error,
                    message = errorMessage,
                    modifier = Modifier.testTag("sftp_mount_probe_error"),
                )
            }

            // 5. 编辑模式下的移出列表危险操作区
            if (editing && onRequestRemove != null) {
                InfinityButton(
                    text = stringResource(Res.string.library_location_action_remove_list),
                    onClick = onRequestRemove,
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.LinkOff,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sftp_mount_remove_btn"),
                )
            }
            Spacer(Modifier.height(InfinitySpacing.Small))
        }

        // 底部固定操作行
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
        Box(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Medium)) {
            InfinityPillRow {
                InfinityPillButton(
                    text = stringResource(if (probing) Res.string.sftp_mount_testing else Res.string.sftp_mount_test_connection),
                    icon = Icons.Rounded.Refresh,
                    onClick = onProbe,
                    enabled = canProbe,
                    tone = InfinityPillTone.NEUTRAL,
                    modifier = Modifier.testTag("sftp_mount_test_btn"),
                )
                InfinityPillButton(
                    text = stringResource(if (saving) Res.string.sftp_mount_saving else Res.string.sftp_mount_save),
                    icon = Icons.Rounded.CloudDone,
                    onClick = onSave,
                    enabled = canSave,
                    tone = InfinityPillTone.PRIMARY,
                    modifier = Modifier.testTag("sftp_mount_save_btn"),
                )
            }
        }
    }
}

/** 将后端校验方法标识格式化为面向用户的简洁工具名。 */
internal fun formatRemoteChecksumMethod(raw: String): String = when (raw.trim()) {
    "ssh_exec_sha256sum" -> "sha256sum"
    "ssh_exec_python3" -> "python3"
    "ssh_exec_shasum" -> "shasum"
    else -> raw.trim().removePrefix("ssh_exec_")
}

@Composable
private fun SftpRemoteDirectoryBrowser(
    hostAlias: String,
    initialPath: String,
    onListDirs: suspend (String) -> List<SftpRemoteDirEntry>,
    onBack: () -> Unit,
    onSelectPath: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var currentPath by rememberSaveable(hostAlias) {
        mutableStateOf(runCatching { SftpRemoteMountSpec.canonicalPath(initialPath) }.getOrDefault("/"))
    }
    var dirs by remember { mutableStateOf<List<SftpRemoteDirEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(hostAlias, currentPath, reloadNonce) {
        loading = true
        error = null
        try {
            dirs = onListDirs(currentPath).sortedBy { it.name.lowercase() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            dirs = emptyList()
            error = failure.message ?: failure.javaClass.simpleName
        } finally {
            loading = false
        }
    }

    val parentPath = remember(currentPath) {
        if (currentPath == "/") null
        else currentPath.substringBeforeLast('/').ifEmpty { "/" }
    }

    Column(Modifier.fillMaxSize().testTag("sftp_remote_dir_browser")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(Res.string.fm_back),
                onClick = onBack,
                tint = scheme.onSurface,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.sftp_mount_browser_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$hostAlias:$currentPath".breakableIdentifier(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(Res.string.fm_retry),
                onClick = { reloadNonce++ },
                enabled = !loading,
                tint = scheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { InfinityLoadingIndicator() }
                error != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(InfinitySpacing.Large),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = scheme.error, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(InfinitySpacing.Small))
                    Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(InfinitySpacing.Medium))
                    InfinityPillButton(
                        text = stringResource(Res.string.fm_retry),
                        icon = Icons.Rounded.Refresh,
                        onClick = { reloadNonce++ },
                        tone = InfinityPillTone.NEUTRAL,
                        compact = true,
                    )
                }
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = InfinitySpacing.Small),
                ) {
                    if (parentPath != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { currentPath = parentPath }
                                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                                .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text("..", style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InfinityMonospace), color = scheme.onSurface)
                                Text(stringResource(Res.string.fm_up_level), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (dirs.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.sftp_mount_browser_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(InfinitySpacing.Large),
                        )
                    } else {
                        dirs.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { currentPath = entry.fullPath }
                                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                                    .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
        Box(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Medium)) {
            InfinityPillButton(
                text = stringResource(Res.string.sftp_mount_browser_use_here),
                icon = Icons.Rounded.CheckCircle,
                onClick = { onSelectPath(currentPath) },
                tone = InfinityPillTone.PRIMARY,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
