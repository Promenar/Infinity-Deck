package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.mediagen.cloud.KtorCloudMediaHttp
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaInputSource
import com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaOutputStore
import com.promenar.infinity.data.repository.TaskRepository
import com.promenar.infinity.data.workspace.CreateFolderResult
import com.promenar.infinity.data.workspace.FolderNameError
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceFolder
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.desktop.shell.rememberDesktopThemePreferenceStore
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.delete_session_worktree_failed
import com.promenar.infinity.ui.browser.AgentBrowserHost
import com.promenar.infinity.ui.browser.LocalAgentBrowserHost
import com.promenar.infinity.ui.chat.command.DesktopSlashCommandDeps
import com.promenar.infinity.ui.chat.command.LocalDesktopSlashCommandDeps
import com.promenar.infinity.ui.chat.export.LocalDesktopSessionExporter
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.git.GitPanelViewModel
import com.promenar.infinity.ui.git.LocalGitPanelViewModelFactory
import com.promenar.infinity.ui.workspace.AgentReachViewModel
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import com.promenar.infinity.ui.workspace.announceDesktopKeptFiles
import com.promenar.infinity.ui.workspace.LocalAgentReachViewModelFactory
import com.promenar.infinity.ui.workspace.LocalWorkspacePickerHost
import com.promenar.infinity.ui.workspace.WorkspaceCreateFolderResult
import com.promenar.infinity.ui.workspace.WorkspaceFolderNameError
import com.promenar.infinity.ui.workspace.WorkspacePickerFolder
import com.promenar.infinity.ui.workspace.WorkspacePickerHost
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/**
 * macOS 桌面端核心会话主屏与输入框浮岛总装入口：
 * 直连 [DesktopAppGraph] 真实后端服务，自动提供资源管理器、Git 变更、Agent 浏览器、导出、斜杠命令、
 * 工作区选择器、可达范围面板与右侧检视器第 8 页签（Terminal）所需的全部跨端宿主与 CompositionLocal。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DesktopChatRoute(
    sessionId: String,
    graph: DesktopAppGraph,
    runtimeOverrides: DesktopChatRuntimeOverrides = DesktopChatRuntimeOverrides(),
    onNavigateBack: () -> Unit = {},
    onNavigateToSession: (String) -> Unit = {},
    onOpenDefaultModels: () -> Unit = {},
    onOpenKnowledgeGraph: ((String) -> Unit)? = null,
    onOpenSubagent: ((sessionId: String, stepId: String, index: Int) -> Unit)? = null,
) {
    val uiActions = LocalPlatformUiActions.current
    val latestNotice by rememberUpdatedState(LocalInfinityNoticeController.current)
    val scope = rememberCoroutineScope()

    val viewModelFactory = remember(graph, runtimeOverrides) {
        createDesktopChatViewModelFactory(graph, runtimeOverrides) { result ->
            announceDesktopKeptFiles(latestNotice, result)
        }
    }
    val taskRepository = remember(graph) {
        TaskRepository(graph.database.taskNodeDao(), graph.database)
    }
    val inspectorKeyValueStore = remember(graph) {
        graph.preferences.open(ChatInspectorPreferenceStore.PREFS_NAME)
    }
    val inspectorPreferenceStore = graph.wave2S2.inspectorPreferences
    val themePreferenceStore = rememberDesktopThemePreferenceStore(graph)
    val supportsBuiltInBrowser = LocalPlatformCapabilities.current.supportsBuiltInBrowser
    val browserHost = remember(graph, runtimeOverrides.agentBrowserHost, supportsBuiltInBrowser) {
        resolveDesktopChatBrowserHost(graph, runtimeOverrides.agentBrowserHost, supportsBuiltInBrowser)
    }
    val readAloudBackend = remember(graph) {
        lazy {
            val models = ProviderCloudMediaModelSource(graph.providerManager)
            val http = KtorCloudMediaHttp(graph.providerManager)
            val inputs = WorkspaceCloudMediaInputSource(graph.s2WorkspaceFiles)
            val outputs = WorkspaceCloudMediaOutputStore(
                graph.s2MediaDownloader,
                graph.s2WorkspaceFiles,
                graph.s2WorkspaceFiles,
            )
            GeminiMediaGenerationBackend(
                models = models,
                http = http,
                inputs = inputs,
                outputs = outputs,
                stagingDir = File(graph.paths.cachesDir, "media_audio_staging"),
            )
        }
    }
    val workspacePickerHost = remember(graph) {
        DesktopWorkspacePickerHost(graph)
    }
    val slashCommandDeps = remember(graph) {
        DesktopSlashCommandDeps(
            catalog = graph.skillCatalog,
            resolveWorkspace = { sid -> graph.resolveS2Workspace(sid) },
        )
    }
    val gitPanelFactoryProvider = remember(graph) {
        { sid: String ->
            GitPanelViewModel.factory(
                sessionId = sid,
                service = graph.gitChangesService,
                listWorktrees = graph.branchSessionService::listWorktrees,
                statusCache = graph.gitStatusCache,
            )
        }
    }
    val agentReachFactoryProvider = remember(graph) {
        { sid: String ->
            AgentReachViewModel.factory(
                resolveWorkspace = { graph.resolveS2Workspace(sid) },
                mounts = graph.wave2S2.mounts.observeMounts(sid),
                sshHostCount = graph.sshHostStore.observeHosts().map { it.size },
                network = graph.agentNetworkAccess.snapshot,
                pythonAvailable = { true },
                termuxEnabled = { false },
                termuxAvailability = { null },
                sideload = true,
            )
        }
    }

    val latestUiActions by rememberUpdatedState(uiActions)

    val host = remember(
        graph,
        runtimeOverrides,
        viewModelFactory,
        taskRepository,
        inspectorPreferenceStore,
        themePreferenceStore,
        browserHost,
        readAloudBackend,
    ) {
        ChatRouteHost(
            viewModelFactory = viewModelFactory,
            taskRepository = taskRepository,
            copyToClipboard = { text -> latestUiActions.copyToClipboard(text) },
            composerDocumentInbox = runtimeOverrides.composerDocumentInbox ?: graph.composerDocumentInbox,
            startupIssuesFlow = kotlinx.coroutines.flow.MutableStateFlow(emptyList()),
            startupIssuesSheetSlot = null,
            resolveSessionWorkspace = { sid -> graph.resolveS2Workspace(sid) },
            resolveSessionTerminalDir = { sid -> resolveDesktopTerminalWorkspaceDir(graph, sid) },
            generationInteractions = runtimeOverrides.generationInteractions ?: graph.wave2S2.interactions,
            generationCoordinator = graph.generationCoordinator,
            subagentApprovalBroker = runtimeOverrides.subagentApprovalBroker ?: graph.wave2S2.subagentApprovals,
            themePreferencesFlow = themePreferenceStore.state,
            providerManager = graph.providerManager,
            rememberActiveLocalModel = { rememberDesktopActiveLocalModelInfo(graph) },
            rememberVisibleLocalModels = { rememberDesktopVisibleLocalModels(graph) },
            localRuntimeProviderDisplayName = if (AppBuildInfo.localInferenceAvailable) {
                LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID to LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME
            } else {
                null
            },
            readAloudBackend = { readAloudBackend.value },
            executionLedger = graph.database.toolExecutionLedgerDao(),
            executionPreferences = graph.preferences.open("execution_history_local"),
            chatInspectorPreferenceStore = inspectorPreferenceStore,
            gitStatusCache = graph.gitStatusCache,
            embeddingSetupHint = graph.wave3.embeddingSetupHint,
            subagentRunStore = runtimeOverrides.subagentRunStore ?: graph.wave2S2.subagentRuns,
            subagentControls = runtimeOverrides.subagentControls ?: graph.wave2S2.subagentLauncher,
            canvasStore = graph.canvasStore,
            sessionArtifacts = graph.sessionArtifacts,
            backgroundJobController = graph.backgroundJobManager,
            scheduledTaskController = graph.scheduledTaskController,
            agentBrowserSessionIds = browserHost?.sessionIds ?: EmptyDesktopBrowserSessionIds,
            agentBrowserState = { sid -> browserHost?.state(sid) },
            observeSessionTitle = { sid -> graph.database.sessionDao().observeById(sid).map { it?.title } },
            branchControls = graph.branchSessionService,
            toolLiveOutputStore = runtimeOverrides.toolLiveOutputStore ?: graph.wave2S2.live,
            longTermMemoryRepository = graph.wave3.longTermMemoryRepository,
            loadDeleteSessionSummary = { sid ->
                graph.privateWorkspaceSummary(sid)?.let { DeleteSessionFileSummary(it.fileCount, it.totalBytes) }
            },
            loadDeleteWorktreeBranch = { sid ->
                withContext(Dispatchers.IO) {
                    graph.database.sessionDao().getById(sid)
                        ?.takeIf { it.worktreeDirectory != null }
                        ?.worktreeBranch
                }
            },
            removeBranchWorktree = { sid ->
                graph.branchSessionService.removeWorktree(sid).onFailure { failure ->
                    latestNotice?.show(
                        severity = InfinityNoticeSeverity.WARNING,
                        message = getString(Res.string.delete_session_worktree_failed, failure.message.orEmpty()),
                        source = InfinityNoticeSource.CHAT,
                    )
                }
            },
            coordinatedWorktreeDeletion = true,
            backgroundKeepAliveAvailable = true,
            exactAlarmAvailable = false,
            rememberExactAlarmState = { ChatExactAlarmState(granted = true, onGrant = null) },
            rememberRunModeState = { null },
            rememberNotificationPermission = { null },
            rememberImagePicker = { onPicked ->
                val latestPicked by rememberUpdatedState(onPicked)
                remember(scope) {
                    {
                        scope.launch {
                            val picked = withContext(Dispatchers.IO) {
                                latestUiActions.pickFiles(
                                    mimeTypes = listOf("image/*"),
                                    allowMultiple = true,
                                )
                            }
                            if (picked.isNotEmpty()) {
                                val uris = picked.map { file ->
                                    (resolveDesktopChatFile(file.pathOrUri)?.let(::fileToPlatformChatUri)
                                        ?: parsePlatformChatUri(file.pathOrUri)).toString()
                                }
                                latestPicked(uris)
                            }
                        }
                        Unit
                    }
                }
            },
            rememberDocumentPicker = { onPicked ->
                val latestPicked by rememberUpdatedState(onPicked)
                remember(scope) {
                    {
                        scope.launch {
                            val picked = withContext(Dispatchers.IO) {
                                latestUiActions.pickFiles(
                                    mimeTypes = listOf("*/*"),
                                    allowMultiple = true,
                                )
                            }
                            if (picked.isNotEmpty()) {
                                val uris = picked.map { file ->
                                    resolveDesktopChatFile(file.pathOrUri)?.let(::fileToPlatformChatUri)
                                        ?: parsePlatformChatUri(file.pathOrUri)
                                }
                                latestPicked(uris)
                            }
                        }
                        Unit
                    }
                }
            },
        )
    }

    CompositionLocalProvider(
        LocalDesktopSessionExporter provides graph.sessionExporter,
        LocalDesktopSlashCommandDeps provides slashCommandDeps,
        LocalDesktopResourceExplorerGraph provides graph,
        LocalDesktopSessionSettingsGraph provides graph,
        LocalDesktopReadAloudCacheDir provides graph.paths.cachesDir,
        LocalInspectorStripLiftStore provides inspectorKeyValueStore,
        LocalGitPanelViewModelFactory provides gitPanelFactoryProvider,
        LocalAgentBrowserHost provides browserHost,
        LocalAgentReachViewModelFactory provides agentReachFactoryProvider,
        LocalWorkspacePickerHost provides workspacePickerHost,
    ) {
        DesktopConversationHost(graph, sessionId) {
            SharedChatRoute(
                sessionId = sessionId,
                host = host,
                onNavigateBack = onNavigateBack,
                onNavigateToSession = onNavigateToSession,
                onOpenDefaultModels = onOpenDefaultModels,
                onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                onOpenSubagent = onOpenSubagent,
                onOpenTailscaleSettings = null,
            )
        }
    }
}

private val EmptyDesktopBrowserSessionIds: StateFlow<Set<String>> =
    MutableStateFlow<Set<String>>(emptySet()).asStateFlow()

internal fun resolveDesktopChatBrowserHost(
    graph: DesktopAppGraph,
    overrideHost: AgentBrowserHost?,
    supportsBuiltInBrowser: Boolean,
): AgentBrowserHost? = overrideHost ?: if (supportsBuiltInBrowser) graph.agentBrowser else null

private suspend fun resolveDesktopTerminalWorkspaceDir(
    graph: DesktopAppGraph,
    sessionId: String,
): File? = when (val workspace = runCatching { graph.resolveS2Workspace(sessionId) }.getOrNull()) {
    is SessionWorkspace.Directory -> workspace.root.takeIf { it.isDirectory }
    SessionWorkspace.Private -> runCatching {
        File(graph.ensurePrivateRoot(sessionId).physicalRootPath)
    }.getOrNull()?.takeIf { it.isDirectory }
    else -> null
}

private class DesktopWorkspacePickerHost(
    private val graph: DesktopAppGraph,
) : WorkspacePickerHost {
    private val browser get() = graph.workspaceDirectoryBrowser

    override val registeredWorkspaces: Flow<List<WorkspaceEntity>> =
        runCatching { graph.database.workspaceDao().observeAll() }.getOrElse { flowOf(emptyList()) }

    override val sharedSupported: Boolean
        get() = browser.sharedSupported

    override fun hasSharedPermission(): Boolean = browser.hasSharedPermission()

    override fun sharedRoots(): List<File> = browser.sharedRoots()

    override suspend fun listProjects(): List<WorkspacePickerFolder> =
        browser.listProjects().map(WorkspaceFolder::toPickerFolder)

    override suspend fun createProject(rawName: String): WorkspaceCreateFolderResult =
        browser.createProject(rawName).toPickerResult()

    override suspend fun registerProject(name: String): WorkspaceEntity =
        browser.registerProject(name)

    override suspend fun listShared(directory: File): List<WorkspacePickerFolder> =
        browser.listShared(directory).map(WorkspaceFolder::toPickerFolder)

    override suspend fun createSharedFolder(parent: File, rawName: String): WorkspaceCreateFolderResult =
        browser.createSharedFolder(parent, rawName).toPickerResult()

    override suspend fun registerShared(directory: File): WorkspaceEntity =
        browser.registerShared(directory)
}

private fun WorkspaceFolder.toPickerFolder(): WorkspacePickerFolder =
    WorkspacePickerFolder(name = name, path = path)

private fun FolderNameError.toPickerError(): WorkspaceFolderNameError = when (this) {
    FolderNameError.EMPTY -> WorkspaceFolderNameError.EMPTY
    FolderNameError.INVALID -> WorkspaceFolderNameError.INVALID
    FolderNameError.RESERVED -> WorkspaceFolderNameError.RESERVED
    FolderNameError.EXISTS -> WorkspaceFolderNameError.EXISTS
}

private fun CreateFolderResult.toPickerResult(): WorkspaceCreateFolderResult = when (this) {
    is CreateFolderResult.Created -> WorkspaceCreateFolderResult.Created(folder.toPickerFolder())
    is CreateFolderResult.Rejected -> WorkspaceCreateFolderResult.Rejected(error.toPickerError())
}
