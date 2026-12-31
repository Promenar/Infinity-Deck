package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.agent.AgentRetrievalMode
import com.promenar.infinity.data.agent.AgentSubagentModelPolicy
import com.promenar.infinity.data.agent.KnowledgeFileAccess
import com.promenar.infinity.data.agentconfig.AgentConfigCatalog
import com.promenar.infinity.data.agentconfig.AgentConfigService
import com.promenar.infinity.data.agentconfig.AgentsReadTool
import com.promenar.infinity.data.agentconfig.AgentsWriteTool
import com.promenar.infinity.data.approval.TimedApprovalGrantStore
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.branch.BranchWorktreeCommandOutput
import com.promenar.infinity.data.branch.BranchWorktreeService
import com.promenar.infinity.data.branch.SessionBranchTool
import com.promenar.infinity.data.branch.SessionListTool
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.document.DefaultUserAttachmentWorkspaceStore
import com.promenar.infinity.data.document.WorkspaceDocumentSaver
import com.promenar.infinity.data.exec.ExecForegroundState
import com.promenar.infinity.data.exec.ExecHeld
import com.promenar.infinity.data.exec.ExecKeepAlive
import com.promenar.infinity.data.exec.ExecRunInfo
import com.promenar.infinity.data.exec.ExecRunRegistry
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.generation.ContextCompactionPipeline
import com.promenar.infinity.data.generation.ContextCompactionService
import com.promenar.infinity.data.generation.ContextUsageEstimate
import com.promenar.infinity.data.generation.DefaultChatGenerationRunnerFactory
import com.promenar.infinity.data.generation.DraftDocumentBudget
import com.promenar.infinity.data.generation.desktopHostShellApprovalTarget
import com.promenar.infinity.data.generation.isDesktopHostShellRequest
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.data.generation.localRuntimeHostIdentity
import com.promenar.infinity.data.generation.DefaultGenerationCoordinator
import com.promenar.infinity.data.generation.DefaultSessionToolResolver
import com.promenar.infinity.data.generation.DesktopMediaViewPreprocessor
import com.promenar.infinity.data.generation.FileHeadlessInteractionPersistence
import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.generation.GenerationKnowledgePort
import com.promenar.infinity.data.generation.GenerationPresentationStore
import com.promenar.infinity.data.generation.HeadlessGenerationResumer
import com.promenar.infinity.data.generation.MediaViewTarget
import com.promenar.infinity.data.generation.RemoteMountTargetResolver
import com.promenar.infinity.data.generation.RoutedToolResultSummarizer
import com.promenar.infinity.data.generation.SessionToolResolver
import com.promenar.infinity.data.generation.TransferLocalBinding
import com.promenar.infinity.data.generation.UnlimitedAutomationConsent
import com.promenar.infinity.data.generation.ViewedMediaContextLoader
import com.promenar.infinity.data.generation.WorkspaceMediaViewer
import com.promenar.infinity.data.generation.generationResumption
import com.promenar.infinity.data.generation.knowledgeSearchAvailableForPrompt
import com.promenar.infinity.data.git.GitInvalidatingGenerationRunner
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.jobs.BackgroundJobCompletion
import com.promenar.infinity.data.jobs.BackgroundJobLocation
import com.promenar.infinity.data.jobs.BackgroundJobManager
import com.promenar.infinity.data.jobs.BackgroundJobStore
import com.promenar.infinity.data.knowledge.KnowledgeAccessPlanner
import com.promenar.infinity.data.knowledge.KnowledgeAccessPreview
import com.promenar.infinity.data.knowledge.KnowledgeTurnState
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaInputSource
import com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.network.DefaultAgentNetworkAccess
import com.promenar.infinity.data.network.DesktopPublicNetworkMonitor
import com.promenar.infinity.data.rag.effectiveKnowledgeFileAccess
import com.promenar.infinity.data.rag.effectiveRetrievalMode
import com.promenar.infinity.data.rag.resolveEffectiveRagOptions
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.mcp.McpInputSchemaPolicy
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.InteractiveInputReconciler
import com.promenar.infinity.data.repository.TaskRepository
import com.promenar.infinity.data.repository.ToolExecutionLedgerRepository
import com.promenar.infinity.data.repository.ToolOutputStore
import com.promenar.infinity.data.script.DefaultScriptToolRunner
import com.promenar.infinity.data.script.DesktopPythonScriptEngine
import com.promenar.infinity.data.script.QuickJsScriptEngine
import com.promenar.infinity.data.script.ScriptFileApprovalBroker
import com.promenar.infinity.data.secret.DefaultSecretDestinationWriter
import com.promenar.infinity.data.secret.SecretInputLedgerRepository
import com.promenar.infinity.data.secret.SessionSecretRecovery
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.chat.queue.ComposerDraftRecoveryStore
import com.promenar.infinity.data.repository.ContextFoldStore
import com.promenar.infinity.data.repository.ToolAllowlistScopes
import com.promenar.infinity.data.repository.ToolAllowlistStore
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.subagent.RoutedSubagentModelClient
import com.promenar.infinity.data.subagent.SubagentApprovalBroker
import com.promenar.infinity.data.subagent.SubagentLauncher
import com.promenar.infinity.data.subagent.SubagentModelSelection
import com.promenar.infinity.data.subagent.SubagentResultFiles
import com.promenar.infinity.data.subagent.SubagentResultTargets
import com.promenar.infinity.data.subagent.SubagentRunStore
import com.promenar.infinity.data.subagent.SubagentRunner
import com.promenar.infinity.data.subagent.SubagentRuntimeTexts
import com.promenar.infinity.data.subagent.SubagentToolHost
import com.promenar.infinity.data.subagent.SubagentToolOutcome
import com.promenar.infinity.ui.chat.ChatInspectorPreferenceStore
import com.promenar.infinity.data.skills.InstallApprovedSkillTool
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.resolveRemoteMountLocalFile
import com.promenar.infinity.data.story.agent.TheaterAgentService
import com.promenar.infinity.data.story.catalog.StoryAvatarFiles
import com.promenar.infinity.data.tailnet.DisabledTailnetRouting
import com.promenar.infinity.data.trigger.DefaultSystemTurnDispatcher
import com.promenar.infinity.data.trigger.DefaultSystemTurnRuntime
import com.promenar.infinity.data.trigger.SubagentCompletionSteering
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceFileDestinationBinding
import com.promenar.infinity.data.workspace.WorkspaceFileTarget
import com.promenar.infinity.data.workspace.WorkspaceFileTargetResolver
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.agentconfig.AgentConfigTools
import com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.domain.network.AgentNetworkPolicy
import com.promenar.infinity.domain.ports.ScheduledTaskPort
import com.promenar.infinity.domain.script.ScriptLanguages
import com.promenar.infinity.domain.script.ScriptRuntime
import com.promenar.infinity.domain.trigger.SystemTurnKind
import com.promenar.infinity.domain.trigger.SystemTurnOutcome
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.bg_subagent_context_limit
import com.promenar.infinity.resources.bg_subagent_execution_failed
import com.promenar.infinity.resources.bg_subagent_interrupted
import com.promenar.infinity.resources.bg_subagent_persistence_failed
import com.promenar.infinity.resources.bg_subagent_result_write_failed
import com.promenar.infinity.resources.bg_subagent_stop_persistence_failed
import com.promenar.infinity.resources.branch_auto_processing_paused
import com.promenar.infinity.resources.schedule_notification_failed_reason
import com.promenar.infinity.resources.subagent_model_unavailable
import com.promenar.infinity.resources.subagent_retry
import com.promenar.infinity.resources.subagent_retry_network
import com.promenar.infinity.resources.subagent_retry_rate_limit
import com.promenar.infinity.resources.subagent_retry_server
import com.promenar.infinity.resources.subagent_retry_timeout
import com.promenar.infinity.resources.subagent_retry_unknown
import com.promenar.infinity.resources.ux2_unavailable_tool_calling
import com.promenar.infinity.ui.chat.ApprovalPreview
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.GenerationFailureNotice
import com.promenar.infinity.ui.chat.manager.ApprovalManager
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.PostProcessor
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.chat.manager.ToolFailureSummary
import com.promenar.infinity.ui.chat.manager.WebSearchContextProvider
import com.promenar.infinity.ui.chat.manager.registry.DefaultSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.McpPublishedSchema
import com.promenar.infinity.ui.chat.manager.registry.McpRegistryConnection
import com.promenar.infinity.ui.chat.manager.registry.McpSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.ModularSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.UserSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.ui.chat.manager.skills.*
import com.promenar.infinity.utils.InfinityLogger
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** 应用级 S2 组装。生成、审批、工具回执和任务状态均使用共享业务实现。 */
class DesktopWave2S2Runtime internal constructor(
    private val graph: DesktopAppGraph,
    private val gate: SessionExecutionGate,
    private val routes: ProviderRequestRouter,
    private val http: OkHttpClient,
    private val enableBrowserTools: Boolean = defaultPlatformCapabilities().supportsWkWebViewBrowser,
    private val systemTurnNotifier: DesktopSystemTurnNotifier = MacDesktopSystemTurnNotifier,
) {
    private val owner = SupervisorJob()
    private val scope = CoroutineScope(owner + Dispatchers.IO)
    internal val store = ChatStore()
    private val paths = graph.paths
    private val database = graph.database
    private val rag = graph.wave3
    private val systems = graph.wave4SysSync
    internal val memorySearchPort get() = rag.memorySearchPort
    internal val scheduledTasks: ScheduledTaskPort get() = systems.scheduledTaskController
    private val knowledgeTurns = KnowledgeTurnState()
    private val settings = graph.platformServices.preferences.open("infinity_settings")
    private val configResolver = AgentConfigResolver(object : KeyValueStore by settings {
        override fun getString(key: String, defaultValue: String?): String? {
            val stored = settings.getString(key, defaultValue)
            if (key != "default_model" || !stored.isNullOrBlank()) return stored
            return graph.providerManager.getMainConfiguredModelId()?.takeIf(String::isNotBlank) ?: stored
        }
    })
    private val networkPolicy = AgentNetworkPolicy()
    internal val live = ToolLiveOutputStore()
    private val output = ToolOutputStore(paths.dataDir.resolve("tool-output"))
    private val ledger = ToolExecutionLedgerRepository(database)
    internal val grants = TimedApprovalGrantStore(scope)
    internal val vault = SessionSecretVault()
    private val commandRedactor = com.promenar.infinity.data.secret.SecretOutputRedactor(vault)
    private val activeExecs = ExecRunRegistry()
    private val keepAlive = object : ExecKeepAlive {
        override suspend fun <T> hold(run: ExecRunInfo, stop: () -> Unit, block: suspend () -> T): ExecHeld<T> {
            activeExecs.register(ExecRunRegistry.Active(run, stop))
            return try { ExecHeld(block(), ExecForegroundState.STARTED) }
            finally { activeExecs.unregister(run.id) }
        }
        override fun update(runId: String, transform: (ExecRunInfo) -> ExecRunInfo) = activeExecs.update(runId, transform)
    }
    val sshPrompts = com.promenar.infinity.data.ssh.SshUserPromptBroker()
    internal val ssh = SshRuntime(graph.sshHostStore, liveOutput = live, vault = vault)
    private val userSkillsDir = graph.platformPaths.filesDir.resolve("agent_skills")
    private val runner = DesktopS2CommandExecutor(
        graph.seatbeltExecutor, paths, userSkillsDir = userSkillsDir,
        writableCachePathsProvider = { home -> graph.settingsStore.state.value.resolveWritableCachePaths(home) },
        customAuthorizedPathsProvider = { graph.settingsStore.state.value.resolveCustomAuthorizedPaths() },
        commandAccessMode = ::commandAccessMode,
        verifyApprovedWorkspace = { id, cwd, target ->
            val current = graph.sessionRepository.getConfigurationById(id)
            current != null && target == desktopHostShellApprovalTarget(current, cwd) &&
                target == currentHostApprovalTarget(current)
        },
    )
    private val searchClient = HttpClient(OkHttp) { engine { preconfigured = http } }
    private val search = WebSearchContextProvider(graph.platformServices.preferences.open("infinity_search"), searchClient, graph.secretStore)
    private val workspace = graph.indexedWorkspace
    internal val mounts = DesktopS2Mounts(graph, ssh, workspace, gate, knowledgeBaseAllowed = { sessionId, rootUuid ->
        val session = graph.sessionRepository.getConfigurationById(sessionId)
        if (session == null) false else {
            val config = graph.agentRepository.getById(session.agentId)?.retrievalConfig
            effectiveKnowledgeFileAccess(config, session.options.toolsEnabled) != KnowledgeFileAccess.OFF &&
                rag.knowledgeCatalog.knowledgeBases(session, resolveEffectiveRagOptions(
                    session.ragOptions, memoryPolicy = config?.memoryPolicy ?: AgentMemoryPolicy(),
                )).any { it.rootUuid == rootUuid }
        }
    })
    internal val knowledgeAccessPlanner = KnowledgeAccessPlanner(
        graph.sessionRepository::getById, { graph.agentRepository.getById(it)?.retrievalConfig }, mounts, rag.knowledgeCatalog,
    )
    private val knowledge: GenerationKnowledgePort = DesktopGenerationKnowledge(database, rag.knowledgeCatalog, knowledgeTurns, knowledgeAccessPlanner)
    private val workspaceTargets by lazy {
        WorkspaceFileTargetResolver(
            sessions = graph.sessionRepository,
            workspace = workspace,
            mounts = mounts,
            sessionWorkspace = graph::resolveS2Workspace,
            userSkillsDirectory = userSkillsDir,
            directoryBackend = { graph.desktopExternalFolderBackend(it.root) },
        )
    }
    internal val documentWorkspaceSaver by lazy {
        WorkspaceDocumentSaver(
            workspaceTargets, workspace, mounts, graph.indexEvents, sessionFor = graph.sessionRepository::getById,
        )
    }
    internal suspend fun visibleMounts(id: String) = mounts.visible(id)
    private val remoteMountTargets = RemoteMountTargetResolver(
        mounts, { graph.sshHostStore.find(it)?.executionIdentity() },
        { id, _, path, writing ->
            val session = requireNotNull(graph.sessionRepository.getById(id))
            val claimed = requireNotNull(session.workspaceRootUuid)
            val relative = normalizeSftpToolWorkspacePath(path)
            resolveRemoteMountLocalFile(id, session.workspaceId ?: claimed, workingDirectory(id), relative, relative,
                privateRootUuid = claimed.takeIf { session.workspaceId == null }, writing = writing)
        },
    )
    val scriptApprovals = ScriptFileApprovalBroker()
    private val scriptRunner = DefaultScriptToolRunner(
        ScriptRuntime { id, request, capabilities ->
            val engine = if (request.language == ScriptLanguages.PYTHON) DesktopPythonScriptEngine(runner, workingDirectory(id))
                else QuickJsScriptEngine()
            try { engine.execute(request, capabilities) } finally { engine.cancel() }
        },
        workspace, mounts, graph.fileOperationRepository, graph.indexEvents, scriptApprovals,
        graph::resolveS2Workspace, networkPolicy, DisabledTailnetRouting,
    )
    private val tasks = TaskRepository(database.taskNodeDao(), database)
    internal val questions = AskUserLedgerRepository(database, gate)
    internal val secretInputs by lazy {
        SecretInputLedgerRepository(
            database,
            DefaultSecretDestinationWriter(
                { SecretGitCredentialStore(graph.secretStore) }, graph.sshHostStore,
                { graph.providerManager }, { backgroundJobManager }, vault,
                githubLoginAvailable = AppBuildInfo.githubOAuthClientId.isNotBlank(),
            ), gate,
        )
    }
    internal val interactions: GenerationInteractionStore = GenerationInteractionStore(
        FileHeadlessInteractionPersistence(paths.dataDir.resolve("headless-generation.json")),
    ).also { interactionStore ->
        interactionStore.onHeadlessDecision = { prompt, allowed ->
            scope.launch {
                try {
                    headlessResumer.resume(prompt, allowed)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    interactionStore.retryHeadlessResponse(prompt.id)
                    InfinityLogger.logError("桌面后台确认结算失败", failure)
                }
            }
        }
    }
    private val subagentCompletions = SubagentCompletionSteering(scope)
    internal val presentations = GenerationPresentationStore()
    internal val draftRecovery = ComposerDraftRecoveryStore()
    internal val subagentRuns = SubagentRunStore(graph.platformPaths.noBackupFilesDir.resolve("subagent-runs"))
    internal val subagentApprovals = SubagentApprovalBroker()
    internal val inspectorPreferences = ChatInspectorPreferenceStore(graph.preferences.open(ChatInspectorPreferenceStore.PREFS_NAME))
    internal val allowlist = ToolAllowlistStore(graph.platformPaths.noBackupFilesDir.resolve("tool-allowlist"))
    private val contextFolds = ContextFoldStore(graph.platformPaths.noBackupFilesDir.resolve("context-folds"))
    private val contextCompactionPipeline = ContextCompactionPipeline(contextFolds)

    internal suspend fun resolveToolAllowlistScope(sessionId: String, target: String) =
        ToolAllowlistScopes.resolveForSession(
            sessionId, target, graph::resolveS2Workspace, mounts,
        )

    private val agentConfigService: AgentConfigService by lazy {
        AgentConfigService(
            graph.agentRepository,
            graph.sessionRepository,
            catalog = { session ->
                val providers = graph.providerManager
                val configured = providers.providers.value.mapTo(hashSetOf()) { it.id }
                val directory = graph.resolveS2Workspace(session.id) as? SessionWorkspace.Directory
                val fileSkills = systems.skillCatalog.scan(
                    directory?.let { SkillWorkspace(it.workspace.id, it.root) },
                ).skills
                AgentConfigCatalog(
                    models = providers.providerModels.value.filter { it.providerId in configured }.associate { it.id to it.name } +
                        withContext(Dispatchers.IO) { graph.currentVisibleLocalModels().associate { it.id to it.name } },
                    skills = systems.skillRepository.getAllCustomSkills().first().associate { it.id to it.name } +
                        fileSkills.associate { it.id to (it.displayName ?: it.name) },
                    mcpServers = systems.skillRepository.getAllMcpServers().first().associate { it.id to it.name },
                )
            },
            workspaceName = { id -> graph.database.workspaceDao().getById(id)?.takeUnless { it.kind == "branch_shared" }?.displayName },
            ragConfig = { RagConfigPersistence(graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME)).loadFullConfig() },
            fallbackModelId = { graph.providerManager.getMainConfiguredModelId() },
            database = database,
            onSessionSaved = { saved, created, fields ->
                if (created) store.upsertSession(saved) else store.updateSession(saved.id) { current ->
                    current.copy(
                        title = if ("title" in fields) saved.title else current.title,
                        customPrompt = if ("customPrompt" in fields) saved.customPrompt else current.customPrompt,
                        modelId = if ("modelId" in fields) saved.modelId else current.modelId,
                        inferenceParams = if ("inferenceParams" in fields) saved.inferenceParams else current.inferenceParams,
                        activeSkillIds = if ("activeSkillIds" in fields) saved.activeSkillIds else current.activeSkillIds,
                        activeMcpServerIds = if ("activeMcpServerIds" in fields) saved.activeMcpServerIds else current.activeMcpServerIds,
                    )
                }
            },
        )
    }

    val publicNetwork = DesktopPublicNetworkMonitor(scope)
    val agentNetworkAccess = DefaultAgentNetworkAccess()
    val sessionManager = SessionManager(
        store, graph.sessionRepository, timedGrants = grants,
        coordinatedRetentionDelete = { id, mode -> graph.deleteSessionRecoverably(id, mode) },
        coordinatedWorktreeDelete = { id, mode -> graph.deleteSessionRecoverably(id, mode, removeWorktree = true) },
    )
    val messageManager = MessageManager(
        store, graph.messageRepository, graph.sessionRepository, scope,
        stateBoardRepository = graph.stateBoardRepository,
        memoryLifecycle = DesktopConversationMemoryPort(rag.conversationMemoryLifecycle),
        isSessionGenerating = { generationCoordinator.isSessionBusy(it) },
    )
    val builtinExecService: com.promenar.infinity.data.exec.BuiltinExecService =
        DesktopBuiltinExecService(runner, ::workingDirectory, ::runMode, vault, commandRedactor)
    val backgroundJobManager = BackgroundJobManager(
        scope, BackgroundJobStore(paths.dataDir.resolve("background-jobs")), paths.cachesDir.resolve("job-runs"), runner,
        prepareWorkspace = { job ->
            val root = workingDirectory(job.sessionId)
            BackgroundJobLocation(root, root, isolated = true, termuxShared = false, sessionId = job.sessionId)
        },
        prepareCommand = { kind, source, stdin, location, minutes ->
            builtinExecService.prepareBackgroundCommand(kind, source, stdin, location, minutes, location.sessionId)
        },
        completion = BackgroundJobCompletion(dispatcher = { systemTurnDispatcher }),
        keepAlive = keepAlive,
        keepAliveMode = "application_process",
        executionGate = gate,
        sessionExists = { database.sessionDao().getById(it) != null },
        sessionMode = ::runMode,
        liveOutput = live,
        vault = vault,
        redactor = commandRedactor,
    )

    private val mediaViewer = WorkspaceMediaViewer(graph.s2WorkspaceFiles, DesktopMediaViewPreprocessor(graph.s2WorkspaceFiles))

    private suspend fun mediaTarget(session: Session, stableId: String? = null): MediaViewTarget {
        val id = stableId ?: session.modelId.orEmpty()
        val route = (routes.resolve(id) as? ProviderResolution.Success)?.value ?: return MediaViewTarget()
        return MediaViewTarget(MediaViewTarget.capabilities(graph.currentProviderModelsWithLocal().firstOrNull { it.id == id }),
            route.config.protocolType, route.remoteModelId)
    }

    private suspend fun mediaTargetForSession(sessionId: String): MediaViewTarget =
        (store.getSession(sessionId) ?: graph.sessionRepository.getById(sessionId))
            ?.let { mediaTarget(it) }
            ?: MediaViewTarget()

    private val builtinRegistry = DefaultSkillRegistry().apply {
        listOf(
            CalculatorSkill(), CurrentTimeSkill(), AskUserTool(), RequestSecretSkill(), ShowSecretSkill(vault),
            ExecJsSkill(scriptRunner), RunScriptSkill(scriptRunner), PythonSandboxSkill(scriptRunner, desktop = true),
            ViewMediaSkill(mediaViewer) { id -> graph.sessionRepository.getById(id)?.let { mediaTarget(it) } ?: MediaViewTarget() },
            ReadToolOutputSkill(output), SessionBranchTool(), SessionListTool { graph.branchSessionService },
            AgentsReadTool { agentConfigService }, AgentsWriteTool { agentConfigService },
            InitializePlanSkill(tasks), GetPlanSkill(tasks), UpdatePlanSkill(tasks), DropPlanSkill(tasks),
            CanvasCreateSkill(graph.canvasStore), CanvasUpdateSkill(graph.canvasStore),
            CanvasReadSkill(graph.canvasStore), CanvasListSkill(graph.canvasStore),
            ArtifactPublishSkill(graph.sessionArtifacts), ArtifactListSkill(graph.sessionArtifacts),
            StateDefineSkill(graph.stateBoardRepository), StateUpdateSkill(graph.stateBoardRepository),
            StateGetSkill(graph.stateBoardRepository), StateRemoveSkill(graph.stateBoardRepository),
            ProductionDefineSkill(graph.productionRepository), ProductionAttachSkill(graph.productionRepository),
            ProductionGetSkill(
                graph.productionRepository,
                tasks = { withContext(Dispatchers.IO) { RoomMediaTaskStore(database).all().map { it.task } } },
                auditFiles = { graph.productionFileAudit.scan(it) },
            ),
            ProductionUpdateSkill(graph.productionRepository),
            ProductionRemoveSkill(graph.productionRepository),
            WebSearchSkill(search), WebFetchSkill(http, networkPolicy, DisabledTailnetRouting),
            ImageGenerationSkill(graph.providerManager, graph.s2WorkspaceFiles, graph.s2MediaDownloader, routes,
                graph.s2WorkspaceFiles, backgroundJobManager),
            MediaFetchSkill(graph.s2WorkspaceFiles, graph.s2MediaDownloader, sessionWorkspace = graph::resolveS2Workspace,
                jobs = backgroundJobManager),
        ).forEach(::register)
        longTermMemoryTools(rag.longTermMemoryRepository, rag.longTermMemoryPort).forEach(::register)
        register(KnowledgeSearchSkill(
            graph.sessionRepository::getById,
            { graph.agentRepository.getById(it)?.retrievalConfig },
            { session, reference ->
                rag.knowledgeCatalog.documentLocation(session, reference)?.let {
                    KnowledgeToolLocation(KnowledgeToolLocationKind.valueOf(it.kind.name), it.path)
                }
            },
            rag.ragProvider, rag.kgProvider, DesktopKnowledgeToolTurns(knowledgeTurns),
            knowledgeAccessAvailable = { current ->
                getSkillByRuntimeToolId("request_knowledge_access") != null &&
                    effectiveKnowledgeFileAccess(
                        graph.agentRepository.getById(current.agentId)?.retrievalConfig,
                        current.options.toolsEnabled,
                    ) == KnowledgeFileAccess.ON_REQUEST
            },
        ))
        register(RequestKnowledgeAccessSkill(
            { id, base, mode, receipt ->
                val approved = json.decodeFromString<KnowledgeAccessPreview>(receipt)
                if (approved.sessionId != id || approved.knowledgeBase != base || approved.accessMode != mode) {
                    throw com.promenar.infinity.domain.storage.ExternalFolderException("APPROVAL_TARGET_CHANGED", "审批目标与申请不一致")
                }
                if (!approved.allowed) throw com.promenar.infinity.domain.storage.ExternalFolderException("ACCESS_DENIED", approved.reason ?: "文档范围不允许挂载")
                knowledgeAccessPlanner.mount(approved)
            },
            graph.sessionRepository::getById,
            { graph.agentRepository.getById(it)?.retrievalConfig },
            DesktopKnowledgeToolTurns(knowledgeTurns),
        ))
        register(InstallApprovedSkillTool(systems.skillCatalog))
        val files = graph.fileOperationRepository
        listOf(FileReadSkill(files, workspace), FileWriteSkill(files, workspace), FileDiffSkill(files, workspace),
            FilePatchSkill(files, workspace), FileListSkill(workspace), FileSearchSkill(workspace, files),
            CreateFileSkill(workspace, files), CreateDirectorySkill(workspace),
            MoveFileSkill(workspace, graph.indexEvents), DeleteFileSkill(workspace),
        ).forEach { register(MountedWorkspaceSkill(it, mounts, workspace, files, graph.indexEvents)) }
        if (defaultPlatformCapabilities().supportsSeatbeltShell) {
            register(ShellExecSkill(builtinExecService, backgroundJobManager))
            register(PythonExecSkill(builtinExecService, backgroundJobManager))
            register(GitExecSkill(builtinExecService, backgroundJobManager))
        }
        if (enableBrowserTools) {
            val screenshotPublisher = DesktopWorkspaceBrowserScreenshotPublisher(
                store = graph.s2WorkspaceFiles,
                viewer = mediaViewer,
                target = ::mediaTargetForSession,
            )
            browserTools(graph.agentBrowser, networkPolicy, screenshotPublisher).forEach(::register)
        }
        backgroundJobTools(backgroundJobManager).forEach(::register)
        val theater = TheaterAgentService(
            database, graph.storyCatalogRepository, graph.storyRoomManager, graph.storyAccessPolicy, graph.storyRunStore,
            StoryAvatarFiles(paths.portraitsDir.resolve("avatars")),
            graph.theaterRuntime.workspaceMedia(graph.s2WorkspaceFiles),
        )
        theaterTools(theater).forEach(::register)
        remoteMountMutationTools(remoteMountTargets, mounts::remoteBackend).forEach(::register)
        register(AgentTaskSkill(
            policyFor = { context ->
                graph.sessionRepository.getById(context.sessionId)?.let { subagentPolicy(it) }
                    ?: AgentSubagentModelPolicy()
            },
            modelSupportsToolCalling = ::subagentModelSupportsTools,
        ) { subagentLauncher })
        register(AgentWaitSkill { subagentLauncher })
        val subagentAddress = SubagentAddressHandler({ subagentLauncher }) { context, run, message ->
            mailbox.recordSubagentSend(context.sessionId, run.id, run.description, message)
        }
        val branchAddress = object : SessionAddressHandler {
            override fun accepts(id: String) = !id.startsWith("sa_")
            override suspend fun execute(operation: String, id: String, args: JsonObject, context: SkillExecutionContext) =
                graph.branchSessionService.address(operation, id, args, context)
        }
        listOf("session_read", "session_search", "session_send", "session_stop").forEach {
            register(SessionSubagentSkill(it, listOf(subagentAddress, branchAddress)))
        }
        sshTools(ssh, backgroundJobManager, SftpTransferAccess(workspaceFile = ::sftpFile, indexEvents = graph.indexEvents)).forEach(::register)
        sshHostManagementTools(graph.sshHostStore, object : SshHostManagementRuntime {
            override suspend fun probe(alias: String) = ssh.probe(alias)
            override suspend fun run(owner: String, alias: String, command: String): Int? =
                ssh.exec(owner, alias, command, timeoutSeconds = 30, maxOutputChars = 4_000).let {
                    if (it.timedOut) null else it.exitCode
                }
            override suspend fun stopForward(alias: String) = ssh.stopForward(alias)
            override fun generateKey() = com.promenar.infinity.data.ssh.SshKeyGenerator.generate().use {
                it.privateKey.copyOf() to it.publicKey
            }
        }, sshPrompts) { settings.getBoolean("ssh_agent_host_management", true) }.forEach(::register)
        val mediaModels = ProviderCloudMediaModelSource(graph.providerManager)
        val mediaInputs = WorkspaceCloudMediaInputSource(graph.s2WorkspaceFiles)
        fun productionTool(definition: SkillDefinition) = object : SkillDefinition by definition {
            override suspend fun execute(args: JsonObject, context: SkillExecutionContext): com.promenar.infinity.data.model.ToolResult {
                graph.productionMediaRuntime()
                return definition.execute(args, context)
            }
        }
        val runtime = graph::requireInstalledProductionMediaRuntime
        listOf(
            ProductionPlanSkill { runtime().planner }, ProductionGenerateSkill { runtime().planner },
            ProductionGenerationTasksSkill({ runtime().store }, { runtime().queue }),
            ProductionOperationsSkill { runtime().processing }, ProductionDeriveSkill { runtime().processing },
            ProductionScoreSkill { runtime().processing }, ProductionExtendSkill { runtime().chains },
            ProductionRunSkill { runtime().runs },
            SpeechGenerationSkill(graph.providerManager, mediaModels, { runtime().geminiAudioBackend }, graph.s2WorkspaceFiles, backgroundJobManager),
            MusicGenerationSkill(graph.providerManager, mediaModels, mediaInputs, { runtime().geminiAudioBackend }, graph.s2WorkspaceFiles, backgroundJobManager),
        ).map(::productionTool).forEach(::register)
        register(VideoGenerationSkill(
            registry = { graph.productionMediaRuntime().registry },
            queue = { runtime().queue },
            mediaResolver = graph.s2WorkspaceFiles,
            jobs = backgroundJobManager,
            scope = scope,
            models = { graph.providerManager.providerModels.value },
            cloudModels = mediaModels,
            comfyTemplate = { graph.comfyModule.repository.templateByChannel(it).template },
            normalizePath = { sessionId, path -> graph.s2WorkspaceFiles.normalizeRelativePath(sessionId, path) },
        ))
        val comfy = graph.comfyModule
        val comfySubmitter = graph.comfySubmitterSupport
        val productionComfyRun by lazy {
            val media = runtime()
            ComfyRunWorkflowSkill(
                repository = comfy.repository,
                executionEngine = comfy.executionEngine,
                jobs = backgroundJobManager,
                productionRunBridge = ComfyProductionRunBridge(
                    workStore = media.workStore,
                    runService = media.runs,
                    queue = { media.queue },
                ),
            )
        }
        comfyTools(
            repository = comfy.repository,
            chainStore = comfy.chainStore,
            executionEngine = comfy.executionEngine,
            submitterRunner = comfy.submitterRunner,
            jobs = backgroundJobManager,
            readWorkspaceFile = comfySubmitter::readWorkspaceFile,
            importSkillSubmitter = comfySubmitter::importSkillSubmitter,
        ).forEach { tool ->
            val registered = if (tool is ComfyRunWorkflowSkill) object : SkillDefinition by tool {
                override suspend fun execute(args: JsonObject, context: SkillExecutionContext): com.promenar.infinity.data.model.ToolResult {
                    // 只有制作目标需要在挂起调用中安装制作运行时。
                    val hasProductionTarget = listOf("shot_ref", "asset_id").any { key ->
                        (args[key] as? JsonPrimitive)?.let { it.isString && it.content.isNotBlank() } == true
                    }
                    if (!hasProductionTarget) return tool.execute(args, context)
                    graph.productionMediaRuntime()
                    return productionComfyRun.execute(args, context)
                }
            } else tool
            register(registered)
        }
    }
    internal val skillCatalog = DesktopS2SkillCatalog(systems.skillCatalog, graph::resolveS2Workspace)
    val mcpSkillRegistry = McpSkillRegistry(
        systems.skillRepository, scope,
        connection = object : McpRegistryConnection {
            override val revision get() = systems.mcpConnectionSettings.revision
            override fun isSupported(id: String, type: String, url: String) =
                systems.mcpConnectionSettings.isAllowed(id, type, url)
            override fun connect(url: String, id: String, allowed: () -> Boolean) = systems.mcpClient(url, id, allowed)
            override fun connect(type: String, url: String, id: String, allowed: () -> Boolean) =
                systems.mcpClientFor(type, url, id, allowed)
            override fun parseSchema(raw: String): McpPublishedSchema =
                McpInputSchemaPolicy.parse(raw).let { McpPublishedSchema(it.schema.toString(), it.headerParameters) }
        },
        mediaStore = graph.s2WorkspaceFiles,
    )
    val skillRegistry = ModularSkillRegistry(listOf(
        builtinRegistry, scheduleSkillRegistry(scheduledTasks), AgentSkillToolRegistry(skillCatalog, sessionId = null),
        UserSkillRegistry(systems.skillRepository), mcpSkillRegistry,
    ))
    val sessionToolResolver: SessionToolResolver by lazy { createDesktopSessionToolResolver(false) }
    val mainChatToolResolver: SessionToolResolver by lazy { createDesktopSessionToolResolver(true) }

    private fun createDesktopSessionToolResolver(stableKnowledgeAvailability: Boolean): SessionToolResolver =
        object : SessionToolResolver {
            override fun resolve(session: Session): List<ProtocolTool> =
                error("桌面会话工具需要使用挂起解析入口")

            override suspend fun resolveAsync(session: Session): List<ProtocolTool> {
                val config = if (session.options.toolsEnabled) graph.agentRepository.getById(session.agentId)?.retrievalConfig else null
                return DefaultSessionToolResolver(
                    settings = settings,
                    skillRegistry = skillRegistry,
                    longTermMemoryAllowedAsync = rag.longTermMemoryAccess::isEnabled,
                    knowledgeSearchAllowedAsync = { current ->
                        if (stableKnowledgeAvailability) knowledgeSearchAvailableForPrompt(current, config)
                        else effectiveRetrievalMode(config, current.options.toolsEnabled) != AgentRetrievalMode.AUTO &&
                            rag.knowledgeCatalog.hasIndexedMaterialAsync(current, resolveEffectiveRagOptions(
                                current.ragOptions, memoryPolicy = config?.memoryPolicy ?: AgentMemoryPolicy(),
                            ))
                    },
                    knowledgeAccessAllowed = { current ->
                        effectiveKnowledgeFileAccess(config, current.options.toolsEnabled) == KnowledgeFileAccess.ON_REQUEST
                    },
                    subagentModelPolicy = { config?.subagentModels ?: AgentSubagentModelPolicy() },
                    modelName = { modelId -> graph.currentProviderModelsWithLocal().firstOrNull { it.id == modelId }?.name },
                    mediaCapabilities = { current ->
                        MediaViewTarget.capabilities(graph.currentProviderModelsWithLocal().firstOrNull { it.id == current.modelId })
                    },
                ).resolveAsync(session)
            }
        }
    private val routeGate = ChatProviderRouteGate(routes)
    private val fallbackProvider = LlmProvider.resolving(ProtocolType.OpenAI_ChatCompletions) { error("请求缺少已配置的会话模型") }
    private val summarizer = RoutedToolResultSummarizer(routeGate, graph::createLocalLlmProvider)

    private suspend fun subagentPolicy(session: Session): AgentSubagentModelPolicy =
        graph.agentRepository.getById(session.agentId)?.subagentModelPolicy ?: AgentSubagentModelPolicy()

    private fun subagentModelSupportsTools(modelId: String): Boolean =
        SubagentModelSelection.supportsToolCalling(modelId, graph.currentProviderModelsWithLocal())

    private val subagentToolHost = object : SubagentToolHost {
        override suspend fun tools(session: Session): List<ProtocolTool> = sessionToolResolver.resolveForExecution(session)

        override suspend fun target(session: Session, tool: ProtocolTool, arguments: String): String? =
            approvalTarget(session, tool, arguments)

        override suspend fun isGranted(sessionId: String, toolName: String, target: String): Boolean = false

        override suspend fun remember(sessionId: String, toolName: String, target: String) = Unit

        override fun preview(toolName: String, arguments: JsonObject): String =
            desktopSubagentApprovalPreview(toolName, arguments)

        override suspend fun execute(
            tool: ProtocolTool,
            arguments: JsonObject,
            context: SkillExecutionContext,
        ): SubagentToolOutcome = gate.withNewSessionAdmission(context.sessionId) {
            systems.requireWritable()
            val skill = skillRegistry.getSkillByRuntimeToolId(tool.runtimeToolId)?.takeIf { it.name == tool.function.name }
                ?: return@withNewSessionAdmission SubagentToolOutcome("工具当前不可用", failed = true)
            val result = try {
                skill.execute(arguments, context)
            } finally {
                try {
                    withContext(NonCancellable + Dispatchers.IO) {
                        graph.branchSessionService.afterTools(context.sessionId)
                    }
                } finally {
                    runCatching { graph.gitStatusCache.invalidateAll() }
                }
            }
            val failed = result.status != "success"
            SubagentToolOutcome(if (failed) ToolFailureSummary.format(result.content) else result.content, failed)
        }
    }

    private val subagentResultFiles by lazy {
        SubagentResultFiles(object : SubagentResultTargets {
            override suspend fun primaryDestination(sessionId: String) = workspaceTargets.primaryDestination(sessionId)

            override suspend fun presenter(sessionId: String) = workspaceTargets.presenter(sessionId)

            override suspend fun resolveForWrite(sessionId: String, path: String, destination: WorkspaceFileDestinationBinding) =
                workspaceTargets.resolve(sessionId, path, writing = true, destination = destination, initializeMissingPrivateRoot = true)

            override suspend fun checkCurrent(target: WorkspaceFileTarget, path: String) =
                workspaceTargets.checkCurrent(target, path)
        }, workspace, mounts, graph.indexEvents)
    }

    private val subagentRuntimeTexts: SubagentRuntimeTexts
        get() {
            val defaults = SubagentRuntimeTexts()
            return SubagentRuntimeTexts(
                retry = { code, seconds, attempt ->
                    val reasonRes = when (code) {
                        GenerationFailureCode.RATE_LIMIT -> Res.string.subagent_retry_rate_limit
                        GenerationFailureCode.NETWORK -> Res.string.subagent_retry_network
                        GenerationFailureCode.TIMEOUT -> Res.string.subagent_retry_timeout
                        GenerationFailureCode.SERVER -> Res.string.subagent_retry_server
                        else -> Res.string.subagent_retry_unknown
                    }
                    val reasonFallback = when (code) {
                        GenerationFailureCode.RATE_LIMIT -> "限流"
                        GenerationFailureCode.NETWORK -> "网络错误"
                        GenerationFailureCode.TIMEOUT -> "超时"
                        GenerationFailureCode.SERVER -> "服务器错误"
                        else -> "请求中断"
                    }
                    val reason = resolveDesktopString(reasonRes, reasonFallback)
                    formatDesktopString(
                        Res.string.subagent_retry,
                        reason,
                        seconds,
                        attempt,
                        fallback = "$reasonFallback，${seconds} 秒后第 ${attempt} 次重试",
                    )
                },
                interrupted = resolveDesktopString(Res.string.bg_subagent_interrupted, defaults.interrupted),
                resultWriteFailed = resolveDesktopString(Res.string.bg_subagent_result_write_failed, defaults.resultWriteFailed),
                executionFailed = resolveDesktopString(Res.string.bg_subagent_execution_failed, defaults.executionFailed),
                persistenceFailed = resolveDesktopString(Res.string.bg_subagent_persistence_failed, defaults.persistenceFailed),
                stopPersistenceFailed = resolveDesktopString(Res.string.bg_subagent_stop_persistence_failed, defaults.stopPersistenceFailed),
                contextLimit = resolveDesktopString(Res.string.bg_subagent_context_limit, defaults.contextLimit),
                modelUnavailable = { model ->
                    formatDesktopString(
                        Res.string.subagent_model_unavailable,
                        model,
                        fallback = defaults.modelUnavailable(model),
                    )
                },
                modelToolCallingUnsupported = resolveDesktopString(
                    Res.string.ux2_unavailable_tool_calling,
                    defaults.modelToolCallingUnsupported,
                ),
            )
        }

    internal val subagentLauncher: SubagentLauncher by lazy {
        val texts = subagentRuntimeTexts
        SubagentLauncher(
            runner = SubagentRunner(
                models = RoutedSubagentModelClient(routeGate, graph::createLocalLlmProvider),
                maxStreamRetries = {
                    settings.getInt(STREAM_RETRY_LIMIT_KEY, DEFAULT_STREAM_RETRY_LIMIT)
                        .coerceIn(0, MAX_STREAM_RETRY_LIMIT)
                },
                retryText = texts.retry,
                host = subagentToolHost,
                approvals = subagentApprovals,
                liveOutput = live,
                contextLimitText = texts.contextLimit,
                modelSupportsToolCalling = ::subagentModelSupportsTools,
                modelUnavailableText = texts.modelUnavailable,
                modelToolCallingUnsupportedText = texts.modelToolCallingUnsupported,
            ),
            store = subagentRuns,
            session = { id ->
                if (gate.isDeleting(id)) null else graph.sessionRepository.getById(id)
            },
            modelFor = { session ->
                session.modelId?.takeIf(String::isNotBlank)
                    ?: configResolver.resolve(graph.agentRepository.getById(session.agentId)).modelId.takeIf(String::isNotBlank)
                    ?: graph.providerManager.getMainConfiguredModelId()
            },
            taskTokenLimit = { settings.getInt("task_token_limit", 0).coerceAtLeast(0).toLong() },
            applicationScope = scope,
            dispatcher = { systemTurnDispatcher },
            contextWindow = { id -> graph.currentProviderModelsWithLocal().firstOrNull { it.id == id }?.contextLength },
            writeResult = { session, run, content ->
                gate.withNewSessionAdmission(session.id) {
                    systems.requireWritable()
                    subagentResultFiles.write(session, run, content)
                }
            },
            texts = texts,
            modelPolicyFor = ::subagentPolicy,
        )
    }

    private suspend fun sftpFile(id: String, claimedRoot: String, path: String, writing: Boolean): SftpToolLocalFile? {
        val session = graph.sessionRepository.getById(id) ?: return null
        if (session.workspaceRootUuid != claimedRoot) return null
        val root = workingDirectory(id)
        val relative = normalizeSftpToolWorkspacePath(path)
        val local = resolveRemoteMountLocalFile(
            id, session.workspaceId ?: claimedRoot, root, relative, relative,
            privateRootUuid = claimedRoot.takeIf { session.workspaceId == null }, writing = writing,
        )
        return SftpToolLocalFile(DesktopS2SftpFile(DesktopExternalFolderBackend(root), relative), local.identity)
    }

    private suspend fun currentHostApprovalTarget(session: Session): String? = try {
        desktopHostShellApprovalTarget(session, workingDirectory(session.id))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IllegalStateException) {
        null
    } catch (_: java.io.IOException) {
        null
    }

    internal suspend fun approvalTarget(
        session: Session,
        tool: ProtocolTool,
        arguments: String,
        assistantMessageId: String? = null,
        expectedTarget: String? = null,
    ): String? {
        if (tool.function.name == "request_knowledge_access") {
            val validArgs = (com.promenar.infinity.domain.tool.ToolArgumentsValidator()
                .validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
            return knowledge.approvalTarget(session.id, validArgs)
        }
        if (tool.function.name == "production_update" && assistantMessageId != null) {
            val validArgs = (com.promenar.infinity.domain.tool.ToolArgumentsValidator()
                .validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
            val ops = validArgs?.get("operations") as? kotlinx.serialization.json.JsonArray
            val reason = validArgs?.let {
                runCatching { com.promenar.infinity.data.production.ProductionLockApprovalPlanner.extractReason(it) }.getOrDefault("")
            }.orEmpty()
            return ops?.let {
                graph.productionRepository
                    .preflightLockApproval(session.id, assistantMessageId, it, reason, expectedTarget = expectedTarget)
                    ?.authorizationTarget
            }
        }
        if (tool.function.name == "comfy_run_workflow") {
            val validArgs = (com.promenar.infinity.domain.tool.ToolArgumentsValidator()
                .validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
            return validArgs?.let {
                com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
                    .analyze(graph.comfyModule.repository, it)
                    ?.authorizationTarget
            }
        }
        if (tool.function.name == AgentConfigTools.WRITE) {
            return agentConfigService.preflight(session, arguments).target
        }
        if (ExecutionModeCodec.parseOrWorkspace(session.executionMode) == ExecutionMode.WORKSPACE &&
            isDesktopHostShellRequest(tool, arguments)) {
            return currentHostApprovalTarget(session)
        }
        return graph.branchSessionService.approvalTarget(session, tool.function.name, arguments)
            ?: com.promenar.infinity.data.generation.resolveSharedSessionToolTarget(
                session, tool, arguments, repository = workspace, mounts = mounts, sshHostStore = graph.sshHostStore, sshSessionHost = ssh::sessionHost, sftpRuntime = ssh,
                workspaceTransferLocal = { id, root, path, writing -> sftpFile(id, root, path, writing)?.let { TransferLocalBinding(it.file, it.identity) } },
            )
    }

    val toolExecutor = ToolExecutor(
        store, messageManager, skillRegistry, mainChatToolResolver, tasks, ledger, gate,
        grantVerifier = { session, definition, args, target -> approvalTarget(session, definition.toProtocolTool(), args.toString()) == target },
        liveOutput = live,
        afterTools = { sessionId ->
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    graph.branchSessionService.afterTools(sessionId)
                }
            } finally {
                runCatching { graph.gitStatusCache.invalidateAll() }
            }
        },
    )
    val approvalManager = ApprovalManager(
        store, ledger, messageManager, graph.sessionRepository, gate,
        toolAllowlistStore = allowlist,
        resolveExecutionTarget = { session, assistantId, identity ->
            val args = session.messages.firstOrNull { it.id == assistantId }?.toolCalls
                ?.firstOrNull { it.id == identity.toolCallId }?.arguments
            val definition = mainChatToolResolver.resolveForExecution(session).singleOrNull { it.runtimeToolId == identity.runtimeToolId }
            if (args == null || definition == null) null else approvalTarget(
                session, definition, args, assistantMessageId = assistantId, expectedTarget = identity.executionTarget,
            )
        },
        resolveAllowlistScope = ::resolveToolAllowlistScope,
        timedGrants = grants,
    ).apply {
        setCallbacks(
            onGenerateMessage = { id, _, _ ->
                generationResumption(requireNotNull(store.getSession(id)))?.let { turn ->
                    val observed = generationCoordinator.observe(id).value
                    observed?.let {
                        generationCoordinator.acknowledgeTerminal(it.taskId)
                        generationCoordinator.release(id, it.taskId)
                    }
                    generationCoordinator.start(GenerationRequest(
                        id, turn.assistant.id, turn.user.id, turn.user.content, emptyList(),
                        GenerationRuntimePolicy.BACKGROUND_ALLOWED, requestId = "approval:${UUID.randomUUID()}",
                    ))
                }
            },
            onExecuteTools = { id, assistantId, allowed ->
                val calls = store.getSession(id)?.messages?.firstOrNull { it.id == assistantId }?.toolCalls.orEmpty()
                if (calls.any { it.id in allowed }) {
                    ssh.resumeOwner("agent:$id")
                    toolExecutor.executeTools(id, assistantId, calls, allowed)
                }
            },
        )
    }
    private val postProcessor = PostProcessor(store, sessionManager, messageManager, titleScope = scope).apply {
        setTitleGenerator { params ->
            val quickModelId = settings.getString("preset_summary_model", "")
            PostProcessor.generateTitleWithFallback(
                params = params,
                quickModelId = quickModelId,
            ) { request -> summarizer.summarizePrompt(request)?.content }
        }
    }
    internal val contextBuilder = ContextBuilder(
        ragProvider = rag.ragProvider,
        kgProvider = rag.kgProvider,
        longTermMemoryRepository = rag.longTermMemoryRepository,
        longTermMemoryAccess = rag.longTermMemoryPort,
        onEmbeddingNotConfigured = rag.embeddingSetupHint::onEmbeddingNotConfigured,
        taskRepository = tasks,
        stateBoardRepository = graph.stateBoardRepository,
        productionRepository = graph.productionRepository,
        productionTasks = { withContext(Dispatchers.IO) { RoomMediaTaskStore(database).all().map { it.task } } },
    )
    val contextCompactionService: ContextCompactionService by lazy {
        ContextCompactionService(
            isGenerating = { generationCoordinator.isSessionBusy(it) },
            manualCompaction = { id, progress ->
                systems.requireWritable()
                prepareSession(id)
                val taskId = "desktop-compaction:${UUID.randomUUID()}"
                presentations.begin(id, taskId)
                try {
                    factory.createRuntime(id, taskId).compactNow(id, progress)
                } finally {
                    scope.launch {
                        delay(3000)
                        presentations.finish(id, taskId)
                    }
                }
            },
            admission = { id, action -> gate.withSessionMutation(id) { action() } },
            applicationScope = scope,
        )
    }

    suspend fun estimateContextUsage(sessionId: String): ContextUsageEstimate =
        withContext(Dispatchers.Default) {
            gate.withNewSessionAdmission(sessionId) {
                store.getOrLoadSession(sessionId) { graph.sessionRepository.getById(sessionId) }
                factory.createRuntime(sessionId, "context-estimate").estimateContext(sessionId)
            }
        }

    suspend fun estimateDraftDocumentBudget(
        sessionId: String,
        text: String,
        documents: List<MessageDocumentAttachment>,
    ): DraftDocumentBudget =
        withContext(Dispatchers.Default) {
            gate.withNewSessionAdmission(sessionId) {
                store.getOrLoadSession(sessionId) { graph.sessionRepository.getById(sessionId) }
                factory.createRuntime(sessionId, "draft-budget")
                    .estimateDraftDocumentBudget(sessionId, text, documents)
            }
        }

    private val factory: DefaultChatGenerationRunnerFactory by lazy {
        DefaultChatGenerationRunnerFactory(
            preferences = settings, applicationScope = scope, store = store, agentRepository = graph.agentRepository,
            configResolver = configResolver, routeGate = routeGate,
            contextBuilder = contextBuilder, messageManager = messageManager,
            localProviderFactory = graph::createLocalLlmProvider, provider = fallbackProvider, toolLedger = ledger,
            prepareLocalContext = { name -> graph.localInferenceEngine.ensureMainContextSize(name) },
            fallbackModelId = graph.providerManager::getMainConfiguredModelId,
            toolExecutor = toolExecutor, postProcessor = postProcessor, memoryManager = DesktopGenerationMemory { rag.memoryManager },
            knowledge = knowledge,
            sessionGraph = { session, assistant, user -> rag.sessionGraphScheduler.schedule(session, assistant, user) },
            sessionState = { session, assistant, user -> rag.sessionStateScheduler.schedule(session, assistant, user) },
            summaryManager = summarizer.historySummaryManager(fallbackProvider), sessionManager = sessionManager,
            skillRegistry = skillRegistry, toolResolver = mainChatToolResolver, presentationStore = presentations, skillCatalog = skillCatalog,
            toolAllowlistStore = allowlist,
            workspaceRepository = workspace, externalFolders = mounts, outputStore = output, interactionStore = interactions, sshRuntime = ssh,
            compactionPipeline = contextCompactionPipeline,
            compactionService = contextCompactionService, sessionWorkspace = graph::resolveS2Workspace,
            runtimeHostIdentity = localRuntimeHostIdentity({ graph.secretStore }, "macos") {
                runCatching { java.net.InetAddress.getLocalHost().hostName.substringBefore(".local") }.getOrDefault("macOS")
            },
            builtinWorkspacePathProvider = { peekBuiltinWorkspacePath(it) },
            builtinUserSkillsPathProvider = { userSkillsDir.canonicalFile.path },
            mediaContextLoader = ViewedMediaContextLoader(mediaViewer, ::mediaTarget),
            composerQueueStore = graph.composerQueueStore, stateBoardRepository = graph.stateBoardRepository,
            productionRepository = graph.productionRepository,
            productionTurnEnd = { sessionId -> graph.productionFileAudit.scan(sessionId) },
            runModeCheck = { null }, platformToolTarget = { s, t, a -> approvalTarget(s, t, a) }, askUserLedger = questions,
            secretInputLedger = secretInputs,
            agentConfigService = { agentConfigService },
            subagentUsage = subagentRuns, subagentCompletions = subagentCompletions, branchService = { graph.branchSessionService },
            branchPlans = graph.s2BranchPlans, sessionMailbox = mailbox, timedGrants = grants,
            cleanupGate = gate, comfyRepository = graph.comfyModule.repository,
            attachmentWorkspaceStore = DefaultUserAttachmentWorkspaceStore(documentWorkspaceSaver),
        )
    }
    val generationCoordinator: DefaultGenerationCoordinator by lazy {
        // 工厂按任务延迟创建，避免手动压缩准入与应用图构造相互等待。
        DefaultGenerationCoordinator(scope, { request, task ->
            systems.requireWritable()
            GitInvalidatingGenerationRunner(factory.create(request, task), graph.gitStatusCache::invalidateAll)
        }, presentations, executionGate = gate, compactionService = contextCompactionService)
    }

    internal val messageBridge get() = messageManager

    internal suspend fun loadGenerationSession(id: String): Session? = withContext(Dispatchers.IO) {
        if (!database.sessionDao().existsById(id)) return@withContext null
        ensurePrivateRoot(id)
        val session = graph.sessionRepository.getById(id) ?: return@withContext null
        if (session.ragOptions != null) return@withContext session
        val config = RagConfigPersistence(graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME)).loadFullConfig()
        val policy = graph.agentRepository.getById(session.agentId)?.memoryPolicy ?: AgentMemoryPolicy()
        val options = policy.defaultsFor(RagOptions(
            enableMemory = config.enableMemory,
            enableDocs = config.enableDocs,
            enableRerank = config.enableRerank,
            enableKnowledgeGraph = config.enableKnowledgeGraph,
        ))
        graph.sessionRepository.updatePartial(id, mapOf("ragOptions" to options))
        session.copy(ragOptions = options)
    }

    private val headlessResumer: HeadlessGenerationResumer by lazy {
        HeadlessGenerationResumer(
            store = store, interactions = interactions, coordinator = generationCoordinator, messages = messageManager,
            awaitReady = { systems.backupRuntime.state.first { it == BackupStartupState.Ready } },
            loadSession = ::loadGenerationSession,
            updateSession = sessionManager::updateSession,
            confirmUnlimited = { UnlimitedAutomationConsent(settings).confirm() },
            track = {},
            executionGate = gate,
        )
    }

    private val baseSystemTurnRuntime: DefaultSystemTurnRuntime by lazy {
        DefaultSystemTurnRuntime(
            startup = systems.backupRuntime.state,
            store = store,
            findSession = ::loadGenerationSession,
            exists = { database.sessionDao().existsById(it) },
            hasApproval = { database.sessionDao().hasPendingUserInteraction(it) },
            messages = messageManager,
            coordinator = generationCoordinator,
            trackForeground = {},
            interactions = interactions,
            executionGate = gate,
            notify = { request, outcome, reply ->
                dispatchSystemTurnNotification(request, outcome, reply)
            },
            failureText = { error ->
                val defaultReason = resolveDesktopString(Res.string.schedule_notification_failed_reason, "本轮未能完成")
                error?.let {
                    val template = GenerationFailureNotice.resourceTemplate(
                        GenerationFailureNotice.from(it.failure),
                    )
                    formatDesktopString(
                        template.resource,
                        *template.args.toTypedArray(),
                        fallback = defaultReason,
                    )
                } ?: defaultReason
            },
            subagentCompletions = subagentCompletions,
            admitMessageWake = mailbox::admitWake,
        )
    }
    private val systemTurnRuntime: com.promenar.infinity.data.trigger.SystemTurnRuntime by lazy {
        val delegate = baseSystemTurnRuntime
        object : com.promenar.infinity.data.trigger.SystemTurnRuntime by delegate {
            override suspend fun run(
                request: SystemTurnRequest,
                ticket: com.promenar.infinity.data.trigger.SystemTurnAdmissionTicket,
            ): SystemTurnOutcome? {
                graph.beginSystemTurn(request.sessionId)
                return try {
                    delegate.run(request, ticket)
                } finally {
                    graph.endSystemTurn(request.sessionId)
                }
            }

            override suspend fun runSubagentCompletion(
                request: SystemTurnRequest,
                ticket: com.promenar.infinity.data.trigger.SystemTurnAdmissionTicket,
            ): SystemTurnOutcome? {
                graph.beginSystemTurn(request.sessionId)
                return try {
                    delegate.runSubagentCompletion(request, ticket)
                } finally {
                    graph.endSystemTurn(request.sessionId)
                }
            }
        }
    }
    internal val systemTurnDispatcher: DefaultSystemTurnDispatcher by lazy {
        DefaultSystemTurnDispatcher(
            scope,
            systemTurnRuntime,
            failureMessage = resolveDesktopString(Res.string.schedule_notification_failed_reason, "后台回合执行失败"),
            interruptedMessage = "后台回合已中断",
        )
    }
    internal val mailbox: SessionMessageStore by lazy {
        SessionMessageStore(database, scope, { systemTurnDispatcher }, store, messageBridge) {
            resolveDesktopString(Res.string.branch_auto_processing_paused, "已暂停自动处理，等你回来继续。")
        }
    }
    internal val worktrees = BranchWorktreeService(
        resolveDirectory = { session ->
            val workspace = session.workspaceId?.let { graph.sessionWorkspaceResolver.resolveWorkspace(it) }
            when (workspace) {
                is SessionWorkspace.Directory -> workspace.root.path
                is SessionWorkspace.Unavailable -> error(workspace.reason)
                else -> ensurePrivateRoot(session.id).physicalRootPath
            }
        },
        execute = { _, cwd, command ->
            val root = DesktopWorkspaceAccess.root(cwd)
            val result = runner.execute(BuiltinCommandRequest(
                listOf("/bin/zsh", "-f", "-c", command), root,
                mapOf("GIT_CONFIG_COUNT" to "1", "GIT_CONFIG_KEY_0" to "core.hooksPath", "GIT_CONFIG_VALUE_0" to "/dev/null"),
                timeoutSeconds = 60, outputLimitOverride = 256 * 1024,
            ), BuiltinCommandControl(), denyNetwork = true)
            BranchWorktreeCommandOutput(result.exitCode, result.stdout, result.stderr,
                result.timedOut, result.stdoutTruncated || result.stderrTruncated)
        },
    )

    /** U2 可按当前会话显式加载快照，然后走应用级协调器。 */
    suspend fun prepareSession(sessionId: String): Session {
        ensurePrivateRoot(sessionId)
        val persisted = requireNotNull(graph.sessionRepository.getById(sessionId)) { "会话不存在" }
        val current = requireNotNull(store.getOrLoadSession(sessionId) { persisted })
        if (current.workspaceRootUuid == persisted.workspaceRootUuid) return current
        val bound = current.copy(workspaceRootUuid = persisted.workspaceRootUuid, workspacePath = persisted.workspacePath)
        store.updateSession(sessionId) { bound }
        return bound
    }

    suspend fun start(request: GenerationRequest): com.promenar.infinity.domain.generation.StartGenerationResult {
        systems.requireWritable()
        prepareSession(request.sessionId)
        return generationCoordinator.start(request)
    }

    internal suspend fun ensurePrivateRoot(sessionId: String): FileEntry = graph.ensurePrivateRoot(sessionId)

    internal suspend fun recoverAfterOpening() {
        // 审批恢复先记录中断的工具批次，再原子结算 RUNNING 台账与配对消息。
        ledger.recoverApprovalState()
        // 先结算已完成的续跑，再让通用修复处理缺少台账的历史输入。
        questions.recoverAnsweredState()
        InteractiveInputReconciler(database).reconcile()
        secretInputs.expirePending()
        SessionSecretRecovery(database, vault).restoreUnavailableSlots()
        interactions.restoreHeadless { database.sessionDao().existsById(it) }
    }

    internal suspend fun recoverSubagents() {
        val sessions = subagentRuns.all().map { it.sessionId }.distinct()
        baseSystemTurnRuntime.recoverSubagentCompletions(sessions)
        subagentLauncher.recover()
    }

    internal fun reloadAfterRestore() {
        store.pendingUserEditSnapshots.clear()
        store.update { it.copy(sessions = emptyList()) }
    }

    private suspend fun peekBuiltinWorkspacePath(sessionId: String): String? = when (val workspace = graph.resolveS2Workspace(sessionId)) {
        is SessionWorkspace.Directory -> workspace.root.path
        is SessionWorkspace.Unavailable -> null
        SessionWorkspace.Private -> {
            val session = database.sessionDao().getById(sessionId)
            session?.workspaceRootUuid?.let { rootUuid ->
                database.fileEntryDao().getActiveByUuid(rootUuid, rootUuid)?.physicalRootPath
            } ?: session?.workspacePath
                ?: graph.paths.workspacesDir.resolve(com.promenar.infinity.infra.util.Sha256Utils.hash(sessionId)).path
        }
    }

    internal suspend fun workingDirectory(sessionId: String): File = when (val workspace = graph.resolveS2Workspace(sessionId)) {
        is SessionWorkspace.Directory -> workspace.root
        is SessionWorkspace.Unavailable -> error(workspace.reason)
        SessionWorkspace.Private -> File(ensurePrivateRoot(sessionId).physicalRootPath)
    }

    private suspend fun runMode(id: String): SessionRunMode? =
        graph.sessionRepository.getById(id)?.let { it.runMode.effectiveForPlatform() ?: SessionRunMode.BUILTIN }

    private suspend fun commandAccessMode(id: String): ExecutionMode? {
        val session = graph.sessionRepository.getConfigurationById(id) ?: return null
        if (gate.isDeleting(id) || (session.runMode.effectiveForPlatform() ?: SessionRunMode.BUILTIN) != SessionRunMode.BUILTIN) return null
        return ExecutionModeCodec.parseOrWorkspace(session.executionMode)
    }

    internal suspend fun stopSessionForDeletion(id: String) {
        systems.scheduledTaskController.cancelForSession(id)
        generationCoordinator.cancelAndJoinSession(id)
        generationCoordinator.release(id, discardTerminal = true)
        graph.chatService.stopGeneration(id)
        backgroundJobManager.stopSession(id)
        ssh.closeOwner("agent:$id")
    }

    internal suspend fun closePendingSessionExecution(id: String) {
        questions.cancelForDeletion(id)
        database.toolExecutionLedgerDao().cancelOpenForSession(id, "会话已进入删除事务", System.currentTimeMillis())
    }

    internal suspend fun cleanupDeletedSession(id: String) = closeDesktopResources(
        { grants.revokeAll(id) },
        { vault.clearSession(id) },
        { commandRedactor.clearSession(id) },
        { inspectorPreferences.deleteSession(id) },
        { allowlist.removeScope("session:$id") },
        { output.deleteSession(id) },
        { mounts.deleteSessionMounts(id) },
        { knowledgeTurns.forget(id) },
        { contextFolds.deleteSession(id) },
        { subagentLauncher.deleteSession(id) },
        { draftRecovery.deleteSession(id) },
        { presentations.discardSubmittedDraft(id) },
        { presentations.discardComposerAttachments(id) },
        { presentations.discardComposerText(id) },
        { graph.composerQueueStore.deleteSession(id) },
        { graph.canvasStore.deleteSession(id) },
        { graph.sessionArtifacts.deleteSession(id) },
        { backgroundJobManager.deleteSession(id) },
        { systems.scheduledTaskController.deleteForSession(id) },
        { interactions.clearHeadless(id) },
    )

    internal suspend fun refreshDeletedSession(id: String) {
        store.removeSession(id)
        graph.chatService.clearDeletedSelection(id)
        database.sessionDao().getAll().filter { it.parentSessionDeleted }.forEach { row ->
            store.updateSession(row.id) { it.copy(parentSessionId = row.parentSessionId, parentSessionDeleted = true) }
        }
    }

    internal fun dispatchSystemTurnNotification(
        request: SystemTurnRequest,
        outcome: SystemTurnOutcome,
        reply: String?,
    ) {
        if (!graph.settingsStore.state.value.desktopNotificationsEnabled) return
        // 前台正在查看该会话时抑制普通完成横幅与提示音，避免打扰；待确认/失败或后台隐藏窗口仍提醒。
        val viewingInForeground = !graph.desktopWindowHidden.get() &&
            graph.chatService.activeSessionId.value == request.sessionId
        if (viewingInForeground && outcome == SystemTurnOutcome.Completed) return
        val english = !graph.platformServices.localeController.currentLocale().language.equals("zh", ignoreCase = true)
        val notification = formatDesktopSystemTurnNotification(request, outcome, reply, english) ?: return
        graph.markSystemTurnNotified(request.sessionId)
        runCatching {
            systemTurnNotifier.postNotification(
                identifier = notification.identifier,
                title = notification.title,
                body = notification.body,
                sessionId = notification.sessionId,
            )
        }.onFailure { failure ->
            InfinityLogger.logError("DesktopSystemTurnNotification", failure)
        }
    }

    internal suspend fun stopWork() = closeDesktopResources(
        { activeExecs.stop() },
        { owner.cancelAndJoin() },
        { ssh.close() },
    )

    internal suspend fun closeNetwork() {
        searchClient.close()
        searchClient.coroutineContext[kotlinx.coroutines.Job]?.join()
    }
}

internal fun desktopSubagentApprovalPreview(toolName: String, arguments: JsonObject): String {
    val preview = ApprovalPreview.format(toolName, arguments) ?: return ""
    return buildList {
        if (preview.hostEscalation) {
            add("宿主无沙箱提权请求")
            add("UNRESTRICTED_HOST（仅本次）")
            preview.escalationReason?.takeIf(String::isNotBlank)?.let { reason ->
                add("智能体说明的提权原因")
                add(reason)
            }
        }
        preview.target.takeIf(String::isNotBlank)?.let(::add)
        preview.detail?.takeIf(String::isNotBlank)?.let(::add)
    }.joinToString("\n")
}

private fun resolveDesktopString(resource: StringResource, fallback: String): String =
    runCatching { runBlocking { getString(resource) } }.getOrDefault(fallback)

private fun formatDesktopString(resource: StringResource, vararg args: Any, fallback: String): String =
    runCatching {
        runBlocking {
            if (args.isEmpty()) getString(resource) else getString(resource, *args)
        }
    }.getOrDefault(fallback)

internal fun interface DesktopSystemTurnNotifier {
    fun postNotification(identifier: String, title: String, body: String, sessionId: String)
}

internal object MacDesktopSystemTurnNotifier : DesktopSystemTurnNotifier {
    override fun postNotification(identifier: String, title: String, body: String, sessionId: String) {
        if (!System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true)) return
        MacChromeBridge.load()
        MacChromeBridge.postNotification(identifier, title, body, sessionId)
    }
}

internal fun desktopSessionNotificationIdentifier(sessionId: String): String =
    "agent-session-$sessionId"

internal data class DesktopSystemTurnNotification(
    val identifier: String,
    val title: String,
    val body: String,
    val sessionId: String,
)

internal fun formatDesktopSystemTurnNotification(
    request: SystemTurnRequest,
    outcome: SystemTurnOutcome,
    reply: String?,
    english: Boolean,
): DesktopSystemTurnNotification? {
    val sourceLabel = when (request.kind) {
        SystemTurnKind.SCHEDULE -> if (english) "Scheduled Task" else "定时任务"
        SystemTurnKind.JOB_EXIT -> if (english) "Background Job" else "后台任务"
        SystemTurnKind.SUBAGENT_DONE -> if (english) "Subagent" else "子代理"
        SystemTurnKind.SESSION_MESSAGE -> if (english) "Session Message" else "会话消息"
        SystemTurnKind.SCRIPT_WAKE -> if (english) "Script Wake" else "脚本唤醒"
    }
    val rawSubject = request.title.lineSequence().map(String::trim).firstOrNull(String::isNotEmpty).orEmpty()
    val subject = if (rawSubject.isNotEmpty()) "$sourceLabel · ${rawSubject.take(48)}" else sourceLabel
    val (title, body) = when (outcome) {
        is SystemTurnOutcome.Skipped -> return null
        SystemTurnOutcome.Completed -> Pair(
            (if (english) "Completed · $subject" else "已完成 · $subject").take(80),
            reply?.lineSequence()?.map(String::trim)?.firstOrNull(String::isNotEmpty)?.take(120)
                ?: if (english) "This turn is complete. Click to view in chat." else "本轮处理已完成，点击回到会话查看",
        )
        SystemTurnOutcome.NeedsUser -> Pair(
            (if (english) "Action Needed · $subject" else "需要确认 · $subject").take(80),
            if (english) "Waiting for your approval or reply. Click to continue." else "有待确认的操作或回复，点击回到会话继续",
        )
        is SystemTurnOutcome.Failed -> Pair(
            (if (english) "Failed · $subject" else "执行失败 · $subject").take(80),
            outcome.message.lineSequence().map(String::trim).firstOrNull(String::isNotEmpty)?.take(120)
                ?: if (english) "This turn could not be completed. Click to view details." else "本轮未能完成，点击回到会话查看详情",
        )
    }
    return DesktopSystemTurnNotification(
        identifier = desktopSessionNotificationIdentifier(request.sessionId),
        title = title,
        body = body,
        sessionId = request.sessionId,
    )
}
