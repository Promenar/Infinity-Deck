package com.promenar.infinity.desktop.shell

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.backupFailureReason
import com.promenar.infinity.data.remote.webdav.RemoteBackup
import com.promenar.infinity.data.remote.webdav.WebDavConfig
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.WebDavAuthRecordCodec
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.onboarding.OnboardingLanguageSelectionCoordinator
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.isSuccessfulOnboardingAssistant
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.recording.RecordingDesktopSetupEntry
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.settings.BackupViewModel
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import com.promenar.infinity.ui.welcome.OnboardingLocalBackupSelection
import com.promenar.infinity.ui.welcome.OnboardingRemoteBackupItem
import com.promenar.infinity.ui.welcome.OnboardingRestoreBackend
import com.promenar.infinity.ui.welcome.OnboardingRestoreBackendState
import com.promenar.infinity.ui.welcome.OnboardingRestoreCapabilities
import com.promenar.infinity.ui.welcome.OnboardingRestoreErrorKind
import com.promenar.infinity.ui.welcome.OnboardingRestorePackage
import com.promenar.infinity.ui.welcome.OnboardingRestoreStatus
import com.promenar.infinity.ui.welcome.SharedOnboardingRoute
import com.promenar.infinity.ui.welcome.peekBackupPackage
import java.io.File
import java.net.URI
import java.security.GeneralSecurityException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 桌面端首次冷启动初始化向导宿主：
 * 100% 复用跨端 [SharedOnboardingRoute]（完整提供商配置、连接测试、模型选择、创建智能体、
 * 本地 `.idbk`/`.iwb` 与 WebDAV 恢复、局域网配对码同步恢复及轻盈文字「跳过」入口），
 * 并在首次对话完成后承接 [RecordingDesktopSetupEntry]。
 */
@Composable
fun DesktopOnboardingHost(
    graph: DesktopAppGraph,
    onOpenFirstChat: (sessionId: String) -> Unit,
    onCompleteToMain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = graph.onboardingStateStore
    val onboarding by store.state.collectAsState()
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current

    val providerViewModel: ProviderSettingsViewModel = viewModel(
        key = "desktop-onboarding-providers-${graph.paths.dataDir.path}",
        factory = remember(graph) {
            viewModelFactory { initializer { graph.platformServices.providerSettingsViewModel() } }
        },
    )
    val languageSelection = remember(graph, store) {
        OnboardingLanguageSelectionCoordinator(
            stateStore = store,
            currentLanguage = { graph.platformServices.localeStore.read() },
            persistLanguage = { code -> graph.platformServices.localeStore.persist(code) },
            applyLanguage = { code -> graph.platformServices.localeStore.apply(code, graph.platformServices.localeController) },
        )
    }
    val restoreBackend = remember(graph, uiActions) {
        DesktopOnboardingRestoreBackend(graph = graph, uiActions = uiActions)
    }
    DisposableEffect(restoreBackend) {
        onDispose { restoreBackend.close() }
    }

    if (onboarding.step == OnboardingStep.RECORDING_SETUP) {
        RecordingDesktopSetupEntry(
            runtime = graph.recordingRuntime,
            onFinish = {
                if (store.completeRecordingSetup() || store.state.value.step == OnboardingStep.COMPLETED) {
                    onCompleteToMain()
                }
            },
            firstRun = true,
        )
        return
    }

    SharedOnboardingRoute(
        store = store,
        languageSelection = languageSelection,
        providerManager = graph.providerManager,
        providerSettingsViewModel = providerViewModel,
        agentRepository = graph.agentRepository,
        sessionRepository = graph.sessionRepository,
        chatStore = graph.wave2S2.store,
        onOpenFirstChat = onOpenFirstChat,
        onCompleteToMain = onCompleteToMain,
        modifier = modifier,
        restoreBackend = restoreBackend,
        onRestoreCompleted = {
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, "数据已从备份恢复完成", source = InfinityNoticeSource.BACKUP)
            onCompleteToMain()
        },
        localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
        builtInProxyRunning = false,
        linuxSummary = null,
        linuxSlot = null,
        linuxSheetSlot = null,
    )
}

/**
 * 观察首次对话完成信号：当用户从冷启动向导进入首次会话并收到首条成功助手回复时，
 * 自动推进 [OnboardingStep.FIRST_CHAT] 检查点，与 Android `NavGraphAndroid` 保持一致。
 */
@Composable
fun DesktopFirstChatOnboardingEffect(graph: DesktopAppGraph) {
    val store = graph.onboardingStateStore
    val onboarding by store.state.collectAsState()
    LaunchedEffect(store, onboarding.step) {
        if (onboarding.step == OnboardingStep.FIRST_CHAT) {
            graph.wave2S2.store.state.collect { chatState ->
                chatState.sessions.firstOrNull { session ->
                    session.id.isNotBlank() && session.messages.any(::isSuccessfulOnboardingAssistant)
                }?.let { session ->
                    store.recordFirstChatResult(session.id, assistantSucceeded = true)
                }
            }
        }
    }
}

private class DesktopOnboardingRestoreBackend(
    private val graph: DesktopAppGraph,
    private val uiActions: PlatformUiActions,
) : OnboardingRestoreBackend, AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = graph.preferences.open(BackupViewModel.PREFS_NAME)
    private val localSelections = ConcurrentHashMap<String, File>()
    private val remoteBackupsById = ConcurrentHashMap<String, RemoteBackup>()
    @Volatile private var selectedRemoteId: String? = null
    @Volatile private var activeWebDavConfig: WebDavConfig? = null
    @Volatile private var activeJob: Job? = null
    @Volatile private var lanObserveJob: Job? = null
    @Volatile private var restartWatchJob: Job? = null

    override val capabilities: OnboardingRestoreCapabilities = OnboardingRestoreCapabilities(
        supportsLocalFile = true,
        supportsWebDav = true,
        supportsLanSync = true,
        localFileHintOverride = ".idbk / .iwb",
    )

    private val _state = MutableStateFlow(loadInitialState())
    override val state: StateFlow<OnboardingRestoreBackendState> = _state.asStateFlow()

    override suspend fun pickLocalBackupFile(): OnboardingLocalBackupSelection? = withContext(Dispatchers.IO) {
        val picked = try {
            uiActions.pickFiles(mimeTypes = listOf("*/*"), allowMultiple = false).firstOrNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.DOCUMENT_OPEN_FAILED)) }
            return@withContext null
        } ?: return@withContext null

        val file = resolveFile(picked.pathOrUri)
        if (file == null || !file.isFile) {
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.DOCUMENT_OPEN_FAILED)) }
            return@withContext null
        }
        val peek = runCatching { file.inputStream().use { peekBackupPackage(it) } }
            .getOrDefault(com.promenar.infinity.ui.welcome.BackupPackagePeek.Unknown)
        val id = UUID.randomUUID().toString()
        localSelections[id] = file
        _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
        OnboardingLocalBackupSelection(
            id = id,
            packageInfo = OnboardingRestorePackage(
                name = file.name,
                sizeBytes = file.length(),
                peek = peek,
                modifiedAt = file.lastModified().takeIf { it > 0L },
            ),
        )
    }

    override fun restoreLocalFile(selectionId: String, password: CharArray?) {
        val file = localSelections[selectionId]
        if (file == null || !file.isFile) {
            password?.fill('\u0000')
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.STALE_SELECTION)) }
            return
        }
        activeJob?.cancel()
        val copiedPassword = password?.copyOf()
        password?.fill('\u0000')
        activeJob = scope.launch {
            val opId = UUID.randomUUID().toString()
            _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = true)) }
            try {
                val metadata = file.inputStream().use { input ->
                    graph.backupRepository.stageLocalRestore(opId, input, copiedPassword)
                }
                graph.onboardingStateStore.recordRestoreStaged(metadata.txId)
                graph.backupRepository.authorizePendingRestore(opId)
                _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = false)) }
                graph.wave4SysSync.applyPendingRestore()
                graph.onboardingStateStore.settleRestore(committed = true)
                _state.update { it.copy(status = OnboardingRestoreStatus.Completed) }
            } catch (cancelled: CancellationException) {
                runCatching { graph.backupRepository.discardPendingRestore(opId) }
                graph.onboardingStateStore.clearRestoreStaged()
                _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
                throw cancelled
            } catch (error: Throwable) {
                runCatching { graph.backupRepository.discardPendingRestore(opId) }
                graph.onboardingStateStore.clearRestoreStaged()
                _state.update {
                    it.copy(status = OnboardingRestoreStatus.Error(mapBackupError(error), error.message))
                }
            } finally {
                copiedPassword?.fill('\u0000')
            }
        }
    }

    override fun listRemoteBackups(url: String, user: String, password: CharArray?) {
        val trimmedUrl = url.trim()
        val trimmedUser = user.trim()
        val copiedPassword = password?.copyOf()
        password?.fill('\u0000')
        activeJob?.cancel()
        activeJob = scope.launch {
            _state.update { it.copy(status = OnboardingRestoreStatus.ListingRemote) }
            try {
                val effectivePassword = copiedPassword?.concatToString()?.takeIf { it.isNotEmpty() }
                    ?: readStoredWebDavPassword()
                    ?: ""
                if (trimmedUrl.isBlank()) {
                    _state.update {
                        it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.CONFIGURATION_MISSING))
                    }
                    return@launch
                }
                val config = WebDavConfig(baseUrl = trimmedUrl, username = trimmedUser, password = effectivePassword)
                val listed = graph.backupRepository.listRemote(config)
                saveWebDavConfig(trimmedUrl, trimmedUser, effectivePassword)
                activeWebDavConfig = config
                remoteBackupsById.clear()
                val items = listed.map { remote ->
                    remoteBackupsById[remote.fileName] = remote
                    OnboardingRemoteBackupItem(
                        fileName = remote.fileName,
                        sizeBytes = remote.sizeBytes,
                        lastModifiedEpochMillis = remote.lastModifiedEpochMillis,
                        id = remote.fileName,
                    )
                }
                _state.update {
                    it.copy(
                        webdavUrl = trimmedUrl,
                        webdavUser = trimmedUser,
                        hasWebDavPassword = effectivePassword.isNotEmpty(),
                        remoteBackups = items,
                        remoteListed = true,
                        status = OnboardingRestoreStatus.RemoteListed(items.size),
                    )
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.REMOTE_LIST_FAILED, error.message))
                }
            } finally {
                copiedPassword?.fill('\u0000')
            }
        }
    }

    override suspend fun revealWebDavPassword(): CharArray? = withContext(Dispatchers.IO) {
        readStoredWebDavPassword()?.toCharArray()
    }

    override fun selectRemoteBackup(remote: OnboardingRemoteBackupItem): Boolean {
        if (!remoteBackupsById.containsKey(remote.id)) return false
        selectedRemoteId = remote.id
        return true
    }

    override fun restoreSelectedRemote(password: CharArray?) {
        val remote = selectedRemoteId?.let(remoteBackupsById::get)
        val config = activeWebDavConfig
        val copiedPassword = password?.copyOf()
        password?.fill('\u0000')
        if (remote == null || config == null) {
            copiedPassword?.fill('\u0000')
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.STALE_SELECTION)) }
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            val opId = UUID.randomUUID().toString()
            _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = true)) }
            try {
                val metadata = graph.backupRepository.stageRemoteRestore(opId, config, remote, copiedPassword)
                graph.onboardingStateStore.recordRestoreStaged(metadata.txId)
                graph.backupRepository.authorizePendingRestore(opId)
                _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = false)) }
                graph.wave4SysSync.applyPendingRestore()
                graph.onboardingStateStore.settleRestore(committed = true)
                _state.update { it.copy(status = OnboardingRestoreStatus.Completed) }
            } catch (cancelled: CancellationException) {
                runCatching { graph.backupRepository.discardPendingRestore(opId) }
                graph.onboardingStateStore.clearRestoreStaged()
                _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
                throw cancelled
            } catch (error: Throwable) {
                runCatching { graph.backupRepository.discardPendingRestore(opId) }
                graph.onboardingStateStore.clearRestoreStaged()
                _state.update {
                    it.copy(status = OnboardingRestoreStatus.Error(mapBackupError(error), error.message))
                }
            } finally {
                copiedPassword?.fill('\u0000')
            }
        }
    }

    override fun startLanSyncReceive(pairingPayload: String) {
        val payload = pairingPayload.trim()
        if (payload.isEmpty()) {
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.LAN_SYNC_FAILED)) }
            return
        }
        lanObserveJob?.cancel()
        val controller = graph.syncSessionController
        if (!controller.startReceiver(payload)) {
            _state.update { it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.LAN_SYNC_FAILED)) }
            return
        }
        lanObserveJob = scope.launch {
            controller.state.collect { snapshot ->
                when (val session = snapshot.session) {
                    SyncSessionState.Preparing, SyncSessionState.Connecting -> {
                        _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = true)) }
                    }
                    is SyncSessionState.Pairing -> {
                        _state.update {
                            it.copy(
                                status = OnboardingRestoreStatus.AwaitingLanSecurityCode(
                                    expectedCodeHint = session.confirmation.securityCode,
                                    detailMessage = session.confirmation.senderName,
                                ),
                            )
                        }
                    }
                    is SyncSessionState.Transfer -> {
                        val fraction = if (session.progress.totalBytes > 0L) {
                            (session.progress.confirmedBytes.toFloat() / session.progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else null
                        _state.update {
                            it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = true, progressFraction = fraction))
                        }
                    }
                    is SyncSessionState.Validating -> {
                        _state.update { it.copy(status = OnboardingRestoreStatus.Restoring(cancellable = false, progressFraction = 1f)) }
                    }
                    SyncSessionState.ReadyToRestart -> {
                        _state.update { it.copy(status = OnboardingRestoreStatus.Restarting) }
                        scheduleRestartWatchdog()
                    }
                    SyncSessionState.Completed -> {
                        restartWatchJob?.cancel()
                        restartWatchJob = null
                        graph.onboardingStateStore.settleRestore(committed = true)
                        _state.update { it.copy(status = OnboardingRestoreStatus.Completed) }
                    }
                    SyncSessionState.Cancelled -> {
                        restartWatchJob?.cancel()
                        restartWatchJob = null
                        _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
                    }
                    is SyncSessionState.Failed -> {
                        restartWatchJob?.cancel()
                        restartWatchJob = null
                        _state.update {
                            it.copy(status = OnboardingRestoreStatus.Error(OnboardingRestoreErrorKind.LAN_SYNC_FAILED, session.message))
                        }
                    }
                    SyncSessionState.Idle, is SyncSessionState.QrReady -> Unit
                }
            }
        }
    }

    override fun confirmLanSecurityCode(code: String) {
        val current = graph.syncSessionController.state.value.session
        if (current is SyncSessionState.Pairing) {
            val expected = current.confirmation.securityCode.filter(Char::isDigit)
            val entered = code.filter(Char::isDigit)
            if (entered.isNotEmpty() && entered != expected) {
                _state.update {
                    it.copy(
                        status = OnboardingRestoreStatus.Error(
                            OnboardingRestoreErrorKind.LAN_SYNC_FAILED,
                            "安全码不匹配，请核对发送端屏幕上的 6 位数字",
                        ),
                    )
                }
                return
            }
            graph.syncSessionController.confirmReceive()
        }
    }

    override fun retryRestart() {
        restartWatchJob?.cancel()
        restartWatchJob = null
        val accepted = graph.syncSessionController.requestPendingRestart()
        if (!accepted) {
            _state.update {
                it.copy(status = OnboardingRestoreStatus.Blocked(OnboardingRestoreErrorKind.RESTART_FAILED))
            }
            return
        }
        _state.update { it.copy(status = OnboardingRestoreStatus.Restarting) }
        scheduleRestartWatchdog()
    }

    override fun cancelPendingRestore() {
        restartWatchJob?.cancel()
        restartWatchJob = null
        lanObserveJob?.cancel()
        lanObserveJob = null
        graph.syncSessionController.dismissResult()
        graph.onboardingStateStore.clearRestoreStaged()
        _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
    }

    override fun cancelOperation() {
        activeJob?.cancel()
        activeJob = null
        lanObserveJob?.cancel()
        lanObserveJob = null
        restartWatchJob?.cancel()
        restartWatchJob = null
        graph.syncSessionController.cancel()
        _state.update { it.copy(status = OnboardingRestoreStatus.Idle) }
    }

    private fun scheduleRestartWatchdog() {
        restartWatchJob?.cancel()
        restartWatchJob = scope.launch {
            delay(RESTART_WATCHDOG_TIMEOUT_MS)
            if (graph.syncSessionController.state.value.session == SyncSessionState.ReadyToRestart) {
                _state.update {
                    it.copy(status = OnboardingRestoreStatus.Blocked(OnboardingRestoreErrorKind.RESTART_FAILED))
                }
            }
        }
    }

    private companion object {
        const val RESTART_WATCHDOG_TIMEOUT_MS = 12_000L
    }

    override fun onSheetClosed() {
        cancelOperation()
        localSelections.clear()
    }

    override fun close() {
        scope.cancel()
    }

    private fun loadInitialState(): OnboardingRestoreBackendState {
        val url = prefs.getString("webdav_url", "").orEmpty()
        val user = prefs.getString("webdav_user", "").orEmpty()
        val hasPassword = runCatching { !readStoredWebDavPassword().isNullOrEmpty() }.getOrDefault(false)
        return OnboardingRestoreBackendState(
            webdavUrl = url,
            webdavUser = user,
            hasWebDavPassword = hasPassword,
        )
    }

    private fun readStoredWebDavPassword(): String? {
        val recordBytes = graph.secretStore.get(SecretCatalog.webDavAuthRecord)
        if (recordBytes != null) {
            val decoded = try {
                runCatching {
                    WebDavAuthRecordCodec.decode(recordBytes).use { record ->
                        record.passwordBytes.decodeToString().takeIf { it.isNotEmpty() }
                    }
                }.getOrNull()
            } finally {
                recordBytes.fill(0)
            }
            if (!decoded.isNullOrEmpty()) return decoded
        }
        val legacyBytes = graph.secretStore.get(SecretCatalog.webDavPassword) ?: return null
        return try {
            legacyBytes.decodeToString().takeIf { it.isNotEmpty() }
        } finally {
            legacyBytes.fill(0)
        }
    }

    private fun saveWebDavConfig(url: String, user: String, password: String) {
        prefs.edit()
            .putString("webdav_url", url)
            .putString("webdav_user", user)
            .apply()
        if (password.isNotEmpty()) {
            val chars = password.toCharArray()
            val encoded = try {
                WebDavAuthRecordCodec.encode(url, user, chars)
            } finally {
                chars.fill('\u0000')
            }
            try {
                graph.secretStore.put(SecretCatalog.webDavAuthRecord, encoded)
            } finally {
                encoded.fill(0)
            }
        }
    }

    private fun mapBackupError(error: Throwable): OnboardingRestoreErrorKind {
        when (error.backupFailureReason()) {
            BackupFailureReason.CAPACITY_EXCEEDED -> return OnboardingRestoreErrorKind.CAPACITY_EXCEEDED
            BackupFailureReason.WORKSPACE_FILE_MISMATCH -> return OnboardingRestoreErrorKind.WORKSPACE_FILE_MISMATCH
            BackupFailureReason.SKILL_CONTENT_UNSUPPORTED -> return OnboardingRestoreErrorKind.SKILL_CONTENT_UNSUPPORTED
            null -> Unit
        }
        if (error is GeneralSecurityException) return OnboardingRestoreErrorKind.PASSWORD_MISMATCH
        val msg = error.message.orEmpty()
        return when {
            msg.contains("密码", ignoreCase = true) && msg.contains("需要", ignoreCase = true) ->
                OnboardingRestoreErrorKind.PASSWORD_REQUIRED
            msg.contains("密码", ignoreCase = true) -> OnboardingRestoreErrorKind.PASSWORD_MISMATCH
            else -> OnboardingRestoreErrorKind.RESTORE_FAILED
        }
    }

    private fun resolveFile(pathOrUri: String): File? {
        val trimmed = pathOrUri.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("file:", ignoreCase = true)) {
            return runCatching {
                val uri = URI(trimmed)
                if (!uri.isOpaque && uri.scheme.equals("file", ignoreCase = true)) File(uri) else null
            }.getOrNull()
        }
        return runCatching { File(trimmed) }.getOrNull()
    }
}
