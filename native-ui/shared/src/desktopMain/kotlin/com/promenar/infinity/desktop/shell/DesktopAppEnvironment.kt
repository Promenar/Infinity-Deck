package com.promenar.infinity.desktop.shell

import com.promenar.infinity.ui.common.appNoticeHistory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.ProductionMediaRuntime
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.data.mediagen.comfy.ComfyWorkflowExecutionEngine
import com.promenar.infinity.data.mediagen.comfy.StatefulChainStore
import com.promenar.infinity.data.production.DefaultProductionWorkspaceFiles
import com.promenar.infinity.data.production.ProductionFileAudit
import com.promenar.infinity.data.production.ProductionPrevisStore
import com.promenar.infinity.data.production.ProductionReviewDispatcher
import com.promenar.infinity.data.production.loadReviewMessageStrings
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.ssh.RemoteSha256Receipt
import com.promenar.infinity.data.ssh.SftpRuntimeMountTransport
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCacheStats
import com.promenar.infinity.data.storage.SftpExternalFolderBackend
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.MacExecutionPolicy
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.storage.RemoteTransferRequest
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.platform.DesktopPlatformHaptics
import com.promenar.infinity.platform.DesktopPlatformLifecycleBridge
import com.promenar.infinity.platform.DesktopPlatformUiActions
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LocalAppLocale
import com.promenar.infinity.platform.LocalKeyValueStoreFactory
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformHaptics
import com.promenar.infinity.platform.LocalPlatformLifecycleBridge
import com.promenar.infinity.platform.LocalPlatformLocaleController
import com.promenar.infinity.platform.LocalPlatformServices
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformAudioEngine
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.platform.PlatformHaptics
import com.promenar.infinity.platform.PlatformImageCodec
import com.promenar.infinity.platform.PlatformLifecycleBridge
import com.promenar.infinity.platform.PlatformLocaleController
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.platform.PlatformPdfExtractor
import com.promenar.infinity.platform.PlatformServices
import com.promenar.infinity.platform.PlatformShellExecutor
import com.promenar.infinity.platform.PlatformShellRequest
import com.promenar.infinity.platform.PlatformShellResult
import com.promenar.infinity.platform.PlatformTerminalSurface
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.platform.PlatformWebHost
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_palette_default_agent
import com.promenar.infinity.resources.desktop_palette_untitled_session
import com.promenar.infinity.resources.desktop_palette_untitled_theater
import com.promenar.infinity.ui.chat.LocalDesktopReadAloudCacheDir
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.desktop.dragdrop.desktopWindowDragAndDropBridge
import com.promenar.infinity.ui.common.LocalDesktopDropRegistry
import com.promenar.infinity.ui.common.ProvideDesktopTextContextMenu
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.files.FileManagerRemoteActions
import com.promenar.infinity.ui.files.LocalFileManagerRemoteActions
import com.promenar.infinity.ui.git.GitPanelViewModel
import com.promenar.infinity.ui.git.LocalGitPanelViewModelFactory
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import com.promenar.infinity.ui.library.LocalDesktopLibraryRuntime
import com.promenar.infinity.ui.library.rememberDesktopLibraryRuntime
import com.promenar.infinity.ui.media.LocalSessionWorkspaceMediaResolver
import com.promenar.infinity.ui.production.LocalProductionPanelRuntimeHost
import com.promenar.infinity.ui.production.ProductionPanelRuntimeHost
import com.promenar.infinity.ui.renderer.LightboxWallpaperTarget
import com.promenar.infinity.ui.renderer.LocalDesktopWindowTitle
import com.promenar.infinity.ui.renderer.LocalLightboxWallpaperTarget
import com.promenar.infinity.ui.renderer.LocalWorkspaceHtmlMediaRootResolver
import com.promenar.infinity.ui.renderer.ProvideSharedMarkdownRichRenderers
import com.promenar.infinity.ui.settings.LocalMediaSettingsViewModelFactory
import com.promenar.infinity.ui.settings.createDesktopMediaSettingsViewModelFactory
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost
import com.promenar.infinity.ui.sync.DesktopSyncQrScannerCard
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.wallpaper.LocalWallpaperAssetStore
import com.promenar.infinity.ui.welcome.LocalOnboardingLanSyncScanner
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import com.promenar.infinity.ui.hub.HubDirectoryHeader
import com.promenar.infinity.ui.hub.LocalHubDirectoryHeader
import com.promenar.infinity.ui.hub.DesktopDirectoryHeader
import com.promenar.infinity.ui.chat.DesktopPanelShortcuts
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage

/**
 * 订阅桌面端 [PlatformLocaleController.languageTag] 并在语言切换时以 [key] 重建子组合树，
 * 使 Compose Resources 的 `DefaultComposeEnvironment`（读取 `Locale.current`）立即按归一化后的 `Locale.getDefault()`
 * 重新解析全部 `stringResource` / `pluralStringResource` 与菜单栏文案，同时保留上层图与窗口状态。
 */
@Composable
fun ProvideDesktopLocaleEnvironment(
    localeController: PlatformLocaleController,
    recreateSubtreeOnChange: Boolean = true,
    content: @Composable () -> Unit,
) {
    val localeTag by localeController.languageTag.collectAsState()
    val effectiveLocaleKey = remember(localeTag) { localeController.currentLocale().toLanguageTag() }
    CompositionLocalProvider(LocalAppLocale provides localeTag) {
        if (recreateSubtreeOnChange) {
            key(effectiveLocaleKey) {
                content()
            }
        } else {
            content()
        }
    }
}

/** ⌘K 命令面板的真实 Room 快照条目。 */
data class DesktopPaletteSessionItem(
    val id: String,
    val title: String,
    val agentName: String,
    val excerpt: String = "",
    val updatedAt: Long = 0L,
)

data class DesktopPaletteTheaterItem(
    val id: String,
    val title: String,
)

data class DesktopCommandPaletteSnapshot(
    val sessions: List<DesktopPaletteSessionItem> = emptyList(),
    val theaterRooms: List<DesktopPaletteTheaterItem> = emptyList(),
)

/** 观察真实 Room 中的会话与剧场房间列表，供桌面壳 ⌘K 命令面板直接消费。 */
@Composable
fun rememberDesktopCommandPaletteSnapshot(graph: DesktopAppGraph): DesktopCommandPaletteSnapshot {
    val untitledSession = stringResource(Res.string.desktop_palette_untitled_session)
    val defaultAgent = stringResource(Res.string.desktop_palette_default_agent)
    val untitledTheater = stringResource(Res.string.desktop_palette_untitled_theater)
    val flow = remember(graph, untitledSession, defaultAgent, untitledTheater) {
        combine(
            graph.database.sessionDao().observeAll(),
            graph.database.agentDao().observeAll(),
            graph.database.storyRoomDao().observeTheaterSessions(),
        ) { sessions, agents, rooms ->
            val agentNames = agents.associate { it.id to it.name }
            val chatItems = sessions
                .asSequence()
                .filter { entity ->
                    entity.agentId != "__system__" &&
                        entity.agentId != THEATER_SENTINEL_AGENT_ID &&
                        entity.sessionMode != THEATER_SESSION_MODE
                }
                .sortedWith(
                    compareByDescending<com.promenar.infinity.data.local.db.entity.SessionEntity> { it.isPinned }
                        .thenByDescending { it.updatedAt },
                )
                .map { entity ->
                    DesktopPaletteSessionItem(
                        id = entity.id,
                        title = entity.title.ifBlank { untitledSession },
                        agentName = agentNames[entity.agentId].orEmpty().ifBlank { defaultAgent },
                        excerpt = entity.lastMessage.orEmpty(),
                        updatedAt = entity.updatedAt,
                    )
                }
                .toList()
            val roomItems = rooms
                .map { entity ->
                    DesktopPaletteTheaterItem(
                        id = entity.id,
                        title = entity.title.ifBlank { untitledTheater },
                    )
                }
            DesktopCommandPaletteSnapshot(sessions = chatItems, theaterRooms = roomItems)
        }.flowOn(Dispatchers.Default)
    }
    val snapshot by flow.collectAsState(initial = DesktopCommandPaletteSnapshot())
    return snapshot
}

/**
 * 为桌面壳创建并持有跨端共享 [ThemePreferenceStore]，监听 `infinity_settings` 键值变更，
 * 使导航轨深/浅切换按钮与「设置 → 外观与主题」实时双向持久化同步。
 */
@Composable
fun rememberDesktopThemePreferenceStore(graph: DesktopAppGraph): ThemePreferenceStore {
    val observeScope = remember(graph) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    val store = remember(graph, observeScope) {
        ThemePreferenceStore(
            preferences = graph.preferences.open(ThemePreferenceStore.PREFERENCES_NAME),
            observeScope = observeScope,
            remoteChanges = graph.settingsRemoteSyncBridge.changes("settings"),
        )
    }
    DisposableEffect(observeScope) {
        onDispose { observeScope.cancel() }
    }
    return store
}

/** 解析共享 [InfinityThemePreferences] 在桌面端的有效深/浅色状态（SYSTEM 跟随系统或传入兜底值）。 */
fun resolveDesktopDarkTheme(
    preferences: InfinityThemePreferences,
    systemDark: Boolean,
): Boolean = when (preferences.mode) {
    InfinityThemeMode.LIGHT -> false
    InfinityThemeMode.DARK -> true
    InfinityThemeMode.SYSTEM -> systemDark
}

/** 桌面端外观模式三态循环顺序：跟随系统 → 浅色 → 深色 → 跟随系统。 */
fun nextDesktopThemeMode(current: InfinityThemeMode): InfinityThemeMode = when (current) {
    InfinityThemeMode.SYSTEM -> InfinityThemeMode.LIGHT
    InfinityThemeMode.LIGHT -> InfinityThemeMode.DARK
    InfinityThemeMode.DARK -> InfinityThemeMode.SYSTEM
}

/** 循环切换桌面端外观模式（跟随系统 / 浅色 / 深色）并写入共享 [ThemePreferenceStore]。 */
fun cycleDesktopThemeMode(store: ThemePreferenceStore): InfinityThemeMode {
    val next = nextDesktopThemeMode(store.state.value.mode)
    store.setMode(next)
    return next
}

/** 面向 CLI 启动参数（`--light`）与无头渲染的共享主题模式写入入口。 */
fun applyDesktopThemeMode(graph: DesktopAppGraph, dark: Boolean) {
    val store = ThemePreferenceStore(graph.preferences.open(ThemePreferenceStore.PREFERENCES_NAME))
    store.setMode(if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT)
}

/**
 * 桌面保活工作区可见性桥接：
 * 当某主工作区转入后台保活或主窗口隐藏时，同时向共享 UI 下发 [LocalWorkspaceVisible] = false 与
 * [LocalMotionPaused] = true，确保星尘星座、空会话字标、生成动效与全部 LED 时钟彻底停帧零空转；
 * 切回前台即刻无缝续接，不损耗任何视觉与交互表现。
 */
@Composable
fun ProvideDesktopWorkspaceVisibility(
    visible: Boolean,
    motionPaused: Boolean = false,
    content: @Composable () -> Unit,
) {
    val parentVisible = LocalWorkspaceVisible.current
    val parentPaused = LocalMotionPaused.current
    val effectiveVisible = parentVisible && visible
    CompositionLocalProvider(
        LocalWorkspaceVisible provides effectiveVisible,
        LocalMotionPaused provides (parentPaused || !effectiveVisible || motionPaused),
        content = content,
    )
}

/**
 * macOS 桌面单代码库统一根环境：
 * 集中注入全部共享 UI 所需的平台能力、CompositionLocal、Markdown 富媒体渲染器、
 * 钥匙串/SSH 运行时、制作面板运行时、远端文件动作与全站顶部悬浮通知胶囊宿主。
 */
@Composable
fun ProvideDesktopAppEnvironment(
    graph: DesktopAppGraph,
    themePreferenceStore: ThemePreferenceStore,
    windowTitle: String? = null,
    panelShortcuts: DesktopPanelShortcuts? = null,
    onOpenCommands: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val capabilities = remember { defaultPlatformCapabilities() }
    val uiActions = remember { DesktopPlatformUiActions() }
    val haptics = remember { DesktopPlatformHaptics() }
    val lifecycleBridge = remember { DesktopPlatformLifecycleBridge() }
    val noticeController = remember { InfinityNoticeController(appNoticeHistory) }
    val libraryRuntime = rememberDesktopLibraryRuntime(graph)
    val localeTag by graph.platformServices.localeController.languageTag.collectAsState()
    val desktopSettings by graph.settingsStore.state.collectAsState()

    val runtimeScope = remember(graph) { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val inspectorResizeController = remember(graph, runtimeScope, desktopSettings.inspectorWidthDp) {
        com.promenar.infinity.ui.common.InfinityInspectorResizeController(
            persistedWidthDp = desktopSettings.inspectorWidthDp,
            onPersistWidthDp = { widthDp ->
                runtimeScope.launch {
                    runCatching { graph.settingsStore.setInspectorWidthDp(widthDp) }
                }
            },
        )
    }
    val platformServices = remember(graph, capabilities, uiActions, lifecycleBridge, haptics) {
        DesktopHostPlatformServices(
            graph = graph,
            capabilities = capabilities,
            uiActions = uiActions,
            lifecycle = lifecycleBridge,
            haptics = haptics,
        )
    }
    val lightboxWallpaperTarget = remember(themePreferenceStore, graph) {
        LightboxWallpaperTarget(
            themePreferenceStore = themePreferenceStore,
            wallpaperAssetStore = graph.platformServices.wallpaperAssetStore,
        )
    }
    val mediaSettingsFactory = remember(graph) { createDesktopMediaSettingsViewModelFactory(graph) }
    val gitPanelFactoryProvider = remember(graph) {
        { sessionId: String ->
            GitPanelViewModel.factory(
                sessionId = sessionId,
                service = graph.gitChangesService,
                listWorktrees = graph.branchSessionService::listWorktrees,
                statusCache = graph.gitStatusCache,
            )
        }
    }
    val htmlMediaRootResolver: suspend (String) -> File? = remember(graph) {
        { sessionId ->
            when (val workspace = runCatching { graph.resolveS2Workspace(sessionId) }.getOrNull()) {
                is SessionWorkspace.Directory -> workspace.root.takeIf { it.isDirectory }
                SessionWorkspace.Private -> runCatching {
                    File(graph.ensurePrivateRoot(sessionId).physicalRootPath)
                }.getOrNull()?.takeIf { it.isDirectory }
                else -> null
            }
        }
    }
    val fileManagerRemoteActions = remember(graph, libraryRuntime) {
        DesktopFileManagerRemoteActions(graph = graph, libraryRuntime = libraryRuntime)
    }
    val productionPanelHost = remember(graph) { DesktopProductionPanelRuntimeHost(graph) }

    LaunchedEffect(productionPanelHost, localeTag) {
        productionPanelHost.ensureInstalled(forceReloadStrings = true)
    }

    DisposableEffect(lifecycleBridge, runtimeScope) {
        onDispose {
            runtimeScope.cancel()
            runCatching { lifecycleBridge.close() }
        }
    }

    val directoryHeader: HubDirectoryHeader? = if (onOpenCommands == null) null else {
        { state, actions, create -> DesktopDirectoryHeader(state, actions, onOpenCommands, create) }
    }
    ProvideDesktopLocaleEnvironment(graph.platformServices.localeController) {
        CompositionLocalProvider(
            LocalPlatformServices provides platformServices,
            LocalPlatformCapabilities provides capabilities,
            LocalHubDirectoryHeader provides directoryHeader,
            com.promenar.infinity.ui.chat.LocalInspectorLayout provides remember(graph, panelShortcuts) {
                com.promenar.infinity.ui.chat.DesktopInspectorLayout(panelShortcuts)
            },
            LocalPlatformUiActions provides uiActions,
            LocalPlatformLocaleController provides graph.platformServices.localeController,
            LocalPlatformHaptics provides haptics,
            LocalPlatformLifecycleBridge provides lifecycleBridge,
            LocalKeyValueStoreFactory provides graph.preferences,
            LocalInfinityNoticeController provides noticeController,
            LocalLightboxWallpaperTarget provides lightboxWallpaperTarget,
            LocalWallpaperAssetStore provides graph.platformServices.wallpaperAssetStore,
            LocalSessionWorkspaceMediaResolver provides graph.s2WorkspaceFiles,
            LocalWorkspaceHtmlMediaRootResolver provides htmlMediaRootResolver,
            LocalMediaSettingsViewModelFactory provides mediaSettingsFactory,
            LocalGitPanelViewModelFactory provides gitPanelFactoryProvider,
            LocalFileManagerRemoteActions provides fileManagerRemoteActions,
            LocalProductionPanelRuntimeHost provides productionPanelHost,
            LocalDesktopLibraryRuntime provides libraryRuntime,
            com.promenar.infinity.ui.chat.LocalDesktopSessionSettingsGraph provides graph,
            LocalDesktopReadAloudCacheDir provides graph.paths.cachesDir,
            LocalDesktopWindowTitle provides windowTitle,
            com.promenar.infinity.ui.common.LocalInfinityInspectorResize provides inspectorResizeController,
            LocalOnboardingLanSyncScanner provides { enabled, invalidHint, onQrScanned ->
                DesktopSyncQrScannerCard(
                    invalidCodeHint = invalidHint,
                    onQrScanned = onQrScanned,
                    compact = true,
                    enabled = enabled,
                )
            },
        ) {
            ProvideSharedMarkdownRichRenderers {
                ProvideDesktopKeychainSshHost(
                    graph = graph,
                    sshRuntime = graph.wave2S2.ssh,
                    toolLiveOutputStore = graph.wave2S2.live,
                    mountUserPromptHost = true,
                ) {
                    ProvideDesktopTextContextMenu {
                        val dropRegistry = LocalDesktopDropRegistry.current
                        Box(
                            Modifier
                                .fillMaxSize()
                                .desktopWindowDragAndDropBridge(dropRegistry),
                        ) {
                            content()
                            InfinityNoticeHost(
                                controller = noticeController,
                                backdrop = null,
                                respectStatusBarInset = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

private class DesktopHostPlatformServices(
    private val graph: DesktopAppGraph,
    override val capabilities: PlatformCapabilities,
    override val uiActions: PlatformUiActions,
    override val lifecycle: PlatformLifecycleBridge,
    override val haptics: PlatformHaptics,
) : PlatformServices {
    override val preferences: KeyValueStoreFactory get() = graph.preferences
    override val paths: PlatformPaths get() = graph.platformPaths
    override val assets: PlatformAssets get() = graph.platformAssets
    override val localeController: PlatformLocaleController get() = graph.platformServices.localeController
    override val secretStore: SecretStore get() = graph.secretStore

    override val shellExecutor: PlatformShellExecutor = object : PlatformShellExecutor {
        override suspend fun execute(request: PlatformShellRequest): PlatformShellResult {
            val result = graph.seatbeltExecutor.execute(
                command = request.arguments,
                workingDirectory = request.workingDirectory,
                policy = MacExecutionPolicy.WORKSPACE_WRITE,
                tempDir = graph.platformPaths.tempDir.apply { mkdirs() },
                timeoutMs = request.timeoutMillis,
                extraEnv = request.environment,
            )
            return PlatformShellResult(
                exitCode = result.exitCode ?: if (result.timedOut) 124 else -1,
                stdout = result.stdout,
                stderr = result.stderr,
            )
        }
    }

    override val webHost: PlatformWebHost = object : PlatformWebHost {
        @Composable
        override fun Content(url: String, modifier: Modifier) {
            // 桌面端浏览器与富文本渲染由 WkBridgeNative 与 WorkspaceHtmlWebView 直接承载。
        }
    }

    override val terminalSurface: PlatformTerminalSurface = object : PlatformTerminalSurface {
        @Composable
        override fun Content(sessionId: String, modifier: Modifier) = Unit
        override suspend fun writeInput(sessionId: String, text: String) = Unit
        override fun resize(sessionId: String, columns: Int, rows: Int) = Unit
        override suspend fun closeSession(sessionId: String) = Unit
    }

    override val audioEngine: PlatformAudioEngine = object : PlatformAudioEngine {
        override suspend fun startRecording(destination: File, sampleRate: Int, channels: Int) {
            error("桌面端离线录音请使用 DesktopRecordingRuntime 专用音频采集管线")
        }
        override suspend fun stopRecording(): File? = null
        override suspend fun play(file: File) {
            graph.recordingRuntime.player.open(file)
            graph.recordingRuntime.player.play()
        }
        override suspend fun stopPlayback() {
            graph.recordingRuntime.player.stop()
        }
    }

    override val imageCodec: PlatformImageCodec = object : PlatformImageCodec {
        override suspend fun decode(bytes: ByteArray): ImageBitmap = withContext(Dispatchers.Default) {
            SkiaImage.makeFromEncoded(bytes).use { image ->
                val bitmap = SkiaBitmap()
                var handedOff = false
                try {
                    if (!bitmap.allocN32Pixels(image.width, image.height)) {
                        throw IOException("Skia 位图内存分配失败")
                    }
                    if (!image.readPixels(bitmap, 0, 0)) {
                        throw IOException("Skia 图像解码失败")
                    }
                    bitmap.setImmutable()
                    val result = bitmap.asComposeImageBitmap()
                    handedOff = true
                    result
                } finally {
                    if (!handedOff) {
                        bitmap.close()
                    }
                }
            }
        }

        override suspend fun encode(image: ImageBitmap, mimeType: String, quality: Int): ByteArray =
            withContext(Dispatchers.Default) {
                val format = when (mimeType.lowercase()) {
                    "image/jpeg", "image/jpg" -> EncodedImageFormat.JPEG
                    "image/webp" -> EncodedImageFormat.WEBP
                    else -> EncodedImageFormat.PNG
                }
                SkiaImage.makeFromBitmap(image.asSkiaBitmap()).use { skiaImage ->
                    val data = skiaImage.encodeToData(format, quality.coerceIn(1, 100))
                        ?: throw IOException("Skia 图像编码失败")
                    data.use { it.bytes }
                }
            }
    }

    override val pdfExtractor: PlatformPdfExtractor = object : PlatformPdfExtractor {
        override suspend fun extractText(file: File): String = withContext(Dispatchers.IO) {
            WkBridgeNative.load()
            WkBridgeNative.extractPdfText(file.path, MAX_PDF_EXTRACT_BYTES)
                ?: throw IOException("PDF 不可读取、已加密或超过文本上限")
        }
    }

    private companion object {
        const val MAX_PDF_EXTRACT_BYTES = 2 * 1024 * 1024
    }
}

private class DesktopFileManagerRemoteActions(
    private val graph: DesktopAppGraph,
    private val libraryRuntime: DesktopLibraryRuntime,
) : FileManagerRemoteActions {
    override val tasks: Flow<List<RemoteTransferTask>>
        get() = libraryRuntime.remoteTransferController.tasks

    override val cacheStats: Flow<RemotePreviewCacheStats?>
        get() = libraryRuntime.remotePreviewCache.stats

    override suspend fun enqueuePreviewCache(request: RemoteTransferRequest) {
        libraryRuntime.remoteTransferController.enqueuePreviewCache(request)
    }

    override suspend fun computeRemoteFileSha256(
        mountId: String,
        scopeKey: String,
        relativePath: String,
    ): RemoteSha256Receipt = withContext(Dispatchers.IO) {
        val mount = graph.wave2S2.visibleMounts(scopeKey).firstOrNull { it.id == mountId }
            ?: graph.wave2S2.visibleMounts(ExternalMountPaths.LIBRARY_SCOPE).firstOrNull { it.id == mountId }
            ?: throw SshFailure("MOUNT_NOT_FOUND")
        if (mount.sourceType != ExternalMountPaths.SFTP_REMOTE_SOURCE) {
            throw SshFailure("INVALID_MOUNT_SPEC")
        }
        val spec = SftpRemoteMountSpec.decode(mount.sourceId) ?: throw SshFailure("INVALID_MOUNT_SPEC")
        val normalized = if (relativePath.startsWith('/')) relativePath else "/$relativePath"
        SftpExternalFolderBackend(
            mount = mount,
            spec = spec,
            stagingDirectory = graph.paths.cachesDir.resolve("sftp-staging"),
            connect = {
                val host = graph.wave2S2.ssh.hostSnapshot(spec.hostAlias)
                SftpRuntimeMountTransport(graph.wave2S2.ssh, "ui", spec.hostAlias, host)
            },
        ).computeFileSha256(normalized)
    }

    override suspend fun enqueueResourceDownload(
        request: RemoteTransferRequest,
        targetDirectory: FileRef,
        name: String,
    ) {
        val targetBase = resolveDownloadBase(targetDirectory)
        val destination = withContext(Dispatchers.IO) {
            resolveSafeDesktopDownloadFile(
                baseDir = targetBase,
                subPath = targetDirectory.path,
                requestedName = name,
                fallbackName = request.remoteFullPath.substringAfterLast('/'),
            ).also { file ->
                file.parentFile?.mkdirs()
            }
        }
        libraryRuntime.remoteTransferController.enqueueDownload(
            request.copy(localPath = destination.absolutePath),
        )
    }

    private suspend fun resolveDownloadBase(target: FileRef): File = withContext(Dispatchers.IO) {
        val locationId = target.locationId
        when {
            locationId == "library" -> File(graph.ensureLibraryRoot().physicalRootPath)
            locationId.startsWith("session:") -> {
                val sid = locationId.removePrefix("session:")
                File(graph.ensurePrivateRoot(sid).physicalRootPath)
            }
            locationId.startsWith("workspace:") -> {
                val wid = locationId.removePrefix("workspace:")
                when (val resolved = graph.sessionWorkspaceResolver.resolveWorkspace(wid)) {
                    is SessionWorkspace.Directory -> resolved.root
                    else -> graph.paths.workspacesDir
                }
            }
            else -> graph.paths.workspacesDir
        }
    }
}

/**
 * 校验并解析桌面端远端下载目标路径：
 * 拒绝 `..`/`.`/控制字符，并通过规范路径前缀校验确保目标目录与最终文件均严格落在工作区根内。
 */
fun resolveSafeDesktopDownloadFile(
    baseDir: File,
    subPath: String,
    requestedName: String,
    fallbackName: String = "download.bin",
): File {
    val canonicalBase = baseDir.canonicalFile
    val basePath = canonicalBase.toPath()

    if (subPath.any { it.code < 0x20 || it.code == 0x7F }) {
        throw IllegalArgumentException("下载子路径包含非法控制字符")
    }
    val rawSub = subPath.trimStart('/', '\\')
    if (rawSub.isNotEmpty()) {
        val segments = rawSub.split('/', '\\').filter { it.isNotEmpty() }
        if (segments.any { it == "." || it == ".." }) {
            throw IllegalArgumentException("下载子路径不允许包含相对跳转段")
        }
    }
    val targetDir = if (rawSub.isEmpty()) canonicalBase else File(canonicalBase, rawSub).canonicalFile
    val targetDirPath = targetDir.toPath()
    if (!targetDirPath.startsWith(basePath)) {
        throw IllegalArgumentException("下载目标目录超出允许的工作区范围")
    }

    val candidate = requestedName.trim().ifEmpty { fallbackName.trim() }.ifEmpty { "download.bin" }
    if (candidate.any { it.code < 0x20 || it.code == 0x7F || it == '/' || it == '\\' } ||
        candidate == "." || candidate == ".."
    ) {
        throw IllegalArgumentException("下载文件名非法")
    }
    val destination = File(targetDir, candidate).canonicalFile
    val destPath = destination.toPath()
    if (!destPath.startsWith(targetDirPath) || destPath == targetDirPath) {
        throw IllegalArgumentException("下载目标文件超出目标目录边界")
    }
    return destination
}

private class DesktopProductionPanelRuntimeHost(
    private val graph: DesktopAppGraph,
) : ProductionPanelRuntimeHost {
    override val installedRuntime: StateFlow<ProductionMediaRuntime?> = graph.installedProductionMediaRuntime

    override val providers: ProviderManager get() = graph.providerManager
    override val comfyRepository: ComfyRepository get() = graph.comfyModule.repository
    override val comfyChainStore: StatefulChainStore get() = graph.comfyModule.chainStore
    override val comfyExecutionEngine: ComfyWorkflowExecutionEngine get() = graph.comfyModule.executionEngine

    override val fileAudit: ProductionFileAudit get() = graph.productionFileAudit
    override val reviewDispatcher: ProductionReviewDispatcher get() = graph.productionReviewDispatcher

    override val shotGenerationPlanner get() = installedRuntime.value?.planner
    override val mediaGenerationQueue get() = installedRuntime.value?.queue
    override val mediaChannelRegistry get() = installedRuntime.value?.registry

    override val previsStore: ProductionPrevisStore by lazy {
        val workspaceFiles = DefaultProductionWorkspaceFiles(
            workspace = graph.indexedWorkspace,
            fileOperations = graph.fileOperationRepository,
            mounts = graph.wave2S2.mounts,
            media = graph.s2WorkspaceFiles,
            modeFor = { SessionRunMode.BUILTIN },
            sessionWorkspace = graph::resolveS2Workspace,
        )
        ProductionPrevisStore(workspaceFiles)
    }

    suspend fun ensureInstalled(forceReloadStrings: Boolean = false) {
        if (forceReloadStrings || graph.productionReviewStrings == null) {
            try {
                graph.productionReviewStrings = loadReviewMessageStrings()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 保持回退文案，不阻塞主线程与面板初始化。
            }
        }
        if (installedRuntime.value != null) return
        try {
            graph.productionMediaRuntime()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 运行时尚未就绪时允许制作面板以基础只读浏览态呈现，后续生成时按需重试。
        }
    }
}
