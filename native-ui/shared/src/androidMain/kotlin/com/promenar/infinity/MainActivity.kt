package com.promenar.infinity

import com.promenar.infinity.ui.common.appNoticeHistory
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.workspace.keptFileNotices
import com.promenar.infinity.ui.document.external.ExternalDocumentNotice
import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import com.promenar.infinity.ui.common.AmbientLightField
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.LocalAmbientLightField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.backdropSource
import com.promenar.infinity.ui.common.motion.LocalOpaqueOcclusionRegistry
import com.promenar.infinity.ui.common.motion.OpaqueOcclusionRegistry
import androidx.compose.ui.input.key.onKeyEvent
import com.promenar.infinity.ui.common.isPlainEscapeDown
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.InfinityNavGraph
import com.promenar.infinity.navigation.AppIntentRouter
import com.promenar.infinity.navigation.initialOnboardingDestination
import com.promenar.infinity.onboarding.OnboardingState
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.chat.ChatRoute
import com.promenar.infinity.ui.chat.ChatRouteDependencies
import com.promenar.infinity.share.core.AndroidShareIndexScheduler
import com.promenar.infinity.share.core.DurableShareInbox
import com.promenar.infinity.share.core.ShareImportTargetProvider
import com.promenar.infinity.share.core.SharedFileImporter
import com.promenar.infinity.share.ui.ShareImportSheet
import com.promenar.infinity.share.ui.ShareImportViewModel
import com.promenar.infinity.share.ui.ShareImportPickerActions
import com.promenar.infinity.share.ui.ShareImportTargetSource
import com.promenar.infinity.share.core.ShareImportOptions
import com.promenar.infinity.share.ui.SharePendingBanner
import com.promenar.infinity.ui.startup.StartupGate
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.util.LocaleHelper
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.share.ui.ShareImportUiState
import com.promenar.infinity.data.document.external.ownsContentUri
import com.promenar.infinity.ui.canvas.CanvasThumbnailController
import com.promenar.infinity.ui.canvas.CanvasThumbnailOffscreenHost
import com.promenar.infinity.ui.canvas.CanvasWebViewSupport
import com.promenar.infinity.ui.canvas.LocalCanvasThumbnailController
import com.promenar.infinity.ui.document.external.message
import com.promenar.infinity.ui.renderer.RichContentWebViewPool

internal fun allowOnboardingEmptyModelsOverride(
    isDebugBuild: Boolean,
    requestedByIntent: Boolean,
): Boolean = isDebugBuild && requestedByIntent

internal fun debugChatSessionId(
    isDebugBuild: Boolean,
    requestedSessionId: String?,
): String? = requestedSessionId
    ?.trim()
    ?.takeIf { isDebugBuild && it.isNotEmpty() }

open class MainActivity : ComponentActivity() {
    private val noticeController = InfinityNoticeController(appNoticeHistory)

    /** 供真实 Activity E2E 以子类覆写依赖，生产默认不暴露全局可变测试注册表。 */
    protected open fun provideChatRouteDependencies(
        application: InfinityApplication,
    ): ChatRouteDependencies = application.createChatRouteDependencies()

    private val appIntentRouter: AppIntentRouter
        get() = (application as InfinityApplication).appIntentRouter
    private val onboardingStore by lazy { (application as InfinityApplication).onboardingStateStore }
    private val canvasThumbnailControllerLazy = lazy(LazyThreadSafetyMode.NONE) {
        CanvasThumbnailController(applicationContext)
    }
    private val durableShareInbox by lazy { DurableShareInbox.get(noBackupFilesDir) }
    private val shareIntentViewModel by viewModels<ShareIntentViewModel> {
        ShareIntentViewModel.factory(durableShareInbox, applicationContext.contentResolver)
    }
    private val shareIntentQueue: ShareIntentQueue get() = shareIntentViewModel.queue
    /** 最近一次窗口用户交互单调时间戳，供手机端 OLED 待机屏保零侵入计时。 */
    private val lastUserInteractionElapsedMs = kotlinx.coroutines.flow.MutableStateFlow(SystemClock.elapsedRealtime())
    /** 设置页「立即预览」待机屏保请求递增序号。 */
    private val screensaverPreviewRequestSeq = kotlinx.coroutines.flow.MutableStateFlow(0L)
    @Volatile private var currentSessionId: String? = null
    /** 当前路由上的聊天会话；它的子代理审批在会话流内显示，全局弹窗跳过。 */
    private var visibleChatSessionId by androidx.compose.runtime.mutableStateOf<String?>(null)
    @Volatile private var currentShareSubmissionId: Long? = null
    private val shareTargetProvider by lazy {
        val app = application as InfinityApplication
        ShareImportTargetProvider(
            app.database.sessionDao(),
            app.workspaceRepository,
            ensureKnowledgeRoot = app.globalKnowledgeWorkspaceProvisioner::ensureRoot,
            linuxRuntime = app.linux.runtime,
        )
    }
    private val sharedFileImporter by lazy {
        val app = application as InfinityApplication
        SharedFileImporter(
            source = durableShareInbox.contentSource(),
            workspace = app.workspaceRepository,
            indexScheduler = AndroidShareIndexScheduler(app),
            linuxFiles = app.linux.files,
            linuxReady = { app.linux.runtime.state.value is com.promenar.infinity.domain.linux.LinuxRuntimeState.Ready },
        ).apply {
            hotwordTempDirectory = cacheDir
        }
    }
    private val externalDocumentViewModel by viewModels<com.promenar.infinity.ui.document.external.ExternalDocumentViewModel> {
        com.promenar.infinity.ui.document.external.externalDocumentViewModelFactory(application as InfinityApplication, shareTargetProvider)
    }
    private val shareImportViewModel by viewModels<ShareImportViewModel> {
        ShareImportViewModel.factory(
            queue = shareIntentQueue,
            importer = sharedFileImporter,
            targets = object : ShareImportTargetSource {
                override suspend fun options(): ShareImportOptions {
                    val session = currentSessionId?.let { appSessionId ->
                        (application as InfinityApplication).chatStore.current.sessions
                            .firstOrNull { it.id == appSessionId }
                    }
                    return shareTargetProvider.options(currentSessionId, session?.title)
                }
                override suspend fun sessions(excludeSessionId: String?) = shareTargetProvider.sessions(excludeSessionId)
                override suspend fun knowledgeFolders(parentUuid: String) = shareTargetProvider.knowledgeFolders(parentUuid)
                override suspend fun sessionDestination(sessionId: String, current: Boolean) =
                    shareTargetProvider.sessionDestination(sessionId, current)
            },
            indexQueueState = (application as InfinityApplication).vectorizationQueueState,
            retryIndex = { root, fileUuid ->
                (application as InfinityApplication).awaitVectorizationQueue().retryDocumentReferenceTask(root, fileUuid)
            },
        )
    }

    override fun attachBaseContext(newBase: Context) {
        val lang = LocaleHelper.getSavedLanguage(newBase)
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.promenar.infinity.recording.registerRecordingShortcut(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                shareIntentViewModel.stagingCoordinator.outcomes.collect { outcome ->
                    handleShareStageOutcome(outcome)
                }
            }
        }
        val launchDelivery = ShareDelivery.of(savedInstanceState != null, intent?.flags ?: 0)
        if (!routeExternalDocumentIntent(intent, launchDelivery)) stageShareIntent(intent, launchDelivery)
        routeOpenGenerationIntent(intent)
        routeOpenSshRemoteIntent(intent)
        routeOpenLabIntent(intent)
        routeOpenRouterOAuthIntent(intent)
        val app = application as InfinityApplication
        onboardingStore.reloadFromPersistence()
        setContent {
            val themePreferences by app.themePreferenceStore.state.collectAsStateWithLifecycle()
            InfinityTheme(preferences = themePreferences) {
                val opaqueOcclusionRegistry = remember { OpaqueOcclusionRegistry() }
                CompositionLocalProvider(LocalOpaqueOcclusionRegistry provides opaqueOcclusionRegistry) {
                com.promenar.infinity.ui.chat.ScriptFileApprovalDialog(app.scriptFileApprovals) { app.chatStore.getSession(it)?.title }
                com.promenar.infinity.ui.chat.SubagentApprovalDialog(
                    broker = app.subagentApprovalBroker,
                    sessionTitle = { app.chatStore.getSession(it)?.title },
                    inlineSessionId = visibleChatSessionId,
                )
                val startupState by app.startupState.collectAsStateWithLifecycle()
                val startupBlockedSummary by app.startupBlockedSummary.collectAsStateWithLifecycle()
                val startupScope = androidx.compose.runtime.rememberCoroutineScope()
                val exportDiagnostics = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
                ) { uri ->
                    if (uri != null) startupScope.launch {
                        // 阻断页没有可写的业务界面，导出失败只能留给用户重试。
                        runCatching { contentResolver.openOutputStream(uri)?.use { app.exportStartupDiagnostics(it) } }
                    }
                }
                StartupGate(
                    state = startupState,
                    onRetry = app::retryStartupRecovery,
                    onRecoverBothDatabases = app::startDualDatabaseRecovery,
                    blockedDetail = startupBlockedSummary,
                    onExportDiagnostics = { exportDiagnostics.launch("infinity-diagnostics.txt") },
                ) {
                    val chatRouteDependencies = remember(app) {
                        provideChatRouteDependencies(app)
                    }
                    LaunchedEffect(noticeController) {
                        keptFileNotices.collect { message ->
                            noticeController.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.CHAT)
                        }
                    }
                    val ambientLightField = remember { AmbientLightField() }
                    val canvasThumbnailController = remember { canvasThumbnailControllerLazy.value }
                    var noticeOverlayActive by remember { mutableStateOf(false) }
                    val rootBackdrop = rememberBackdropSource(
                        enabled = LocalInfinityMotionStyles.current.surface == ComposerSurfaceStyle.FROSTED && noticeOverlayActive,
                    )
                    CompositionLocalProvider(
                        LocalInfinityNoticeController provides noticeController,
                        LocalAmbientLightField provides ambientLightField,
                        LocalCanvasThumbnailController provides canvasThumbnailController,
                        com.promenar.infinity.ui.screensaver.LocalOledScreensaverPreviewLauncher provides {
                            screensaverPreviewRequestSeq.value += 1L
                        },
                    ) {
                    val rootBackDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                    Box(
                        Modifier
                            .fillMaxSize()
                            .onKeyEvent { event ->
                                // 仅在冒泡阶段处理未被终端/输入框/弹层消费的 Esc，且只在存在活跃返回回调时触发，避免在首页误退出应用。
                                if (event.isPlainEscapeDown() && rootBackDispatcher?.hasEnabledCallbacks() == true) {
                                    rootBackDispatcher.onBackPressed()
                                    true
                                } else {
                                    false
                                }
                            }
                            .semantics { testTagsAsResourceId = true }
                    ) {
                        Box(Modifier.fillMaxSize().backdropSource(rootBackdrop)) {
                        val navController = rememberNavController()
                        val backStackEntry by navController.currentBackStackEntryAsState()
                        val importState by shareImportViewModel.state.collectAsStateWithLifecycle()
                        val openGenerationRequest by appIntentRouter.pending.collectAsStateWithLifecycle()
                        val debugChatSessionId = debugChatSessionId(
                            isDebugBuild = BuildConfig.DEBUG,
                            requestedSessionId = intent.getStringExtra(
                                EXTRA_CHAT_SESSION_ID_FOR_TESTING,
                            ),
                        )
                        val startDestination = remember(onboardingStore) {
                            initialOnboardingDestination(onboardingStore.state.value.step)
                        }

                        InfinityNavGraph(
                            navController = navController,
                            startDestination = startDestination,
                            onboardingStateStore = onboardingStore,
                            onboardingModelsOverride = if (allowOnboardingEmptyModelsOverride(
                                isDebugBuild = BuildConfig.DEBUG,
                                requestedByIntent = intent.getBooleanExtra(
                                    EXTRA_ONBOARDING_EMPTY_MODELS_FOR_TESTING,
                                    false,
                                ),
                            )) {
                                emptyList<ModelInfo>()
                            } else {
                                null
                            },
                            forceLocalProbeFailureForTesting = allowOnboardingEmptyModelsOverride(
                                isDebugBuild = BuildConfig.DEBUG,
                                requestedByIntent = intent.getBooleanExtra(
                                    EXTRA_ONBOARDING_LOCAL_PROBE_FAILURE_FOR_TESTING,
                                    false,
                                ),
                            ),
                            chatDestination = { sessionId, onNavigateBack, onNavigateToSession, onOpenDefaultModels, onOpenKnowledgeGraph, onOpenSubagent, onOpenTailscaleSettings ->
                                val windowOccluded = noticeController.current != null || noticeOverlayActive ||
                                    importState.visible || importState.pendingCount > 0 ||
                                    importState.pendingHotwordPayload != null
                                CompositionLocalProvider(
                                    com.promenar.infinity.ui.browser.LocalBrowserWindowOccluded provides windowOccluded,
                                ) {
                                    ChatRoute(
                                        sessionId = sessionId,
                                        onNavigateBack = onNavigateBack,
                                        onNavigateToSession = onNavigateToSession,
                                        dependencies = chatRouteDependencies,
                                        onOpenDefaultModels = onOpenDefaultModels,
                                        onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                                        onOpenSubagent = onOpenSubagent,
                                        onOpenTailscaleSettings = onOpenTailscaleSettings,
                                    )
                                }
                            },
                            openGenerationRequest = openGenerationRequest,
                            onOpenGenerationConsumed = appIntentRouter::consume,
                        )
                        val onboardingState by onboardingStore.state.collectAsStateWithLifecycle()
                        val onboardingStep = onboardingState.step
                        LaunchedEffect(onboardingStep, backStackEntry) {
                            // 录音准备页是独立路由，恢复到此页时欢迎页可能不在导航栈中。
                            if (onboardingStep == OnboardingStep.COMPLETED &&
                                navController.currentDestination?.route == NavDestinations.RECORDING_SETUP &&
                                !navController.popBackStack(NavDestinations.MAIN_TAB_SCAFFOLD, inclusive = false)
                            ) {
                                val welcomeEntry = runCatching { navController.getBackStackEntry(NavDestinations.WELCOME) }
                                navController.navigate(NavDestinations.MAIN_TAB_SCAFFOLD) {
                                    popUpTo(
                                        if (welcomeEntry.isSuccess) NavDestinations.WELCOME else NavDestinations.RECORDING_SETUP,
                                    ) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        LaunchedEffect(debugChatSessionId) {
                            debugChatSessionId?.let { sessionId ->
                                navController.navigate(NavDestinations.chatHero(sessionId)) {
                                    popUpTo(startDestination) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        // 视觉实验室深链：启动就绪后直接打开版本页。
                        val labRequested by openLabRequest.collectAsStateWithLifecycle()
                        LaunchedEffect(labRequested, startupState) {
                            val request = labRequested ?: return@LaunchedEffect
                            if (startupState != BackupStartupState.Ready) return@LaunchedEffect
                            openLabRequest.value = null
                            navController.navigate(NavDestinations.labVersion(request.versionId, request.record)) { launchSingleTop = true }
                        }
                        // SSH 连接通知的“打开远程”：启动就绪后打开 SSH 设置页（活动连接与终端入口）。
                        val sshRemoteRequested by openSshRemoteRequest.collectAsStateWithLifecycle()
                        LaunchedEffect(sshRemoteRequested, startupState) {
                            if (!sshRemoteRequested || startupState != BackupStartupState.Ready) return@LaunchedEffect
                            openSshRemoteRequest.value = false
                            navController.navigate(NavDestinations.SSH_CONFIG) { launchSingleTop = true }
                        }
                        LaunchedEffect(startupState, backStackEntry) {
                            currentSessionId = backStackEntry?.arguments?.getString("sessionId")
                            app.visibleSessionId = currentSessionId
                            // 只有聊天页把审批放进会话流；子代理查看页、命令输出页仍需弹窗。
                            visibleChatSessionId = currentSessionId?.takeIf {
                                backStackEntry?.destination?.route == com.promenar.infinity.navigation.NavDestinations.CHAT_HERO
                            }
                            if (startupState == BackupStartupState.Ready) shareImportViewModel.presentNext()
                        }
                        val backupRestoreNotice by app.backupRestoreNotice.collectAsStateWithLifecycle()
                        backupRestoreNotice?.let { result ->
                            // 备份不含密钥层时，“去填写”直接打开提供商管理补填密钥。
                            com.promenar.infinity.ui.settings.BackupRestoreResultDialog(
                                result = result,
                                onDismiss = app::consumeBackupRestoreNotice,
                                onFillKeys = {
                                    navController.navigate(NavDestinations.PROVIDER_LIST) { launchSingleTop = true }
                                },
                            )
                        }
                        val restoreNotAppliedNotice by app.restoreNotAppliedNotice.collectAsStateWithLifecycle()
                        if (restoreNotAppliedNotice) {
                            com.promenar.infinity.ui.startup.RestoreNotAppliedDialog(app::consumeRestoreNotAppliedNotice)
                        }
                        ShareImportSheet(
                            state = importState,
                            onSelectTarget = shareImportViewModel::selectTarget,
                            onImport = shareImportViewModel::importAll,
                            onRetry = shareImportViewModel::retryLastFailure,
                            onClose = { shareImportViewModel.postpone() },
                            onCancel = shareImportViewModel::cancelConfirmed,
                            pickers = ShareImportPickerActions(
                                onOpenSessionPicker = shareImportViewModel::openSessionPicker,
                                onPickSession = shareImportViewModel::pickSession,
                                onDismissSessionPicker = shareImportViewModel::dismissSessionPicker,
                                onOpenFolderPicker = shareImportViewModel::openFolderPicker,
                                onEnterFolder = shareImportViewModel::enterFolder,
                                onFolderUp = shareImportViewModel::folderUp,
                                onConfirmFolder = shareImportViewModel::confirmFolder,
                                onDismissFolderPicker = shareImportViewModel::dismissFolderPicker,
                                onPickLinuxDirectory = shareImportViewModel::pickLinuxDirectory,
                                // 先把这次分享留到稍后处理，再去安装 Linux；装好后从待处理横幅回来。
                                onInstallLinux = {
                                    shareImportViewModel.postpone()
                                    navController.navigate(NavDestinations.LINUX_ENVIRONMENT) { launchSingleTop = true }
                                },
                            ),
                        )
                        importState.pendingHotwordPayload?.let { payload ->
                            com.promenar.infinity.recording.RecordingHotwordExternalReviewHost(
                                sourceLabel = payload.sourceLabel,
                                rawText = payload.rawText,
                                controller = app.recordings,
                                onDismiss = shareImportViewModel::consumePendingHotwordPayload,
                                onImported = { _, summaryMessage ->
                                    noticeController.show(
                                        severity = com.promenar.infinity.ui.common.InfinityNoticeSeverity.SUCCESS,
                                        message = summaryMessage,
                                        source = InfinityNoticeSource.SHARE,
                                    )
                                    shareImportViewModel.consumePendingHotwordPayload()
                                },
                            )
                        }
                        com.promenar.infinity.ui.document.external.ExternalDocumentViewer(externalDocumentViewModel)
                        LaunchedEffect(externalDocumentViewModel) {
                            externalDocumentViewModel.events.collect { event ->
                                when (event) {
                                    is com.promenar.infinity.ui.document.external.ExternalDocumentEvent.OpenSession ->
                                        navController.navigate(NavDestinations.chatHero(event.sessionId)) { launchSingleTop = true }
                                    is com.promenar.infinity.ui.document.external.ExternalDocumentEvent.OpenLibraryDocument ->
                                        navController.navigate(NavDestinations.libraryDocument(event.documentId)) { launchSingleTop = true }
                                    is com.promenar.infinity.ui.document.external.ExternalDocumentEvent.Notice ->
                                        noticeController.show(
                                            severity = when (event.notice) {
                                                is ExternalDocumentNotice.Saved, ExternalDocumentNotice.SavedAs -> InfinityNoticeSeverity.SUCCESS
                                                else -> InfinityNoticeSeverity.ERROR
                                            },
                                            message = event.notice.message(this@MainActivity),
                                            source = InfinityNoticeSource.DOCUMENT,
                                        )
                                }
                            }
                        }
                        com.promenar.infinity.ui.ssh.SshUserPromptHost(app.sshUserPrompts)
                        com.promenar.infinity.ui.sync.RealtimePairingDialogHost(app.realtimeSyncCoordinator)
                        SharePendingBanner(
                            pendingCount = importState.pendingCount,
                            visible = !importState.visible && importState.pendingCount > 0,
                            onOpen = shareImportViewModel::presentNext,
                        )
                        }
                        InfinityNoticeHost(
                            controller = noticeController,
                            backdrop = rootBackdrop,
                            onOverlayActiveChange = { noticeOverlayActive = it },
                        )
                        com.promenar.infinity.ui.screensaver.OledScreensaverHost(
                            app = app,
                            prefs = themePreferences.oledScreensaver,
                            lastInteractionElapsedMs = lastUserInteractionElapsedMs,
                            previewRequestSeq = screensaverPreviewRequestSeq,
                            onUserActivity = {
                                lastUserInteractionElapsedMs.value = SystemClock.elapsedRealtime()
                            },
                        )
                        CanvasThumbnailOffscreenHost(canvasThumbnailController)
                    }
                    }
                }
                }
            }
        }
        scheduleIdleChromiumPrewarm()
    }

    override fun onDestroy() {
        if (canvasThumbnailControllerLazy.isInitialized()) {
            canvasThumbnailControllerLazy.value.dispose()
        }
        super.onDestroy()
    }

    /** 首页首帧绘制空闲后静默预热 Chromium 与 WebView 隔离能力缓存，不阻塞冷启动首帧。 */
    private fun scheduleIdleChromiumPrewarm() {
        runCatching {
            window?.decorView?.post {
                if (isFinishing || isDestroyed) return@post
                runCatching {
                    Looper.myQueue().addIdleHandler {
                        if (!isFinishing && !isDestroyed) {
                            runCatching { CanvasWebViewSupport.scriptsAllowed() }
                            runCatching { RichContentWebViewPool.prewarm(applicationContext) }
                        }
                        false
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (routeExternalDocumentIntent(intent, ShareDelivery.Fresh)) return
        if (routeOpenRouterOAuthIntent(intent)) return
        if (ShareIntentQueue.isShareIntent(intent)) {
            setIntent(intent)
            stageShareIntent(intent, ShareDelivery.of(restoredInstanceState = false, intentFlags = intent.flags))
        } else if (!routeOpenSshRemoteIntent(intent) && !routeOpenLabIntent(intent) && !routeOpenGenerationIntent(intent) && currentShareSubmissionId == null) {
            setIntent(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        lastUserInteractionElapsedMs.value = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            shareIntentQueue.refreshDurableCount()
            consumeShareIntentsIfReady()
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastUserInteractionElapsedMs.value = SystemClock.elapsedRealtime()
    }

    @VisibleForTesting
    internal fun onboardingStateForTesting(): OnboardingState = onboardingStore.state.value

    @VisibleForTesting
    internal fun onboardingStateStoreForTesting(): OnboardingStateStore = onboardingStore

    private fun routeOpenRouterOAuthIntent(candidate: Intent?): Boolean {
        if (!com.promenar.infinity.data.remote.oauth.OpenRouterOAuthDeepLinkBus.isOAuthCallbackIntent(candidate)) return false
        candidate?.data?.let(com.promenar.infinity.data.remote.oauth.OpenRouterOAuthDeepLinkBus::dispatch)
        setIntent(cleanMainIntent())
        return true
    }

    private fun stageShareIntent(candidate: Intent?, delivery: ShareDelivery) {
        if (!ShareIntentQueue.isShareIntent(candidate)) return
        currentShareSubmissionId = shareIntentViewModel.stagingCoordinator.submit(candidate!!, delivery)
    }

    private fun handleShareStageOutcome(outcome: ShareStageOutcome) {
        val isCurrent = currentShareSubmissionId == outcome.submissionId
        when (outcome.result) {
            ShareEnqueueResult.Accepted, ShareEnqueueResult.Duplicate -> {
                try {
                    if (isCurrent) {
                        setIntent(cleanMainIntent())
                        currentShareSubmissionId = null
                    }
                    // 系统重放保持静默；用户新的分享与待处理请求重复时必须告知，避免看似被丢弃。
                    if (outcome.result == ShareEnqueueResult.Duplicate && outcome.delivery == ShareDelivery.Fresh) {
                        showShareFeedback(R.string.share_intent_already_pending)
                    }
                    consumeShareIntentsIfReady()
                } finally {
                    shareIntentViewModel.stagingCoordinator.acknowledge(outcome.submissionId)
                }
            }
            ShareEnqueueResult.RejectedInvalid -> {
                try {
                    revokeShareReadGrants(outcome.candidate)
                    if (isCurrent) {
                        setIntent(cleanMainIntent())
                        currentShareSubmissionId = null
                    }
                    showShareFeedback(R.string.share_intent_invalid)
                } finally {
                    shareIntentViewModel.stagingCoordinator.acknowledge(outcome.submissionId)
                }
            }
            ShareEnqueueResult.RejectedCapacity -> showShareFeedback(R.string.share_intent_queue_full)
        }
    }

    /**
     * 外部应用打开或分享的单个 Markdown 文件交给查看器；多个文件、其它格式与本应用自己提供的内容链接仍走原有流程。
     * 系统重放（进程重建、从最近任务恢复）时查看器已从暂存区恢复，不重复读取来源。
     */
    private fun routeExternalDocumentIntent(candidate: Intent?, delivery: ShareDelivery): Boolean {
        val uri = com.promenar.infinity.data.document.external.ExternalDocumentIntents.markdownUri(candidate)
            ?.takeUnless { ownsContentUri(it) } ?: return false
        setIntent(cleanMainIntent())
        if (delivery == ShareDelivery.Fresh) {
            val context = applicationContext
            externalDocumentViewModel.open {
                com.promenar.infinity.data.document.external.androidExternalDocumentInput(context, uri)
            }
        }
        return true
    }

    private fun cleanMainIntent() = Intent(this, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
    }

    /** SSH 连接通知点按与“打开远程”按钮；消费后把 Activity intent 换成普通启动。 */
    private val openSshRemoteRequest = kotlinx.coroutines.flow.MutableStateFlow(false)

    private fun routeOpenSshRemoteIntent(candidate: Intent?): Boolean {
        if (candidate?.action != com.promenar.infinity.background.ssh.SshConnectionService.ACTION_OPEN_REMOTE) return false
        setIntent(cleanMainIntent())
        openSshRemoteRequest.value = true
        return true
    }

    /** 视觉实验室深链 [EXTRA_LAB_VERSION]：只在开发者模式开启且版本存在时生效，否则当作普通启动。 */
    private val openLabRequest = kotlinx.coroutines.flow.MutableStateFlow<com.promenar.infinity.ui.lab.LabDeepLink?>(null)

    private fun routeOpenLabIntent(candidate: Intent?): Boolean {
        val versionId = candidate?.getStringExtra(EXTRA_LAB_VERSION) ?: return false
        val enabled = com.promenar.infinity.ui.developer.DeveloperModeStore.get(this).enabled.value
        val request = com.promenar.infinity.ui.lab.LabDeepLink.resolve(
            versionId = versionId,
            record = candidate.getBooleanExtra(EXTRA_LAB_RECORD, false),
            developerModeEnabled = enabled,
        )
        setIntent(cleanMainIntent())
        if (request != null) openLabRequest.value = request
        return true
    }

    private fun routeOpenGenerationIntent(candidate: Intent?): Boolean {
        if (candidate?.action == AppIntentRouter.ACTION_OPEN_SESSION) {
            val sessionIntent = Intent(candidate)
            setIntent(cleanMainIntent())
            lifecycleScope.launch {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { appIntentRouter.offer(sessionIntent) }
            }
            return true
        }
        if (!appIntentRouter.offer(candidate)) return false
        setIntent(cleanMainIntent())
        return true
    }

    private fun revokeShareReadGrants(candidate: Intent) {
        val uris = linkedSetOf<android.net.Uri>()
        candidate.data?.let(uris::add)
        try {
            @Suppress("DEPRECATION")
            if (candidate.action == Intent.ACTION_SEND) {
                candidate.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)?.let(uris::add)
            } else {
                uris += candidate.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM).orEmpty()
            }
        } catch (_: IllegalArgumentException) {
            // 无法解析 EXTRA_STREAM 时仍继续回收 data/ClipData 授权并清空 Activity intent。
        } catch (_: ClassCastException) {
            // 同上。
        }
        candidate.clipData?.let { clip ->
            repeat(clip.itemCount) { index -> clip.getItemAt(index).uri?.let(uris::add) }
        }
        uris.forEach { uri ->
            try {
                revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // grant 可能已由发送方或系统回收。
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        // 仅作为 Android 窗口级兜底：聚焦的终端/输入框/弹层已在 dispatchKeyEvent 阶段优先处理；
        // 当无控件聚焦且存在活跃返回回调（如附件菜单、展开搜索栏或子页面）时，未修饰 Esc 触发返回，根页不误退应用。
        if (
            keyCode == android.view.KeyEvent.KEYCODE_ESCAPE &&
            event != null &&
            event.repeatCount == 0 &&
            event.hasNoModifiers() &&
            onBackPressedDispatcher.hasEnabledCallbacks()
        ) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun showShareFeedback(message: Int) {
        noticeController.show(InfinityNoticeSeverity.WARNING, getString(message), source = InfinityNoticeSource.SHARE)
    }

    private fun consumeShareIntentsIfReady() {
        val app = application as InfinityApplication
        if (app.startupState.value != BackupStartupState.Ready) return
        shareImportViewModel.presentNext()
    }

    @VisibleForTesting
    internal fun shareImportStateForTesting(): ShareImportUiState = shareImportViewModel.state.value

    companion object {
        /** 视觉实验室深链：值为版本 id，例如 `chat.workflow.ade-json`。 */
        const val EXTRA_LAB_VERSION = "com.promenar.infinity.extra.LAB_VERSION"
        /** 与 [EXTRA_LAB_VERSION] 一起传 true 时以录制模式打开。 */
        const val EXTRA_LAB_RECORD = "com.promenar.infinity.extra.LAB_RECORD"
        @VisibleForTesting
        internal const val EXTRA_ONBOARDING_EMPTY_MODELS_FOR_TESTING =
            "com.promenar.infinity.extra.ONBOARDING_EMPTY_MODELS_FOR_TESTING"
        @VisibleForTesting
        internal const val EXTRA_ONBOARDING_LOCAL_PROBE_FAILURE_FOR_TESTING =
            "com.promenar.infinity.extra.ONBOARDING_LOCAL_PROBE_FAILURE_FOR_TESTING"
        @VisibleForTesting
        internal const val EXTRA_CHAT_SESSION_ID_FOR_TESTING =
            "com.promenar.infinity.extra.CHAT_SESSION_ID_FOR_TESTING"
    }
}
