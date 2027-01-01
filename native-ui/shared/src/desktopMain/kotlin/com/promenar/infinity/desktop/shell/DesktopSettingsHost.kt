package com.promenar.infinity.desktop.shell

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.promenar.infinity.data.files.isSystemSession
import com.promenar.infinity.data.generation.BuiltinToolPreferences
import com.promenar.infinity.data.generation.UnlimitedAutomationConsent
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.remote.mcp.DesktopChromeMcpPreset
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.skills.AgentSkillStore
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopKeepAliveSnapshot
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.update.AppUpdateResult
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.navigation.InfinityPageNavHost
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.navigation.SettingsPaneRoots
import com.promenar.infinity.navigation.composablePage
import com.promenar.infinity.navigation.encodeRouteComponent
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.recording.RecordingDesktopSettingsEntry
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_tool_list
import com.promenar.infinity.resources.artifact_tool_list_description
import com.promenar.infinity.resources.artifact_tool_publish
import com.promenar.infinity.resources.artifact_tool_publish_description
import com.promenar.infinity.resources.ask_user_tool_description
import com.promenar.infinity.resources.ask_user_tool_name
import com.promenar.infinity.resources.canvas_tool_create
import com.promenar.infinity.resources.canvas_tool_create_description
import com.promenar.infinity.resources.canvas_tool_list
import com.promenar.infinity.resources.canvas_tool_list_description
import com.promenar.infinity.resources.canvas_tool_read
import com.promenar.infinity.resources.canvas_tool_read_description
import com.promenar.infinity.resources.canvas_tool_update
import com.promenar.infinity.resources.canvas_tool_update_description
import com.promenar.infinity.resources.permanent_delete_tool_description
import com.promenar.infinity.resources.production_tool_attach
import com.promenar.infinity.resources.production_tool_attach_desc
import com.promenar.infinity.resources.production_tool_define
import com.promenar.infinity.resources.production_tool_define_desc
import com.promenar.infinity.resources.production_tool_get
import com.promenar.infinity.resources.production_tool_get_desc
import com.promenar.infinity.resources.production_tool_remove
import com.promenar.infinity.resources.production_tool_remove_desc
import com.promenar.infinity.resources.production_tool_update
import com.promenar.infinity.resources.production_tool_update_desc
import com.promenar.infinity.resources.settings_default_user_name
import com.promenar.infinity.resources.desktop_mcp_chrome_desc
import com.promenar.infinity.resources.local_models_desktop_settings_enabled
import com.promenar.infinity.resources.local_models_desktop_settings_off
import com.promenar.infinity.resources.local_models_desktop_settings_ready
import com.promenar.infinity.resources.skill_agent_task
import com.promenar.infinity.resources.skill_agent_task_desc
import com.promenar.infinity.resources.skill_calculator
import com.promenar.infinity.resources.skill_calculator_desc
import com.promenar.infinity.resources.skill_create_directory
import com.promenar.infinity.resources.skill_create_directory_desc
import com.promenar.infinity.resources.skill_create_file
import com.promenar.infinity.resources.skill_create_file_desc
import com.promenar.infinity.resources.skill_delete_file
import com.promenar.infinity.resources.skill_drop_plan
import com.promenar.infinity.resources.skill_drop_plan_desc
import com.promenar.infinity.resources.skill_exec_js
import com.promenar.infinity.resources.skill_exec_js_desc
import com.promenar.infinity.resources.skill_file_diff
import com.promenar.infinity.resources.skill_file_diff_desc
import com.promenar.infinity.resources.skill_file_list
import com.promenar.infinity.resources.skill_file_list_desc
import com.promenar.infinity.resources.skill_file_patch
import com.promenar.infinity.resources.skill_file_patch_desc
import com.promenar.infinity.resources.skill_file_read
import com.promenar.infinity.resources.skill_file_read_desc
import com.promenar.infinity.resources.skill_file_search
import com.promenar.infinity.resources.skill_file_search_desc
import com.promenar.infinity.resources.skill_file_write
import com.promenar.infinity.resources.skill_file_write_desc
import com.promenar.infinity.resources.skill_get_plan
import com.promenar.infinity.resources.skill_get_plan_desc
import com.promenar.infinity.resources.skill_image_generation
import com.promenar.infinity.resources.skill_image_generation_desc
import com.promenar.infinity.resources.skill_initialize_plan
import com.promenar.infinity.resources.skill_initialize_plan_desc
import com.promenar.infinity.resources.skill_media_fetch
import com.promenar.infinity.resources.skill_media_fetch_desc
import com.promenar.infinity.resources.skill_move_file
import com.promenar.infinity.resources.skill_move_file_desc
import com.promenar.infinity.resources.skill_music_generation
import com.promenar.infinity.resources.skill_music_generation_desc
import com.promenar.infinity.resources.skill_video_generation
import com.promenar.infinity.resources.skill_video_generation_desc
import com.promenar.infinity.resources.skill_python_exec
import com.promenar.infinity.resources.skill_python_exec_desc
import com.promenar.infinity.resources.skill_python_sandbox
import com.promenar.infinity.resources.skill_python_sandbox_desc
import com.promenar.infinity.resources.skill_run_script
import com.promenar.infinity.resources.skill_run_script_desc
import com.promenar.infinity.resources.skill_shell_exec
import com.promenar.infinity.resources.skill_shell_exec_desc
import com.promenar.infinity.resources.skill_speech_generation
import com.promenar.infinity.resources.skill_speech_generation_desc
import com.promenar.infinity.resources.skill_update_plan
import com.promenar.infinity.resources.skill_update_plan_desc
import com.promenar.infinity.resources.skill_view_media
import com.promenar.infinity.resources.skill_view_media_desc
import com.promenar.infinity.resources.skill_web_fetch
import com.promenar.infinity.resources.skill_web_fetch_desc
import com.promenar.infinity.resources.skill_web_search
import com.promenar.infinity.resources.skill_web_search_desc
import com.promenar.infinity.resources.state_tool_define
import com.promenar.infinity.resources.state_tool_define_desc
import com.promenar.infinity.resources.state_tool_get
import com.promenar.infinity.resources.state_tool_get_desc
import com.promenar.infinity.resources.state_tool_remove
import com.promenar.infinity.resources.state_tool_remove_desc
import com.promenar.infinity.resources.state_tool_update
import com.promenar.infinity.resources.state_tool_update_desc
import com.promenar.infinity.resources.theater_tool_admin
import com.promenar.infinity.resources.theater_tool_admin_desc
import com.promenar.infinity.resources.theater_tool_character
import com.promenar.infinity.resources.theater_tool_character_desc
import com.promenar.infinity.resources.theater_tool_lorebook
import com.promenar.infinity.resources.theater_tool_lorebook_desc
import com.promenar.infinity.resources.theater_tool_media
import com.promenar.infinity.resources.theater_tool_media_desc
import com.promenar.infinity.resources.theater_tool_persona
import com.promenar.infinity.resources.theater_tool_persona_desc
import com.promenar.infinity.resources.theater_tool_query
import com.promenar.infinity.resources.theater_tool_query_desc
import com.promenar.infinity.resources.theater_tool_room
import com.promenar.infinity.resources.theater_tool_room_desc
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.chat.rememberDesktopLocalInferenceEnabled
import com.promenar.infinity.ui.chat.manager.registry.McpSyncResult
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.developer.DeveloperRoute
import com.promenar.infinity.ui.hub.AppUpdateUiState
import com.promenar.infinity.ui.hub.UserSettingsHomeScreen
import com.promenar.infinity.ui.keychain.DesktopKeychainEditorScreen
import com.promenar.infinity.ui.keychain.DesktopKeychainEntryScreen
import com.promenar.infinity.ui.keychain.DesktopKeychainScreen
import com.promenar.infinity.ui.keychain.KeychainSettingsLink
import com.promenar.infinity.ui.memory.LongTermMemoryScreen
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.memory.factory
import com.promenar.infinity.ui.rag.KnowledgeBaseSettingsScreen
import com.promenar.infinity.ui.rag.KnowledgeDebugSettingsScreen
import com.promenar.infinity.ui.rag.KnowledgeGraphSettingsScreen
import com.promenar.infinity.ui.rag.RagDebugScreen
import com.promenar.infinity.ui.rag.RagViewModel
import com.promenar.infinity.ui.rag.factory
import com.promenar.infinity.ui.settings.AgentRuntimeSection
import com.promenar.infinity.ui.settings.AgentSkillsViewModel
import com.promenar.infinity.ui.settings.BackgroundActivitySettingsScreen
import com.promenar.infinity.ui.settings.BackupSettingsScreen
import com.promenar.infinity.ui.settings.BackupViewModel
import com.promenar.infinity.ui.settings.BuiltinToolEntry
import com.promenar.infinity.ui.settings.DefaultModelsScreen
import com.promenar.infinity.ui.settings.DesktopKeepAliveSettingsSection
import com.promenar.infinity.ui.settings.DesktopSandboxSettingsScreen
import com.promenar.infinity.ui.settings.DesktopSshSettingsScreen
import com.promenar.infinity.ui.settings.LocalModelsDesktopEntry
import com.promenar.infinity.ui.settings.McpServerConfigError
import com.promenar.infinity.ui.settings.McpServerEntry
import com.promenar.infinity.ui.settings.MediaSettingsRoutes
import com.promenar.infinity.ui.settings.NetworkAccessSettingsScreen
import com.promenar.infinity.ui.settings.ProviderFormScreen
import com.promenar.infinity.ui.settings.ProviderListScreen
import com.promenar.infinity.ui.settings.ProviderLocalEntryState
import com.promenar.infinity.ui.settings.ProviderModelsScreen
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import com.promenar.infinity.ui.settings.SearchConfigViewModel
import com.promenar.infinity.ui.settings.SettingsTwoPane
import com.promenar.infinity.ui.settings.SkillsScreenHost
import com.promenar.infinity.ui.settings.SkillsSettingsVisualState
import com.promenar.infinity.ui.settings.ThemeScreen
import com.promenar.infinity.ui.settings.TokenUsageScreen
import com.promenar.infinity.ui.settings.TokenUsageViewModel
import com.promenar.infinity.ui.settings.UserProfileSettingsViewModel
import com.promenar.infinity.ui.settings.WallpaperSettingsScreen
import com.promenar.infinity.ui.settings.desktopFactory
import com.promenar.infinity.ui.settings.mediaSettingsDestinations
import com.promenar.infinity.ui.skills.SkillCatalogViewModel
import com.promenar.infinity.ui.skills.store.SkillStoreScreen
import com.promenar.infinity.ui.skills.store.SkillStoreSourcesScreen
import com.promenar.infinity.ui.skills.store.SkillStoreViewModel
import com.promenar.infinity.ui.sync.CrossDeviceSyncScreen
import com.promenar.infinity.ui.sync.DesktopSyncQrScannerCard
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.welcome.saveSharedProviderConfiguration
import java.io.File
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val SETTINGS_HOME_ROUTE = "desktop_settings_home"

/**
 * macOS 桌面端「设置（Tab 4）」生产总装宿主：
 * 宽屏渲染真实 [SettingsTwoPane]（左侧 [UserSettingsHomeScreen] + 右侧全部共享二级设置路由），
 * 窄窗口自动退化为单列 [InfinityPageNavHost]；
 * 彻底隐藏 macOS 永久排除项（Linux / Termux / Tailscale / 内置代理 / 桌宠），不留任何死入口。
 */
@Composable
fun DesktopSettingsHost(
    graph: DesktopAppGraph,
    themePreferenceStore: ThemePreferenceStore,
    mainTabsState: MainTabsState,
    externalRouteRequest: Pair<String, Int>? = null,
    keepAliveSnapshot: StateFlow<DesktopKeepAliveSnapshot>? = null,
    onOpenSession: (String) -> Unit,
    onOpenLibraryMemory: () -> Unit,
    onOpenKnowledgeGraph: (String?) -> Unit,
    onOpenSshTerminal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val graphKey = graph.paths.dataDir.path
    val hostStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val noticeController = LocalInfinityNoticeController.current
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val defaultUserName = stringResource(Res.string.settings_default_user_name)

    val profileViewModel: UserProfileSettingsViewModel = viewModel(
        key = "desktop-settings-profile-$graphKey",
        factory = remember(graph, defaultUserName) {
            viewModelFactory {
                initializer {
                    graph.platformServices.userProfileSettingsViewModel(
                        remoteChanges = graph.settingsRemoteSyncBridge.changes("settings"),
                    ) { defaultUserName }
                }
            }
        },
    )
    val providerViewModel: ProviderSettingsViewModel = viewModel(
        key = "desktop-settings-providers-$graphKey",
        factory = remember(graph) {
            viewModelFactory {
                initializer {
                    graph.platformServices.providerSettingsViewModel(graph.settingsRemoteSyncBridge.changes("settings/session-headers"))
                }
            }
        },
    )
    val runtimeSettingsViewModel: DesktopAgentRuntimeSettingsViewModel = viewModel(
        key = "desktop-settings-runtime-$graphKey",
        factory = remember(graph) { DesktopAgentRuntimeSettingsViewModel.factory(graph) },
    )

    val mcpServers by runtimeSettingsViewModel.mcpServers.collectAsState()
    val keychainCount by remember(graph) {
        graph.keychainRepository.entries().map { it.size }
    }.collectAsState(initial = null)
    val sshHostCount by remember(graph) {
        graph.sshHostStore.observeHosts().map { it.size }
    }.collectAsState(initial = null)
    val localEngineEnabled = rememberDesktopLocalInferenceEnabled(graph)
    val localOverrides by graph.localModelOverrideStore.overrides.collectAsStateWithLifecycle()
    val localStorageVersion by graph.localModelStorage.changeVersion.collectAsStateWithLifecycle()
    val initialLocalEntry = remember(localEngineEnabled) {
        if (AppBuildInfo.localInferenceAvailable && localEngineEnabled) {
            ProviderLocalEntryState(engineLabel = "llama.cpp Metal")
        } else {
            null
        }
    }
    // 保留为 State 引用再传入 NavGraph，避免二级路由闭包捕获初始快照导致开关或模型数变化后提供商管理不更新。
    val localProviderEntryState = produceState(
        initialValue = initialLocalEntry,
        graph,
        localEngineEnabled,
        localOverrides,
        localStorageVersion,
    ) {
        if (!AppBuildInfo.localInferenceAvailable || !localEngineEnabled) {
            value = null
            return@produceState
        }
        val stored = withContext(Dispatchers.IO) {
            runCatching { graph.localModelStorage.listModelsSnapshot() }.getOrDefault(emptyList())
        }
        val enabledCount = stored.count { (localOverrides[it.fileName]?.enabled ?: true) }
        value = ProviderLocalEntryState(
            installedCount = stored.size,
            enabledCount = enabledCount,
            engineLabel = "llama.cpp Metal",
        )
    }
    val localProviderEntry = localProviderEntryState.value
    val localInferenceSubtitle = when {
        !AppBuildInfo.localInferenceAvailable -> null
        !localEngineEnabled -> stringResource(Res.string.local_models_desktop_settings_off)
        (localProviderEntry?.enabledCount ?: 0) > 0 ->
            stringResource(Res.string.local_models_desktop_settings_enabled, localProviderEntry?.enabledCount ?: 0)
        else -> stringResource(Res.string.local_models_desktop_settings_ready)
    }

    val handleCheckUpdate: suspend (String) -> AppUpdateUiState = remember(graph) {
        { currentVersion ->
            when (val result = graph.wave4SysSync.appUpdateChecker.check(currentVersion)) {
                AppUpdateResult.UpToDate -> AppUpdateUiState.UpToDate
                is AppUpdateResult.Available -> AppUpdateUiState.Available(result.release.versionName, result.release.pageUrl)
                AppUpdateResult.Failed -> AppUpdateUiState.Failed
            }
        }
    }

    val handleExportDiagnostics: () -> Unit = remember(graph, uiActions, noticeController, scope) {
        {
            scope.launch {
                when (
                    val result = exportLatestDesktopDiagnostics(graph) {
                        uiActions.saveFile("infinity-deck-diagnostics.ndjson", "application/x-ndjson")
                    }
                ) {
                    DesktopDiagnosticsExportResult.NoSession -> noticeController?.show(
                        severity = InfinityNoticeSeverity.INFO,
                        message = "暂无可导出的会话诊断日志",
                        source = InfinityNoticeSource.DEVELOPER,
                    )
                    DesktopDiagnosticsExportResult.Cancelled -> Unit
                    is DesktopDiagnosticsExportResult.Exported -> noticeController?.show(
                        severity = InfinityNoticeSeverity.SUCCESS,
                        message = "诊断日志已导出至 ${result.path}",
                        source = InfinityNoticeSource.DEVELOPER,
                    )
                    DesktopDiagnosticsExportResult.Failed -> noticeController?.show(
                        severity = InfinityNoticeSeverity.ERROR,
                        message = "诊断日志导出失败",
                        source = InfinityNoticeSource.DEVELOPER,
                    )
                }
            }
        }
    }

    val handleOutsideRoute: (String) -> Unit = remember(
        onOpenSession,
        onOpenKnowledgeGraph,
        onOpenSshTerminal,
    ) {
        { route ->
            when {
                route.startsWith("chat_hero/") -> onOpenSession(route.removePrefix("chat_hero/"))
                route.startsWith("ssh_terminal/") -> onOpenSshTerminal(route.removePrefix("ssh_terminal/"))
                route == NavDestinations.KNOWLEDGE_GRAPH -> onOpenKnowledgeGraph(null)
                route.startsWith("knowledge_graph?") -> {
                    val query = route.substringAfter("query=", "").takeIf { it.isNotBlank() }
                    onOpenKnowledgeGraph(query)
                }
                else -> Unit
            }
        }
    }

    val activeSelectRoot = remember { arrayOfNulls<(String) -> Unit>(1) }
    val activePaneNavigator = remember { arrayOfNulls<SettingsNavigator>(1) }
    val activeNavBranchOwner = remember { arrayOfNulls<Any>(1) }
    var pendingExternalRoute by remember { mutableStateOf<String?>(null) }

    val openRequestedRoute: (String) -> Boolean = remember(handleOutsideRoute) {
        { route ->
            val clean = route.trim()
            when {
                clean.isEmpty() -> true
                clean.startsWith("chat_hero/") ||
                    clean.startsWith("ssh_terminal/") ||
                    clean.startsWith("knowledge_graph") -> {
                    handleOutsideRoute(clean)
                    true
                }
                clean in SettingsPaneRoots -> {
                    val select = activeSelectRoot[0]
                    val nav = activePaneNavigator[0]
                    when {
                        select != null -> {
                            select(clean)
                            true
                        }
                        nav != null -> {
                            nav.open(clean)
                            true
                        }
                        else -> false
                    }
                }
                else -> {
                    val nav = activePaneNavigator[0]
                    if (nav != null) {
                        nav.open(clean)
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    LaunchedEffect(externalRouteRequest) {
        val (route, _) = externalRouteRequest ?: return@LaunchedEffect
        if (!openRequestedRoute(route)) {
            pendingExternalRoute = route
        }
    }

    val registerSettingsGraph: NavGraphBuilder.(SettingsNavigator) -> Unit = { navigator ->
        activePaneNavigator[0] = navigator
        desktopSettingsDestinations(
            navigator = navigator,
            graph = graph,
            hostStoreOwner = hostStoreOwner,
            themePreferenceStore = themePreferenceStore,
            keepAliveSnapshot = keepAliveSnapshot,
            providerViewModel = providerViewModel,
            runtimeSettingsViewModel = runtimeSettingsViewModel,
            localProviderEntryState = localProviderEntryState,
            onOpenLibraryMemory = onOpenLibraryMemory,
            onOpenSession = onOpenSession,
            onNotify = { message -> noticeController?.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.SETTINGS) },
        )
    }

    // 校正来自跨端恢复的非桌面设置根路由，避免在组合期内直接修改状态或让双栏 NavHost 以无效起点挂载。
    val settingsRootValid = mainTabsState.settingsLastRoot in DESKTOP_VALID_SETTINGS_ROOTS
    LaunchedEffect(mainTabsState.settingsLastRoot) {
        if (mainTabsState.settingsLastRoot !in DESKTOP_VALID_SETTINGS_ROOTS) {
            mainTabsState.settingsLastRoot = NavDestinations.PROVIDER_LIST
            mainTabsState.settingsStack = emptyList()
            val select = activeSelectRoot[0]
            if (select != null) {
                select(NavDestinations.PROVIDER_LIST)
            } else {
                activePaneNavigator[0]?.open(NavDestinations.PROVIDER_LIST)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val twoPane = maxWidth >= 700.dp && maxHeight >= 480.dp
        if (twoPane) {
            if (settingsRootValid) {
                val twoPaneOwner = remember { Any() }
                activeNavBranchOwner[0] = twoPaneOwner
                DisposableEffect(twoPaneOwner) {
                    onDispose {
                        if (activeNavBranchOwner[0] === twoPaneOwner) {
                            activeSelectRoot[0] = null
                            activePaneNavigator[0] = null
                            activeNavBranchOwner[0] = null
                        }
                    }
                }
                SettingsTwoPane(
                    state = mainTabsState,
                    onNavigateToSecondary = handleOutsideRoute,
                    paneGraph = registerSettingsGraph,
                    homeContent = { openSecondary, selectedRoute ->
                        activeSelectRoot[0] = openSecondary
                        UserSettingsHomeScreen(
                            profileViewModel = profileViewModel,
                            developerModeStore = graph.platformServices.developerModeStore,
                            onNavigateToSecondary = openSecondary,
                            selectedRoute = selectedRoute,
                            mcpServerCount = mcpServers.size,
                            keychainCount = keychainCount,
                            sshHostCount = sshHostCount,
                            localInferenceSubtitle = localInferenceSubtitle,
                            onCheckUpdate = handleCheckUpdate,
                            onExportDiagnostics = handleExportDiagnostics,
                        )
                    },
                )
            }
        } else {
            val singleNav = rememberNavController()
            val navigator = remember(singleNav, handleOutsideRoute) {
                SettingsNavigator(singleNav, outside = handleOutsideRoute)
            }
            val singlePaneOwner = remember(singleNav) { Any() }
            activeNavBranchOwner[0] = singlePaneOwner
            activeSelectRoot[0] = { route -> navigator.open(route) }
            activePaneNavigator[0] = navigator
            DisposableEffect(singlePaneOwner) {
                onDispose {
                    if (activeNavBranchOwner[0] === singlePaneOwner) {
                        activeSelectRoot[0] = null
                        activePaneNavigator[0] = null
                        activeNavBranchOwner[0] = null
                    }
                }
            }
            InfinityPageNavHost(
                navController = singleNav,
                startDestination = SETTINGS_HOME_ROUTE,
                modifier = Modifier.fillMaxSize(),
            ) {
                composablePage(SETTINGS_HOME_ROUTE) {
                    UserSettingsHomeScreen(
                        profileViewModel = profileViewModel,
                        developerModeStore = graph.platformServices.developerModeStore,
                        onNavigateToSecondary = { route -> navigator.open(route) },
                        selectedRoute = null,
                        mcpServerCount = mcpServers.size,
                        keychainCount = keychainCount,
                        sshHostCount = sshHostCount,
                        localInferenceSubtitle = localInferenceSubtitle,
                        onCheckUpdate = handleCheckUpdate,
                        onExportDiagnostics = handleExportDiagnostics,
                    )
                }
                registerSettingsGraph(navigator)
            }
        }
        LaunchedEffect(pendingExternalRoute, twoPane, settingsRootValid) {
            val route = pendingExternalRoute ?: return@LaunchedEffect
            if (openRequestedRoute(route)) {
                pendingExternalRoute = null
            }
        }
    }
}

/** 判断路由是否为桌面端双栏设置页可直接作为左列根项打开的有效设置根路由。 */
fun isDesktopSettingsPaneRoot(route: String): Boolean =
    route in DESKTOP_VALID_SETTINGS_ROOTS && route in SettingsPaneRoots

private val DESKTOP_VALID_SETTINGS_ROOTS = setOf(
    NavDestinations.THEME_CONFIG,
    NavDestinations.PROVIDER_LIST,
    NavDestinations.DEFAULT_MODELS,
    NavDestinations.LOCAL_MODELS,
    NavDestinations.COMFY_HUB,
    NavDestinations.RECORDING_SETTINGS,
    NavDestinations.AGENT_BUDGET,
    NavDestinations.BUILTIN_TOOLS,
    NavDestinations.SKILLS_CONFIG,
    NavDestinations.MCP_SERVERS,
    NavDestinations.RAG_GLOBAL_CONFIG,
    NavDestinations.RAG_ADVANCED_KG,
    NavDestinations.LONG_TERM_MEMORY,
    NavDestinations.RAG_DEBUG,
    NavDestinations.TOKEN_USAGE,
    NavDestinations.SSH_CONFIG,
    NavDestinations.DESKTOP_SANDBOX,
    NavDestinations.NETWORK_ACCESS,
    NavDestinations.KEYCHAIN,
    NavDestinations.BACKGROUND_ACTIVITY,
    NavDestinations.CROSS_DEVICE_SYNC,
    NavDestinations.BACKUP_SETTINGS,
    NavDestinations.DEVELOPER,
)

private fun NavGraphBuilder.desktopSettingsDestinations(
    navigator: SettingsNavigator,
    graph: DesktopAppGraph,
    hostStoreOwner: ViewModelStoreOwner,
    themePreferenceStore: ThemePreferenceStore,
    keepAliveSnapshot: StateFlow<DesktopKeepAliveSnapshot>?,
    providerViewModel: ProviderSettingsViewModel,
    runtimeSettingsViewModel: DesktopAgentRuntimeSettingsViewModel,
    localProviderEntryState: State<ProviderLocalEntryState?>,
    onOpenLibraryMemory: () -> Unit,
    onOpenSession: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val graphKey = graph.paths.dataDir.path
    composablePage(NavDestinations.THEME_CONFIG) { entry ->
        navigator.Page(entry) {
            ThemeScreen(
                store = themePreferenceStore,
                onNavigateBack = { navigator.back() },
                onOpenWallpaper = { navigator.open(NavDestinations.WALLPAPER_SETTINGS) },
                wallpaperAssetStore = graph.platformServices.wallpaperAssetStore,
                dynamicColorAvailable = false,
            )
        }
    }

    composablePage(NavDestinations.WALLPAPER_SETTINGS) { entry ->
        navigator.Page(entry) {
            WallpaperSettingsScreen(
                themePreferenceStore = themePreferenceStore,
                wallpaperAssetStore = graph.platformServices.wallpaperAssetStore,
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.PROVIDER_LIST) { entry ->
        navigator.Page(entry) {
            ProviderListScreen(
                viewModel = providerViewModel,
                onNavigateBack = { navigator.back() },
                onAddProvider = { navigator.open(NavDestinations.providerForm()) },
                onEditProvider = { providerId -> navigator.open(NavDestinations.providerForm(providerId)) },
                onProviderModels = { providerId -> navigator.open(NavDestinations.providerModels(providerId)) },
                localEntry = localProviderEntryState.value,
                onOpenLocalModels = { navigator.open(NavDestinations.LOCAL_MODELS) },
            )
        }
    }

    composablePage(
        route = NavDestinations.PROVIDER_FORM,
        arguments = listOf(navArgument("providerId") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            val providerId = entry.arguments?.read { getStringOrNull("providerId") }
            var savedProviderId by remember(providerId) { mutableStateOf(providerId) }
            ProviderFormScreen(
                viewModel = providerViewModel,
                providerId = providerId,
                onNavigateBack = { navigator.back() },
                onNavigateToModels = {
                    val targetId = savedProviderId ?: providerId.orEmpty()
                    if (targetId.isNotBlank()) {
                        navigator.open(NavDestinations.providerModels(targetId)) {
                            popUpTo(NavDestinations.PROVIDER_FORM) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        navigator.back()
                    }
                },
                localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
                onSave = { protocolType, baseUrl, credential, model, name, _ ->
                    saveSharedProviderConfiguration(
                        providerManager = graph.providerManager,
                        existingProviderId = providerId,
                        protocolType = protocolType,
                        baseUrl = baseUrl,
                        credential = credential,
                        model = model,
                        name = name,
                        // 桌面端不暴露内置代理开关；传 null 保留既有提供商的 useBuiltInProxy，避免编辑后破坏回传手机的配置。
                        useBuiltInProxy = null,
                    ).also { savedProviderId = it }
                },
            )
        }
    }

    composablePage(
        route = NavDestinations.PROVIDER_MODELS,
        arguments = listOf(navArgument("providerId") { type = NavType.StringType }),
    ) { entry ->
        navigator.Page(entry) {
            val providerId = entry.arguments?.read { getStringOrNull("providerId") }.orEmpty()
            val providers by providerViewModel.providers.collectAsState()
            val providerName = remember(providers, providerId) {
                providers.firstOrNull { it.id == providerId }?.name.orEmpty()
            }
            ProviderModelsScreen(
                viewModel = providerViewModel,
                providerId = providerId,
                providerName = providerName,
                onNavigateBack = { navigator.back() },
                onEditProvider = { navigator.open(NavDestinations.providerForm(providerId)) },
                onOpenMediaModel = { modelId -> navigator.open(MediaSettingsRoutes.model(modelId)) },
                isTailnetProvider = false,
            )
        }
    }

    composablePage(NavDestinations.DEFAULT_MODELS) { entry ->
        navigator.Page(entry) {
            DefaultModelsScreen(
                viewModel = providerViewModel,
                onNavigateBack = { navigator.back() },
                onNavigateToMediaModels = { navigator.open(MediaSettingsRoutes.MODELS) },
            )
        }
    }

    composablePage(NavDestinations.LOCAL_MODELS) { entry ->
        navigator.Page(entry) {
            LocalModelsDesktopEntry(
                graph = graph,
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.TOKEN_USAGE) { entry ->
        navigator.Page(entry) {
            val tokenUsageViewModel: TokenUsageViewModel = viewModel(
                viewModelStoreOwner = hostStoreOwner,
                key = "desktop-settings-usage-$graphKey",
                factory = remember(graph) {
                    viewModelFactory { initializer { graph.platformServices.tokenUsageViewModel() } }
                },
            )
            TokenUsageScreen(
                viewModel = tokenUsageViewModel,
                onNavigateBack = { navigator.back() },
            )
        }
    }

    mediaSettingsDestinations(navigator)

    desktopAgentRuntimeDestination(
        navigator = navigator,
        route = NavDestinations.AGENT_BUDGET,
        section = AgentRuntimeSection.Budget,
        graph = graph,
        hostStoreOwner = hostStoreOwner,
        runtimeSettingsViewModel = runtimeSettingsViewModel,
    )
    desktopAgentRuntimeDestination(
        navigator = navigator,
        route = NavDestinations.BUILTIN_TOOLS,
        section = AgentRuntimeSection.BuiltinTools,
        graph = graph,
        hostStoreOwner = hostStoreOwner,
        runtimeSettingsViewModel = runtimeSettingsViewModel,
    )
    desktopAgentRuntimeDestination(
        navigator = navigator,
        route = NavDestinations.SKILLS_CONFIG,
        section = AgentRuntimeSection.SkillPacks,
        graph = graph,
        hostStoreOwner = hostStoreOwner,
        runtimeSettingsViewModel = runtimeSettingsViewModel,
    )
    desktopAgentRuntimeDestination(
        navigator = navigator,
        route = NavDestinations.MCP_SERVERS,
        section = AgentRuntimeSection.Mcp,
        graph = graph,
        hostStoreOwner = hostStoreOwner,
        runtimeSettingsViewModel = runtimeSettingsViewModel,
    )

    composablePage(NavDestinations.SKILL_STORE) { entry ->
        navigator.Page(entry) {
            val skillStoreViewModel: SkillStoreViewModel = viewModel(
                viewModelStoreOwner = hostStoreOwner,
                key = "desktop-settings-skill-store-$graphKey",
                factory = remember(graph) {
                    SkillStoreViewModel.factory(graph.wave4SysSync.skillStoreRepository, graph.skillCatalog)
                },
            )
            SkillStoreScreen(
                viewModel = skillStoreViewModel,
                onBack = { navigator.back() },
                onOpenSources = { navigator.open(NavDestinations.SKILL_STORE_SOURCES) },
            )
        }
    }

    composablePage(NavDestinations.SKILL_STORE_SOURCES) { entry ->
        navigator.Page(entry) {
            val skillStoreViewModel: SkillStoreViewModel = viewModel(
                viewModelStoreOwner = hostStoreOwner,
                key = "desktop-settings-skill-store-$graphKey",
                factory = remember(graph) {
                    SkillStoreViewModel.factory(graph.wave4SysSync.skillStoreRepository, graph.skillCatalog)
                },
            )
            SkillStoreSourcesScreen(
                viewModel = skillStoreViewModel,
                onBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.RAG_GLOBAL_CONFIG) { entry ->
        navigator.Page(entry) {
            val ragViewModel = rememberDesktopSettingsRagViewModel(hostStoreOwner, graph, graphKey)
            KnowledgeBaseSettingsScreen(
                viewModel = ragViewModel,
                providerSettingsViewModel = providerViewModel,
                onNavigateBack = { navigator.back() },
                onOpenDefaultModels = { navigator.open(NavDestinations.DEFAULT_MODELS) },
            )
        }
    }

    composablePage(NavDestinations.RAG_ADVANCED_KG) { entry ->
        navigator.Page(entry) {
            val ragViewModel = rememberDesktopSettingsRagViewModel(hostStoreOwner, graph, graphKey)
            KnowledgeGraphSettingsScreen(
                viewModel = ragViewModel,
                providerSettingsViewModel = providerViewModel,
                onNavigateBack = { navigator.back() },
                onNavigateToGraph = { navigator.open(NavDestinations.KNOWLEDGE_GRAPH) },
                onNavigateToDebug = { navigator.open(NavDestinations.RAG_DEBUG) },
            )
        }
    }

    composablePage(NavDestinations.LONG_TERM_MEMORY) { entry ->
        navigator.Page(entry) {
            val longTermMemoryViewModel: LongTermMemoryViewModel = viewModel(
                viewModelStoreOwner = hostStoreOwner,
                key = "desktop-settings-ltm-$graphKey",
                factory = remember(graph) {
                    LongTermMemoryViewModel.factory(graph.wave3, graph.database, graph.preferences)
                },
            )
            LongTermMemoryScreen(
                viewModel = longTermMemoryViewModel,
                onNavigateBack = { navigator.back() },
                onOpenLibrary = onOpenLibraryMemory,
            )
        }
    }

    composablePage(NavDestinations.RAG_DEBUG) { entry ->
        navigator.Page(entry) {
            val ragViewModel = rememberDesktopSettingsRagViewModel(hostStoreOwner, graph, graphKey)
            KnowledgeDebugSettingsScreen(
                viewModel = ragViewModel,
                providerSettingsViewModel = providerViewModel,
                onNavigateBack = { navigator.back() },
                onOpenVectorStats = { navigator.open(NavDestinations.RAG_VECTOR_STATS) },
            )
        }
    }

    composablePage(NavDestinations.RAG_VECTOR_STATS) { entry ->
        navigator.Page(entry) {
            val ragViewModel = rememberDesktopSettingsRagViewModel(hostStoreOwner, graph, graphKey)
            RagDebugScreen(
                viewModel = ragViewModel,
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.NETWORK_ACCESS) { entry ->
        navigator.Page(entry) {
            NetworkAccessSettingsScreen(
                access = graph.agentNetworkAccess,
                onBack = { navigator.back() },
                onOpenTailscale = {},
                onOpenBuiltInProxy = null,
            )
        }
    }

    composablePage(NavDestinations.DESKTOP_SANDBOX) { entry ->
        navigator.Page(entry) {
            DesktopSandboxSettingsScreen(
                graph = graph,
                onBack = { navigator.back() },
                onNotify = onNotify,
            )
        }
    }

    composablePage(NavDestinations.BACKGROUND_ACTIVITY) { entry ->
        navigator.Page(entry) {
            val sessionTitles = remember(graph) {
                graph.database.sessionDao().observeAll().map { rows ->
                    rows.associate { it.id to it.title }
                }
            }
            val liveKeepAlive = keepAliveSnapshot?.collectAsState()?.value ?: DesktopKeepAliveSnapshot()
            BackgroundActivitySettingsScreen(
                backgroundJobController = graph.backgroundJobManager,
                scheduledTaskController = graph.scheduledTaskController,
                sessionTitles = sessionTitles,
                onBack = { navigator.back() },
                onOpenSession = onOpenSession,
                desktopKeepAliveSlot = {
                    DesktopKeepAliveSettingsSection(
                        graph = graph,
                        snapshot = liveKeepAlive,
                        onNotify = onNotify,
                    )
                },
            )
        }
    }

    composablePage(NavDestinations.KEYCHAIN) { entry ->
        navigator.Page(entry) {
            DesktopKeychainScreen(
                graph = graph,
                onBack = { navigator.back() },
                onOpenEntry = { ref -> navigator.open(NavDestinations.keychainEntry(ref)) },
                onNewEntry = { navigator.open(NavDestinations.keychainEdit()) },
                sshRuntime = graph.wave2S2.ssh,
            )
        }
    }

    composablePage(NavDestinations.KEYCHAIN_SSH_KEYS) { entry ->
        navigator.Page(entry) {
            DesktopKeychainScreen(
                graph = graph,
                initialFilter = KeychainCategory.SSH_KEY,
                lockedFilter = KeychainCategory.SSH_KEY,
                onBack = { navigator.back() },
                onOpenEntry = { ref -> navigator.open(NavDestinations.keychainEntry(ref)) },
                onNewEntry = { navigator.open(NavDestinations.keychainEdit()) },
                sshRuntime = graph.wave2S2.ssh,
            )
        }
    }

    composablePage(
        route = NavDestinations.KEYCHAIN_ENTRY,
        arguments = listOf(navArgument("ref") { type = NavType.StringType }),
    ) { entry ->
        navigator.Page(entry) {
            val ref = entry.arguments?.read { getStringOrNull("ref") }.orEmpty()
            DesktopKeychainEntryScreen(
                graph = graph,
                ref = ref,
                onBack = { navigator.back() },
                onEdit = { editRef -> navigator.open(NavDestinations.keychainEdit(editRef)) },
                onOpenSettings = { link ->
                    desktopKeychainSettingsRoute(link)?.let { route -> navigator.open(route) }
                },
                sshRuntime = graph.wave2S2.ssh,
            )
        }
    }

    composablePage(
        route = NavDestinations.KEYCHAIN_EDIT,
        arguments = listOf(navArgument("ref") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            val ref = entry.arguments?.read { getStringOrNull("ref") }
            DesktopKeychainEditorScreen(
                graph = graph,
                ref = ref,
                onBack = { navigator.back() },
                onSaved = { saved ->
                    navigator.back()
                    if (ref != null && saved != ref) navigator.back()
                    if (saved != ref) navigator.open(NavDestinations.keychainEntry(saved))
                },
                sshRuntime = graph.wave2S2.ssh,
            )
        }
    }

    composablePage(NavDestinations.SSH_CONFIG) { entry ->
        navigator.Page(entry) {
            DesktopSshSettingsScreen(
                graph = graph,
                onBack = { navigator.back() },
                onOpenTerminal = { alias -> navigator.open("ssh_terminal/${encodeRouteComponent(alias)}") },
                onOpenSshKeys = { navigator.open(NavDestinations.KEYCHAIN_SSH_KEYS) },
                sshRuntime = graph.wave2S2.ssh,
                toolLiveOutputStore = graph.wave2S2.live,
                mountUserPromptHost = false,
            )
        }
    }

    composablePage(NavDestinations.CROSS_DEVICE_SYNC) { entry ->
        navigator.Page(entry) {
            CrossDeviceSyncScreen(
                controller = graph.syncSessionController,
                onNavigateBack = { navigator.back() },
                realtimeCoordinator = graph.realtimeSyncCoordinator,
                scannerContent = { invalidHint, onQrScanned ->
                    DesktopSyncQrScannerCard(
                        invalidCodeHint = invalidHint,
                        onQrScanned = onQrScanned,
                    )
                },
                onRequestHotspotSend = null,
            )
        }
    }

    composablePage(NavDestinations.BACKUP_SETTINGS) { entry ->
        navigator.Page(entry) {
            val backupViewModel: BackupViewModel = viewModel(
                viewModelStoreOwner = hostStoreOwner,
                key = "desktop-settings-backup-$graphKey",
                factory = remember(graph) {
                    BackupViewModel.desktopFactory(graph.wave4SysSync, graph.preferences, graph.secretStore)
                },
            )
            BackupSettingsScreen(
                onNavigateBack = { navigator.back() },
                viewModel = backupViewModel,
            )
        }
    }

    composablePage(NavDestinations.RECORDING_SETTINGS) { entry ->
        navigator.Page(entry) {
            RecordingDesktopSettingsEntry(
                runtime = graph.recordingRuntime,
                onBack = { navigator.back() },
                onQuickModels = { navigator.open(NavDestinations.DEFAULT_MODELS) },
                onLocalModels = { navigator.open(NavDestinations.LOCAL_MODELS) },
            )
        }
    }

    composablePage(NavDestinations.DEVELOPER) { entry ->
        navigator.Page(entry) {
            DeveloperRoute(
                store = graph.platformServices.developerModeStore,
                database = graph.database,
                onNavigateBack = { navigator.back() },
                onOpenVisualLab = { onNotify("视觉实验室为 Android 调试工具，桌面端已内置实时组件验收") },
            )
        }
    }
}

@Composable
private fun rememberDesktopSettingsRagViewModel(
    hostStoreOwner: ViewModelStoreOwner,
    graph: DesktopAppGraph,
    graphKey: String,
): RagViewModel = viewModel(
    viewModelStoreOwner = hostStoreOwner,
    key = "desktop-settings-rag-$graphKey",
    factory = remember(graph) {
        RagViewModel.factory(
            runtime = graph.wave3,
            database = graph.database,
            workspaceRepository = graph.indexedWorkspace,
            fileOperationRepository = graph.fileOperationRepository,
            preferences = graph.preferences,
            filesDir = graph.platformPaths.filesDir,
        )
    },
)

private fun NavGraphBuilder.desktopAgentRuntimeDestination(
    navigator: SettingsNavigator,
    route: String,
    section: AgentRuntimeSection,
    graph: DesktopAppGraph,
    hostStoreOwner: ViewModelStoreOwner,
    runtimeSettingsViewModel: DesktopAgentRuntimeSettingsViewModel,
) {
    val graphKey = graph.paths.dataDir.path
    composablePage(route) { entry ->
        navigator.Page(entry) {
            when (section) {
                AgentRuntimeSection.SkillPacks -> {
                    val skillStore = remember(graph) {
                        AgentSkillStore(
                            rootDir = graph.platformPaths.filesDir.resolve("agent_skills"),
                            settings = graph.preferences.open("infinity_settings"),
                        )
                    }
                    val agentSkillsViewModel: AgentSkillsViewModel = viewModel(
                        viewModelStoreOwner = hostStoreOwner,
                        key = "desktop-settings-agent-skills-$graphKey",
                        factory = remember(skillStore, graph) {
                            AgentSkillsViewModel.factory(
                                store = skillStore,
                                catalog = graph.skillCatalog,
                                remoteChanges = graph.settingsRemoteSyncBridge.changes("settings/skills"),
                            )
                        },
                    )
                    val skillCatalogViewModel: SkillCatalogViewModel = viewModel(
                        viewModelStoreOwner = hostStoreOwner,
                        key = "desktop-settings-skill-catalog-$graphKey",
                        factory = remember(graph) {
                            SkillCatalogViewModel.factory(
                                catalog = graph.skillCatalog,
                                resolveWorkspace = graph::resolveS2Workspace,
                            )
                        },
                    )
                    val storeUpdateCount by graph.wave4SysSync.skillStoreRepository.updateCount.collectAsState()
                    SkillsScreenHost(
                        section = section,
                        onNavigateBack = { navigator.back() },
                        agentSkillsViewModel = agentSkillsViewModel,
                        skillCatalogViewModel = skillCatalogViewModel,
                        storeUpdateCount = storeUpdateCount,
                        onOpenStore = { navigator.open(NavDestinations.SKILL_STORE) },
                    )
                }

                AgentRuntimeSection.Budget -> {
                    val budget by runtimeSettingsViewModel.budgetState.collectAsStateWithLifecycle()
                    SkillsScreenHost(
                        section = section,
                        onNavigateBack = { navigator.back() },
                        budgetState = budget,
                        onLoopLimitChange = runtimeSettingsViewModel::updateLoopLimit,
                        onTokenLimitChange = runtimeSettingsViewModel::updateTaskTokenLimit,
                        onRepeatLimitChange = runtimeSettingsViewModel::updateToolLoopRepeatLimit,
                        onRetryLimitChange = runtimeSettingsViewModel::updateStreamRetryLimit,
                        onResetConsent = runtimeSettingsViewModel::resetUnlimitedAutoConsent,
                    )
                }

                AgentRuntimeSection.BuiltinTools -> {
                    LaunchedEffect(runtimeSettingsViewModel) {
                        runtimeSettingsViewModel.ensureBuiltinToolsLoaded()
                    }
                    val builtinTools by runtimeSettingsViewModel.builtinTools.collectAsStateWithLifecycle()
                    val searchConfigViewModel: SearchConfigViewModel = viewModel(
                        viewModelStoreOwner = hostStoreOwner,
                        key = "desktop-settings-search-$graphKey",
                        factory = remember(graph) {
                            SearchConfigViewModel.factory(
                                preferences = graph.preferences.open("infinity_search"),
                                secretStore = graph.secretStore,
                            )
                        },
                    )
                    SkillsScreenHost(
                        section = section,
                        onNavigateBack = { navigator.back() },
                        searchConfigViewModel = searchConfigViewModel,
                        builtinTools = builtinTools,
                        onToggleTool = runtimeSettingsViewModel::toggleBuiltinTool,
                    )
                }

                AgentRuntimeSection.Mcp -> {
                    val mcpServers by runtimeSettingsViewModel.mcpServers.collectAsStateWithLifecycle()
                    val mcpConfigError by runtimeSettingsViewModel.mcpConfigError.collectAsStateWithLifecycle()
                    SkillsScreenHost(
                        section = section,
                        onNavigateBack = { navigator.back() },
                        mcpServers = mcpServers,
                        mcpConfigError = mcpConfigError,
                        onClearMcpConfigError = runtimeSettingsViewModel::clearMcpConfigError,
                        onToggleMcpServer = runtimeSettingsViewModel::toggleMcpServer,
                        onDeleteMcpServer = runtimeSettingsViewModel::deleteMcpServer,
                        onSyncMcpServer = runtimeSettingsViewModel::syncMcpServer,
                        onAddMcpServer = runtimeSettingsViewModel::addMcpServer,
                    )
                }
            }
        }
    }
}

private fun desktopKeychainSettingsRoute(link: KeychainSettingsLink): String? = when (link) {
    KeychainSettingsLink.SSH_HOSTS -> NavDestinations.SSH_CONFIG
    KeychainSettingsLink.PROVIDERS -> NavDestinations.PROVIDER_LIST
    KeychainSettingsLink.BUILTIN_TOOLS -> NavDestinations.BUILTIN_TOOLS
    KeychainSettingsLink.DEFAULT_MODELS -> NavDestinations.DEFAULT_MODELS
    KeychainSettingsLink.BACKUP -> NavDestinations.BACKUP_SETTINGS
    KeychainSettingsLink.MCP -> NavDestinations.MCP_SERVERS
    KeychainSettingsLink.TAILSCALE -> null
}

/**
 * 桌面端智能体运行设置 ViewModel：
 * 真实读写 `infinity_settings` 执行预算、[BuiltinToolPreferences]、[UnlimitedAutomationConsent]
 * 与 [DesktopAppGraph.skillRepository] / [DesktopAppGraph.mcpSkillRegistry] / [DesktopAppGraph.mcpConnectionSettings]。
 */
internal class DesktopAgentRuntimeSettingsViewModel(
    private val graph: DesktopAppGraph,
) : ViewModel() {
    private val prefs: KeyValueStore = graph.preferences.open("infinity_settings")
    private val mcpSyncErrors = mutableMapOf<String, String>()

    private val _budgetState = MutableStateFlow(readBudgetState())
    val budgetState: StateFlow<SkillsSettingsVisualState> = _budgetState.asStateFlow()

    private val _builtinTools = MutableStateFlow<List<BuiltinToolEntry>>(emptyList())
    val builtinTools: StateFlow<List<BuiltinToolEntry>> = _builtinTools.asStateFlow()

    private val _mcpServers = MutableStateFlow<List<McpServerEntry>>(emptyList())
    val mcpServers: StateFlow<List<McpServerEntry>> = _mcpServers.asStateFlow()

    private val _mcpConfigError = MutableStateFlow<McpServerConfigError?>(null)
    val mcpConfigError: StateFlow<McpServerConfigError?> = _mcpConfigError.asStateFlow()

    @Volatile
    private var builtinToolsRequested = false

    init {
        observeMcpServers()
        viewModelScope.launch {
            graph.settingsRemoteSyncBridge.changes("settings").collectLatest {
                _budgetState.value = readBudgetState()
                if (builtinToolsRequested) {
                    loadBuiltinTools()
                }
            }
        }
    }

    /** 仅在用户实际打开内置工具路由时于后台调度器按需解析 52 项工具双语文案与开关状态。 */
    fun ensureBuiltinToolsLoaded() {
        if (builtinToolsRequested && _builtinTools.value.isNotEmpty()) return
        builtinToolsRequested = true
        viewModelScope.launch(Dispatchers.Default) {
            loadBuiltinTools()
        }
    }

    fun updateLoopLimit(limit: Int) {
        val clamped = limit.coerceIn(0, 100)
        prefs.edit().putInt("loop_limit", clamped).apply()
        _budgetState.update { it.copy(loopLimit = clamped) }
    }

    fun updateTaskTokenLimit(value: Int) {
        val clamped = value.coerceIn(0, 10_000_000)
        prefs.edit().putInt("task_token_limit", clamped).apply()
        _budgetState.update { it.copy(tokenLimit = clamped) }
    }

    fun updateToolLoopRepeatLimit(value: Int) {
        val clamped = value.coerceIn(2, 20)
        prefs.edit().putInt("tool_loop_repeat_limit", clamped).apply()
        _budgetState.update { it.copy(repeatLimit = clamped) }
    }

    fun updateStreamRetryLimit(value: Int) {
        val clamped = value.coerceIn(0, MAX_STREAM_RETRY_LIMIT)
        prefs.edit().putInt(STREAM_RETRY_LIMIT_KEY, clamped).apply()
        _budgetState.update { it.copy(retryLimit = clamped) }
    }

    fun resetUnlimitedAutoConsent() {
        viewModelScope.launch {
            UnlimitedAutomationConsent(prefs).reset()
        }
    }

    fun toggleBuiltinTool(id: String) {
        _builtinTools.update { list ->
            val updated = list.map { entry ->
                if (entry.id == id) entry.copy(enabled = !entry.enabled) else entry
            }
            val enabled = updated.filter { it.enabled }.map { it.id }.toSet()
            prefs.edit()
                .putStringSet(BuiltinToolPreferences.ENABLED_KEY, enabled)
                .putStringSet(BuiltinToolPreferences.KNOWN_KEY, updated.map { it.id }.toSet())
                .apply()
            updated
        }
    }

    fun clearMcpConfigError() {
        _mcpConfigError.value = null
    }

    fun addMcpServer(
        name: String,
        url: String,
        type: String,
        bearerToken: String = "",
        onComplete: (Boolean) -> Unit = {},
    ) {
        val normalizedUrl = url.trim()
        val isStdio = type.equals("stdio", ignoreCase = true)
        if (!isStdio && bearerToken.isNotEmpty() && !McpEndpointPolicy.isValidBearerToken(bearerToken)) {
            _mcpConfigError.value = McpServerConfigError.BEARER_REQUIRED
            onComplete(false)
            return
        }
        if (name.isBlank() || !McpEndpointPolicy.isAllowed(type = type, url = normalizedUrl, allowStdio = true)) {
            _mcpConfigError.value = McpServerConfigError.INVALID_ENDPOINT
            onComplete(false)
            return
        }
        _mcpConfigError.value = null
        viewModelScope.launch {
            val server = McpServerEntity(
                id = "mcp_${IdGenerator.uuid()}",
                name = name.trim(),
                url = normalizedUrl,
                type = if (isStdio) "stdio" else "http",
            )
            var bearerSaved = false
            var serverSaved = false
            val success = try {
                if (!isStdio && bearerToken.isNotEmpty()) {
                    graph.mcpConnectionSettings.saveBearerToken(server.id, bearerToken)
                    bearerSaved = true
                    check(graph.mcpConnectionSettings.isAllowed(server.id, type, normalizedUrl))
                }
                graph.skillRepository.insertMcpServer(server)
                serverSaved = true
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _mcpConfigError.value = McpServerConfigError.SAVE_FAILED
                false
            } finally {
                if (bearerSaved && !serverSaved) {
                    withContext(NonCancellable) {
                        runCatching { graph.mcpConnectionSettings.removeBearerToken(server.id) }
                    }
                }
            }
            if (success && isStdio) {
                syncMcpServer(server.id)
            }
            onComplete(success)
        }
    }

    fun deleteMcpServer(id: String) {
        viewModelScope.launch {
            val server = _mcpServers.value.find { it.id == id } ?: return@launch
            graph.wave4SysSync.invalidateStdioMcpServer(id)
            graph.skillRepository.deleteMcpServer(
                McpServerEntity(
                    id = server.id,
                    name = server.name,
                    url = server.url,
                    type = server.type,
                    enabled = server.isEnabled,
                    callIntervalMs = server.callIntervalMs,
                    isDefault = server.isDefault,
                ),
            )
            if (graph.mcpConnectionSettings.hasBearerToken(id)) {
                try {
                    graph.mcpConnectionSettings.removeBearerToken(id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    _mcpConfigError.value = McpServerConfigError.SAVE_FAILED
                }
            }
        }
    }

    fun toggleMcpServer(id: String, enabled: Boolean) {
        viewModelScope.launch {
            graph.skillRepository.updateMcpServerEnabled(id, enabled)
            if (!enabled) {
                graph.wave4SysSync.invalidateStdioMcpServer(id)
            } else {
                val entry = _mcpServers.value.find { it.id == id }
                if (entry != null && entry.type.equals("stdio", ignoreCase = true) && entry.tools.isEmpty()) {
                    syncMcpServer(id)
                }
            }
        }
    }

    fun syncMcpServer(id: String) {
        viewModelScope.launch {
            if (_mcpServers.value.none { it.id == id }) return@launch
            val result = graph.mcpSkillRegistry.syncServer(id)
            val snapshots = graph.skillRepository.getMcpToolSnapshots(id)
            val error = (result as? McpSyncResult.Failure)?.code
            if (error == null) mcpSyncErrors.remove(id) else mcpSyncErrors[id] = error
            _mcpServers.update { list ->
                list.map { entry ->
                    if (entry.id == id) {
                        entry.copy(
                            isConnected = result is McpSyncResult.Success,
                            tools = snapshots.map { it.remoteToolName },
                            syncError = error,
                        )
                    } else entry
                }
            }
        }
    }

    private fun readBudgetState(): SkillsSettingsVisualState = SkillsSettingsVisualState(
        loopLimit = prefs.getInt("loop_limit", 50).coerceIn(0, 100),
        tokenLimit = prefs.getInt("task_token_limit", 0).coerceIn(0, 10_000_000),
        repeatLimit = prefs.getInt("tool_loop_repeat_limit", 3).coerceIn(2, 20),
        retryLimit = prefs.getInt(STREAM_RETRY_LIMIT_KEY, DEFAULT_STREAM_RETRY_LIMIT)
            .coerceIn(0, MAX_STREAM_RETRY_LIMIT),
    )

    private suspend fun loadBuiltinTools() {
        _builtinTools.value = withContext(Dispatchers.Default) {
            DESKTOP_BUILTIN_TOOL_SPECS.map { (id, titleRes, descRes) ->
                BuiltinToolEntry(
                    id = id,
                    name = getString(titleRes),
                    description = getString(descRes),
                    enabled = BuiltinToolPreferences.isEnabled(prefs, id),
                )
            }
        }
    }

    private fun observeMcpServers() {
        viewModelScope.launch {
            val chromeDesc = runCatching { getString(Res.string.desktop_mcp_chrome_desc) }.getOrNull()
            graph.skillRepository.getAllMcpServers().collectLatest { entities ->
                _mcpServers.value = entities.map { entity ->
                    val snapshots = graph.skillRepository.getMcpToolSnapshots(entity.id)
                    val supported = graph.mcpConnectionSettings.isAllowed(entity.id, entity.type, entity.url)
                    val isChromePreset = entity.id == DesktopChromeMcpPreset.SERVER_ID ||
                        entity.url.contains("chrome-devtools-mcp", ignoreCase = true)
                    McpServerEntry(
                        id = entity.id,
                        name = entity.name,
                        url = entity.url,
                        type = entity.type,
                        isConnected = supported && snapshots.isNotEmpty(),
                        isEnabled = entity.enabled,
                        isDefault = entity.isDefault,
                        callIntervalMs = entity.callIntervalMs,
                        tools = snapshots.map { it.remoteToolName },
                        isSupported = supported,
                        syncError = mcpSyncErrors[entity.id],
                        isPreset = entity.id == DesktopChromeMcpPreset.SERVER_ID,
                        subtitleHint = if (isChromePreset) chromeDesc else null,
                        helperUrl = if (isChromePreset) DesktopChromeMcpPreset.REMOTE_DEBUGGING_URL else null,
                    )
                }
            }
        }
    }

    companion object {
        internal val DESKTOP_BUILTIN_TOOL_SPECS: List<Triple<String, StringResource, StringResource>> = listOf(
            Triple("web_search", Res.string.skill_web_search, Res.string.skill_web_search_desc),
            Triple("view_media", Res.string.skill_view_media, Res.string.skill_view_media_desc),
            Triple("ask_user", Res.string.ask_user_tool_name, Res.string.ask_user_tool_description),
            Triple("web_fetch", Res.string.skill_web_fetch, Res.string.skill_web_fetch_desc),
            Triple("calculator", Res.string.skill_calculator, Res.string.skill_calculator_desc),
            Triple("image_generation", Res.string.skill_image_generation, Res.string.skill_image_generation_desc),
            Triple("speech_generation", Res.string.skill_speech_generation, Res.string.skill_speech_generation_desc),
            Triple("music_generation", Res.string.skill_music_generation, Res.string.skill_music_generation_desc),
            Triple("video_generation", Res.string.skill_video_generation, Res.string.skill_video_generation_desc),
            Triple("file_read", Res.string.skill_file_read, Res.string.skill_file_read_desc),
            Triple("file_write", Res.string.skill_file_write, Res.string.skill_file_write_desc),
            Triple("file_list", Res.string.skill_file_list, Res.string.skill_file_list_desc),
            Triple("file_search", Res.string.skill_file_search, Res.string.skill_file_search_desc),
            Triple("file_diff", Res.string.skill_file_diff, Res.string.skill_file_diff_desc),
            Triple("file_patch", Res.string.skill_file_patch, Res.string.skill_file_patch_desc),
            Triple("create_file", Res.string.skill_create_file, Res.string.skill_create_file_desc),
            Triple("create_directory", Res.string.skill_create_directory, Res.string.skill_create_directory_desc),
            Triple("move_file", Res.string.skill_move_file, Res.string.skill_move_file_desc),
            Triple("delete_file", Res.string.skill_delete_file, Res.string.permanent_delete_tool_description),
            Triple("exec_js", Res.string.skill_exec_js, Res.string.skill_exec_js_desc),
            Triple("run_script", Res.string.skill_run_script, Res.string.skill_run_script_desc),
            Triple("shell_exec", Res.string.skill_shell_exec, Res.string.skill_shell_exec_desc),
            Triple("python_exec", Res.string.skill_python_exec, Res.string.skill_python_exec_desc),
            Triple("python_sandbox", Res.string.skill_python_sandbox, Res.string.skill_python_sandbox_desc),
            Triple("media_fetch", Res.string.skill_media_fetch, Res.string.skill_media_fetch_desc),
            Triple("state_define", Res.string.state_tool_define, Res.string.state_tool_define_desc),
            Triple("state_update", Res.string.state_tool_update, Res.string.state_tool_update_desc),
            Triple("state_get", Res.string.state_tool_get, Res.string.state_tool_get_desc),
            Triple("state_remove", Res.string.state_tool_remove, Res.string.state_tool_remove_desc),
            Triple("production_define", Res.string.production_tool_define, Res.string.production_tool_define_desc),
            Triple("production_attach", Res.string.production_tool_attach, Res.string.production_tool_attach_desc),
            Triple("production_get", Res.string.production_tool_get, Res.string.production_tool_get_desc),
            Triple("production_update", Res.string.production_tool_update, Res.string.production_tool_update_desc),
            Triple("production_remove", Res.string.production_tool_remove, Res.string.production_tool_remove_desc),
            Triple("initialize_plan", Res.string.skill_initialize_plan, Res.string.skill_initialize_plan_desc),
            Triple("update_plan", Res.string.skill_update_plan, Res.string.skill_update_plan_desc),
            Triple("get_plan", Res.string.skill_get_plan, Res.string.skill_get_plan_desc),
            Triple("drop_plan", Res.string.skill_drop_plan, Res.string.skill_drop_plan_desc),
            Triple("canvas_create", Res.string.canvas_tool_create, Res.string.canvas_tool_create_description),
            Triple("canvas_update", Res.string.canvas_tool_update, Res.string.canvas_tool_update_description),
            Triple("canvas_read", Res.string.canvas_tool_read, Res.string.canvas_tool_read_description),
            Triple("canvas_list", Res.string.canvas_tool_list, Res.string.canvas_tool_list_description),
            Triple("artifact_publish", Res.string.artifact_tool_publish, Res.string.artifact_tool_publish_description),
            Triple("artifact_list", Res.string.artifact_tool_list, Res.string.artifact_tool_list_description),
            Triple("agent_task", Res.string.skill_agent_task, Res.string.skill_agent_task_desc),
            Triple("theater_query", Res.string.theater_tool_query, Res.string.theater_tool_query_desc),
            Triple("theater_character", Res.string.theater_tool_character, Res.string.theater_tool_character_desc),
            Triple("theater_persona", Res.string.theater_tool_persona, Res.string.theater_tool_persona_desc),
            Triple("theater_lorebook", Res.string.theater_tool_lorebook, Res.string.theater_tool_lorebook_desc),
            Triple("theater_room", Res.string.theater_tool_room, Res.string.theater_tool_room_desc),
            Triple("theater_media", Res.string.theater_tool_media, Res.string.theater_tool_media_desc),
            Triple("theater_admin", Res.string.theater_tool_admin, Res.string.theater_tool_admin_desc),
        )

        fun factory(graph: DesktopAppGraph): ViewModelProvider.Factory = viewModelFactory {
            initializer { DesktopAgentRuntimeSettingsViewModel(graph) }
        }
    }
}

/** 桌面端导出诊断日志的执行结果，用于区分无会话、用户取消、成功落盘与异常失败。 */
internal sealed interface DesktopDiagnosticsExportResult {
    data object NoSession : DesktopDiagnosticsExportResult
    data object Cancelled : DesktopDiagnosticsExportResult
    data class Exported(val path: String) : DesktopDiagnosticsExportResult
    data object Failed : DesktopDiagnosticsExportResult
}

/** 按 `updatedAt` 降序选出最新的用户会话（排除 `__system__` 资料库等内部系统会话）。 */
internal suspend fun selectLatestDiagnosticsSessionId(graph: DesktopAppGraph): String? =
    graph.database.sessionDao().getAll()
        .asSequence()
        .filterNot(::isSystemSession)
        .sortedByDescending { it.updatedAt }
        .firstOrNull()
        ?.id

/** 导出最近活跃会话的脱敏诊断日志；无可用会话时不弹保存框、不写出空文件。 */
internal suspend fun exportLatestDesktopDiagnostics(
    graph: DesktopAppGraph,
    chooseTarget: suspend () -> String?,
): DesktopDiagnosticsExportResult {
    val latestId = withContext(Dispatchers.IO) {
        runCatching { selectLatestDiagnosticsSessionId(graph) }
    }.getOrElse { return DesktopDiagnosticsExportResult.Failed }
        ?: return DesktopDiagnosticsExportResult.NoSession
    val content = withContext(Dispatchers.IO) {
        runCatching { graph.platformServices.diagnosticsExporter.exportNdjson(latestId) }.getOrNull()
    }?.takeIf { it.isNotBlank() } ?: return DesktopDiagnosticsExportResult.Failed
    val target = withContext(Dispatchers.IO) { chooseTarget() }
        ?: return DesktopDiagnosticsExportResult.Cancelled
    val exportedPath = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = resolveDesktopLocalTargetFile(target) ?: return@runCatching null
            writeDesktopTextAtomically(destFile, content)
            destFile.absolutePath
        }.getOrNull()
    }
    return if (exportedPath != null) {
        DesktopDiagnosticsExportResult.Exported(exportedPath)
    } else {
        DesktopDiagnosticsExportResult.Failed
    }
}

/** 解析桌面端导出路径，兼容普通文件系统路径与 `file:` URI。 */
fun resolveDesktopLocalTargetFile(pathOrUri: String): File? {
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

/** 自动创建父目录并经同目录临时文件原子替换写入 UTF-8 文本，防止半写损坏。 */
fun writeDesktopTextAtomically(destination: File, content: String) {
    val absoluteDest = destination.absoluteFile
    val parent = absoluteDest.parentFile ?: throw IllegalArgumentException("导出路径缺少父目录")
    Files.createDirectories(parent.toPath())
    val tempPath = Files.createTempFile(parent.toPath(), ".infinity-export-", ".tmp")
    var moved = false
    try {
        Files.writeString(tempPath, content, Charsets.UTF_8)
        try {
            Files.move(
                tempPath,
                absoluteDest.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                tempPath,
                absoluteDest.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
        moved = true
    } finally {
        if (!moved) {
            runCatching { Files.deleteIfExists(tempPath) }
        }
    }
}
