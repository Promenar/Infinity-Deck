package com.promenar.infinity.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.promenar.infinity.ui.runtime.Destination
import com.promenar.infinity.ui.runtime.RuntimeHost
import com.promenar.infinity.ui.runtime.RuntimeSources
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.onboarding.OnboardingLanguageSelectionCoordinator
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.isSuccessfulOnboardingAssistant
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabScaffold
import com.promenar.infinity.ui.chat.ChatRoute
import com.promenar.infinity.ui.hub.AgentEditScreen
import com.promenar.infinity.ui.hub.hubThreePaneAvailable
import com.promenar.infinity.ui.rag.DocEditorScreen
import com.promenar.infinity.ui.rag.KnowledgeBaseSettingsScreen
import com.promenar.infinity.ui.rag.KnowledgeDebugSettingsScreen
import com.promenar.infinity.ui.rag.KnowledgeGraphScreen
import com.promenar.infinity.ui.rag.KnowledgeGraphSettingsScreen
import com.promenar.infinity.ui.rag.RagDebugScreen
import com.promenar.infinity.ui.rememberMainTabsState
import com.promenar.infinity.ui.settings.AgentRuntimeSection
import com.promenar.infinity.ui.settings.BackupSettingsScreen
import com.promenar.infinity.ui.settings.DefaultModelsScreen
import com.promenar.infinity.ui.settings.LocalModelsScreen
import com.promenar.infinity.ui.settings.ProviderFormScreen
import com.promenar.infinity.ui.settings.ProviderListScreen
import com.promenar.infinity.ui.settings.ProviderModelsScreen
import com.promenar.infinity.ui.settings.SettingsViewModel
import com.promenar.infinity.ui.settings.SkillsScreen
import com.promenar.infinity.ui.settings.ThemeScreen
import com.promenar.infinity.ui.settings.TokenUsageScreen
import com.promenar.infinity.ui.settings.mediaSettingsDestinations
import com.promenar.infinity.ui.settings.settingsTwoPaneAvailable
import com.promenar.infinity.ui.welcome.OnboardingRoute
import com.promenar.infinity.ui.welcome.offersOnboardingLinux
import com.promenar.infinity.util.LocaleController
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InfinityNavGraph(
    navController: NavHostController,
    startDestination: String = NavDestinations.WELCOME,
    onboardingStateStore: OnboardingStateStore? = null,
    onboardingModelsOverride: List<ModelInfo>? = null,
    forceLocalProbeFailureForTesting: Boolean = false,
    openGenerationRequest: OpenGenerationRequest? = null,
    onOpenGenerationConsumed: (String) -> Boolean = { false },
    chatDestination: ChatDestination = { sessionId, onNavigateBack, onNavigateToSession, onOpenDefaultModels, onOpenKnowledgeGraph, onOpenSubagent, onOpenTailscaleSettings ->
        ChatRoute(
            sessionId = sessionId,
            onNavigateBack = onNavigateBack,
            onNavigateToSession = onNavigateToSession,
            onOpenDefaultModels = onOpenDefaultModels,
            onOpenKnowledgeGraph = onOpenKnowledgeGraph,
            onOpenSubagent = onOpenSubagent,
            onOpenTailscaleSettings = onOpenTailscaleSettings,
        )
    },
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val onboardingStore = remember(app, onboardingStateStore) {
        onboardingStateStore ?: OnboardingStateStore(app, linuxOffered = app.offersOnboardingLinux())
    }
    val onboardingState by onboardingStore.state.collectAsState()
    val languageSelection = remember(context, onboardingStore) {
        OnboardingLanguageSelectionCoordinator(
            stateStore = onboardingStore,
            currentLanguage = { LocaleController.getSavedLanguage(context) },
            persistLanguage = { LocaleController.persistLanguage(context, it) },
            applyLanguage = { LocaleController.applyLanguage(context, it) },
        )
    }

    LaunchedEffect(onboardingStore, onboardingState.step) {
        if (onboardingState.step == OnboardingStep.FIRST_CHAT) {
            app.chatStore.state.collect { chatState ->
                chatState.sessions.firstOrNull {
                    it.id.isNotBlank() && it.messages.any(::isSuccessfulOnboardingAssistant)
                }?.let { onboardingStore.recordFirstChatResult(it.id, assistantSucceeded = true) }
            }
        }
    }

    LaunchedEffect(onboardingState.step) {
        if (onboardingState.step == OnboardingStep.RECORDING_SETUP &&
            navController.currentDestination?.route != NavDestinations.RECORDING_SETUP
        ) {
            navController.navigate(NavDestinations.RECORDING_SETUP) { launchSingleTop = true }
        }
    }

    LaunchedEffect(openGenerationRequest, onboardingState.step) {
        val request = openGenerationRequest ?: return@LaunchedEffect
        if (onboardingState.step != OnboardingStep.COMPLETED) return@LaunchedEffect
        navController.navigate(NavDestinations.chatHero(request.sessionId)) {
            launchSingleTop = true
        }
        onOpenGenerationConsumed(request.requestId)
    }

    val mainTabs = rememberMainTabsState()
    val openLibraryMemory: () -> Unit = remember(mainTabs, navController) {
        {
            mainTabs.openLibrary(LibraryPageKeys.MEMORY)
            navController.popBackStack(NavDestinations.MAIN_TAB_SCAFFOLD, inclusive = false)
        }
    }
    val configuration = LocalConfiguration.current
    val settingsTwoPane = settingsTwoPaneAvailable(configuration.screenWidthDp, configuration.screenHeightDp)
    // 窗口变宽：设置标签打开的整页设置子页收回到设置右列，主导航回到主标签页。
    LaunchedEffect(settingsTwoPane) {
        if (!settingsTwoPane || mainTabs.selectedTab != AppTab.SETTINGS) return@LaunchedEffect
        val pages = NavControllerSettingsBackStack(navController).takeSettingsPagesAboveMainTabs() ?: return@LaunchedEffect
        mainTabs.settingsStack = pages
        mainTabs.settingsLastRoot = pages.first()
    }
    val hubThreePane = hubThreePaneAvailable(configuration.screenWidthDp, configuration.screenHeightDp)
    // 窗口变宽（展开折叠屏）：对话页打开的整页会话收进首页会话列，主导航回到主标签页。
    LaunchedEffect(hubThreePane) {
        if (!hubThreePane || mainTabs.selectedTab != AppTab.CHAT) return@LaunchedEffect
        val pages = NavControllerSettingsBackStack(navController).takeHubPagesAboveMainTabs() ?: return@LaunchedEffect
        mainTabs.restoreHubStack(pages)
    }
    // 窗口变宽（展开折叠屏）：剧场打开的整页房间、建房页或角色/世界书编辑页收回剧场双栏右列。
    LaunchedEffect(settingsTwoPane) {
        if (!settingsTwoPane || mainTabs.selectedTab != AppTab.THEATER) return@LaunchedEffect
        val route = NavControllerSettingsBackStack(navController).takeTheaterPageAboveMainTabs() ?: return@LaunchedEffect
        when (val target = parseTheaterPaneTarget(route)) {
            is TheaterPaneTarget.Room -> {
                mainTabs.theaterRoomId = target.sessionId
                mainTabs.theaterDetailRoute = null
            }
            is TheaterPaneTarget.CreateRoom,
            is TheaterPaneTarget.CreateNovelRoom,
            is TheaterPaneTarget.EditCharacter,
            is TheaterPaneTarget.EditLorebook,
            is TheaterPaneTarget.EditScene,
            -> {
                mainTabs.theaterDetailRoute = route
            }
            null -> Unit
        }
    }
    // 首页会话列：会话与子代理查看页在列内切换，其余页面（默认模型、知识图谱、Linux 等）仍由主导航整页打开。
    val hubPaneGraph: NavGraphBuilder.(HubPaneNavigator) -> Unit = remember(navController, chatDestination, app) {
        { navigator -> hubPaneDestinations(navigator, navController, chatDestination, app) }
    }

    val openTheaterStudioSession: (String, Boolean) -> Unit = remember(navController, app, mainTabs, hubThreePane) {
        { studioSessionId, openProductionPanel ->
            if (openProductionPanel) {
                app.chatInspectorPreferenceStore.requestOpenPage(
                    studioSessionId,
                    com.promenar.infinity.ui.chat.ChatPage.Production,
                )
            }
            if (hubThreePane) {
                mainTabs.selectTab(AppTab.CHAT)
                mainTabs.restoreHubStack(listOf(NavDestinations.chatHero(studioSessionId)))
                navController.popBackStack(NavDestinations.MAIN_TAB_SCAFFOLD, inclusive = false)
            } else {
                navController.navigate(NavDestinations.chatHero(studioSessionId)) {
                    launchSingleTop = true
                }
            }
        }
    }

    // 页面层级导航统一用视差推入：新页整页从右缘推入，旧页左移并压暗；返回反向。内屏同样按全宽推入。
    CompositionLocalProvider(
        com.promenar.infinity.ui.story.LocalTheaterOpenChatNavigator provides openTheaterStudioSession,
    ) {
    val destination by navController.currentBackStackEntryAsState()
    RuntimeHost(
        key = app,
        compact = configuration.screenWidthDp < 600,
        mergedRail = mainTabs.hubExpanded,
        fromHeader = destination?.destination?.route == NavDestinations.CHAT_HERO,
        enabled = onboardingState.step == OnboardingStep.COMPLETED,
        load = {
            RuntimeSources(
                app, app.generationCoordinator, app.generationInteractions, app.database.sessionDao(),
                app.backgroundJobController, app.scheduledTaskController, app.remoteTransferManager,
                app.crossDeviceSyncController.state, app.realtimeSyncCoordinator.status,
                app.localInferenceRuntimeGate.createIfAvailable { app.localInferenceEngine },
                app.vectorizationQueueState, app.realtimeSyncCoordinator,
                app.database.mediaGenerationDao(), app.recordingActivity,
            )
        },
        navigate = { target, route ->
            fun home() {
                if (navController.currentDestination?.route != NavDestinations.MAIN_TAB_SCAFFOLD)
                    navController.popBackStack(NavDestinations.MAIN_TAB_SCAFFOLD, false)
            }
            when (target) {
                Destination.RECORDING -> { home(); mainTabs.collapseHub(); mainTabs.selectTab(AppTab.RECORDING) }
                Destination.SESSION -> if (hubThreePane) {
                    home()
                    mainTabs.selectTab(AppTab.CHAT)
                    mainTabs.restoreHubStack(listOf(NavDestinations.chatHero(route)))
                } else if (navController.currentBackStackEntry?.arguments?.getString("sessionId") != route ||
                    navController.currentDestination?.route != NavDestinations.CHAT_HERO) {
                    navController.navigate(NavDestinations.chatHero(route))
                }
                Destination.SETTINGS -> if (settingsTwoPane) {
                    home()
                    mainTabs.selectTab(AppTab.SETTINGS)
                    mainTabs.settingsLastRoot = route
                    mainTabs.settingsStack = listOf(route)
                } else navController.navigate(route)
                Destination.LIBRARY, Destination.TRANSFERS -> {
                    home()
                    mainTabs.collapseHub()
                    mainTabs.openLibrary(if (target == Destination.LIBRARY) LibraryPageKeys.OVERVIEW else LibraryPageKeys.TRANSFERS)
                }
            }
        },
    ) {
    AndroidQuickFinder(app, navController, mainTabs, startDestination) {
        composablePage(NavDestinations.RECORDING_SETUP) {
            com.promenar.infinity.recording.RecordingSetupPage(onFinish = {
                if (onboardingStore.completeRecordingSetup() || onboardingStore.state.value.step == OnboardingStep.COMPLETED) {
                    if (navController.previousBackStackEntry == null) {
                        navController.navigate(NavDestinations.MAIN_TAB_SCAFFOLD) {
                            popUpTo(NavDestinations.RECORDING_SETUP) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else navController.popBackStack()
                }
            })
        }

        composablePage(NavDestinations.WELCOME) {
            OnboardingRoute(
                store = onboardingStore,
                languageSelection = languageSelection,
                navController = navController,
                modelsOverride = onboardingModelsOverride,
                forceLocalProbeFailureForTesting = forceLocalProbeFailureForTesting,
            )
        }

        composablePage(NavDestinations.MAIN_TAB_SCAFFOLD) {
            MainTabScaffold(
                onNavigateToSecondary = { route ->
                    navController.navigate(route)
                },
                onNavigateToAgentEdit = { agentId ->
                    navController.navigate(NavDestinations.agentEdit(agentId))
                },
                onNavigateToChat = { sessionId ->
                    navController.navigate(NavDestinations.chatHero(sessionId))
                },
                state = mainTabs,
                settingsPaneGraph = { navigator -> settingsDestinations(navigator, openLibraryMemory) },
                hubPaneGraph = hubPaneGraph,
            )
        }

        composablePage(
            route = NavDestinations.CHAT_HERO,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getString("sessionId") ?: ""
            ChatHeroDestination(
                sessionId = sessionId,
                navController = navController,
                chatDestination = chatDestination,
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onNavigateToSession = { branchedSessionId ->
                    navController.navigate(NavDestinations.chatHero(branchedSessionId)) {
                        launchSingleTop = true
                    }
                },
                onOpenSubagent = { owner, stepId, index -> navController.navigate(NavDestinations.subagentViewer(owner, stepId, index)) },
            )
        }

        composablePage(
            route = NavDestinations.SUBAGENT_VIEWER_ROUTE,
            arguments = SharedSubagentViewerArguments,
        ) { backStackEntry ->
            SubagentViewerDestination(app, backStackEntry, onBack = { navController.popBackStackFrom(backStackEntry) })
        }

        composablePage(
            route = NavDestinations.AGENT_EDIT,
            arguments = listOf(navArgument("agentId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val agentId = backStackEntry.arguments?.getString("agentId") ?: ""
            AgentEditScreen(
                agentId = agentId,
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onNavigateToSkills = { navController.navigate(NavDestinations.SKILLS_CONFIG) { launchSingleTop = true } },
                onNavigateToKnowledgeSettings = {
                    navController.navigate(NavDestinations.RAG_GLOBAL_CONFIG) { launchSingleTop = true }
                },
            )
        }

        composablePage(
            route = NavDestinations.DOC_EDITOR,
            arguments = listOf(
                navArgument("workspaceRootUuid") { type = NavType.StringType },
                navArgument("docId") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val workspaceRootUuid = backStackEntry.arguments?.getString("workspaceRootUuid") ?: ""
            val docId = backStackEntry.arguments?.getString("docId") ?: ""
            DocEditorScreen(
                workspaceRootUuid = workspaceRootUuid,
                docId = docId,
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }

        composablePage(
            route = NavDestinations.LIBRARY_DOCUMENT,
            arguments = listOf(navArgument("docId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId") ?: ""
            com.promenar.infinity.ui.library.LibraryDocumentRoute(
                documentId = docId,
                onBack = { navController.popBackStackFrom(backStackEntry) },
                onNavigateToSecondary = { route -> navController.navigate(route) { launchSingleTop = true } },
                onOpenSession = { sessionId -> navController.navigate(NavDestinations.chatHero(sessionId)) },
            )
        }

        settingsDestinations(SettingsNavigator(navController), openLibraryMemory)

        composablePage(
            route = NavDestinations.LAB_VERSION,
            arguments = listOf(
                navArgument("versionId") { type = NavType.StringType },
                navArgument("record") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { backStackEntry ->
            com.promenar.infinity.ui.lab.LabVersionScreen(
                versionId = backStackEntry.arguments?.getString("versionId").orEmpty(),
                record = backStackEntry.arguments?.getBoolean("record") ?: false,
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }

        composablePage(
            route = NavDestinations.KNOWLEDGE_GRAPH_ROUTE,
            arguments = listOf(navArgument("query") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            KnowledgeGraphScreen(
                initialQuery = backStackEntry.arguments?.getString("query"),
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onOpenSession = { sessionId -> navController.navigate(NavDestinations.chatHero(sessionId)) },
            )
        }

        composablePage(
            NavDestinations.LINUX_TERMINAL,
            arguments = listOf("session", "dir", "cmd").map { name ->
                navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null }
            },
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val command = args?.getString("cmd")
            val request = args?.getString("session")?.let {
                com.promenar.infinity.ui.linux.terminal.LinuxTerminalRequest(com.promenar.infinity.domain.linux.LinuxTerminalLocation.SessionWorkspace(it), command)
            } ?: args?.getString("dir")?.let {
                com.promenar.infinity.ui.linux.terminal.LinuxTerminalRequest(com.promenar.infinity.domain.linux.LinuxTerminalLocation.Directory(it), command)
            }
            com.promenar.infinity.ui.linux.terminal.LinuxTerminalScreen(
                request = request,
                onBack = { navController.popBackStackFrom(backStackEntry) },
                onOpenEnvironment = { navController.navigate(NavDestinations.LINUX_ENVIRONMENT) },
            )
        }

        composablePage(
            NavDestinations.COMMAND_OUTPUT,
            arguments = listOf("sessionId", "messageId", "toolCallId").map { navArgument(it) { type = NavType.StringType } },
        ) { backStackEntry ->
            val args = requireNotNull(backStackEntry.arguments)
            com.promenar.infinity.ui.linux.output.CommandOutputScreen(
                source = com.promenar.infinity.ui.linux.output.CommandOutputSource(
                    sessionId = requireNotNull(args.getString("sessionId")),
                    messageId = requireNotNull(args.getString("messageId")),
                    toolCallId = requireNotNull(args.getString("toolCallId")),
                ),
                onBack = { navController.popBackStackFrom(backStackEntry) },
                onRerunInTerminal = { command, sessionId -> navController.navigate(NavDestinations.linuxTerminal(sessionId = sessionId, command = command)) },
            )
        }

        composablePage(NavDestinations.SSH_TERMINAL) { entry ->
            val alias = entry.arguments?.getString("alias").orEmpty()
            com.promenar.infinity.ui.ssh.SshTerminalScreen(alias, onBack = { navController.popBackStackFrom(entry) })
        }

        composablePage(
            route = NavDestinations.THEATER_ROOM,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getString("sessionId").orEmpty()
            com.promenar.infinity.ui.story.TheaterRoomRoute(
                sessionId = sessionId,
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onOpenDefaultModels = {
                    navController.navigate(NavDestinations.DEFAULT_MODELS) { launchSingleTop = true }
                },
                onOpenRoom = { newRoomId ->
                    mainTabs.theaterRoomId = newRoomId
                    navController.navigate(NavDestinations.theaterRoom(newRoomId)) { launchSingleTop = true }
                },
            )
        }

        composablePage(NavDestinations.THEATER_CREATE_ROOM) { backStackEntry ->
            com.promenar.infinity.ui.story.CreateTheaterRoomScreen(
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onRoomCreated = { roomId ->
                    mainTabs.theaterRoomId = roomId
                    mainTabs.theaterDetailRoute = null
                    mainTabs.selectTab(AppTab.THEATER)
                    if (settingsTwoPane) {
                        navController.popBackStackFrom(backStackEntry)
                    } else {
                        navController.navigate(NavDestinations.theaterRoom(roomId)) {
                            popUpTo(NavDestinations.THEATER_CREATE_ROOM) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }

        composablePage(NavDestinations.THEATER_CREATE_NOVEL_ROOM) { backStackEntry ->
            com.promenar.infinity.ui.story.TheaterNovelWhatIfWizardScreen(
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
                onRoomCreated = { roomId ->
                    mainTabs.theaterRoomId = roomId
                    mainTabs.theaterDetailRoute = null
                    mainTabs.selectTab(AppTab.THEATER)
                    if (settingsTwoPane) {
                        navController.popBackStackFrom(backStackEntry)
                    } else {
                        navController.navigate(NavDestinations.theaterRoom(roomId)) {
                            popUpTo(NavDestinations.THEATER_CREATE_NOVEL_ROOM) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }

        composablePage(
            route = NavDestinations.THEATER_CHARACTER_EDIT,
            arguments = listOf(navArgument("cardId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            com.promenar.infinity.ui.story.TheaterCharacterEditorScreen(
                cardId = backStackEntry.arguments?.getString("cardId"),
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }

        composablePage(
            route = NavDestinations.THEATER_PERSONA_EDIT,
            arguments = listOf(navArgument("personaId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            com.promenar.infinity.ui.story.TheaterPersonaEditorScreen(
                personaId = backStackEntry.arguments?.getString("personaId"),
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }

        composablePage(
            route = NavDestinations.THEATER_LOREBOOK_EDIT,
            arguments = listOf(navArgument("bookId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            com.promenar.infinity.ui.story.TheaterLorebookEditorScreen(
                bookId = backStackEntry.arguments?.getString("bookId"),
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }

        composablePage(
            route = NavDestinations.THEATER_SCENE_EDIT,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            com.promenar.infinity.ui.story.TheaterSceneEditorScreen(
                sceneId = backStackEntry.arguments?.getString("sceneId"),
                onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            )
        }
    }
    }
    }
}

/** 会话页：整页与首页会话列共用，差别只在返回、打开别的会话与子代理查看页的去向。 */
@Composable
private fun ChatHeroDestination(
    sessionId: String,
    navController: NavHostController,
    chatDestination: ChatDestination,
    onNavigateBack: () -> Unit,
    onNavigateToSession: (String) -> Unit,
    onOpenSubagent: (sessionId: String, stepId: String, index: Int) -> Unit,
) {
    val linuxNavigation = remember(navController, sessionId) {
        com.promenar.infinity.ui.linux.LinuxNavigation(
            openEnvironment = { navController.navigate(NavDestinations.LINUX_ENVIRONMENT) { launchSingleTop = true } },
            openCommandOutput = { messageId, toolCallId ->
                navController.navigate(NavDestinations.commandOutput(sessionId, messageId, toolCallId))
            },
        )
    }
    val sessionSettingsNavigation = remember(navController) {
        com.promenar.infinity.ui.chat.SessionSettingsNavigation(
            openSkills = { navController.navigate(NavDestinations.SKILLS_CONFIG) { launchSingleTop = true } },
            openNetworkAccess = { navController.navigate(NavDestinations.NETWORK_ACCESS) { launchSingleTop = true } },
            openAgentEdit = { agentId -> navController.navigate(NavDestinations.agentEdit(agentId)) { launchSingleTop = true } },
            openRemoteSettings = { link ->
                val route = when (link) {
                    com.promenar.infinity.ui.remote.RemoteSettingsLink.LINUX -> NavDestinations.LINUX_ENVIRONMENT
                    com.promenar.infinity.ui.remote.RemoteSettingsLink.TERMUX -> NavDestinations.TERMUX_CONFIG
                    com.promenar.infinity.ui.remote.RemoteSettingsLink.BACKGROUND -> NavDestinations.BACKGROUND_ACTIVITY
                    com.promenar.infinity.ui.remote.RemoteSettingsLink.BUILT_IN_PROXY -> NavDestinations.BUILT_IN_PROXY
                }
                navController.navigate(route) { launchSingleTop = true }
            },
            openRoute = { route -> navController.navigate(route) },
        )
    }
    // 对话“本轮用到的资料”的文档行：整页打开资料文档并定位到被引用的段落。
    val openLibraryDocument: (String, String?) -> Unit = remember(navController) {
        { documentId, chunkContent ->
            com.promenar.infinity.ui.library.LibraryLocateHandoff.put(documentId, chunkContent)
            navController.navigate(NavDestinations.libraryDocument(documentId))
        }
    }
    CompositionLocalProvider(
        com.promenar.infinity.ui.linux.LocalLinuxNavigation provides linuxNavigation,
        com.promenar.infinity.ui.chat.LocalSessionSettingsNavigation provides sessionSettingsNavigation,
        com.promenar.infinity.ui.library.LocalOpenLibraryDocument provides openLibraryDocument,
    ) {
        chatDestination(
            sessionId,
            onNavigateBack,
            { branchedSessionId -> if (branchedSessionId != sessionId) onNavigateToSession(branchedSessionId) },
            {
                navController.navigate(NavDestinations.DEFAULT_MODELS) {
                    launchSingleTop = true
                }
            },
            { query -> navController.navigate(NavDestinations.knowledgeGraph(query)) },
            onOpenSubagent,
            { navController.navigate(NavDestinations.TAILSCALE_CONFIG) { launchSingleTop = true } },
        )
    }
}

@Composable
private fun SubagentViewerDestination(app: InfinityApplication, backStackEntry: NavBackStackEntry, onBack: () -> Unit) {
    val owner = backStackEntry.arguments?.getString("sessionId").orEmpty()
    val stepId = backStackEntry.arguments?.getString("stepId").orEmpty()
    val index = backStackEntry.arguments?.getInt("index") ?: 0
    val initial = remember(owner, stepId) { app.subagentRunStore.snapshot(owner, stepId) }
    // 已结束的记录要从磁盘读取，读完之前不显示“记录不存在”。
    var loaded by remember(owner, stepId) { mutableStateOf(initial != null) }
    val batch by remember(owner, stepId) { app.subagentRunStore.observe(owner, stepId).onEach { loaded = true } }
        .collectAsState(initial = initial)
    val providerModels by ProviderManager.getInstance().providerModels.collectAsState()
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(com.promenar.infinity.ui.chat.LocalToolLiveOutput provides app.toolLiveOutputStore) {
        com.promenar.infinity.ui.chat.SubagentViewerScreen(
            batch = batch,
            loading = !loaded,
            index = index,
            modelName = { modelId ->
                com.promenar.infinity.ui.chat.resolveModelDisplayNames(modelId, emptyList(), providerModels)[modelId] ?: modelId
            },
            onBack = onBack,
            onStop = { run -> scope.launch { withContext(NonCancellable) { app.subagentControls.stop(owner, run.id) } } },
        )
    }
}

/** 首页会话列（内屏三列右列）的页面：会话打开别的会话换掉整列，子代理查看页压在会话之上。 */
private fun NavGraphBuilder.hubPaneDestinations(
    navigator: HubPaneNavigator,
    navController: NavHostController,
    chatDestination: ChatDestination,
    app: InfinityApplication,
) {
    composablePage(
        route = NavDestinations.CHAT_HERO,
        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
    ) { backStackEntry ->
        ChatHeroDestination(
            sessionId = backStackEntry.arguments?.getString("sessionId") ?: "",
            navController = navController,
            chatDestination = chatDestination,
            // 会话列的会话没有返回键；删除会话等收尾回到新建入口。
            onNavigateBack = navigator::clear,
            onNavigateToSession = navigator::openSession,
            onOpenSubagent = { owner, stepId, index -> navigator.open(NavDestinations.subagentViewer(owner, stepId, index)) },
        )
    }
    composablePage(route = NavDestinations.SUBAGENT_VIEWER_ROUTE, arguments = SharedSubagentViewerArguments) { backStackEntry ->
        SubagentViewerDestination(app, backStackEntry, onBack = navigator::back)
    }
}

/** “智能体运行”的四个页面：执行轮次与预算、内置工具、技能包、MCP 服务器。 */
private fun NavGraphBuilder.agentRuntimeDestination(navigator: SettingsNavigator, route: String, section: AgentRuntimeSection) {
    composablePage(route) { entry ->
        navigator.Page(entry) {
            SkillsScreen(
                onNavigateBack = { navigator.back() },
                section = section,
                onOpenStore = if (section == AgentRuntimeSection.SkillPacks) {
                    { navigator.open(NavDestinations.SKILL_STORE) }
                } else null,
            )
        }
    }
}

/**
 * 设置子页的注册：主导航（整页）与宽屏设置右列（[SettingsNavigator] 带 outside）共用。
 * 页面间跳转经 [navigator]，右列中打开终端、知识图谱与会话等整页内容时交给主导航；Linux 文件页留在右列。
 */
internal fun NavGraphBuilder.settingsDestinations(
    navigator: SettingsNavigator,
    /** 设置里长期记忆页的“在资料中管理”：切到资料页签的长期记忆。 */
    onOpenLibraryMemory: () -> Unit = {},
) {
    composablePage(NavDestinations.RAG_ADVANCED_KG) { entry ->
        navigator.Page(entry) {
            KnowledgeGraphSettingsScreen(
                onNavigateBack = { navigator.back() },
                onNavigateToGraph = { navigator.open(NavDestinations.KNOWLEDGE_GRAPH) },
                onNavigateToDebug = { navigator.open(NavDestinations.RAG_DEBUG) },
            )
        }
    }

    composablePage(NavDestinations.RAG_GLOBAL_CONFIG) { entry ->
        navigator.Page(entry) {
            KnowledgeBaseSettingsScreen(
                onNavigateBack = { navigator.back() },
                onOpenDefaultModels = { navigator.open(NavDestinations.DEFAULT_MODELS) },
            )
        }
    }

    composablePage(NavDestinations.LONG_TERM_MEMORY) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.memory.LongTermMemoryScreen(
                onNavigateBack = { navigator.back() },
                onOpenLibrary = onOpenLibraryMemory,
            )
        }
    }

    composablePage(NavDestinations.RAG_DEBUG) { entry ->
        navigator.Page(entry) {
            KnowledgeDebugSettingsScreen(
                onNavigateBack = { navigator.back() },
                onOpenVectorStats = { navigator.open(NavDestinations.RAG_VECTOR_STATS) },
            )
        }
    }

    composablePage(NavDestinations.RAG_VECTOR_STATS) { entry ->
        navigator.Page(entry) {
            RagDebugScreen(onNavigateBack = { navigator.back() })
        }
    }

    composablePage(
        route = NavDestinations.PROVIDER_FORM,
        arguments = listOf(
            navArgument("providerId") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) { backStackEntry ->
        navigator.Page(backStackEntry) {
            val app = LocalContext.current.applicationContext as InfinityApplication
            val providerId = backStackEntry.arguments?.getString("providerId")
            val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app))
            ProviderFormScreen(
                providerId = providerId,
                onNavigateBack = { navigator.back() },
                onOpenTailscaleSettings = { navigator.open(NavDestinations.TAILSCALE_CONFIG) { launchSingleTop = true } },
                onOpenBuiltInProxySettings = { navigator.open(NavDestinations.BUILT_IN_PROXY) { launchSingleTop = true } },
                onNavigateToModels = {
                    val pid = providerId ?: ""
                    navigator.open(NavDestinations.providerModels(pid)) {
                        popUpTo(NavDestinations.PROVIDER_FORM) { inclusive = true }
                        // 从模型页“编辑提供商”进入时，保存后回到原模型页而不是再叠一层。
                        launchSingleTop = true
                    }
                },
                onNavigateToLocalModels = {
                    if (BuildConfig.LOCAL_INFERENCE_AVAILABLE) {
                        navigator.open(NavDestinations.LOCAL_MODELS) {
                            popUpTo(NavDestinations.PROVIDER_FORM) { inclusive = true }
                        }
                    }
                },
                onSave = { protocolType, baseUrl, credential, model, name, useBuiltInProxy ->
                    saveProviderConfiguration(
                        app, providerId, protocolType, baseUrl, credential, model, name, useBuiltInProxy,
                    )
                },
            )
        }
    }

    composablePage(
        route = NavDestinations.PROVIDER_MODELS,
        arguments = listOf(navArgument("providerId") { type = NavType.StringType }),
    ) { backStackEntry ->
        navigator.Page(backStackEntry) {
            val providerId = backStackEntry.arguments?.getString("providerId") ?: ""
            val context = LocalContext.current
            val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(context.applicationContext as android.app.Application))

            ProviderModelsScreen(
                providerId = providerId,
                onNavigateBack = { navigator.back() },
                onNavigateToSecondary = { route -> navigator.open(route) },
            )
        }
    }

    composablePage(NavDestinations.TOKEN_USAGE) { entry ->
        navigator.Page(entry) {
            TokenUsageScreen(
                onNavigateBack = { navigator.back() },
            )
        }
    }

    agentRuntimeDestination(navigator, NavDestinations.AGENT_BUDGET, AgentRuntimeSection.Budget)
    agentRuntimeDestination(navigator, NavDestinations.BUILTIN_TOOLS, AgentRuntimeSection.BuiltinTools)
    agentRuntimeDestination(navigator, NavDestinations.SKILLS_CONFIG, AgentRuntimeSection.SkillPacks)
    agentRuntimeDestination(navigator, NavDestinations.MCP_SERVERS, AgentRuntimeSection.Mcp)

    if (com.promenar.infinity.distribution.AppBuildInfo.distribution == "sideload") {
        composablePage(NavDestinations.PLUGIN_MANAGER) { entry ->
            navigator.Page(entry) {
                com.promenar.infinity.ui.settings.PluginManagerScreen(onBack = { navigator.back() })
            }
        }
    }

    composablePage(NavDestinations.SKILL_STORE) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.skills.store.SkillStoreScreen(
                onBack = { navigator.back() },
                onOpenSources = { navigator.open(NavDestinations.SKILL_STORE_SOURCES) },
            )
        }
    }
    composablePage(NavDestinations.SKILL_STORE_SOURCES) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.skills.store.SkillStoreSourcesScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.LINUX_ENVIRONMENT) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.settings.LinuxEnvironmentScreen(
                onBack = { navigator.back() },
                onOpenTerminal = { navigator.open(NavDestinations.linuxTerminal()) },
                onOpenFiles = { navigator.open(NavDestinations.linuxFiles()) },
                onOpenPackages = { navigator.open(NavDestinations.LINUX_PACKAGES) },
                onOpenMirrors = { navigator.open(NavDestinations.LINUX_MIRRORS) },
                onOpenTermux = { navigator.open(NavDestinations.TERMUX_CONFIG) },
                onOpenSsh = { navigator.open(NavDestinations.SSH_CONFIG) },
            )
        }
    }

    // Linux 主目录、整个根目录与单文件详情：宽屏时在设置右列内推入，终端仍交给主导航整页打开。
    composablePage(
        NavDestinations.LINUX_FILES,
        arguments = listOf(navArgument("path") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.files.LinuxFileManagerScreen(
                onBack = { navigator.back() },
                onOpenTerminal = { directory -> navigator.open(NavDestinations.linuxTerminal(directory = directory)) },
                onOpenEnvironment = { navigator.open(NavDestinations.LINUX_ENVIRONMENT) },
                onOpenFile = { navigator.open(NavDestinations.linuxFile(it)) },
                onBrowseSystemRoot = { navigator.open(NavDestinations.linuxSystemFiles("/")) },
                initialPath = entry.arguments?.getString("path"),
            )
        }
    }
    // 整个根目录路由统一并入统一资源管理器（支持 ~ | / 顶栏原地切换）。
    composablePage(
        NavDestinations.LINUX_SYSTEM_FILES,
        arguments = listOf(navArgument("path") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.files.LinuxFileManagerScreen(
                onBack = { navigator.back() },
                onOpenTerminal = { directory -> navigator.open(NavDestinations.linuxTerminal(directory = directory)) },
                onOpenEnvironment = { navigator.open(NavDestinations.LINUX_ENVIRONMENT) },
                onOpenFile = { navigator.open(NavDestinations.linuxFile(it)) },
                initialPath = entry.arguments?.getString("path") ?: "/",
            )
        }
    }
    composablePage(
        NavDestinations.LINUX_FILE,
        arguments = listOf(navArgument("path") { type = NavType.StringType }),
    ) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.files.LinuxFileScreen(
                path = entry.arguments?.getString("path") ?: com.promenar.infinity.ui.linux.files.LINUX_HOME_PATH,
                onBack = { navigator.back() },
                onOpenTerminal = { directory, command -> navigator.open(NavDestinations.linuxTerminal(directory = directory, command = command)) },
            )
        }
    }

    composablePage(NavDestinations.LINUX_PACKAGES) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.settings.LinuxPackagesScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.LINUX_MIRRORS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.linux.settings.LinuxMirrorsScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.NETWORK_ACCESS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.NetworkAccessSettingsScreen(
                onBack = { navigator.back() },
                onOpenTailscale = { navigator.open(NavDestinations.TAILSCALE_CONFIG) },
                onOpenBuiltInProxy = { navigator.open(NavDestinations.BUILT_IN_PROXY) },
            )
        }
    }

    composablePage(NavDestinations.KEYCHAIN_SSH_KEYS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.keychain.KeychainScreen(
                initialFilter = com.promenar.infinity.domain.keychain.KeychainCategory.SSH_KEY,
                lockedFilter = com.promenar.infinity.domain.keychain.KeychainCategory.SSH_KEY,
                onBack = { navigator.back() },
                onOpenEntry = { ref -> navigator.open(NavDestinations.keychainEntry(ref)) },
                onNewEntry = {},
            )
        }
    }

    composablePage(NavDestinations.DEVELOPER) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.developer.DeveloperRoute(
                onNavigateBack = { navigator.back() },
                onOpenVisualLab = { navigator.open(NavDestinations.visualLab()) },
            )
        }
    }

    composablePage(
        route = NavDestinations.VISUAL_LAB,
        arguments = listOf(navArgument("path") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.lab.VisualLabScreen(
                path = entry.arguments?.getString("path").orEmpty(),
                onNavigateBack = { navigator.back() },
                onOpenNode = { path -> navigator.open(NavDestinations.visualLab(path)) },
                onOpenVersion = { version -> navigator.open(NavDestinations.labVersion(version.id)) },
            )
        }
    }

    composablePage(NavDestinations.BACKGROUND_ACTIVITY) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.BackgroundActivitySettingsScreen(
                onBack = { navigator.back() },
                onOpenSession = { sessionId -> navigator.open(NavDestinations.chatHero(sessionId)) },
            )
        }
    }

    composablePage(NavDestinations.TAILSCALE_CONFIG) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.TailscaleSettingsScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.BUILT_IN_PROXY) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.ProxySettingsScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.TERMUX_CONFIG) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.TermuxSettingsScreen(
                onBack = { navigator.back() },
                onOpenSsh = { navigator.open(NavDestinations.SSH_CONFIG) },
            )
        }
    }

    composablePage(NavDestinations.SSH_CONFIG) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.SshSettingsScreen(
                onBack = { navigator.back() },
                onOpenTerminal = { alias -> navigator.open("ssh_terminal/${encodeRouteComponent(alias)}") },
                onOpenTailscale = { navigator.open(NavDestinations.TAILSCALE_CONFIG) },
                onOpenSshKeys = { navigator.open(NavDestinations.KEYCHAIN_SSH_KEYS) },
            )
        }
    }

    composablePage(NavDestinations.KEYCHAIN) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.keychain.KeychainScreen(
                initialFilter = null,
                onBack = { navigator.back() },
                onOpenEntry = { ref -> navigator.open(NavDestinations.keychainEntry(ref)) },
                onNewEntry = { navigator.open(NavDestinations.keychainEdit()) },
            )
        }
    }

    composablePage(
        route = NavDestinations.KEYCHAIN_ENTRY,
        arguments = listOf(navArgument("ref") { type = NavType.StringType }),
    ) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.keychain.KeychainEntryScreen(
                ref = entry.arguments?.getString("ref").orEmpty(),
                onBack = { navigator.back() },
                onEdit = { ref -> navigator.open(NavDestinations.keychainEdit(ref)) },
                onOpenSettings = { link -> navigator.open(keychainSettingsRoute(link)) },
            )
        }
    }

    composablePage(
        route = NavDestinations.KEYCHAIN_EDIT,
        arguments = listOf(navArgument("ref") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        val ref = entry.arguments?.getString("ref")
        navigator.Page(entry) {
            com.promenar.infinity.ui.keychain.KeychainEditorScreen(
                ref = ref,
                onBack = { navigator.back() },
                onSaved = { saved ->
                    navigator.back()
                    // 新建后进入新条目；编辑改变了类别时条目以新引用重建，详情页换成新条目。
                    if (ref != null && saved != ref) navigator.back()
                    if (saved != ref) navigator.open(NavDestinations.keychainEntry(saved))
                },
            )
        }
    }

    composablePage(NavDestinations.THEME_CONFIG) { entry ->
        navigator.Page(entry) {
            ThemeScreen(
                onNavigateBack = { navigator.back() },
                onOpenWallpaper = { navigator.open(NavDestinations.WALLPAPER_SETTINGS) },
            )
        }
    }

    composablePage(NavDestinations.WALLPAPER_SETTINGS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.WallpaperSettingsScreen(
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.PET_SETTINGS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.settings.PetSettingsScreen(onBack = { navigator.back() })
        }
    }

    composablePage(NavDestinations.PROVIDER_LIST) { entry ->
        navigator.Page(entry) {
            ProviderListScreen(
                onNavigateToSecondary = { route -> navigator.open(route) },
                onNavigateBack = { navigator.back() },
            )
        }
    }

    mediaSettingsDestinations(navigator)

    composablePage(NavDestinations.DEFAULT_MODELS) { entry ->
        navigator.Page(entry) {
            DefaultModelsScreen(
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.CROSS_DEVICE_SYNC) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.ui.sync.CrossDeviceSyncScreen(
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.BACKUP_SETTINGS) { entry ->
        navigator.Page(entry) {
            BackupSettingsScreen(
                onNavigateBack = { navigator.back() },
            )
        }
    }

    composablePage(NavDestinations.RECORDING_SETTINGS) { entry ->
        navigator.Page(entry) {
            com.promenar.infinity.recording.RecordingSettingsScreen(
                onBack = { navigator.back() },
                onQuickModels = { navigator.open(NavDestinations.DEFAULT_MODELS) },
                onLocalModels = { navigator.open(NavDestinations.LOCAL_MODELS) },
            )
        }
    }

    if (BuildConfig.LOCAL_INFERENCE_AVAILABLE) {
        composablePage(NavDestinations.LOCAL_MODELS) { entry ->
            navigator.Page(entry) {
                LocalModelsScreen(
                    onNavigateBack = { navigator.back() },
                )
            }
        }
    }
}

/** 钥匙串汇总条目“在原设置页编辑”对应的设置页。 */
internal fun keychainSettingsRoute(link: com.promenar.infinity.ui.keychain.KeychainSettingsLink): String = when (link) {
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.SSH_HOSTS -> NavDestinations.SSH_CONFIG
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.PROVIDERS -> NavDestinations.PROVIDER_LIST
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.BUILTIN_TOOLS -> NavDestinations.BUILTIN_TOOLS
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.DEFAULT_MODELS -> NavDestinations.DEFAULT_MODELS
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.BACKUP -> NavDestinations.BACKUP_SETTINGS
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.TAILSCALE -> NavDestinations.TAILSCALE_CONFIG
    com.promenar.infinity.ui.keychain.KeychainSettingsLink.MCP -> NavDestinations.MCP_SERVERS
}
