@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.security.SshCredential
import com.promenar.infinity.data.ssh.SshActiveConnection
import com.promenar.infinity.data.ssh.SshAgentPreferences
import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.ssh.SshHostKey
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.data.ssh.SshKeyGenerator
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.ssh.SshTerminalIdlePolicy
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.domain.keychain.ImportSshKeyResult
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.domain.keychain.KeychainOrigin
import com.promenar.infinity.domain.keychain.KeychainRepository
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.keychain_settings_entry_count
import com.promenar.infinity.resources.keychain_settings_entry_count_zero
import com.promenar.infinity.resources.keychain_ssh_already_exists
import com.promenar.infinity.resources.keychain_ssh_generate_title
import com.promenar.infinity.resources.keychain_ssh_import_name_default
import com.promenar.infinity.resources.keychain_ssh_import_title
import com.promenar.infinity.resources.keychain_ssh_passphrase_required
import com.promenar.infinity.resources.keychain_ssh_pick_title
import com.promenar.infinity.resources.keychain_title
import com.promenar.infinity.resources.settings_batch1_network_forwarding
import com.promenar.infinity.resources.settings_batch1_ssh_forward_running_summary
import com.promenar.infinity.resources.settings_batch1_ssh_forward_summary
import com.promenar.infinity.resources.settings_batch1_ssh_untrusted_summary
import com.promenar.infinity.resources.ssh_add_host
import com.promenar.infinity.resources.ssh_agent_manage_description
import com.promenar.infinity.resources.ssh_agent_manage_summary_off
import com.promenar.infinity.resources.ssh_agent_manage_summary_on
import com.promenar.infinity.resources.ssh_agent_manage_title
import com.promenar.infinity.resources.ssh_agent_section
import com.promenar.infinity.resources.ssh_alias
import com.promenar.infinity.resources.ssh_alias_help
import com.promenar.infinity.resources.ssh_auth_key
import com.promenar.infinity.resources.ssh_auth_password
import com.promenar.infinity.resources.ssh_authentication
import com.promenar.infinity.resources.ssh_backup_notice
import com.promenar.infinity.resources.ssh_cancel
import com.promenar.infinity.resources.ssh_changed_title
import com.promenar.infinity.resources.ssh_cleanup_warning
import com.promenar.infinity.resources.ssh_compare_fingerprint
import com.promenar.infinity.resources.ssh_copy_public_key
import com.promenar.infinity.resources.ssh_delete
import com.promenar.infinity.resources.ssh_delete_message
import com.promenar.infinity.resources.ssh_delete_title
import com.promenar.infinity.resources.ssh_edit_host
import com.promenar.infinity.resources.ssh_error_alias_invalid
import com.promenar.infinity.resources.ssh_fingerprint_matches
import com.promenar.infinity.resources.ssh_forward_configure
import com.promenar.infinity.resources.ssh_forward_local_port
import com.promenar.infinity.resources.ssh_forward_remote_host
import com.promenar.infinity.resources.ssh_forward_remote_port
import com.promenar.infinity.resources.ssh_host_actions
import com.promenar.infinity.resources.ssh_hostname
import com.promenar.infinity.resources.ssh_idle_2h
import com.promenar.infinity.resources.ssh_idle_30m
import com.promenar.infinity.resources.ssh_idle_off
import com.promenar.infinity.resources.ssh_idle_summary
import com.promenar.infinity.resources.ssh_idle_title
import com.promenar.infinity.resources.ssh_keep_credential_hint
import com.promenar.infinity.resources.ssh_key_choose
import com.promenar.infinity.resources.ssh_key_deploy_first
import com.promenar.infinity.resources.ssh_keys_entry
import com.promenar.infinity.resources.ssh_no_hosts
import com.promenar.infinity.resources.ssh_open_terminal
import com.promenar.infinity.resources.ssh_password
import com.promenar.infinity.resources.ssh_port
import com.promenar.infinity.resources.ssh_presented_fingerprint
import com.promenar.infinity.resources.ssh_previous_fingerprint
import com.promenar.infinity.resources.ssh_public_key_copied
import com.promenar.infinity.resources.ssh_replace_trust
import com.promenar.infinity.resources.ssh_save
import com.promenar.infinity.resources.ssh_settings_description
import com.promenar.infinity.resources.ssh_settings_title
import com.promenar.infinity.resources.ssh_tailnet_disconnected
import com.promenar.infinity.resources.ssh_tailnet_pick_button
import com.promenar.infinity.resources.ssh_tailnet_pick_title
import com.promenar.infinity.resources.ssh_trust
import com.promenar.infinity.resources.ssh_trust_title
import com.promenar.infinity.resources.ssh_trusted
import com.promenar.infinity.resources.ssh_username
import com.promenar.infinity.resources.ssh_verify
import com.promenar.infinity.resources.ssh_visual_connection_section
import com.promenar.infinity.resources.ssh_visual_host_address
import com.promenar.infinity.resources.ssh_visual_manage_section
import com.promenar.infinity.resources.ssh_visual_status_section
import com.promenar.infinity.resources.ssh_visual_terminal_section
import com.promenar.infinity.resources.ssh_visual_working
import com.promenar.infinity.ui.chat.rememberSensitiveClipboardCopy
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNavigationHeader
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinitySettingsEmbedded
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.SecretKeyboardOptions
import com.promenar.infinity.ui.common.SecretTextInput
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.excludeFromAutofill
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.keychain.KEYCHAIN_TEXT_ERROR
import com.promenar.infinity.ui.keychain.KeychainSshResult
import com.promenar.infinity.ui.keychain.KeychainSshViewModel
import com.promenar.infinity.ui.keychain.KeychainViewModel
import com.promenar.infinity.ui.keychain.SshKeyGenerateContent
import com.promenar.infinity.ui.keychain.SshKeyGenerateForm
import com.promenar.infinity.ui.keychain.SshKeyImportContent
import com.promenar.infinity.ui.keychain.SshKeyImportForm
import com.promenar.infinity.ui.keychain.SshKeyImportSource
import com.promenar.infinity.ui.keychain.SshKeyPickerContent
import com.promenar.infinity.ui.keychain.keychainKeyTypeLabel
import com.promenar.infinity.ui.keychain.rememberKeychainSshViewModelFactory
import com.promenar.infinity.ui.keychain.rememberKeychainViewModelFactory
import com.promenar.infinity.ui.keychain.rememberSshKeyPlatformIo
import com.promenar.infinity.ui.keychain.sshCode
import com.promenar.infinity.ui.keychain.sshKeyItems
import com.promenar.infinity.ui.ssh.SshErrorMessages
import com.promenar.infinity.ui.ssh.SshHostDraft
import com.promenar.infinity.ui.ssh.SshHostEditorFieldsTarget
import com.promenar.infinity.ui.ssh.SshInputException
import com.promenar.infinity.ui.ssh.SshPrivateKeyInput
import com.promenar.infinity.ui.ssh.SshTailnetAvailability
import com.promenar.infinity.ui.ssh.SshTailnetCandidate
import com.promenar.infinity.ui.ssh.SshUserTerminals
import com.promenar.infinity.ui.ssh.applyTailnetCandidate
import com.promenar.infinity.ui.ssh.safeSshError
import com.promenar.infinity.ui.ssh.sshErrorText
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private enum class SshPendingAction { VERIFY, TERMINAL, FORWARD }
private data class SshTrustPrompt(val host: SshHost, val key: SshHostKey, val action: SshPendingAction)

internal data class SshSettingsEnvironment(
    val hostStore: SshHostStore,
    val runtime: SshRuntime,
    val keychainRepository: KeychainRepository,
    val settingsPrefs: KeyValueStore,
)

@Composable
internal expect fun rememberSshSettingsEnvironment(): SshSettingsEnvironment?

@Composable
internal expect fun rememberSshPublicKeyCopy(): (String) -> Unit

/** 主机编辑面板的 Tailscale 选设备桥接：Android 对接内置 Tailnet；桌面端返回 HIDDEN 且不显示入口。 */
internal interface SshTailnetEditorBridge {
    val initialCandidate: SshTailnetCandidate?
    val availability: SshTailnetAvailability

    @Composable
    fun PickerContent(
        onPick: (SshTailnetCandidate) -> Unit,
    )
}

@Composable
internal expect fun rememberSshTailnetEditorBridge(
    existing: SshHost?,
    hosts: List<SshHost>,
    initialPeer: TailnetPeer?,
): SshTailnetEditorBridge

/**
 * SSH 主机设置。[leadingContent] 插在列表最前，供会话“远程”面板放“智能体正在使用”；
 * 嵌入面板时由 [com.promenar.infinity.ui.common.LocalInfinitySettingsEmbedded] 去掉顶栏。
 */
@Composable
fun SshSettingsScreen(
    onBack: () -> Unit,
    onOpenTerminal: (String) -> Unit,
    leadingContent: (LazyListScope.() -> Unit)? = null,
    importPeer: TailnetPeer? = null,
    onImportConsumed: () -> Unit = {},
    onOpenTailscale: (() -> Unit)? = null,
    onOpenSshKeys: (() -> Unit)? = null,
) {
    val env = rememberSshSettingsEnvironment() ?: return
    val store = env.hostStore
    val runtime = env.runtime
    val settingsPrefs = env.settingsPrefs
    val copyPublicKey = rememberSshPublicKeyCopy()
    val hosts by remember(store) { store.observeHosts() }.collectAsState(initial = emptyList())
    val forwards by runtime.forwardStates.collectAsState()
    val activity by runtime.activity.collectAsState()
    val cleanupWarnings by runtime.cleanupWarnings.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<SshHost?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    // 从“远程 › Tailscale”带来的设备：打开新建面板并预填。
    var editorPeer by remember { mutableStateOf<TailnetPeer?>(null) }
    LaunchedEffect(importPeer) {
        if (importPeer != null) {
            editing = null
            editorPeer = importPeer
            showEditor = true
            onImportConsumed()
        }
    }
    var deleting by remember { mutableStateOf<SshHost?>(null) }
    var trustPrompt by remember { mutableStateOf<SshTrustPrompt?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var agentManagement by remember(settingsPrefs) { mutableStateOf(SshAgentPreferences.isHostManagementEnabled(settingsPrefs)) }
    // 设置页与会话“远程”面板可能同时显示该开关，跟随偏好变化刷新。
    LaunchedEffect(settingsPrefs) {
        settingsPrefs.observeKeys().collect { key ->
            if (key == null || key == SshAgentPreferences.HOST_MANAGEMENT_KEY) {
                agentManagement = SshAgentPreferences.isHostManagementEnabled(settingsPrefs)
            }
        }
    }
    val idlePolicy by remember(settingsPrefs) { SshTerminalIdlePolicy.observe(settingsPrefs) }
        .collectAsState(initial = remember(settingsPrefs) { SshTerminalIdlePolicy.read(settingsPrefs) })
    val copiedMessage = stringResource(Res.string.ssh_public_key_copied)
    val sshKeyCount by remember(env.keychainRepository) {
        env.keychainRepository.entries()
            .map<List<KeychainItem>, Int?> { items -> items.count { it.category == KeychainCategory.SSH_KEY } }
            .catch { emit(null) }
    }.collectAsState(initial = null)
    val verifiedMessage = stringResource(Res.string.ssh_fingerprint_matches)

    fun showToast(message: String, isError: Boolean) {
        statusIsError = isError
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = null
        statusIsError = false
        scope.launch {
            try {
                action()
            } catch (error: Exception) {
                showToast(SshErrorMessages.message(safeSshError(error)), isError = true)
            } finally {
                busy = false
            }
        }
    }

    suspend fun finishAction(host: SshHost, action: SshPendingAction) {
        when (action) {
            SshPendingAction.VERIFY -> showToast(verifiedMessage, isError = false)
            SshPendingAction.TERMINAL -> {
                // 用户明确打开终端：已断开的终端在此重新连接，其余情况沿用正在运行的终端。
                SshUserTerminals.open(store, runtime, host.alias)
                onOpenTerminal(host.alias)
            }
            SshPendingAction.FORWARD -> withContext(Dispatchers.IO) { runtime.startForward(host.alias) }
        }
    }

    fun verify(host: SshHost, action: SshPendingAction) = perform {
        val key = withContext(Dispatchers.IO) { runtime.probe(host.alias) }
        if (host.trustedFingerprint == key.fingerprint && host.trustedKeyType == key.type) {
            finishAction(host, action)
        } else {
            trustPrompt = SshTrustPrompt(host, key, action)
        }
    }

    Box(Modifier.fillMaxSize()) {
        SshSettingsContent(
            state = SshSettingsVisualState(
                hosts = hosts,
                forwards = forwards,
                busy = busy,
                cleanupWarning = cleanupWarnings.isNotEmpty(),
                status = null,
                statusIsError = false,
                agentManagementEnabled = agentManagement,
                activeConnections = activity.connections,
                terminalIdlePolicy = idlePolicy,
            ),
            leadingContent = leadingContent,
            sshKeyCount = sshKeyCount,
            onOpenSshKeys = onOpenSshKeys,
            actions = SshSettingsVisualActions(
                onOpenConnectedTerminal = onOpenTerminal,
                onDisconnect = { connection ->
                    perform { withContext(Dispatchers.IO) { runtime.disconnect(connection.owner, connection.alias) } }
                },
                onTerminalIdlePolicyChange = { SshTerminalIdlePolicy.write(settingsPrefs, it) },
                onAgentManagementChange = { value ->
                    settingsPrefs.edit().putBoolean(SshAgentPreferences.HOST_MANAGEMENT_KEY, value).apply()
                    agentManagement = value
                },
                onBack = onBack,
                onAddHost = { editing = null; editorPeer = null; showEditor = true },
                onTerminal = { verify(it, SshPendingAction.TERMINAL) },
                onVerify = { verify(it, SshPendingAction.VERIFY) },
                onEdit = { editing = it; editorPeer = null; showEditor = true },
                onDelete = { deleting = it },
                onCopyPublicKey = { host ->
                    perform {
                        val publicKey = withContext(Dispatchers.IO) {
                            store.credential(host)?.use { credential ->
                                SshKeyGenerator.publicKey(credential.privateKey, credential.passphrase)
                            } ?: throw SshInputException("SSH_CREDENTIAL_MISSING")
                        }
                        copyPublicKey(publicKey)
                        showToast(copiedMessage, isError = false)
                    }
                },
                onToggleForward = { host ->
                    if (forwards.containsKey(host.alias)) perform {
                        withContext(Dispatchers.IO) { runtime.stopForward(host.alias) }
                    } else verify(host, SshPendingAction.FORWARD)
                },
            ),
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        ) { data ->
            InfinitySnackbar(
                InfinitySnackbarData(
                    message = data.visuals.message,
                    type = if (statusIsError) SnackbarType.ERROR else SnackbarType.SUCCESS,
                ),
            )
        }
    }

    if (showEditor) {
        SshHostEditorSheet(
            existing = editing,
            hosts = hosts,
            initialPeer = editorPeer,
            onDismiss = { showEditor = false; editing = null; editorPeer = null },
            onSave = { host, credential, keyEntryId ->
                withContext(Dispatchers.IO) {
                    // 选了钥匙串密钥时绑定条目并保留已存登录密码；其余沿用主机凭据保存。
                    if (host.authType == SshAuthType.KEY && keyEntryId != null) store.saveWithKey(host, keyEntryId)
                    else store.save(host, credential)
                }
                showEditor = false
                editing = null
                editorPeer = null
            },
        )
    }

    val deletingHost = deleting
    if (deletingHost != null) {
        InfinityConfirmDialog(
            onDismissRequest = { if (!busy) deleting = null },
            title = stringResource(Res.string.ssh_delete_title),
            message = stringResource(Res.string.ssh_delete_message, deletingHost.alias),
            confirmText = stringResource(Res.string.ssh_delete),
            cancelText = stringResource(Res.string.ssh_cancel),
            onConfirm = {
                perform {
                    withContext(Dispatchers.IO) {
                        runtime.stopForward(deletingHost.alias)
                        store.delete(deletingHost.alias)
                    }
                    deleting = null
                }
            },
            // 忙碌时取消按钮原为禁用；统一对话框无禁用态，改为忙碌期间忽略点击。
            onCancel = { deleting = null },
            cancelEnabled = !busy,
            isDestructive = true,
            confirmEnabled = !busy,
            confirmButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
            cancelButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
        )
    }

    val currentPrompt = trustPrompt
    if (currentPrompt != null) {
        InfinityConfirmDialog(
            onDismissRequest = { if (!busy) trustPrompt = null },
            title = stringResource(if (currentPrompt.host.trustedFingerprint == null) Res.string.ssh_trust_title else Res.string.ssh_changed_title),
            message = "",
            confirmText = stringResource(if (currentPrompt.host.trustedFingerprint == null) Res.string.ssh_trust else Res.string.ssh_replace_trust),
            cancelText = stringResource(Res.string.ssh_cancel),
            onConfirm = {
                perform {
                    val accepted = withContext(Dispatchers.IO) {
                        store.trust(currentPrompt.host.alias, currentPrompt.host.trustedFingerprint, currentPrompt.key, currentPrompt.host)
                    }
                    if (!accepted) throw SshInputException("SSH_HOST_CHANGED_RETRY")
                    trustPrompt = null
                    finishAction(currentPrompt.host, currentPrompt.action)
                }
            },
            // 忙碌时取消按钮原为禁用；统一对话框无禁用态，改为忙碌期间忽略点击。
            onCancel = { trustPrompt = null },
            cancelEnabled = !busy,
            confirmEnabled = !busy,
            confirmButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
            cancelButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
            content = {
                // 统一对话框正文不自带滚动与高度上限，长指纹在此限高滚动，避免挤掉按钮。
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
                    Text(stringResource(Res.string.ssh_compare_fingerprint))
                    val previous = currentPrompt.host.trustedFingerprint
                    if (previous != null) {
                        Text(stringResource(Res.string.ssh_previous_fingerprint), style = MaterialTheme.typography.labelLarge)
                        SelectionContainer {
                            Text("${currentPrompt.host.trustedKeyType.orEmpty()}\n$previous", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace))
                        }
                    }
                    Text(stringResource(Res.string.ssh_presented_fingerprint), style = MaterialTheme.typography.labelLarge)
                    SelectionContainer {
                        Text("${currentPrompt.key.type}\n${currentPrompt.key.fingerprint}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace))
                    }
                    val currentStatus = status
                    if (currentStatus != null) {
                        Text(currentStatus, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
        )
    }
}

internal data class SshSettingsVisualState(
    val hosts: List<SshHost> = emptyList(),
    val forwards: Map<String, Int> = emptyMap(),
    val busy: Boolean = false,
    val cleanupWarning: Boolean = false,
    val status: String? = null,
    val statusIsError: Boolean = false,
    val agentManagementEnabled: Boolean = true,
    /** 当前活动的 SSH 连接（终端、转发、智能体与后台命令）。 */
    val activeConnections: List<SshActiveConnection> = emptyList(),
    val terminalIdlePolicy: SshTerminalIdlePolicy = SshTerminalIdlePolicy.OFF,
)

internal data class SshSettingsVisualActions(
    val onBack: () -> Unit = {},
    val onAddHost: () -> Unit = {},
    val onTerminal: (SshHost) -> Unit = {},
    val onVerify: (SshHost) -> Unit = {},
    val onEdit: (SshHost) -> Unit = {},
    val onDelete: (SshHost) -> Unit = {},
    val onCopyPublicKey: (SshHost) -> Unit = {},
    val onToggleForward: (SshHost) -> Unit = {},
    val onAgentManagementChange: (Boolean) -> Unit = {},
    val onTerminalIdlePolicyChange: (SshTerminalIdlePolicy) -> Unit = {},
    val onDisconnect: (SshActiveConnection) -> Unit = {},
    /** 回到已连接的终端，不再核验指纹。 */
    val onOpenConnectedTerminal: (String) -> Unit = {},
)

@Composable
internal fun SshSettingsContent(
    state: SshSettingsVisualState,
    actions: SshSettingsVisualActions,
    modifier: Modifier = Modifier,
    leadingContent: (LazyListScope.() -> Unit)? = null,
    sshKeyCount: Int? = null,
    onOpenSshKeys: (() -> Unit)? = null,
) {
    val useSequence = LocalInfinitySettingsEmbedded.current == null
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.ssh_settings_title),
        onBack = actions.onBack,
        modifier = modifier,
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            leadingContent?.invoke(this)
            if (onOpenSshKeys != null) {
                item("ssh_keys") {
                    if (useSequence) {
                        InfinitySettingsSection(title = stringResource(Res.string.keychain_title), ordinal = 1) {
                            SshKeysEntryRow(sshKeyCount, onOpenSshKeys)
                        }
                    } else {
                        InfinitySettingsGroup { SshKeysEntryRow(sshKeyCount, onOpenSshKeys) }
                    }
                }
            }
            val activeList = sortedActiveConnections(state.activeConnections)
            val activeOrdinal = if (!useSequence) null else if (onOpenSshKeys == null) 1 else 2
            val manageOrdinal = if (activeList.isEmpty()) activeOrdinal else activeOrdinal?.plus(1)
            item("active") {
                val shownActive = rememberLastNonNull(activeList.takeIf { it.isNotEmpty() })
                AnimatedVisibility(
                    visible = activeList.isNotEmpty(),
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (shownActive != null) {
                        SshActiveConnectionsSection(
                            ordinal = activeOrdinal,
                            connections = shownActive,
                            enabled = !state.busy,
                            onOpenTerminal = actions.onOpenConnectedTerminal,
                            onDisconnect = actions.onDisconnect,
                        )
                    }
                }
            }
            item("manage") {
                // 主机列表：每台主机一行，点击整行直接打开终端，其余动作收进紧贴行尾 ⋮ 的下拉菜单。
                InfinitySettingsSection(
                    ordinal = manageOrdinal,
                    title = stringResource(Res.string.ssh_visual_manage_section),
                    footer = stringResource(Res.string.ssh_settings_description),
                ) {
                    if (state.hosts.isEmpty()) {
                        InfinitySettingsRowLayout(
                            title = stringResource(Res.string.ssh_no_hosts),
                            icon = Icons.Rounded.Terminal,
                        )
                    }
                    state.hosts.forEach { host ->
                        key(host.id) {
                            SshHostRow(
                                host = host,
                                forwardPort = state.forwards[host.alias],
                                enabled = !state.busy,
                                actions = actions,
                            )
                        }
                    }
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Add,
                        title = stringResource(Res.string.ssh_add_host),
                        titleColor = MaterialTheme.colorScheme.primary,
                        enabled = !state.busy,
                        onClick = actions.onAddHost,
                        modifier = Modifier.testTag("ssh_add_host"),
                    )
                }
            }
            item("terminal") {
                SshTerminalIdleSection(
                    policy = state.terminalIdlePolicy,
                    enabled = !state.busy,
                    onChange = actions.onTerminalIdlePolicyChange,
                    ordinal = manageOrdinal?.plus(1),
                )
            }
            item("agent") {
                InfinitySettingsSection(
                    ordinal = manageOrdinal?.plus(2),
                    title = stringResource(Res.string.ssh_agent_section),
                    footer = stringResource(Res.string.ssh_agent_manage_description),
                ) {
                    SettingsToggle(
                        title = stringResource(Res.string.ssh_agent_manage_title),
                        // 副标题描述当前状态，避免开关已打开时仍显示“默认关闭”。
                        description = stringResource(
                            if (state.agentManagementEnabled) Res.string.ssh_agent_manage_summary_on
                            else Res.string.ssh_agent_manage_summary_off,
                        ),
                        checked = state.agentManagementEnabled,
                        onCheckedChange = actions.onAgentManagementChange,
                        icon = Icons.Rounded.SmartToy,
                        enabled = !state.busy,
                    )
                }
            }
            item("status") {
                val showStatus = state.busy || state.cleanupWarning || state.status != null
                val shownStatusText = rememberLastNonNull(state.status)
                AnimatedVisibility(
                    visible = showStatus,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    InfinitySettingsSection(
                        ordinal = manageOrdinal?.plus(3),
                        title = stringResource(Res.string.ssh_visual_status_section),
                    ) {
                        AnimatedVisibility(
                            visible = state.busy,
                            enter = InfinityMotion.expandIn,
                            exit = InfinityMotion.shrinkOut,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Large),
                                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityCircularProgressIndicator(modifier = Modifier.size(InfinitySpacing.XLarge))
                                Text(stringResource(Res.string.ssh_visual_working), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        AnimatedVisibility(
                            visible = state.cleanupWarning,
                            enter = InfinityMotion.expandIn,
                            exit = InfinityMotion.shrinkOut,
                        ) {
                            SshInformationRow(
                                icon = Icons.Rounded.WarningAmber,
                                text = stringResource(Res.string.ssh_cleanup_warning),
                                color = MaterialTheme.infinityDomainColors.warning,
                            )
                        }
                        AnimatedVisibility(
                            visible = state.status != null,
                            enter = InfinityMotion.expandIn,
                            exit = InfinityMotion.shrinkOut,
                        ) {
                            if (shownStatusText != null) {
                                SshInformationRow(
                                    icon = if (state.statusIsError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    text = shownStatusText,
                                    color = if (state.statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.infinityDomainColors.success,
                                )
                            }
                        }
                    }
                }
            }
            item("notes") {
                InfinityTypographicFootnote(text = stringResource(Res.string.ssh_backup_notice))
            }
        }
    }
}

/** 主机行：点击整行直接打开终端，行尾 ⋮ 紧贴展开主机全部动作下拉选单。 */
@Composable
private fun SshHostRow(
    host: SshHost,
    forwardPort: Int?,
    enabled: Boolean,
    actions: SshSettingsVisualActions,
) {
    var menuOpen by remember(host.id) { mutableStateOf(false) }
    val activeMenu = menuOpen && enabled
    val auth = stringResource(if (host.authType == SshAuthType.KEY) Res.string.ssh_auth_key else Res.string.ssh_auth_password)
    val address = stringResource(Res.string.ssh_visual_host_address, host.username, host.hostname, host.port)
    val trust = stringResource(if (host.trustedFingerprint == null) Res.string.settings_batch1_ssh_untrusted_summary else Res.string.ssh_trusted)
    val forward = if (forwardPort != null) stringResource(Res.string.settings_batch1_ssh_forward_running_summary, forwardPort) else null
    InfinitySettingsItem(
        title = host.alias,
        // 固定两行副标题，各主机行等高：地址单行、过长时省略中段；认证、指纹与转发状态另起一行。
        subtitleContent = {
            Column {
                Text(
                    address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                InfinityMetaLine(
                    segments = listOfNotNull(auth, trust, forward),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        onClick = { actions.onTerminal(host) },
        enabled = enabled,
        onClickLabel = stringResource(Res.string.ssh_open_terminal),
        modifier = Modifier.testTag("ssh_host:${host.alias}"),
        leadingContent = {
            Icon(
                if (host.trustedFingerprint == null) Icons.Rounded.WarningAmber else Icons.Rounded.Dns,
                contentDescription = null,
                tint = if (host.trustedFingerprint == null) MaterialTheme.infinityDomainColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(InfinitySpacing.RowIconSize),
            )
        },
        trailingContent = {
            Box {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.ssh_host_actions),
                    onClick = { menuOpen = true },
                    enabled = enabled,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    modifier = Modifier
                        .infinityMenuHost(active = activeMenu)
                        .testTag("ssh_host_actions:${host.alias}"),
                )
                InfinityDropdownMenu(
                    expanded = activeMenu,
                    onDismissRequest = { menuOpen = false },
                    alignToAnchorEnd = true,
                ) {
                    SshHostActionsMenuItems(
                        host = host,
                        forwardPort = forwardPort,
                        enabled = enabled,
                        onTerminal = { menuOpen = false; actions.onTerminal(host) },
                        onEdit = { menuOpen = false; actions.onEdit(host) },
                        onVerify = { menuOpen = false; actions.onVerify(host) },
                        onCopyPublicKey = { menuOpen = false; actions.onCopyPublicKey(host) },
                        onToggleForward = { menuOpen = false; actions.onToggleForward(host) },
                        onDelete = { menuOpen = false; actions.onDelete(host) },
                    )
                }
            }
        },
    )
}

/** 主机行尾 ⋮ 下拉菜单项；无状态，供运行时菜单与截图预览复用。 */
@Composable
internal fun ColumnScope.SshHostActionsMenuItems(
    host: SshHost,
    forwardPort: Int?,
    enabled: Boolean,
    onTerminal: () -> Unit,
    onEdit: () -> Unit,
    onVerify: () -> Unit,
    onCopyPublicKey: () -> Unit,
    onToggleForward: () -> Unit,
    onDelete: () -> Unit,
) {
    val publicKeyReason = UnavailableReasons.sshCopyPublicKeyResource(host.authType)
    val forwardReason = UnavailableReasons.sshForwardResource(host.localForwardPort)
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_open_terminal), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
        onClick = onTerminal,
    )
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_edit_host), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
        onClick = onEdit,
    )
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_verify), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
        onClick = onVerify,
    )
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_copy_public_key), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled && publicKeyReason == null,
        onClick = onCopyPublicKey,
    )
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_forward_configure), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled && forwardReason == null,
        selected = forwardPort != null,
        onClick = onToggleForward,
    )
    InfinityMenuDivider()
    InfinityMenuItem(
        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
        text = { Text(stringResource(Res.string.ssh_delete), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
        destructive = true,
        onClick = onDelete,
    )
}

@Composable
private fun SshInformationRow(
    icon: ImageVector,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Large),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(InfinitySpacing.XLarge))
        SelectionContainer {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
}

@Composable
private fun SshStatusTag(text: String, icon: ImageVector, color: Color) {
    Surface(
        color = color.copy(alpha = 0.1f),
        contentColor = color,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = InfinitySpacing.Small, vertical = InfinitySpacing.XSmall),
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(InfinitySpacing.Large))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * 主机编辑表单的字段；密码与口令只在面板存续期间保留在内存。
 * 用户终端改为一直保持连接后，表单不再编辑“退出时保留终端”，已有主机的旧值原样保存。
 */
@Stable
internal class SshHostEditorFields(existing: SshHost?, initialCandidate: SshTailnetCandidate? = null) : SshHostEditorFieldsTarget {
    var alias by mutableStateOf(existing?.alias.orEmpty())
    override var hostname by mutableStateOf(existing?.hostname.orEmpty())

    /** 从 tailnet 选择的设备；主机名改成别的地址后清除。 */
    override var tailnetPeer by mutableStateOf<TailnetPeer?>(null)
    var port by mutableStateOf((existing?.port ?: 22).toString())
    var username by mutableStateOf(existing?.username.orEmpty())
    var authType by mutableStateOf(existing?.authType ?: SshAuthType.KEY)
    private val keepTerminal = existing?.keepTerminal ?: false
    var forwarding by mutableStateOf(existing?.localForwardPort != null)
    var localPort by mutableStateOf(existing?.localForwardPort?.toString().orEmpty())
    var forwardHost by mutableStateOf(existing?.forwardHost ?: "127.0.0.1")
    var forwardPort by mutableStateOf(existing?.forwardPort?.toString().orEmpty())
    var password by mutableStateOf("")

    /** 密钥认证选用的钥匙串条目。 */
    var keyEntryId by mutableStateOf(existing?.keyEntryId)

    init {
        initialCandidate?.let(::applyTailnetCandidate)
    }

    fun editHostname(value: String) {
        hostname = value
        if (tailnetPeer?.ips?.contains(value.trim()) != true) tailnetPeer = null
    }

    fun draft() = SshHostDraft(
        alias, hostname, port, username, authType, keepTerminal, forwarding,
        localPort, forwardHost, forwardPort, aliasSeed = tailnetPeer?.name,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SshHostEditorSheet(
    existing: SshHost?,
    hosts: List<SshHost>,
    initialPeer: TailnetPeer?,
    onDismiss: () -> Unit,
    onSave: suspend (SshHost, SshCredential?, String?) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val takenAliases = remember(hosts) { hosts.mapTo(mutableSetOf()) { it.alias } }
    val tailnetBridge = rememberSshTailnetEditorBridge(existing = existing, hosts = hosts, initialPeer = initialPeer)
    val fields = remember { SshHostEditorFields(existing, tailnetBridge.initialCandidate) }
    val scrollState = rememberScrollState()
    var busy by remember { mutableStateOf(false) }
    var subpageBusy by remember { mutableStateOf(false) }
    val effectiveBusy = busy || subpageBusy
    var errorCode by remember { mutableStateOf<String?>(null) }
    val keychainFactory = rememberKeychainViewModelFactory() ?: return
    val keychain: KeychainViewModel = viewModel(factory = keychainFactory)
    val keychainItems by keychain.items.collectAsState()
    val sshKeys = sshKeyItems(keychainItems)
    // 改用密钥时保留的登录密码仍在钥匙串里，切回密码认证可留空沿用。
    val hasStoredPassword = existing != null && keychainItems.orEmpty().any { it.ref == "ssh-password:${existing.id}" }
    var editorPage by remember { mutableStateOf(SshHostEditorPage.FORM) }

    fun clearSecrets() {
        fields.password = ""
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) clearSecrets() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            clearSecrets()
        }
    }

    // 错误固定显示在操作按钮上方；指向顶部字段时同时滚回顶部，让出错字段可见。
    fun showError(code: String) {
        errorCode = code
        if (code in SshErrorMessages.CONNECTION_FIELD_CODES) scope.launch { scrollState.animateScrollTo(0) }
    }

    fun save() {
        if (busy) return
        val host = try {
            fields.draft().toHost(existing, fields.keyEntryId != null, fields.password.isNotEmpty() || hasStoredPassword, false, takenAliases)
        } catch (error: SshInputException) {
            showError(safeSshError(error))
            return
        }
        // 主机 ID 留空时回填自动生成的值，保存失败后用户也能看到将使用的 ID。
        fields.alias = host.alias
        busy = true
        errorCode = null
        scope.launch {
            var credential: SshCredential? = null
            try {
                credential = when {
                    fields.authType == SshAuthType.PASSWORD && fields.password.isNotEmpty() ->
                        SshCredential(password = fields.password.toByteArray(Charsets.UTF_8))
                    else -> null
                }
                onSave(host, credential, fields.keyEntryId.takeIf { fields.authType == SshAuthType.KEY })
                clearSecrets()
            } catch (error: Exception) {
                showError(safeSshError(error))
            } finally {
                credential?.close()
                busy = false
            }
        }
    }

    val pageTitle = when (editorPage) {
        SshHostEditorPage.FORM -> stringResource(if (existing == null) Res.string.ssh_add_host else Res.string.ssh_edit_host)
        SshHostEditorPage.PICK_KEY -> stringResource(Res.string.keychain_ssh_pick_title)
        SshHostEditorPage.GENERATE_KEY -> stringResource(Res.string.keychain_ssh_generate_title)
        SshHostEditorPage.IMPORT_KEY -> stringResource(Res.string.keychain_ssh_import_title)
        SshHostEditorPage.PICK_TAILNET -> stringResource(Res.string.ssh_tailnet_pick_title)
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = { if (!effectiveBusy) onDismiss() },
        dismissEnabled = !effectiveBusy,
        dragGesturesEnabled = false,
        title = null,
        height = InfinitySheetHeight.Large,
        modifier = Modifier.imePadding(),
    ) {
        BackHandler(enabled = editorPage != SshHostEditorPage.FORM && !effectiveBusy) {
            editorPage = editorPage.parent()
        }
        Column(Modifier.fillMaxSize()) {
            InfinityNavigationHeader(
                title = pageTitle,
                onBack = if (editorPage != SshHostEditorPage.FORM && !effectiveBusy) {
                    { editorPage = editorPage.parent() }
                } else null,
                depth = editorPage.depth,
                titleStyle = MaterialTheme.typography.titleLarge,
                backButtonTag = "ssh_editor_subpage_back",
            )
            AnimatedContent(
                targetState = editorPage,
                transitionSpec = { hierarchicalTransition { it.depth } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "ssh_host_editor_page",
            ) { page ->
                when (page) {
                    SshHostEditorPage.FORM -> SshHostEditorForm(
                        fields = fields,
                        existing = existing,
                        aliasSuggestion = if (existing == null) SshHostDraft.suggestAlias(fields.tailnetPeer?.name ?: fields.hostname, takenAliases) else null,
                        busy = busy,
                        selectedKey = sshKeys.firstOrNull { it.ref == fields.keyEntryId },
                        errorCode = errorCode,
                        scrollState = scrollState,
                        onAuthTypeChange = { fields.authType = it; clearSecrets() },
                        onPickKey = { editorPage = SshHostEditorPage.PICK_KEY },
                        onCancel = onDismiss,
                        onSave = ::save,
                        tailnet = tailnetBridge.availability,
                        onPickTailnet = { editorPage = SshHostEditorPage.PICK_TAILNET },
                    )
                    SshHostEditorPage.PICK_KEY -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        SshKeyPickerContent(
                            keys = sshKeys,
                            hosts = hosts,
                            selected = fields.keyEntryId,
                            onPick = {
                                fields.keyEntryId = it.ref
                                if (errorCode == "SSH_KEY_REQUIRED") errorCode = null
                                editorPage = SshHostEditorPage.FORM
                            },
                            onGenerate = { editorPage = SshHostEditorPage.GENERATE_KEY },
                            onImport = { editorPage = SshHostEditorPage.IMPORT_KEY },
                        )
                    }
                    SshHostEditorPage.GENERATE_KEY -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        SshEditorKeyGeneratePage(
                            onBusyChange = { subpageBusy = it },
                            onCancel = { editorPage = SshHostEditorPage.PICK_KEY },
                            onGenerated = { item ->
                                fields.keyEntryId = item.ref
                                if (errorCode == "SSH_KEY_REQUIRED") errorCode = null
                                editorPage = SshHostEditorPage.FORM
                            },
                        )
                    }
                    SshHostEditorPage.IMPORT_KEY -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        SshEditorKeyImportPage(
                            onBusyChange = { subpageBusy = it },
                            onCancel = { editorPage = SshHostEditorPage.PICK_KEY },
                            onImported = { item ->
                                fields.keyEntryId = item.ref
                                if (errorCode == "SSH_KEY_REQUIRED") errorCode = null
                                editorPage = SshHostEditorPage.FORM
                            },
                        )
                    }
                    SshHostEditorPage.PICK_TAILNET -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        tailnetBridge.PickerContent(
                            onPick = { candidate ->
                                fields.applyTailnetCandidate(candidate)
                                if (errorCode == "SSH_HOST_INVALID") errorCode = null
                                editorPage = SshHostEditorPage.FORM
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 主机编辑面板内嵌的 SSH 密钥生成子页：与钥匙串共用无状态表单，避免弹层套弹层。 */
@Composable
private fun SshEditorKeyGeneratePage(
    onBusyChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onGenerated: (KeychainItem) -> Unit,
) {
    val sshFactory = rememberKeychainSshViewModelFactory() ?: return
    val ssh: KeychainSshViewModel = viewModel(factory = sshFactory)
    val copySensitive = rememberSensitiveClipboardCopy()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(SshKeyGenerateForm()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(busy) { onBusyChange(busy) }
    DisposableEffect(Unit) {
        onDispose {
            onBusyChange(false)
            form = form.copy(passphrase = "")
        }
    }
    SshKeyGenerateContent(
        form = form,
        busy = busy,
        error = error,
        onChange = { form = it; error = null },
        onCancel = onCancel,
        onGenerate = {
            busy = true
            val phrase = form.passphrase.toCharArray()
            form = form.copy(passphrase = "")
            scope.launch {
                when (val result = ssh.generate(form.name, form.type, phrase)) {
                    is KeychainSshResult.Ok -> {
                        result.value.publicKey?.let { keyText ->
                            val chars = keyText.toCharArray()
                            try { copySensitive(result.value.name, chars) } finally { chars.fill('\u0000') }
                        }
                        onGenerated(result.value)
                    }
                    is KeychainSshResult.Failed -> error = result.code
                }
                busy = false
            }
        },
    )
}

/** 主机编辑面板内嵌的 SSH 私钥导入子页：剪贴板导入后清空剪贴板，离开时清零私钥字节。 */
@Composable
private fun SshEditorKeyImportPage(
    onBusyChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onImported: (KeychainItem) -> Unit,
) {
    val sshFactory = rememberKeychainSshViewModelFactory() ?: return
    val ssh: KeychainSshViewModel = viewModel(factory = sshFactory)
    val platformIo = rememberSshKeyPlatformIo()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(SshKeyImportForm()) }
    var keyBytes by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val defaultName = stringResource(Res.string.keychain_ssh_import_name_default)
    val passphraseRequired = stringResource(Res.string.keychain_ssh_passphrase_required)
    val alreadyTemplate = stringResource(Res.string.keychain_ssh_already_exists, "%s")
    LaunchedEffect(busy) { onBusyChange(busy) }
    DisposableEffect(Unit) {
        onDispose {
            onBusyChange(false)
            keyBytes?.fill(0)
            keyBytes = null
        }
    }

    fun accept(source: SshKeyImportSource, fileName: String?, read: () -> ByteArray) {
        busy = true
        error = null
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { read() }
                keyBytes?.fill(0)
                keyBytes = bytes
                form = SshKeyImportForm(source, fileName, fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: defaultName)
            } catch (failure: Exception) {
                error = failure.sshCode()
            } finally {
                busy = false
            }
        }
    }

    SshKeyImportContent(
        form = form,
        busy = busy,
        error = error,
        onPickFile = {
            platformIo.launchPickPrivateKeyFile { fileName, read ->
                accept(SshKeyImportSource.FILE, fileName, read)
            }
        },
        onPickClipboard = {
            val text = platformIo.readClipboardText()
            if (text.isNullOrBlank()) error = "SSH_KEY_CLIPBOARD_EMPTY"
            else accept(SshKeyImportSource.CLIPBOARD, null) { SshPrivateKeyInput.read(text.trim().byteInputStream(Charsets.UTF_8)) }
        },
        onChange = { form = it; error = null },
        onCancel = onCancel,
        onImport = {
            val bytes = keyBytes?.copyOf() ?: return@SshKeyImportContent
            val phrase = form.passphrase.toCharArray()
            val source = form.source
            busy = true
            scope.launch {
                val origin = if (source == SshKeyImportSource.CLIPBOARD) KeychainOrigin.CLIPBOARD_IMPORT else KeychainOrigin.FILE_IMPORT
                when (val result = ssh.import(form.name, bytes, phrase, origin)) {
                    is KeychainSshResult.Failed -> error = result.code
                    is KeychainSshResult.Ok -> when (val imported = result.value) {
                        is ImportSshKeyResult.Imported -> {
                            if (source == SshKeyImportSource.CLIPBOARD) {
                                platformIo.clearClipboard()
                            }
                            keyBytes?.fill(0)
                            keyBytes = null
                            form = form.copy(passphrase = "")
                            onImported(imported.item)
                        }
                        is ImportSshKeyResult.AlreadyExists -> error = KEYCHAIN_TEXT_ERROR + alreadyTemplate.replace("%s", imported.item.name)
                        ImportSshKeyResult.PassphraseRequired -> error = KEYCHAIN_TEXT_ERROR + passphraseRequired
                        ImportSshKeyResult.WrongPassphrase -> error = "INVALID_KEY_PASSPHRASE"
                        is ImportSshKeyResult.InvalidFormat -> error = imported.code
                        ImportSshKeyResult.UnsupportedKeyType -> error = "UNSUPPORTED_USER_KEY"
                    }
                }
                busy = false
            }
        },
    )
}

/** 编辑面板内容：滚动的表单、固定在按钮上方的错误区与操作按钮。不持有秘密，便于截图测试。 */
@Composable
internal fun SshHostEditorForm(
    fields: SshHostEditorFields,
    existing: SshHost?,
    aliasSuggestion: String?,
    busy: Boolean,
    selectedKey: KeychainItem?,
    errorCode: String?,
    scrollState: ScrollState,
    onAuthTypeChange: (SshAuthType) -> Unit,
    onPickKey: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    tailnet: SshTailnetAvailability = SshTailnetAvailability.HIDDEN,
    onPickTailnet: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState),
        ) {
            InfinitySettingsSection(title = stringResource(Res.string.ssh_visual_connection_section)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Large),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    // 默认显示单行简短提示；字段出错时再展示完整字符规则。
                    val aliasError = errorCode in SshErrorMessages.ALIAS_CODES
                    SshEditorField(
                        fields.alias,
                        { fields.alias = SshHostDraft.normalizeAliasInput(it) },
                        Res.string.ssh_alias,
                        enabled = !busy && existing == null,
                        supportingText = stringResource(if (aliasError) Res.string.ssh_error_alias_invalid else Res.string.ssh_alias_help),
                        placeholder = aliasSuggestion,
                        isError = aliasError,
                        testTag = "ssh_editor_alias",
                    )
                    SshEditorField(
                        fields.hostname,
                        fields::editHostname,
                        Res.string.ssh_hostname,
                        enabled = !busy,
                        isError = errorCode == "SSH_HOST_INVALID",
                        supportingText = if (tailnet == SshTailnetAvailability.DISCONNECTED) stringResource(Res.string.ssh_tailnet_disconnected) else null,
                        trailing = if (tailnet == SshTailnetAvailability.HIDDEN) null else {
                            { SshTailnetPickButton(enabled = !busy && tailnet == SshTailnetAvailability.CONNECTED, onClick = onPickTailnet) }
                        },
                        testTag = "ssh_editor_hostname",
                    )
                    SshEditorField(fields.port, { fields.port = it }, Res.string.ssh_port, keyboardType = KeyboardType.Number, enabled = !busy, isError = errorCode == "SSH_PORT_INVALID")
                    SshEditorField(fields.username, { fields.username = it }, Res.string.ssh_username, enabled = !busy, isError = errorCode == "SSH_USERNAME_INVALID")
                }
            }
            InfinitySettingsSection(
                title = stringResource(Res.string.ssh_authentication),
                footer = listOfNotNull(
                    if (fields.authType == SshAuthType.KEY) stringResource(Res.string.ssh_key_deploy_first) else null,
                    if (existing != null && fields.authType == SshAuthType.PASSWORD) stringResource(Res.string.ssh_keep_credential_hint) else null,
                ).joinToString("\n"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Large),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    InfinitySegmentedControl(
                        segments = SshAuthType.entries.map { type ->
                            InfinitySegment(type, stringResource(if (type == SshAuthType.KEY) Res.string.ssh_auth_key else Res.string.ssh_auth_password))
                        },
                        selected = fields.authType,
                        onSelect = onAuthTypeChange,
                        enabled = !busy,
                        fillWidth = true,
                    )
                    if (fields.authType == SshAuthType.PASSWORD) {
                        SshEditorField(fields.password, { fields.password = it }, Res.string.ssh_password, secret = true, enabled = !busy, isError = errorCode == "SSH_PASSWORD_REQUIRED")
                    } else {
                        // 密钥来自钥匙串：点选打开选择面板，面板底部可现场生成或导入。
                        val keySegments = if (selectedKey != null) {
                            listOfNotNull(
                                keychainKeyTypeLabel(selectedKey.keyType),
                                selectedKey.fingerprintSha256?.let { if (it.length > 22) it.take(22) + "…" else it },
                            )
                        } else null
                        InfinitySettingsItem(
                            icon = Icons.Rounded.VpnKey,
                            title = selectedKey?.name ?: stringResource(Res.string.ssh_key_choose),
                            subtitleSegments = keySegments,
                            titleColor = if (errorCode == "SSH_KEY_REQUIRED") MaterialTheme.colorScheme.error else null,
                            onClick = onPickKey,
                            enabled = !busy,
                            showChevron = true,
                            horizontalPadding = 0.dp,
                            modifier = Modifier.testTag("ssh_editor_pick_key"),
                        )
                    }
                }
            }
            InfinitySettingsSection(
                title = stringResource(Res.string.ssh_forward_configure),
            ) {
                SettingsToggle(
                    title = stringResource(Res.string.settings_batch1_network_forwarding),
                    description = stringResource(Res.string.settings_batch1_ssh_forward_summary),
                    checked = fields.forwarding,
                    onCheckedChange = { fields.forwarding = it },
                    enabled = !busy,
                )
                AnimatedVisibility(
                    visible = fields.forwarding,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Large),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        SshEditorField(fields.localPort, { fields.localPort = it }, Res.string.ssh_forward_local_port, keyboardType = KeyboardType.Number, enabled = !busy)
                        SshEditorField(fields.forwardHost, { fields.forwardHost = it }, Res.string.ssh_forward_remote_host, enabled = !busy)
                        SshEditorField(fields.forwardPort, { fields.forwardPort = it }, Res.string.ssh_forward_remote_port, keyboardType = KeyboardType.Number, enabled = !busy)
                    }
                }
            }
        }
        // 错误区不随表单滚动：无论点哪个按钮触发，错误都出现在可见位置。
        val lastErrorCode = rememberLastNonNull(errorCode)
        AnimatedVisibility(
            visible = errorCode != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            if (lastErrorCode != null) {
                Box(Modifier.fillMaxWidth().testTag("ssh_editor_error").semantics { liveRegion = LiveRegionMode.Polite }) {
                    SshInformationRow(icon = Icons.Rounded.ErrorOutline, text = sshErrorText(lastErrorCode), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(InfinityMotion.contentSizeSpec())
                .padding(start = InfinitySpacing.Large, top = InfinitySpacing.Medium, end = InfinitySpacing.Large),
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityPillButton(
                text = stringResource(Res.string.ssh_cancel),
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                onClick = { if (!busy) onSave() },
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = true,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                val contentTint = LocalContentColor.current
                AnimatedVisibility(
                    visible = busy,
                    enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InfinityCircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = contentTint,
                            trackColor = contentTint.copy(alpha = 0.28f),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Text(
                    text = stringResource(Res.string.ssh_save),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentTint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SshEditorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: StringResource,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    supportingText: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val field = @Composable {
        InfinityTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(label)) },
            placeholder = if (placeholder != null) {
                { Text(placeholder) }
            } else null,
            trailingIcon = trailing,
            supportingText = if (supportingText != null) {
                { Text(supportingText) }
            } else null,
            isError = isError,
            enabled = enabled,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .then(if (secret) Modifier.excludeFromAutofill() else Modifier),
            textStyle = MaterialTheme.typography.bodyLarge.forInput(),
            shape = MaterialTheme.shapes.medium,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            // 主机 ID、主机名与用户名都区分大小写，不让输入法自动大写首字母。
            keyboardOptions = if (secret) SecretKeyboardOptions else KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                keyboardType = keyboardType,
                autoCorrectEnabled = false,
            ),
        )
    }
    if (secret) SecretTextInput(field) else field()
}

/** 主机名输入框行尾的“Tailscale”：打开 tailnet 设备选择；未连接时灰显，原因写在输入框下方。 */
@Composable
private fun SshTailnetPickButton(enabled: Boolean, onClick: () -> Unit) {
    InfinityPillButton(
        text = stringResource(Res.string.ssh_tailnet_pick_button),
        onClick = onClick,
        enabled = enabled,
        icon = Icons.Rounded.Hub,
        compact = true,
        modifier = Modifier.padding(end = InfinitySpacing.XSmall).testTag("ssh_editor_tailnet"),
    )
}

/** “终端会话”分区：全局空闲自动断开，只作用于用户自己的终端。 */
@Composable
internal fun SshTerminalIdleSection(
    policy: SshTerminalIdlePolicy,
    enabled: Boolean,
    onChange: (SshTerminalIdlePolicy) -> Unit,
    ordinal: Int? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val activeMenu = menuOpen && enabled
    val currentLabel = stringResource(policy.labelResource)
    InfinitySettingsSection(
        ordinal = ordinal,
        title = stringResource(Res.string.ssh_visual_terminal_section),
    ) {
        InfinitySettingsItem(
            icon = Icons.Rounded.TimerOff,
            title = stringResource(Res.string.ssh_idle_title),
            subtitle = stringResource(Res.string.ssh_idle_summary),
            onClick = { menuOpen = true },
            enabled = enabled,
            modifier = Modifier
                .infinityMenuHost(active = activeMenu)
                .semantics { stateDescription = currentLabel }
                .testTag("ssh_terminal_idle"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = currentLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = activeMenu,
                        onDismissRequest = { menuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        SshTerminalIdlePolicy.entries.forEach { option ->
                            InfinityMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(option.labelResource),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                onClick = { onChange(option); menuOpen = false },
                                selected = option == policy,
                            )
                        }
                    }
                }
            },
        )
    }
}

private val SshTerminalIdlePolicy.labelResource: StringResource
    get() = when (this) {
        SshTerminalIdlePolicy.OFF -> Res.string.ssh_idle_off
        SshTerminalIdlePolicy.MINUTES_30 -> Res.string.ssh_idle_30m
        SshTerminalIdlePolicy.HOURS_2 -> Res.string.ssh_idle_2h
    }

/** 主机编辑面板内的页面层级：表单为根，选钥与 Tailscale 为二级，生成/导入密钥为三级。 */
private enum class SshHostEditorPage(val depth: Int) {
    FORM(0),
    PICK_KEY(1),
    GENERATE_KEY(2),
    IMPORT_KEY(2),
    PICK_TAILNET(1);

    fun parent(): SshHostEditorPage = when (this) {
        FORM -> FORM
        PICK_KEY, PICK_TAILNET -> FORM
        GENERATE_KEY, IMPORT_KEY -> PICK_KEY
    }
}

/** SSH 主机页顶部进入钥匙串的 SSH 密钥列表。 */
@Composable
private fun SshKeysEntryRow(count: Int?, onClick: () -> Unit) {
    InfinitySettingsItem(
        icon = Icons.Rounded.VpnKey,
        title = stringResource(Res.string.ssh_keys_entry),
        subtitle = if (count != null) {
            if (count == 0) stringResource(Res.string.keychain_settings_entry_count_zero)
            else pluralStringResource(Res.plurals.keychain_settings_entry_count, count, count)
        } else null,
        onClick = onClick,
        showChevron = true,
        modifier = Modifier.testTag("ssh_keys_entry"),
    )
}
