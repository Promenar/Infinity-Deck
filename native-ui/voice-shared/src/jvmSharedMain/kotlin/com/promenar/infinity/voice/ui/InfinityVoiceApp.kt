package com.promenar.infinity.voice.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.platform.LocalKeyValueStoreFactory
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.voicePlatformCapabilities
import com.promenar.infinity.recording.LocalRecordingUiHostConfig
import com.promenar.infinity.recording.RecordingStopLifecycleEffect
import com.promenar.infinity.recording.RecordingUiHostConfig
import com.promenar.infinity.recording.RecordingUiMessage
import com.promenar.infinity.recording.recordingUiMessageCode
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.ui.common.backdropSource
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.voice.importing.ExternalImportOptions
import com.promenar.infinity.voice.importing.ExternalImportUiState
import com.promenar.infinity.voice.importing.readVoiceImportedSessionIds
import com.promenar.infinity.voice.importing.recordVoiceImportedSessionId
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_import_unsupported_notice
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource

/**
 * Infinity Voice 跨端共享 Compose 根入口（Android 与 macOS Desktop 共用同一份 `jvmSharedMain` 组合树）：
 * - 注入平台能力集、冰蓝黑曜石/云白主题与 `:feature-recording-ui` [RecordingUiHostConfig]；
 * - 未完成首次引导时渲染两步极简引导 [VoiceOnboardingScreen]，完成后进入自适应主舞台 [VoiceMainStageScreen]；
 * - 统一分发 [VoiceAppCommand] 命令流（托盘/菜单栏/快捷方式/深链/外部分享/桌面拖放）。
 */
@Composable
public fun InfinityVoiceApp(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    commands: Flow<VoiceAppCommand> = emptyFlow(),
    initialSessionId: String? = null,
    autoStartRecording: Boolean = false,
    darkTheme: Boolean? = null,
    useDynamicColor: Boolean = false,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = darkTheme ?: systemDark
    val themePreferences = remember(darkTheme, useDynamicColor) {
        val mode = when (darkTheme) {
            true -> InfinityThemeMode.DARK
            false -> InfinityThemeMode.LIGHT
            null -> InfinityThemeMode.SYSTEM
        }
        InfinityThemePreferences(
            mode = mode,
            colorSource = if (useDynamicColor) InfinityColorSource.DYNAMIC else InfinityColorSource.INFINITY,
            pureBlack = darkTheme ?: true,
        )
    }

    val baseCapabilities = remember { voicePlatformCapabilities() }
    val effectiveCapabilities = remember(baseCapabilities, platformHost.isDesktopWindow) {
        if (platformHost.isDesktopWindow && !baseCapabilities.isDesktop) {
            baseCapabilities.copy(
                isDesktop = true,
                supportsNativeMacWindowChrome = true,
                supportsWkWebViewBrowser = true,
            )
        } else {
            baseCapabilities
        }
    }

    val recommendations = remember(runtime.localModelSelector) {
        runtime.localModelSelector.recordingRecommendations()
    }
    val recordingUiHostConfig = remember(runtime.brand, recommendations) {
        RecordingUiHostConfig(
            localInferenceAvailable = true,
            brandConfig = runtime.brand.toRecordingBrandConfig(),
            localRecommendations = recommendations,
        )
    }

    val platformUiActions = rememberFallbackVoicePlatformUiActions(runtime.brand.displayName)
    val noticeController = remember { InfinityNoticeController() }
    var noticeOverlayActive by remember { mutableStateOf(false) }
    val noticeBackdrop = rememberBackdropSource(enabled = noticeOverlayActive)

    // 音频回放时间轴轮询与生命周期停止保护
    LaunchedEffect(platformHost.playback, platformHost.playback.playing) {
        while (platformHost.playback.playing) {
            delay(200)
            platformHost.playback.refreshPosition()
        }
    }
    RecordingStopLifecycleEffect { platformHost.playback.release() }

    CompositionLocalProvider(
        LocalPlatformCapabilities provides effectiveCapabilities,
        LocalKeyValueStoreFactory provides runtime.preferences,
        LocalPlatformUiActions provides platformUiActions,
        LocalRecordingUiHostConfig provides recordingUiHostConfig,
        LocalInfinityNoticeController provides noticeController,
    ) {
        InfinityTheme(
            darkTheme = effectiveDark,
            dynamicColor = useDynamicColor,
            preferences = themePreferences,
        ) {
            val onboardingState by runtime.onboardingStore.state.collectAsStateWithLifecycle()
            val screenState by runtime.controller.state.collectAsStateWithLifecycle()
            val importState by runtime.importPipeline.state.collectAsStateWithLifecycle()

            var destinationName by rememberSaveable { mutableStateOf(VoiceRootDestination.MAIN_STAGE.name) }
            var settingsSubRouteName by rememberSaveable { mutableStateOf<String?>(null) }
            var selectedSessionId by rememberSaveable(initialSessionId) { mutableStateOf(initialSessionId) }
            var sidebarExpanded by rememberSaveable { mutableStateOf(true) }
            var searchActive by rememberSaveable { mutableStateOf(false) }
            var searchQuery by rememberSaveable { mutableStateOf("") }
            var searchFocusToken by rememberSaveable { mutableIntStateOf(0) }
            var exportSessionId by rememberSaveable { mutableStateOf<String?>(null) }
            var importSheet by remember { mutableStateOf<VoiceImportSheetRequest?>(null) }
            var lastImportAttempt by remember { mutableStateOf<Pair<File, ExternalImportOptions>?>(null) }
            var autoStartConsumed by rememberSaveable(autoStartRecording) { mutableStateOf(false) }
            var lastSeenActiveId by rememberSaveable { mutableStateOf<String?>(null) }

            var importedSessionIds by remember(runtime.preferences) {
                mutableStateOf(readVoiceImportedSessionIds(runtime.preferences))
            }

            LaunchedEffect(importState) {
                val completed = importState as? ExternalImportUiState.Completed ?: return@LaunchedEffect
                recordVoiceImportedSessionId(runtime.preferences, completed.session.id)
                importedSessionIds = importedSessionIds + completed.session.id
            }

            // 新录音启动后自动聚焦到活跃录音详情
            LaunchedEffect(screenState.activeId) {
                val currentActiveId = screenState.activeId
                if (currentActiveId != null && currentActiveId != lastSeenActiveId) {
                    selectedSessionId = currentActiveId
                }
                lastSeenActiveId = currentActiveId
            }

            val latestPlatformHost by rememberUpdatedState(platformHost)
            val beginCaptureWithPermission: (String?) -> Unit = remember(runtime.controller) {
                { targetSessionId ->
                    latestPlatformHost.onRequestMicrophonePermission { granted ->
                        if (granted) {
                            latestPlatformHost.onBeginCapture(targetSessionId)
                        } else {
                            runtime.controller.report(
                                recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED),
                            )
                        }
                    }
                }
            }

            LaunchedEffect(onboardingState.completed, autoStartRecording, autoStartConsumed) {
                if (onboardingState.completed && autoStartRecording && !autoStartConsumed) {
                    autoStartConsumed = true
                    if (screenState.activeId == null) {
                        beginCaptureWithPermission(null)
                    }
                }
            }

            fun currentCoordinatorState(): VoiceUiCoordinatorState = VoiceUiCoordinatorState(
                destination = VoiceRootDestination.entries.firstOrNull { it.name == destinationName }
                    ?: VoiceRootDestination.MAIN_STAGE,
                settingsSubRoute = settingsSubRouteName?.let { raw ->
                    VoiceSettingsSubRoute.entries.firstOrNull { it.name == raw }
                },
                selectedSessionId = selectedSessionId,
                sidebarExpanded = sidebarExpanded,
                searchActive = searchActive,
                searchQuery = searchQuery,
                searchFocusToken = searchFocusToken,
                importSheet = importSheet,
                exportSessionId = exportSessionId,
            )

            fun applyCoordinatorState(next: VoiceUiCoordinatorState) {
                destinationName = next.destination.name
                settingsSubRouteName = next.settingsSubRoute?.name
                selectedSessionId = next.selectedSessionId
                sidebarExpanded = next.sidebarExpanded
                searchActive = next.searchActive
                searchQuery = next.searchQuery
                searchFocusToken = next.searchFocusToken
                importSheet = next.importSheet
                exportSessionId = next.exportSessionId
            }

            val latestScreenState by rememberUpdatedState(screenState)
            LaunchedEffect(commands) {
                commands.collect { command ->
                    val currentScreen = latestScreenState
                    val activeId = currentScreen.activeId
                    val activePhase = activeId?.let { id ->
                        currentScreen.sessions.firstOrNull { it.id == id }?.phase
                    }
                    val sessionIds = currentScreen.sessions.mapTo(mutableSetOf()) { it.id }
                    val (nextState, effect) = reduceVoiceAppCommand(
                        state = currentCoordinatorState(),
                        command = command,
                        activeRecordingId = activeId,
                        activeRecordingPhase = activePhase,
                        availableSessionIds = sessionIds,
                    )
                    applyCoordinatorState(nextState)
                    when (effect) {
                        VoiceCommandEffect.None -> Unit
                        is VoiceCommandEffect.BeginCapture -> beginCaptureWithPermission(effect.sessionId)
                        VoiceCommandEffect.PauseCapture -> runtime.controller.pause()
                        VoiceCommandEffect.FinishCapture -> latestPlatformHost.onFinishCapture()
                        VoiceCommandEffect.LaunchSystemImportPicker -> {
                            latestPlatformHost.onPickImportMediaFile { pickedFile, pickedName ->
                                importSheet = VoiceImportSheetRequest(
                                    file = pickedFile,
                                    displayName = pickedName,
                                )
                            }
                        }
                    }
                }
            }

            val unsupportedFormatMsg = stringResource(Res.string.voice_import_unsupported_notice)
            RegisterDesktopDropTarget(
                enabled = onboardingState.completed,
                onDragChanged = {},
                onDrop = { files ->
                    val supported = files.firstOrNull { ExternalAudioImportFormats.isSupportedFile(it) }
                    if (supported != null) {
                        destinationName = VoiceRootDestination.MAIN_STAGE.name
                        settingsSubRouteName = null
                        exportSessionId = null
                        importSheet = VoiceImportSheetRequest(
                            file = supported,
                            displayName = supported.name,
                        )
                        true
                    } else {
                        if (files.isNotEmpty()) {
                            noticeController.show(
                                severity = InfinityNoticeSeverity.WARNING,
                                message = unsupportedFormatMsg,
                            )
                        }
                        false
                    }
                },
            )

            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .backdropSource(noticeBackdrop),
                ) {
                    if (!onboardingState.completed) {
                        VoiceOnboardingScreen(
                            runtime = runtime,
                            platformHost = platformHost,
                            onCompleted = { initialSettingsRoute ->
                                if (initialSettingsRoute != null) {
                                    destinationName = VoiceRootDestination.SETTINGS.name
                                    settingsSubRouteName = initialSettingsRoute.name
                                } else {
                                    destinationName = VoiceRootDestination.MAIN_STAGE.name
                                    settingsSubRouteName = null
                                }
                            },
                        )
                    } else {
                        val activeDestination = VoiceRootDestination.entries.firstOrNull {
                            it.name == destinationName
                        } ?: VoiceRootDestination.MAIN_STAGE
                        val subPages = if (activeDestination == VoiceRootDestination.SETTINGS) {
                            listOf(VoiceRootDestination.SETTINGS)
                        } else {
                            emptyList()
                        }

                        InfinityPageStack(
                            pages = subPages,
                            popped = if (subPages.isNotEmpty()) emptyList() else null,
                            onPop = {
                                destinationName = VoiceRootDestination.MAIN_STAGE.name
                                settingsSubRouteName = null
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) { stack ->
                            when (stack.lastOrNull()) {
                                VoiceRootDestination.SETTINGS -> VoiceSettingsHubScreen(
                                    runtime = runtime,
                                    platformHost = platformHost,
                                    initialSubRoute = settingsSubRouteName?.let { raw ->
                                        VoiceSettingsSubRoute.entries.firstOrNull { it.name == raw }
                                    },
                                    onBack = {
                                        destinationName = VoiceRootDestination.MAIN_STAGE.name
                                        settingsSubRouteName = null
                                    },
                                )

                                else -> VoiceMainStageScreen(
                                    runtime = runtime,
                                    platformHost = platformHost,
                                    importedSessionIds = importedSessionIds,
                                    selectedSessionId = selectedSessionId,
                                    sidebarExpanded = sidebarExpanded,
                                    searchActive = searchActive,
                                    searchQuery = searchQuery,
                                    searchFocusToken = searchFocusToken,
                                    canRetryImport = lastImportAttempt != null,
                                    onSelectSession = { nextId -> selectedSessionId = nextId },
                                    onToggleSidebar = { sidebarExpanded = !sidebarExpanded },
                                    onSearchActiveChange = { active ->
                                        searchActive = active
                                        if (!active) searchQuery = ""
                                    },
                                    onSearchQueryChange = { query -> searchQuery = query },
                                    onStartNewRecording = {
                                        val activeId = screenState.activeId
                                        if (activeId == null) {
                                            beginCaptureWithPermission(null)
                                        } else {
                                            selectedSessionId = activeId
                                        }
                                    },
                                    onOpenImport = {
                                        exportSessionId = null
                                        importSheet = VoiceImportSheetRequest(file = null, displayName = null)
                                        platformHost.onPickImportMediaFile { pickedFile, pickedName ->
                                            importSheet = VoiceImportSheetRequest(
                                                file = pickedFile,
                                                displayName = pickedName,
                                            )
                                        }
                                    },
                                    onRetryFailedImport = {
                                        val attempt = lastImportAttempt ?: return@VoiceMainStageScreen
                                        runtime.importPipeline.startImport(
                                            sourceFile = attempt.first,
                                            options = attempt.second,
                                        )
                                    },
                                    onOpenExport = { session ->
                                        importSheet = null
                                        exportSessionId = session.id
                                    },
                                    onOpenSettings = {
                                        importSheet = null
                                        exportSessionId = null
                                        settingsSubRouteName = null
                                        destinationName = VoiceRootDestination.SETTINGS.name
                                    },
                                    onOpenSettingsSubRoute = { subRoute ->
                                        importSheet = null
                                        exportSessionId = null
                                        settingsSubRouteName = subRoute.name
                                        destinationName = VoiceRootDestination.SETTINGS.name
                                    },
                                )
                            }
                        }

                        VoiceImportSheet(
                            request = importSheet,
                            runtime = runtime,
                            platformHost = platformHost,
                            onUpdateCandidate = { file, displayName ->
                                importSheet = VoiceImportSheetRequest(
                                    file = file,
                                    displayName = displayName,
                                )
                            },
                            onStartImport = { file, options ->
                                lastImportAttempt = file to options
                                importSheet = null
                                runtime.importPipeline.startImport(
                                    sourceFile = file,
                                    options = options,
                                )
                            },
                            onDismiss = { importSheet = null },
                        )

                        val exportTarget = exportSessionId?.let { id ->
                            screenState.sessions.firstOrNull { it.id == id }
                        }?.takeUnless { it.id == screenState.activeId }
                        VoiceExportSheet(
                            session = exportTarget,
                            runtime = runtime,
                            platformHost = platformHost,
                            onDismiss = { exportSessionId = null },
                        )
                    }
                }

                InfinityNoticeHost(
                    controller = noticeController,
                    backdrop = noticeBackdrop,
                    onOverlayActiveChange = { active -> noticeOverlayActive = active },
                )
            }
        }
    }
}
