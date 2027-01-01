package com.promenar.infinity.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabScaffold
import com.promenar.infinity.ui.MainTabSlots
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.hub.hubThreePaneAvailable
import com.promenar.infinity.ui.rememberMainTabsState
import com.promenar.infinity.ui.settings.settingsTwoPaneAvailable

/**
 * 资料页跨端纯常量路由键：供 [MainTabsState] 与跨端导航在不依赖 Wave 3 资料模块时使用。
 * 与 `ui.library.LibraryPageKeys` 保持完全一致的字符串字面量。
 */
object LibraryPageKeys {
    const val OVERVIEW = "overview"
    const val RECENT = "recent"
    const val PENDING = "pending"
    const val CITED = "cited"
    const val MEMORY = "memory"
    const val FRAGMENTS = "frag"
    const val GRAPH = "graph"
    const val FILES = "files"
    const val TRANSFERS = "transfers"
    const val ASK = "ask"
}

object NavDestinations {
    const val RECORDING_SETUP = "recording_setup"
    const val WELCOME = "welcome"
    const val MAIN_TAB_SCAFFOLD = "main_tab_scaffold"
    const val CHAT_HERO = "chat_hero/{sessionId}"
    const val PROVIDER_FORM = "provider_form?providerId={providerId}"
    const val PROVIDER_MODELS = "provider_models/{providerId}"
    const val AGENT_EDIT = "agent_edit/{agentId}"
    const val DOC_EDITOR = "doc_editor/{workspaceRootUuid}/{docId}"
    const val LIBRARY_DOCUMENT = "library_document/{docId}"
    const val KNOWLEDGE_GRAPH = "knowledge_graph"
    const val KNOWLEDGE_GRAPH_ROUTE = "knowledge_graph?query={query}"
    const val SUBAGENT_VIEWER_ROUTE = "subagent/{sessionId}/{stepId}/{index}"
    const val RAG_ADVANCED_KG = "rag_advanced_kg"
    const val RAG_GLOBAL_CONFIG = "rag_global_config"
    const val LONG_TERM_MEMORY = "long_term_memory"
    const val RAG_DEBUG = "rag_debug"
    const val RAG_VECTOR_STATS = "rag_vector_stats"
    const val TOKEN_USAGE = "token_usage"
    const val PLUGIN_MANAGER = "plugin_manager"
    const val SKILLS_CONFIG = "skills_config"
    const val SKILL_STORE = "skill_store"
    const val SKILL_STORE_SOURCES = "skill_store_sources"
    const val AGENT_BUDGET = "agent_budget"
    const val BUILTIN_TOOLS = "builtin_tools"
    const val MCP_SERVERS = "mcp_servers"
    const val SSH_CONFIG = "ssh_config"
    const val TERMUX_CONFIG = "termux_config"
    const val LINUX_ENVIRONMENT = "linux_environment"
    const val LINUX_PACKAGES = "linux_packages"
    const val LINUX_MIRRORS = "linux_mirrors"
    const val LINUX_TERMINAL = "linux_terminal?session={session}&dir={dir}&cmd={cmd}"
    const val LINUX_FILES = "linux_files?path={path}"
    const val LINUX_SYSTEM_FILES = "linux_system_files?path={path}"
    const val LINUX_FILE = "linux_file?path={path}"
    const val COMMAND_OUTPUT = "command_output/{sessionId}/{messageId}/{toolCallId}"
    const val NETWORK_ACCESS = "network_access"
    const val TAILSCALE_CONFIG = "tailscale_config"
    const val BUILT_IN_PROXY = "built_in_proxy"
    const val SSH_TERMINAL = "ssh_terminal/{alias}"
    const val KEYCHAIN = "keychain"
    const val KEYCHAIN_SSH_KEYS = "keychain_ssh_keys"
    const val KEYCHAIN_ENTRY = "keychain_entry/{ref}"
    const val KEYCHAIN_EDIT = "keychain_edit?ref={ref}"
    const val BACKGROUND_ACTIVITY = "background_activity"
    const val DESKTOP_SANDBOX = "desktop_sandbox"
    const val THEME_CONFIG = "theme_config"
    const val WALLPAPER_SETTINGS = "wallpaper_settings"
    const val PET_SETTINGS = "pet_settings"
    const val CROSS_DEVICE_SYNC = "cross_device_sync"
    const val BACKUP_SETTINGS = "backup_settings"
    const val LOCAL_MODELS = "local_models"
    const val RECORDING_SETTINGS = "recording_settings"
    const val PROVIDER_LIST = "provider_list"
    const val DEFAULT_MODELS = "default_models"
    const val COMFY_HUB = "comfy_hub"

    /** 开发者页：版本号连点解锁后才在设置首页出现。 */
    const val DEVELOPER = "developer"

    /** 视觉实验室目录，path 为目录节点路径（如 chat/conversation），空为根目录。 */
    const val VISUAL_LAB = "visual_lab?path={path}"

    /** 视觉实验室的一个版本：整页渲染，不进设置右列；record 为 true 时以录制模式打开。 */
    const val LAB_VERSION = "lab_version/{versionId}?record={record}"
    const val THEATER_ROOM = "theater_room/{sessionId}"
    const val THEATER_CREATE_ROOM = "theater_create_room"
    const val THEATER_CREATE_NOVEL_ROOM = "theater_create_novel_room"
    const val THEATER_CHARACTER_EDIT = "theater_character_edit?cardId={cardId}"
    const val THEATER_PERSONA_EDIT = "theater_persona_edit?personaId={personaId}"
    const val THEATER_LOREBOOK_EDIT = "theater_lorebook_edit?bookId={bookId}"
    const val THEATER_SCENE_EDIT = "theater_scene_edit?sceneId={sceneId}"

    fun chatHero(sessionId: String) = "chat_hero/$sessionId"
    fun theaterRoom(sessionId: String) = "theater_room/${encodeRouteComponent(sessionId)}"
    fun theaterCharacterEdit(cardId: String? = null) =
        if (cardId == null) "theater_character_edit" else "theater_character_edit?cardId=${encodeRouteComponent(cardId)}"
    fun theaterPersonaEdit(personaId: String? = null) =
        if (personaId == null) "theater_persona_edit" else "theater_persona_edit?personaId=${encodeRouteComponent(personaId)}"
    fun theaterLorebookEdit(bookId: String? = null) =
        if (bookId == null) "theater_lorebook_edit" else "theater_lorebook_edit?bookId=${encodeRouteComponent(bookId)}"
    fun theaterSceneEdit(sceneId: String? = null) =
        if (sceneId == null) "theater_scene_edit" else "theater_scene_edit?sceneId=${encodeRouteComponent(sceneId)}"
    fun agentEdit(agentId: String) = "agent_edit/$agentId"
    fun providerForm(providerId: String? = null) =
        if (providerId != null) "provider_form?providerId=$providerId" else "provider_form"
    fun providerModels(providerId: String) = "provider_models/$providerId"
    fun keychainEntry(ref: String) = "keychain_entry/${encodeRouteComponent(ref)}"
    fun keychainEdit(ref: String? = null) = if (ref == null) "keychain_edit" else "keychain_edit?ref=${encodeRouteComponent(ref)}"
    fun docEditor(workspaceRootUuid: String, docId: String) = "doc_editor/$workspaceRootUuid/$docId"
    fun libraryDocument(docId: String) = "library_document/${encodeRouteComponent(docId)}"

    @Suppress("UNUSED_PARAMETER")
    fun knowledgeGraph(query: String) = "knowledge_graph?query=${encodeRouteComponent(query)}"
    fun linuxTerminal(sessionId: String? = null, directory: String? = null, command: String? = null) =
        "linux_terminal" + query("session" to sessionId, "dir" to directory, "cmd" to command)
    fun linuxFiles(path: String? = null) = "linux_files" + query("path" to path)
    fun linuxSystemFiles(path: String? = null) = "linux_system_files" + query("path" to path)
    fun linuxFile(path: String) = "linux_file" + query("path" to path)
    fun commandOutput(sessionId: String, messageId: String, toolCallId: String) =
        "command_output/${encodeRouteComponent(sessionId)}/${encodeRouteComponent(messageId)}/${encodeRouteComponent(toolCallId)}"

    private fun query(vararg params: Pair<String, String?>) = params.filter { it.second != null }
        .joinToString("&", prefix = "?") { (key, value) -> "$key=${encodeRouteComponent(value.orEmpty())}" }
        .takeIf { it != "?" }.orEmpty()

    fun visualLab(path: String = "") = if (path.isEmpty()) "visual_lab" else "visual_lab?path=${encodeRouteComponent(path)}"
    fun labVersion(versionId: String, record: Boolean = false) =
        "lab_version/${encodeRouteComponent(versionId)}" + if (record) "?record=true" else ""
    fun subagentViewer(sessionId: String, stepId: String, index: Int) =
        "subagent/${encodeRouteComponent(sessionId)}/${encodeRouteComponent(stepId)}/$index"
}

typealias ChatDestination = @Composable (
    sessionId: String,
    onNavigateBack: () -> Unit,
    onNavigateToSession: (String) -> Unit,
    onOpenDefaultModels: () -> Unit,
    onOpenKnowledgeGraph: (String) -> Unit,
    onOpenSubagent: (sessionId: String, stepId: String, index: Int) -> Unit,
    onOpenTailscaleSettings: () -> Unit,
) -> Unit

/**
 * 跨端主壳导航图可插拔槽位：把所有尚未上浮或平台专有的目的地收口，使 macOS 桌面端首跑即可挂载
 * Wave 1 设置/引导页与 U1 多栏主壳（`HubThreePane`/`AgentHub`/`AgentEdit`/`UserSettingsHome`/`SettingsTwoPane`）。
 */
data class InfinityNavSlots(
    val mainTabSlots: MainTabSlots,
    val settingsPaneGraph: (NavGraphBuilder.(SettingsNavigator) -> Unit)? = null,
    val hubPaneGraph: (NavGraphBuilder.(HubPaneNavigator) -> Unit)? = null,
    val welcome: (@Composable (NavHostController) -> Unit)? = null,
    val recordingSetup: (@Composable (NavHostController) -> Unit)? = null,
    val chatHero: (@Composable (sessionId: String, entry: NavBackStackEntry, navController: NavHostController) -> Unit)? = null,
    val subagentViewer: (
        @Composable (
            sessionId: String,
            stepId: String,
            index: Int,
            entry: NavBackStackEntry,
            navController: NavHostController,
        ) -> Unit
    )? = null,
    val agentEdit: (@Composable (agentId: String, entry: NavBackStackEntry, navController: NavHostController) -> Unit)? = null,
    val extraDestinations: (NavGraphBuilder.(NavHostController, MainTabsState, settingsTwoPane: Boolean) -> Unit)? = null,
)

/**
 * 跨端共享导航壳：统一驱动宽屏三栏/双栏窗口尺寸自适应收回（设置子页、会话列、剧场右列）、
 * 外部会话打开请求分发及 [InfinityPageNavHost] 视差转场，供 Android 与 macOS 桌面端共用。
 */
@Composable
fun InfinityShellNavHost(
    navController: NavHostController,
    slots: InfinityNavSlots,
    startDestination: String = NavDestinations.MAIN_TAB_SCAFFOLD,
    onboardingStep: OnboardingStep = OnboardingStep.COMPLETED,
    openGenerationRequest: OpenGenerationRequest? = null,
    onOpenGenerationConsumed: (String) -> Boolean = { false },
    mainTabs: MainTabsState = rememberMainTabsState(),
) {
    LaunchedEffect(onboardingStep) {
        if (onboardingStep == OnboardingStep.RECORDING_SETUP &&
            slots.recordingSetup != null &&
            navController.currentDestination?.route != NavDestinations.RECORDING_SETUP
        ) {
            navController.navigate(NavDestinations.RECORDING_SETUP) { launchSingleTop = true }
        }
    }

    LaunchedEffect(openGenerationRequest, onboardingStep) {
        val request = openGenerationRequest ?: return@LaunchedEffect
        if (onboardingStep != OnboardingStep.COMPLETED) return@LaunchedEffect
        navController.navigate(NavDestinations.chatHero(request.sessionId)) {
            launchSingleTop = true
        }
        onOpenGenerationConsumed(request.requestId)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.toInt()
        val heightDp = maxHeight.value.toInt()
        val settingsTwoPane = settingsTwoPaneAvailable(widthDp, heightDp)
        val hubThreePane = hubThreePaneAvailable(widthDp, heightDp)

        // 窗口变宽：设置标签打开的整页设置子页收回到设置右列，主导航回到主标签页。
        LaunchedEffect(settingsTwoPane) {
            if (!settingsTwoPane || mainTabs.selectedTab != AppTab.SETTINGS) return@LaunchedEffect
            val pages = NavControllerSettingsBackStack(navController).takeSettingsPagesAboveMainTabs() ?: return@LaunchedEffect
            mainTabs.settingsStack = pages
            mainTabs.settingsLastRoot = pages.first()
        }
        // 窗口变宽：对话页打开的整页会话收进首页会话列，主导航回到主标签页。
        LaunchedEffect(hubThreePane) {
            if (!hubThreePane || mainTabs.selectedTab != AppTab.CHAT) return@LaunchedEffect
            val pages = NavControllerSettingsBackStack(navController).takeHubPagesAboveMainTabs() ?: return@LaunchedEffect
            mainTabs.restoreHubStack(pages)
        }
        // 窗口变宽：剧场打开的整页房间、建房页或角色/世界书编辑页收回剧场双栏右列。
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

        InfinityPageNavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            slots.recordingSetup?.let { recordingSetup ->
                composablePage(NavDestinations.RECORDING_SETUP) {
                    recordingSetup(navController)
                }
            }

            slots.welcome?.let { welcome ->
                composablePage(NavDestinations.WELCOME) {
                    welcome(navController)
                }
            }

            composablePage(NavDestinations.MAIN_TAB_SCAFFOLD) {
                MainTabScaffold(
                    onNavigateToSecondary = { route -> navController.navigate(route) },
                    slots = slots.mainTabSlots,
                    state = mainTabs,
                    settingsPaneGraph = slots.settingsPaneGraph,
                    hubPaneGraph = slots.hubPaneGraph,
                )
            }

            slots.chatHero?.let { chatHero ->
                composablePage(
                    route = NavDestinations.CHAT_HERO,
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                ) { entry ->
                    val sessionId = entry.arguments?.read { getStringOrNull("sessionId") }.orEmpty()
                    chatHero(sessionId, entry, navController)
                }
            }

            slots.subagentViewer?.let { subagentViewer ->
                composablePage(
                    route = NavDestinations.SUBAGENT_VIEWER_ROUTE,
                    arguments = SharedSubagentViewerArguments,
                ) { entry ->
                    val sessionId = entry.arguments?.read { getStringOrNull("sessionId") }.orEmpty()
                    val stepId = entry.arguments?.read { getStringOrNull("stepId") }.orEmpty()
                    val index = entry.arguments?.read { getIntOrNull("index") } ?: 0
                    subagentViewer(sessionId, stepId, index, entry, navController)
                }
            }

            slots.agentEdit?.let { agentEdit ->
                composablePage(
                    route = NavDestinations.AGENT_EDIT,
                    arguments = listOf(navArgument("agentId") { type = NavType.StringType }),
                ) { entry ->
                    val agentId = entry.arguments?.read { getStringOrNull("agentId") }.orEmpty()
                    agentEdit(agentId, entry, navController)
                }
            }

            slots.settingsPaneGraph?.invoke(this, SettingsNavigator(navController))
            slots.extraDestinations?.invoke(this, navController, mainTabs, settingsTwoPane)
        }
    }
}

internal val SharedSubagentViewerArguments = listOf(
    navArgument("sessionId") { type = NavType.StringType },
    navArgument("stepId") { type = NavType.StringType },
    navArgument("index") { type = NavType.IntType },
)
