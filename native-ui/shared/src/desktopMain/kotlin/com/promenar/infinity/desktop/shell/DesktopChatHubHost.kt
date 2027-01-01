package com.promenar.infinity.desktop.shell

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.data.rag.loadLibraryCollections
import com.promenar.infinity.data.skills.AgentSkillStore
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.subagent.SubagentRunStore
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.usecase.CreateAgentUseCase
import com.promenar.infinity.domain.usecase.DeleteAgentUseCase
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.navigation.HubPaneNavigator
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SharedSubagentViewerArguments
import com.promenar.infinity.navigation.composablePage
import com.promenar.infinity.platform.MimeTypes
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.delete_session_worktree_failed
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import com.promenar.infinity.ui.avatar.avatarFileFromImageUri
import com.promenar.infinity.ui.chat.DesktopChatRoute
import com.promenar.infinity.ui.chat.DesktopChatRuntimeOverrides
import com.promenar.infinity.ui.chat.LocalSessionSettingsNavigation
import com.promenar.infinity.ui.chat.LocalToolLiveOutput
import com.promenar.infinity.ui.chat.SessionSettingsNavigation
import com.promenar.infinity.ui.chat.SubagentViewerScreen
import com.promenar.infinity.ui.chat.components.LocalRagOpenLibraryDocument
import com.promenar.infinity.ui.chat.rememberDesktopLocalInferenceEnabled
import com.promenar.infinity.ui.chat.resolveModelDisplayNames
import com.promenar.infinity.ui.chat.sessionSkillsSummary
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.hub.AgentEditScreen
import com.promenar.infinity.ui.hub.AgentEditViewModel
import com.promenar.infinity.ui.hub.AgentHubScreen
import com.promenar.infinity.ui.hub.AgentHubViewModel
import com.promenar.infinity.ui.hub.HubThreePaneHost
import com.promenar.infinity.ui.hub.LocalPendingHubSession
import com.promenar.infinity.ui.hub.SessionListViewModel
import com.promenar.infinity.ui.library.LibraryLocateHandoff
import com.promenar.infinity.ui.library.LocalOpenLibraryDocument
import com.promenar.infinity.ui.remote.RemoteSettingsLink
import com.promenar.infinity.ui.settings.AgentSkillEditorSheet
import com.promenar.infinity.ui.settings.AgentSkillsSection
import com.promenar.infinity.ui.settings.AgentSkillsViewModel
import com.promenar.infinity.ui.settings.rememberPlatformSkillImporter
import com.promenar.infinity.ui.skills.SkillCatalogActions
import com.promenar.infinity.ui.skills.SkillCatalogViewModel
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import com.promenar.infinity.ui.workspace.announceDesktopKeptFiles
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

private sealed interface DesktopChatOverlayPage {
    data object Hub : DesktopChatOverlayPage
    data class NarrowChat(val sessionId: String) : DesktopChatOverlayPage
    data class NarrowSubagent(val sessionId: String, val stepId: String, val index: Int) : DesktopChatOverlayPage
    data class AgentEdit(val agentId: String) : DesktopChatOverlayPage
}

private data class DesktopInlineSkillEditor(
    val name: String?,
    val description: String,
    val body: String,
    val allowedTools: List<String>,
)

/**
 * macOS 桌面端「对话（Tab 1）」生产总装宿主：
 * - 宽屏直接挂载真实 [AgentHubScreen] + [HubThreePaneHost]（`railWidth = 0.dp`，外层由 76dp 毛玻璃导航轨承载）
 *   + [DesktopChatRoute]（真实 `ComposerIsland`、`PipelineBubble`、7+1 检视器含空闲干净的 `DesktopInspectorTerminalTab`）
 *   + [SubagentViewerScreen]；
 * - 完整挂载 [AgentEditScreen]（含 `skillBindingsSlot` 展示真实 [AgentSkillsSection]）；
 * - 注入完整 [SessionSettingsNavigation]、[LocalOpenLibraryDocument] 与 [LocalRagOpenLibraryDocument] 跨页导航。
 */
@Composable
fun DesktopChatHubHost(
    graph: DesktopAppGraph,
    mainTabsState: MainTabsState,
    initialSessionId: String? = null,
    openSessionRequest: Pair<String, Int>? = null,
    createNewChatTrigger: Int = 0,
    onOpenSettingsRoute: (String) -> Unit,
    onOpenLibraryDocument: (documentId: String, chunkContent: String?) -> Unit,
    onOpenKnowledgeGraph: (String) -> Unit,
    onOpenRemotePage: (sessionId: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val graphKey = graph.paths.dataDir.path
    val scope = rememberCoroutineScope()
    val noticeController by rememberUpdatedState(LocalInfinityNoticeController.current)

    val createAgentUseCase = remember(graph) { CreateAgentUseCase(graph.agentRepository) }
    val deleteAgentUseCase = remember(graph) { DeleteAgentUseCase(graph.agentRepository, graph.sessionRepository) }
    val ragConfigPersistence = remember(graph) {
        RagConfigPersistence(graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME))
    }
    val subagentRunStore = graph.wave2S2.subagentRuns
    val chatRuntimeOverrides = remember(graph) {
        DesktopChatRuntimeOverrides(
            presentationStore = graph.wave2S2.presentations,
            timedApprovalGrants = graph.wave2S2.grants,
            generationInteractions = graph.wave2S2.interactions,
            toolLiveOutputStore = graph.wave2S2.live,
            sessionSecretVault = graph.wave2S2.vault,
            subagentRunStore = subagentRunStore,
        )
    }

    val agentHubViewModel: AgentHubViewModel = viewModel(
        key = "desktop-agent-hub-$graphKey",
        factory = remember(graph, createAgentUseCase, deleteAgentUseCase) {
            viewModelFactory {
                initializer {
                    AgentHubViewModel(
                        agentRepository = graph.agentRepository,
                        createAgentUseCase = createAgentUseCase,
                        defaultAgents = graph.presetAgents,
                        deleteAgentUseCase = deleteAgentUseCase,
                        directorySessions = graph.database.sessionDao().observeAll(),
                    )
                }
            }
        },
    )
    val sessionListViewModel: SessionListViewModel = viewModel(
        key = "desktop-session-list-$graphKey",
        factory = remember(graph, ragConfigPersistence) {
            SessionListViewModel.provideFactory(
                store = graph.wave2S2.store,
                sessionRepository = graph.sessionRepository,
                agentRepository = graph.agentRepository,
                globalRagConfig = { ragConfigPersistence.loadFullConfig() },
                deleteSessionAction = { id, mode ->
                    announceDesktopKeptFiles(noticeController, graph.sessionManager.deleteSession(id, mode))
                },
                deleteSessionWithWorktreeAction = { id, mode ->
                    announceDesktopKeptFiles(noticeController, graph.sessionManager.deleteSession(id, mode, removeWorktree = true))
                },
                boundStudioSessionIdsFlow = graph.storyCatalogRepository.observeBoundStudioSessionIds(),
            )
        },
    )

    val allModels by graph.providerManager.providerModels.collectAsState()
    val providers by graph.providerManager.providers.collectAsState()
    val summaryModelId by graph.providerManager.summaryModelId.collectAsState()
    val defaultModelId = remember(summaryModelId, allModels) {
        summaryModelId.takeIf { it.isNotBlank() }
            ?: graph.providerManager.getMainConfiguredModelId().orEmpty()
    }
    val activeGeneration by graph.generationCoordinator.sessions.collectAsState()
    val agents by agentHubViewModel.agents.collectAsState()

    val reduceMotion = LocalDesktopReduceMotion.current
    val hubExpansion = remember(mainTabsState) { Animatable(if (mainTabsState.hubExpanded) 1f else 0f) }
    LaunchedEffect(mainTabsState.hubExpanded, reduceMotion) {
        val target = if (mainTabsState.hubExpanded) 1f else 0f
        if (reduceMotion) {
            hubExpansion.snapTo(target)
        } else {
            hubExpansion.animateTo(
                targetValue = target,
                animationSpec = tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
            )
        }
    }

    var editingAgentId by rememberSaveable(graphKey) { mutableStateOf<String?>(null) }
    // 窄窗直接显示目标页，宽窗由已挂载且完成恢复的会话列消费目标。
    val sessionTarget = rememberSaveable(graphKey) {
        mutableStateOf(initialSessionId?.takeIf { it.isNotBlank() && mainTabsState.hubStack.isEmpty() })
    }
    var narrowChatSessionId by sessionTarget
    var narrowSubagent by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    val openSessionInHub: (String) -> Unit = remember(mainTabsState, sessionTarget) {
        { sessionId ->
            editingAgentId = null
            narrowSubagent = null
            mainTabsState.hubDrawerOpen = false
            narrowChatSessionId = sessionId
        }
    }

    LaunchedEffect(openSessionRequest) {
        val (sessionId, _) = openSessionRequest ?: return@LaunchedEffect
        if (sessionId.isNotBlank()) openSessionInHub(sessionId)
    }

    LaunchedEffect(createNewChatTrigger) {
        if (createNewChatTrigger <= 0) return@LaunchedEffect
        val targetAgentId = agents.firstOrNull()?.id
            ?: graph.presetAgents.firstOrNull()?.id
            ?: return@LaunchedEffect
        sessionListViewModel.createSession(targetAgentId) { createdSessionId ->
            openSessionInHub(createdSessionId)
        }
    }

    val sessionSettingsNavigation = remember(onOpenSettingsRoute, onOpenRemotePage) {
        SessionSettingsNavigation(
            openSkills = { onOpenSettingsRoute(NavDestinations.SKILLS_CONFIG) },
            openNetworkAccess = { onOpenSettingsRoute(NavDestinations.NETWORK_ACCESS) },
            openAgentEdit = { agentId -> editingAgentId = agentId },
            openRemoteSettings = { link ->
                when (link) {
                    RemoteSettingsLink.BACKGROUND -> onOpenSettingsRoute(NavDestinations.BACKGROUND_ACTIVITY)
                    // macOS 永久排除 Linux / Termux / 内置代理；点击若误达则导向 SSH 远程主机设置
                    RemoteSettingsLink.LINUX,
                    RemoteSettingsLink.TERMUX,
                    RemoteSettingsLink.BUILT_IN_PROXY,
                    -> onOpenSettingsRoute(NavDestinations.SSH_CONFIG)
                }
            },
            openRoute = { route ->
                when {
                    route.startsWith("agent_edit/") -> editingAgentId = route.removePrefix("agent_edit/")
                    route.startsWith("chat_hero/") -> openSessionInHub(route.removePrefix("chat_hero/"))
                    route.startsWith("knowledge_graph") -> {
                        val query = route.substringAfter("query=", "").takeIf { route.contains("query=") }.orEmpty()
                        onOpenKnowledgeGraph(query)
                    }
                    else -> onOpenSettingsRoute(route)
                }
            },
        )
    }

    val openLibraryDocument: (String, String?) -> Unit = remember(onOpenLibraryDocument) {
        { documentId, chunkContent ->
            LibraryLocateHandoff.put(documentId, chunkContent)
            onOpenLibraryDocument(documentId, chunkContent)
        }
    }

    val loadWorkspaceSummary: suspend (String) -> DeleteSessionFileSummary? = remember(graph) {
        { sid -> graph.privateWorkspaceSummary(sid)?.let { DeleteSessionFileSummary(it.fileCount, it.totalBytes) } }
    }
    val loadWorktreeBranch: suspend (String) -> String? = remember(graph) {
        { sid ->
            withContext(Dispatchers.IO) {
                graph.database.sessionDao().getById(sid)
                    ?.takeIf { it.worktreeDirectory != null }
                    ?.worktreeBranch
            }
        }
    }
    val removeBranchWorktreeAction: suspend (String) -> Unit = remember(graph) {
        { sid ->
            graph.branchSessionService.removeWorktree(sid).onFailure { failure ->
                noticeController?.show(
                    severity = InfinityNoticeSeverity.WARNING,
                    message = getString(Res.string.delete_session_worktree_failed, failure.message.orEmpty()),
                    source = InfinityNoticeSource.CHAT,
                )
            }
        }
    }
    val paneGraph: NavGraphBuilder.(HubPaneNavigator) -> Unit = remember(
        graph,
        chatRuntimeOverrides,
        sessionSettingsNavigation,
        openLibraryDocument,
        onOpenSettingsRoute,
        onOpenKnowledgeGraph,
        subagentRunStore,
    ) {
        { navigator ->
            composablePage(
                route = NavDestinations.CHAT_HERO,
                arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
            ) { entry ->
                val sid = entry.arguments?.read { getStringOrNull("sessionId") }.orEmpty()
                CompositionLocalProvider(
                    LocalSessionSettingsNavigation provides sessionSettingsNavigation,
                    LocalOpenLibraryDocument provides openLibraryDocument,
                    LocalRagOpenLibraryDocument provides openLibraryDocument,
                ) {
                    DesktopChatRoute(
                        sessionId = sid,
                        graph = graph,
                        runtimeOverrides = chatRuntimeOverrides,
                        onNavigateBack = navigator::clear,
                        onNavigateToSession = { nextSessionId ->
                            if (nextSessionId != sid) navigator.openSession(nextSessionId)
                        },
                        onOpenDefaultModels = { onOpenSettingsRoute(NavDestinations.DEFAULT_MODELS) },
                        onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                        onOpenSubagent = { owner, stepId, index ->
                            navigator.open(NavDestinations.subagentViewer(owner, stepId, index))
                        },
                    )
                }
            }
            composablePage(
                route = NavDestinations.SUBAGENT_VIEWER_ROUTE,
                arguments = SharedSubagentViewerArguments,
            ) { entry ->
                val owner = entry.arguments?.read { getStringOrNull("sessionId") }.orEmpty()
                val stepId = entry.arguments?.read { getStringOrNull("stepId") }.orEmpty()
                val index = entry.arguments?.read { getIntOrNull("index") } ?: 0
                DesktopSubagentViewerHost(
                    graph = graph,
                    runStore = subagentRunStore,
                    sessionId = owner,
                    stepId = stepId,
                    index = index,
                    onBack = navigator::back,
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useThreePane = maxWidth >= 700.dp && maxHeight >= 480.dp
        val threePaneHost = remember(useThreePane, mainTabsState, hubExpansion, paneGraph) {
            if (useThreePane) {
                HubThreePaneHost(
                    state = mainTabsState,
                    expansion = hubExpansion,
                    railWidth = 0.dp,
                    paneGraph = paneGraph,
                )
            } else {
                null
            }
        }

        LaunchedEffect(useThreePane) {
            if (useThreePane) narrowSubagent = null
        }

        val pages = buildList {
            add(DesktopChatOverlayPage.Hub)
            if (!useThreePane) {
                narrowChatSessionId?.let { add(DesktopChatOverlayPage.NarrowChat(it)) }
                narrowSubagent?.let { (owner, stepId, idx) ->
                    add(DesktopChatOverlayPage.NarrowSubagent(owner, stepId, idx))
                }
            }
            editingAgentId?.let { add(DesktopChatOverlayPage.AgentEdit(it)) }
        }

        InfinityPageStack(
            pages = pages,
            popped = if (pages.size > 1) pages.dropLast(1) else null,
            onPop = {
                when (pages.lastOrNull()) {
                    is DesktopChatOverlayPage.AgentEdit -> editingAgentId = null
                    is DesktopChatOverlayPage.NarrowSubagent -> narrowSubagent = null
                    is DesktopChatOverlayPage.NarrowChat -> narrowChatSessionId = null
                    else -> Unit
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { stack ->
            when (val top = stack.last()) {
                DesktopChatOverlayPage.Hub -> CompositionLocalProvider(
                    LocalPendingHubSession provides sessionTarget.takeIf { useThreePane && editingAgentId == null },
                ) {
                    AgentHubScreen(
                        viewModel = agentHubViewModel,
                        sessionListViewModel = sessionListViewModel,
                        allModels = allModels,
                        activeGeneration = activeGeneration,
                        onNavigateToChat = { sessionId -> narrowChatSessionId = sessionId },
                        onNavigateToAgentEdit = { agentId -> editingAgentId = agentId },
                        onOpenLinuxEnvironment = {},
                        threePane = threePaneHost,
                        defaultModelId = defaultModelId,
                        onRemoveBranchWorktree = removeBranchWorktreeAction,
                        coordinatedDeletion = true,
                        loadWorkspaceSummary = loadWorkspaceSummary,
                        loadWorktreeBranch = loadWorktreeBranch,
                    )
                }

                is DesktopChatOverlayPage.NarrowChat -> {
                    CompositionLocalProvider(
                        LocalSessionSettingsNavigation provides sessionSettingsNavigation,
                        LocalOpenLibraryDocument provides openLibraryDocument,
                        LocalRagOpenLibraryDocument provides openLibraryDocument,
                    ) {
                        DesktopChatRoute(
                            sessionId = top.sessionId,
                            graph = graph,
                            runtimeOverrides = chatRuntimeOverrides,
                            onNavigateBack = { narrowChatSessionId = null },
                            onNavigateToSession = { nextId -> narrowChatSessionId = nextId },
                            onOpenDefaultModels = { onOpenSettingsRoute(NavDestinations.DEFAULT_MODELS) },
                            onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                            onOpenSubagent = { owner, stepId, index ->
                                narrowSubagent = Triple(owner, stepId, index)
                            },
                        )
                    }
                }

                is DesktopChatOverlayPage.NarrowSubagent -> DesktopSubagentViewerHost(
                    graph = graph,
                    runStore = subagentRunStore,
                    sessionId = top.sessionId,
                    stepId = top.stepId,
                    index = top.index,
                    onBack = { narrowSubagent = null },
                )

                is DesktopChatOverlayPage.AgentEdit -> DesktopAgentEditHost(
                    graph = graph,
                    agentId = top.agentId,
                    providers = providers,
                    allModels = allModels,
                    deleteAgentUseCase = deleteAgentUseCase,
                    onNavigateBack = { editingAgentId = null },
                    onNavigateToSkills = {
                        editingAgentId = null
                        onOpenSettingsRoute(NavDestinations.SKILLS_CONFIG)
                    },
                    onNavigateToSkillStore = {
                        editingAgentId = null
                        onOpenSettingsRoute(NavDestinations.SKILL_STORE)
                    },
                    onNavigateToKnowledgeSettings = {
                        editingAgentId = null
                        onOpenSettingsRoute(NavDestinations.RAG_GLOBAL_CONFIG)
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopAgentEditHost(
    graph: DesktopAppGraph,
    agentId: String,
    providers: List<com.promenar.infinity.data.model.ProviderListItem>,
    allModels: List<com.promenar.infinity.data.model.ModelInfo>,
    deleteAgentUseCase: DeleteAgentUseCase,
    onNavigateBack: () -> Unit,
    onNavigateToSkills: () -> Unit,
    onNavigateToSkillStore: () -> Unit,
    onNavigateToKnowledgeSettings: () -> Unit,
) {
    val graphKey = graph.paths.dataDir.path
    val scope = rememberCoroutineScope()
    val editViewModel: AgentEditViewModel = viewModel(
        key = "desktop-agent-edit-$graphKey-$agentId",
        factory = remember(graph, deleteAgentUseCase) {
            AgentEditViewModel.provideFactory(
                agentRepository = graph.agentRepository,
                avatarImporter = { uri, slot ->
                    withContext(Dispatchers.IO) {
                        val file = avatarFileFromImageUri(uri) ?: return@withContext null
                        if (!file.isFile) return@withContext null
                        graph.platformServices.avatarStore.save(
                            mimeType = MimeTypes.fromFileName(file.name) ?: "image/png",
                            slot = slot,
                            openInput = { file.inputStream() },
                        )
                    }
                },
                avatarCleaner = { uri ->
                    cleanDesktopAvatarCropTemp(graph.platformPaths.cacheDir, uri)
                },
                workspaces = graph.database.workspaceDao().observeAll(),
                parameterSchemeRepository = graph.parameterSchemeRepository,
                deleteAgentUseCase = deleteAgentUseCase,
                mcpServers = graph.skillRepository.getAllMcpServers(),
                countAgentSessions = { targetId ->
                    withContext(Dispatchers.IO) {
                        graph.sessionRepository.getAll().count { it.agentId == targetId }
                    }
                },
            )
        },
    )

    val libraryCollections by produceState(emptyList<KgCollectionSummary>(), graph) {
        value = withContext(Dispatchers.IO) {
            runCatching { loadLibraryCollections(graph.database) }.getOrDefault(emptyList())
        }
    }
    val mcpConnectionRevision by graph.mcpConnectionSettings.revision.collectAsStateWithLifecycle()

    val skillStore = remember(graph) {
        AgentSkillStore(
            rootDir = graph.platformPaths.filesDir.resolve("agent_skills"),
            settings = graph.preferences.open("infinity_settings"),
        )
    }
    val agentSkillsViewModel: AgentSkillsViewModel = viewModel(
        key = "desktop-agent-edit-skills-$graphKey",
        factory = remember(skillStore, graph) {
            AgentSkillsViewModel.factory(
                store = skillStore,
                catalog = graph.skillCatalog,
                remoteChanges = graph.settingsRemoteSyncBridge.changes("settings/skills"),
            )
        },
    )
    val skillCatalogViewModel: SkillCatalogViewModel = viewModel(
        key = "desktop-agent-edit-skill-catalog-$graphKey",
        factory = remember(graph) {
            SkillCatalogViewModel.factory(
                catalog = graph.skillCatalog,
                resolveWorkspace = graph::resolveS2Workspace,
            )
        },
    )
    val storeUpdateCount by graph.wave4SysSync.skillStoreRepository.updateCount.collectAsState()
    val skillsState by skillCatalogViewModel.state.collectAsState()
    val skillGroups by agentSkillsViewModel.groups.collectAsState()
    val importSkill = rememberPlatformSkillImporter(agentSkillsViewModel)
    var inlineEditor by remember { mutableStateOf<DesktopInlineSkillEditor?>(null) }

    LaunchedEffect(skillCatalogViewModel, agentSkillsViewModel) {
        skillCatalogViewModel.bind(null)
        agentSkillsViewModel.bindWorkspace(null)
    }
    val skillsSnapshot = skillsState.snapshot
    val enabledUserSkills = sessionSkillsSummary(
        loading = skillsState.loading,
        hasSnapshot = skillsSnapshot != null,
        enabledUserSkills = skillsSnapshot?.user?.count { it.status == SkillStatus.ENABLED } ?: 0,
        projectAvailable = skillsState.projectAvailable,
        projectSkillsCount = skillsSnapshot?.project?.size ?: 0,
        workspaceName = skillsSnapshot?.workspace?.root?.name,
    )?.enabledUserSkills
    val refreshSkillGroupsAfter: (Job) -> Unit = { job ->
        scope.launch {
            job.join()
            agentSkillsViewModel.refreshGroups()
        }
    }

    AgentEditScreen(
        agentId = agentId,
        viewModel = editViewModel,
        providers = providers,
        allModels = allModels,
        onNavigateBack = onNavigateBack,
        onNavigateToSkills = onNavigateToSkills,
        onNavigateToKnowledgeSettings = onNavigateToKnowledgeSettings,
        libraryCollections = libraryCollections,
        mcpConnectionRevision = mcpConnectionRevision,
        isMcpServerAllowed = { server ->
            server.enabled && graph.mcpConnectionSettings.isAllowed(server.id, server.type, server.url)
        },
        enabledUserSkills = enabledUserSkills,
        skillBindingsSlot = {
            AgentSkillsSection(
                groups = skillGroups,
                onSetGroupEnabled = { skillScope, enabled ->
                    agentSkillsViewModel.setGroupEnabled(skillScope, enabled)
                },
                actions = SkillCatalogActions(
                    onToggle = { skill, enabled ->
                        refreshSkillGroupsAfter(skillCatalogViewModel.setEnabled(skill, enabled))
                    },
                    onAcknowledge = { skill ->
                        refreshSkillGroupsAfter(skillCatalogViewModel.acknowledgeModified(skill))
                    },
                    onDelete = { skill ->
                        refreshSkillGroupsAfter(skillCatalogViewModel.delete(skill))
                    },
                    loadDocument = skillCatalogViewModel::loadDocument,
                    onEdit = { skill ->
                        scope.launch {
                            val document = agentSkillsViewModel.loadDocument(skill.name) ?: return@launch
                            inlineEditor = DesktopInlineSkillEditor(
                                name = skill.name,
                                description = document.metadata.description,
                                body = document.body,
                                allowedTools = document.metadata.allowedTools,
                            )
                        }
                    },
                ),
                onImport = importSkill,
                onCreate = {
                    inlineEditor = DesktopInlineSkillEditor(
                        name = null,
                        description = "",
                        body = "",
                        allowedTools = emptyList(),
                    )
                },
                onOpenStore = onNavigateToSkillStore,
                storeUpdateCount = storeUpdateCount,
            )
        },
    )

    val editor = inlineEditor
    if (editor != null) {
        AgentSkillEditorSheet(
            initialName = editor.name,
            initialDescription = editor.description,
            initialBody = editor.body,
            allowedTools = editor.allowedTools,
            onDismiss = { inlineEditor = null },
            onSave = { name, description, body ->
                refreshSkillGroupsAfter(agentSkillsViewModel.save(editor.name, name, description, body))
                inlineEditor = null
            },
        )
    }
}

private fun cleanDesktopAvatarCropTemp(appCacheDir: File, uri: com.promenar.infinity.platform.LegacyImageUri?) {
    if (uri == null) return
    AvatarCropFiles.deleteIfOwned(appCacheDir, uri)
    val desktopCropDir = File(System.getProperty("java.io.tmpdir"), "infinity-deck-avatar-cache")
    AvatarCropFiles.deleteIfOwned(desktopCropDir, uri)
    val file = avatarFileFromImageUri(uri) ?: return
    runCatching {
        val rootPath = desktopCropDir.canonicalFile.toPath()
        val rawPath = file.toPath()
        if (!Files.isRegularFile(rawPath, LinkOption.NOFOLLOW_LINKS)) return@runCatching
        val canonicalPath = file.canonicalFile.toPath()
        if (canonicalPath.startsWith(rootPath) && canonicalPath != rootPath) {
            Files.deleteIfExists(canonicalPath)
        }
    }
}

@Composable
private fun DesktopSubagentViewerHost(
    graph: DesktopAppGraph,
    runStore: SubagentRunStore,
    sessionId: String,
    stepId: String,
    index: Int,
    onBack: () -> Unit,
) {
    val initial = remember(runStore, sessionId, stepId) { runStore.snapshot(sessionId, stepId) }
    var loaded by remember(runStore, sessionId, stepId) { mutableStateOf(initial != null) }
    val batch by remember(runStore, sessionId, stepId) {
        runStore.observe(sessionId, stepId).onEach { loaded = true }
    }.collectAsState(initial = initial)
    val providerModels by graph.providerManager.providerModels.collectAsState()
    val localModelsEnabled = rememberDesktopLocalInferenceEnabled(graph)
    val localOverrides by graph.localModelOverrideStore.overrides.collectAsStateWithLifecycle()
    val localStorageVersion by graph.localModelStorage.changeVersion.collectAsStateWithLifecycle()
    val resolvedModels by produceState(
        initialValue = providerModels,
        graph,
        providerModels,
        localModelsEnabled,
        localOverrides,
        localStorageVersion,
    ) {
        value = withContext(Dispatchers.IO) { graph.currentProviderModelsWithLocal() }
    }
    val scope = rememberCoroutineScope()

    CompositionLocalProvider(LocalToolLiveOutput provides graph.wave2S2.live) {
        SubagentViewerScreen(
            batch = batch,
            loading = !loaded,
            index = index,
            modelName = { modelId ->
                resolveModelDisplayNames(modelId, emptyList(), resolvedModels)[modelId] ?: modelId
            },
            onBack = onBack,
            onStop = { run ->
                scope.launch {
                    withContext(NonCancellable) {
                        graph.wave2S2.subagentLauncher.stop(sessionId, run.id)
                    }
                }
            },
        )
    }
}
