package com.promenar.infinity.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.promenar.infinity.onboarding.OnboardingStateStore
import kotlinx.coroutines.launch

/** 引导页持有的恢复面板：[state] 为 null 表示面板关闭。 */
class OnboardingRestoreController(
    val state: OnboardingRestoreSheetState?,
    val actions: OnboardingRestoreSheetActions,
    val open: () -> Unit,
)

/**
 * 跨端恢复面板控制器：通过 [OnboardingRestoreBackend] 驱动本机 `.idbk`/`.iwb` 文件恢复、
 * WebDAV 远端恢复与桌面端局域网同步配对码恢复。
 */
@Composable
fun rememberSharedOnboardingRestore(
    store: OnboardingStateStore,
    backend: OnboardingRestoreBackend?,
    onRestoreCompleted: () -> Unit = {},
): OnboardingRestoreController {
    if (backend == null) {
        return remember {
            OnboardingRestoreController(
                state = null,
                actions = OnboardingRestoreSheetActions(),
                open = {},
            )
        }
    }
    val scope = rememberCoroutineScope()
    val latestOnCompleted by rememberUpdatedState(onRestoreCompleted)
    var open by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(OnboardingRestorePage.SOURCES) }
    var selected by remember { mutableStateOf<OnboardingRestorePackage?>(null) }
    var selectedLocalId by remember { mutableStateOf<String?>(null) }
    var inspecting by remember { mutableStateOf(false) }
    // 换页时把当前状态视为已读，避免上一份备份的错误留在新页面上；按引用比较，新的失败照常显示。
    var dismissedStatus by remember { mutableStateOf<OnboardingRestoreStatus?>(null) }

    val backendState by backend.state.collectAsState()

    LaunchedEffect(backendState.status) {
        if (backendState.status is OnboardingRestoreStatus.Completed) {
            open = false
            page = OnboardingRestorePage.SOURCES
            selected = null
            selectedLocalId = null
            dismissedStatus = null
            store.settleRestore(committed = true)
            latestOnCompleted()
        }
    }

    val goTo: (OnboardingRestorePage) -> Unit = { target ->
        dismissedStatus = backend.state.value.status
        page = target
    }

    val actions = OnboardingRestoreSheetActions(
        onPickFile = {
            if (!inspecting) {
                dismissedStatus = backend.state.value.status
                inspecting = true
                scope.launch {
                    val picked = try {
                        backend.pickLocalBackupFile()
                    } finally {
                        inspecting = false
                    }
                    if (picked == null) {
                        dismissedStatus = null
                    } else {
                        selectedLocalId = picked.id
                        selected = picked.packageInfo
                        goTo(OnboardingRestorePage.CONFIRM)
                    }
                }
            }
        },
        onOpenWebDav = { goTo(OnboardingRestorePage.WEBDAV) },
        onOpenLanSync = { goTo(OnboardingRestorePage.LAN_SYNC) },
        onListRemote = { url, user, password ->
            dismissedStatus = null
            backend.listRemoteBackups(url, user, password.takeIf(String::isNotEmpty)?.toCharArray())
        },
        onRevealWebDavPassword = { backend.revealWebDavPassword() },
        onSelectRemote = { remote ->
            if (backend.selectRemoteBackup(remote)) {
                selectedLocalId = null
                selected = OnboardingRestorePackage(
                    name = remote.fileName,
                    sizeBytes = remote.sizeBytes,
                    peek = BackupPackagePeek.Unknown,
                    modifiedAt = remote.lastModifiedEpochMillis.takeIf { it > 0 },
                    remote = remote,
                )
                goTo(OnboardingRestorePage.CONFIRM)
            }
        },
        onStartLanSync = { payload ->
            dismissedStatus = null
            backend.startLanSyncReceive(payload)
        },
        onConfirmLanSecurityCode = { code ->
            dismissedStatus = null
            backend.confirmLanSecurityCode(code)
        },
        onBackToSources = {
            selected = null
            selectedLocalId = null
            goTo(OnboardingRestorePage.SOURCES)
        },
        onRestore = { password ->
            val owned = password.takeIf(String::isNotEmpty)?.toCharArray()
            val localId = selectedLocalId
            dismissedStatus = null
            when {
                selected?.remote != null -> backend.restoreSelectedRemote(owned)
                localId != null -> backend.restoreLocalFile(localId, owned)
                else -> owned?.fill('\u0000')
            }
        },
        onCancelOperation = { backend.cancelOperation() },
        onRetryRestart = { backend.retryRestart() },
        onCancelRestore = { backend.cancelPendingRestore() },
        onDismiss = {
            open = false
            page = OnboardingRestorePage.SOURCES
            selected = null
            selectedLocalId = null
            dismissedStatus = null
            backend.onSheetClosed()
        },
    )

    val sheetState = if (open) {
        OnboardingRestoreSheetState(
            page = page,
            selected = selected,
            inspecting = inspecting,
            status = backendState.status.takeUnless { it === dismissedStatus } ?: OnboardingRestoreStatus.Idle,
            canExecute = backendState.canExecute && !inspecting,
            capabilities = backend.capabilities,
            webdavUrl = backendState.webdavUrl,
            webdavUser = backendState.webdavUser,
            hasWebDavPassword = backendState.hasWebDavPassword,
            remoteBackups = backendState.remoteBackups,
            remoteListed = backendState.remoteListed,
        )
    } else {
        null
    }

    return OnboardingRestoreController(
        state = sheetState,
        actions = actions,
        open = {
            page = OnboardingRestorePage.SOURCES
            dismissedStatus = backend.state.value.status
            open = true
        },
    )
}
