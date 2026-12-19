package com.promenar.infinity.ui.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.background.generation.GENERATION_NOTIFICATION_PERMISSION_ASKED
import com.promenar.infinity.background.generation.GENERATION_NOTIFICATION_PERMISSION_PREFS
import com.promenar.infinity.background.generation.NotificationPermissionPromptState
import com.promenar.infinity.background.generation.shouldExplainNotificationPermission
import com.promenar.infinity.background.schedule.canScheduleExact
import com.promenar.infinity.background.schedule.exactAlarmPermissionIntent
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.session.SessionRunModeCheck
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.repository.ITaskRepository
import com.promenar.infinity.ui.chat.runmode.RunModeBadge
import com.promenar.infinity.ui.chat.runmode.RunModeCheckpointSheet
import com.promenar.infinity.ui.chat.runmode.RunModeCheckpointStage
import com.promenar.infinity.ui.chat.runmode.RunModePickerSheet
import com.promenar.infinity.ui.chat.runmode.initialStage
import com.promenar.infinity.ui.chat.runmode.switchRunMode
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityPopoverAlign
import com.promenar.infinity.ui.common.InfinityPopoverSide
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.startup.StartupIssuesSheet
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import com.promenar.infinity.ui.workspace.removeBranchWorktree
import com.promenar.infinity.ui.workspace.worktreeBranchLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Chat 路由的显式依赖边界；测试可替换工厂和系统端口，无需全局可变注册表。 */
data class ChatRouteDependencies(
    val viewModelFactory: ViewModelProvider.Factory,
    val taskRepository: ITaskRepository,
    val copyToClipboard: (Context, String) -> Unit = ::copyTextToClipboard,
) {
    companion object {
        fun production(application: InfinityApplication): ChatRouteDependencies =
            ChatRouteDependencies(
                viewModelFactory = ChatViewModel.factory(application),
                taskRepository = application.taskRepository,
            )

        fun withGenerationCoordinator(
            application: InfinityApplication,
            generationCoordinator: GenerationCoordinator,
        ): ChatRouteDependencies = ChatRouteDependencies(
            viewModelFactory = ChatViewModel.factory(
                application = application,
                generationCoordinatorOverride = generationCoordinator,
            ),
            taskRepository = application.taskRepository,
        )
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Infinity Deck", text))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatRoute(
    sessionId: String,
    onNavigateBack: () -> Unit = {},
    onNavigateToSession: (String) -> Unit = {},
    dependencies: ChatRouteDependencies? = null,
    onOpenDefaultModels: () -> Unit = {},
    /** 打开知识图谱页并搜索给定实体（“本轮记忆”面板的“在图谱中查看”）。 */
    onOpenKnowledgeGraph: ((String) -> Unit)? = null,
    /** 打开子代理只读查看页。 */
    onOpenSubagent: ((sessionId: String, stepId: String, index: Int) -> Unit)? = null,
    /** 打开 Tailscale 设置（模型选择器的 Tailscale 灯、tailnet 失败提示的“Tailscale 设置”与“去登录”）。 */
    onOpenTailscaleSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val application = context.applicationContext as InfinityApplication
    val resolvedDependencies = remember(application, dependencies) {
        dependencies ?: ChatRouteDependencies.production(application)
    }
    val host = remember(application, context, resolvedDependencies) {
        ChatRouteHost(
            viewModelFactory = resolvedDependencies.viewModelFactory,
            taskRepository = resolvedDependencies.taskRepository,
            copyToClipboard = { text -> resolvedDependencies.copyToClipboard(context, text) },
            composerDocumentInbox = application.composerDocumentInbox,
            startupIssuesFlow = application.startupIssues,
            startupIssuesSheetSlot = { onDismiss, diagnosisAgentId, onOpenSession ->
                StartupIssuesSheet(
                    onDismiss = onDismiss,
                    diagnosisAgentId = diagnosisAgentId,
                    onOpenSession = onOpenSession,
                )
            },
            resolveSessionWorkspace = { id -> application.sessionWorkspaceResolver.resolve(id) },
            resolveSessionTerminalDir = { null },
            generationInteractions = application.generationInteractions,
            generationCoordinator = application.generationCoordinator,
            subagentApprovalBroker = application.subagentApprovalBroker,
            themePreferencesFlow = application.themePreferenceStore.state,
            providerManager = ProviderManager.getInstance(),
            rememberActiveLocalModel = { LocalSessionModelBridge.rememberActiveLocalModelInfo() },
            rememberVisibleLocalModels = { LocalSessionModelBridge.rememberVisibleLocalModels() },
            localRuntimeProviderDisplayName =
                LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID to LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
            readAloudBackend = { application.productionMediaRuntime.geminiAudioBackend },
            chatInspectorPreferenceStore = application.chatInspectorPreferenceStore,
            gitStatusCache = application.gitStatusCache,
            embeddingSetupHint = application.embeddingSetupHint,
            subagentRunStore = application.subagentRunStore,
            subagentControls = application.subagentControls,
            canvasStore = application.canvasStore,
            sessionArtifacts = application.sessionArtifacts,
            backgroundJobController = application.backgroundJobController,
            scheduledTaskController = application.scheduledTaskController,
            agentBrowserSessionIds = application.agentBrowser.sessionIds,
            agentBrowserState = { id -> application.agentBrowser.state(id) },
            observeSessionTitle = { id -> application.database.sessionDao().observeById(id).map { it?.title } },
            branchControls = application.branchControls,
            toolLiveOutputStore = application.toolLiveOutputStore,
            longTermMemoryRepository = application.longTermMemoryRepository,
            loadDeleteSessionSummary = { id ->
                application.privateWorkspaceSummary(id)?.let { summary ->
                    DeleteSessionFileSummary(summary.fileCount, summary.totalBytes)
                }
            },
            loadDeleteWorktreeBranch = worktreeBranchLoader(application),
            removeBranchWorktree = { id -> removeBranchWorktree(context, application.branchControls, id) },
            backgroundKeepAliveAvailable = DistributionCapabilities.backgroundKeepAliveAvailable,
            exactAlarmAvailable = DistributionCapabilities.exactAlarmAvailable,
            rememberExactAlarmState = { rememberAndroidExactAlarmState(application, context) },
            rememberRunModeState = { sid -> rememberAndroidChatRunModeState(application, sid) },
            rememberNotificationPermission = { vm -> rememberAndroidNotificationPermission(context, vm) },
            rememberImagePicker = { onPicked ->
                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.GetMultipleContents(),
                ) { uris -> onPicked(uris.map(Uri::toString)) }
                remember(launcher) { { launcher.launch("image/*") } }
            },
            rememberDocumentPicker = { onPicked ->
                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenMultipleDocuments(),
                ) { uris -> onPicked(uris) }
                remember(launcher) {
                    {
                        launcher.launch(arrayOf("*/*"))
                    }
                }
            },
        )
    }

    key(sessionId) {
        com.promenar.infinity.ui.common.LocalTouchQuickFind.current?.BindChat(sessionId, onNavigateToSession)
        val tools = remember(application, sessionId) {
            val reader = com.promenar.infinity.data.document.FullContextDocumentReader(application.contentResolver)
            TouchConversationTools(sessionId, application.fileManagerServices, host.sessionArtifacts) { uri ->
                reader.read(Uri.parse(uri))
            }
        }
        val exportSnapshot = rememberSnapshotExporter(sessionId, host)
        androidx.compose.runtime.CompositionLocalProvider(
            LocalConversationExtras provides tools, LocalExportSnapshot provides exportSnapshot,
        ) {
            SharedChatRoute(
                sessionId = sessionId,
                host = host,
                onNavigateBack = onNavigateBack,
                onNavigateToSession = onNavigateToSession,
                onOpenDefaultModels = onOpenDefaultModels,
                onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                onOpenSubagent = onOpenSubagent,
                onOpenTailscaleSettings = onOpenTailscaleSettings,
            )
        }
    }
}

@Composable
private fun rememberAndroidExactAlarmState(
    application: InfinityApplication,
    context: Context,
): ChatExactAlarmState {
    // 从系统授权页返回时在 IO 线程异步读取精确闹钟权限，避免进入会话首帧同步执行双次系统 Binder IPC。
    val scope = rememberCoroutineScope()
    val exactAlarmAvailable = DistributionCapabilities.exactAlarmAvailable
    var exactAlarmGranted by remember(exactAlarmAvailable) {
        mutableStateOf(if (exactAlarmAvailable) ChatExactAlarmCache.initial() else false)
    }
    LifecycleResumeEffect(exactAlarmAvailable) {
        val refreshJob = if (exactAlarmAvailable) {
            scope.launch {
                val granted = withContext(Dispatchers.IO) {
                    canScheduleExact(application)
                }
                ChatExactAlarmCache.update(granted)
                exactAlarmGranted = granted
            }
        } else {
            null
        }
        onPauseOrDispose {
            refreshJob?.cancel()
        }
    }
    val onGrant = remember(context, exactAlarmGranted) {
        if (exactAlarmGranted) {
            null
        } else {
            exactAlarmPermissionIntent(context)?.let { intent ->
                {
                    runCatching { context.startActivity(intent) }
                    Unit
                }
            }
        }
    }
    return ChatExactAlarmState(granted = exactAlarmGranted, onGrant = onGrant)
}

@Composable
private fun rememberAndroidChatRunModeState(
    application: InfinityApplication,
    sessionId: String,
): ChatRunModeState {
    // 运行模式：进入会话做一次检查（旧会话在 Linux 可用时首次固定为 Linux），不可用或未选择时弹出检查点；
    // 之后只观察，不在环境变化时自动弹出或改变模式。
    val linuxSupported = DistributionCapabilities.linuxRuntimeAvailable
    val runModeStatus by remember(sessionId) { application.sessionRunModes.observe(sessionId) }
        .collectAsStateWithLifecycle(initialValue = null)
    var runModeCheckpoint by remember(sessionId) { mutableStateOf<RunModeCheckpointStage?>(null) }
    var showRunModePicker by remember(sessionId) { mutableStateOf(false) }
    val runModeScope = rememberCoroutineScope()
    LaunchedEffect(sessionId) {
        val check = runCatching {
            withContext(Dispatchers.IO) { application.sessionRunModes.check(sessionId) }
        }.getOrNull()
        runModeCheckpoint = check?.let { initialStage(it) }
    }
    val runModeBadge = remember(runModeStatus, linuxSupported) {
        runModeStatus?.takeIf { linuxSupported }?.let { status ->
            RunModeBadge(
                status.mode,
                unavailable = status.check is SessionRunModeCheck.EnvironmentUnavailable,
            )
        }
    }
    val runModeSwitchFailed = stringResource(R.string.run_mode_switch_failed)
    return ChatRunModeState(
        badge = runModeBadge,
        currentMode = runModeStatus?.mode,
        blocksMotion = showRunModePicker || runModeCheckpoint != null,
        onOpen = {
            val check = runModeStatus?.check
            val pending = check?.let { initialStage(it) }
            if (pending != null) runModeCheckpoint = pending else showRunModePicker = true
        },
        overlays = { workspaceId, popoverAnchors, showError ->
            RunModePickerSheet(
                show = showRunModePicker,
                selected = runModeStatus?.mode,
                linuxSupported = linuxSupported,
                onDismiss = { showRunModePicker = false },
                popover = InfinityPopoverSpec(
                    popoverAnchors.runMode,
                    InfinityPopoverSide.Below,
                    InfinityPopoverAlign.Auto,
                    RunModePopoverWidth,
                ),
                onSelect = { mode ->
                    runModeScope.launch {
                        try {
                            runModeCheckpoint = switchRunMode(application, sessionId, mode)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            showError(runModeSwitchFailed)
                        }
                    }
                },
            )
            val activeCheckpoint = runModeCheckpoint
            if (activeCheckpoint != null) {
                RunModeCheckpointSheet(
                    application = application,
                    sessionId = sessionId,
                    initial = activeCheckpoint,
                    workspaceId = workspaceId,
                    onDismiss = { runModeCheckpoint = null },
                )
            }
        },
    )
}

@Composable
private fun rememberAndroidNotificationPermission(
    context: Context,
    chatViewModel: ChatViewModel,
): ChatNotificationPermissionController {
    var permissionExplanationTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionInFlightTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingNotificationPermission = permissionExplanationTaskId?.let(::NotificationPermissionRequest)
    val permissionPrefs = remember(context) {
        context.getSharedPreferences(GENERATION_NOTIFICATION_PERMISSION_PREFS, 0)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionPrefs.edit().putBoolean(GENERATION_NOTIFICATION_PERMISSION_ASKED, true).apply()
        notificationPermissionResultTaskId(
            inFlightTaskId = permissionInFlightTaskId,
            explanationTaskId = permissionExplanationTaskId,
        )?.let { chatViewModel.onNotificationPermissionResult(it, granted) }
        permissionInFlightTaskId = null
        permissionExplanationTaskId = null
    }

    LaunchedEffect(chatViewModel) {
        chatViewModel.notificationPermissionRequests.collect { request ->
            if (request == null) {
                permissionExplanationTaskId = null
                return@collect
            }
            val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            val shouldExplain = shouldExplainNotificationPermission(
                NotificationPermissionPromptState(
                    sdkInt = Build.VERSION.SDK_INT,
                    granted = granted,
                    alreadyAsked = permissionPrefs.getBoolean(
                        GENERATION_NOTIFICATION_PERMISSION_ASKED,
                        false,
                    ),
                ),
            )
            when (notificationPermissionDisposition(
                requestTaskId = request.taskId,
                granted = granted,
                shouldExplain = shouldExplain,
                inFlightTaskId = permissionInFlightTaskId,
            )) {
                NotificationPermissionDisposition.GRANTED ->
                    chatViewModel.onNotificationPermissionResult(request.taskId, true)
                NotificationPermissionDisposition.SHOW_EXPLANATION ->
                    permissionExplanationTaskId = request.taskId
                NotificationPermissionDisposition.WAIT_FOR_SYSTEM_RESULT -> Unit
                NotificationPermissionDisposition.REJECTED ->
                    chatViewModel.onNotificationPermissionResult(request.taskId, false)
            }
        }
    }

    return ChatNotificationPermissionController(
        hasPendingRequest = permissionExplanationTaskId != null,
        hasInFlightRequest = permissionInFlightTaskId != null,
        dialog = { visible ->
            val request = pendingNotificationPermission
            if (visible && request != null) {
                InfinityConfirmDialog(
                    modifier = Modifier.testTag(UiTags.NOTIFICATION_PERMISSION_DIALOG),
                    onDismissRequest = {
                        permissionPrefs.edit().putBoolean(GENERATION_NOTIFICATION_PERMISSION_ASKED, true).apply()
                        chatViewModel.onNotificationPermissionResult(request.taskId, false)
                        permissionExplanationTaskId = null
                    },
                    title = stringResource(R.string.generation_notification_permission_title),
                    message = stringResource(R.string.generation_notification_permission_explanation),
                    confirmText = stringResource(R.string.generation_notification_permission_continue),
                    cancelText = stringResource(R.string.common_btn_cancel),
                    onConfirm = {
                        permissionPrefs.edit().putBoolean(GENERATION_NOTIFICATION_PERMISSION_ASKED, true).apply()
                        permissionInFlightTaskId = request.taskId
                        permissionExplanationTaskId = null
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onCancel = {
                        permissionPrefs.edit().putBoolean(GENERATION_NOTIFICATION_PERMISSION_ASKED, true).apply()
                        chatViewModel.onNotificationPermissionResult(request.taskId, false)
                        permissionExplanationTaskId = null
                    },
                    confirmButtonModifier = Modifier.testTag(UiTags.NOTIFICATION_PERMISSION_CONTINUE),
                    cancelButtonModifier = Modifier.testTag(UiTags.NOTIFICATION_PERMISSION_FOREGROUND_ONLY),
                )
            }
        },
    )
}

/** 兼容现有调用；新导航使用 [ChatRoute]。 */
@Composable
fun ChatScreen(sessionId: String, onNavigateBack: () -> Unit = {}) =
    ChatRoute(sessionId, onNavigateBack)

/** 整个会话共用一个系统保存入口，避免懒列表回收卡片后丢失回调。 */
@Composable
private fun rememberSnapshotExporter(sessionId: String, host: ChatRouteHost): (ArtifactExport) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notice = com.promenar.infinity.ui.common.LocalInfinityNoticeController.current
    val failed = inspectorWords("无法保存此版本", "Could not save this version")
    val saved = inspectorWords("已保存此版本", "Version saved")
    var pending by rememberSaveable(sessionId) { mutableStateOf<android.os.Bundle?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val copy = pending
        pending = null
        val target = result.data?.data
        if (copy != null && result.resultCode == android.app.Activity.RESULT_OK && target?.scheme == "content") {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val id = checkNotNull(copy.getString("id"))
                        val version = copy.getInt("version")
                        check(copy.getString("session") == sessionId && version > 0)
                        // 先确认快照仍是选中的那一版，且已成功打开，再打开目标写入。
                        val input = if (copy.getBoolean("page")) {
                            val snapshot = checkNotNull(host.canvasStore.readPreviewHtml(sessionId, id, version))
                            check(snapshot.version == version)
                            snapshot.html.byteInputStream()
                        } else {
                            val snapshot = checkNotNull(host.sessionArtifacts.readFile(sessionId, id, version))
                            check(snapshot.version == version)
                            snapshot.file.inputStream()
                        }
                        input.use { source ->
                            checkNotNull(context.contentResolver.openOutputStream(target, "wt")).use { source.copyTo(it) }
                        }
                    }
                    notice?.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.SUCCESS, saved)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    notice?.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.ERROR, failed)
                }
            }
        }
    }
    return { data ->
        if (pending == null) {
            pending = android.os.Bundle().apply {
                putString("session", sessionId)
                putString("id", data.id)
                putInt("version", data.version)
                putBoolean("page", data.isPage)
            }
            try {
                launcher.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type = data.mime
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(Intent.EXTRA_TITLE, data.name.substringAfterLast('/').substringAfterLast('\\'))
                })
            } catch (_: android.content.ActivityNotFoundException) {
                pending = null
                notice?.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.ERROR, failed)
            }
        }
    }
}
