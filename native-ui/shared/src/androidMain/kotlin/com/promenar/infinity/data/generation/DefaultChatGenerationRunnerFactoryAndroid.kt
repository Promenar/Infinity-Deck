package com.promenar.infinity.data.generation

import android.content.SharedPreferences
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.ToolExecutionLedger
import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRunner
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.PostProcessor
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.SummaryManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.chat.manager.registry.SkillRegistry
import kotlinx.coroutines.CoroutineScope

import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.domain.ports.GenerationExtractionPort

internal fun DefaultChatGenerationRunnerFactory(
    settings: SharedPreferences,
    applicationScope: CoroutineScope,
    store: ChatStore,
    agentRepository: IAgentRepository,
    configResolver: AgentConfigResolver,
    routeGate: ChatProviderRouteGate,
    contextBuilder: ContextBuilder,
    messageManager: MessageManager,
    localProviderFactory: (String) -> LlmProvider,
    provider: LlmProvider,
    toolLedger: ToolExecutionLedger,
    toolExecutor: ToolExecutor,
    postProcessor: PostProcessor,
    memoryManager: MemoryManager?,
    summaryManager: SummaryManager,
    sessionManager: SessionManager,
    skillRegistry: SkillRegistry?,
    toolResolver: SessionToolResolver,
    presentationStore: GenerationPresentationStore,
    skillCatalog: com.promenar.infinity.data.skills.SkillCatalog? = null,
    toolAllowlistStore: com.promenar.infinity.data.repository.ToolAllowlistStore? = null,
    workspaceRepository: com.promenar.infinity.domain.repository.IWorkspaceRepository? = null,
    outputStore: com.promenar.infinity.data.repository.ToolOutputStore? = null,
    interactionStore: GenerationInteractionStore? = null,
    externalFolders: com.promenar.infinity.domain.storage.ExternalWorkspaceAccess? = null,
    sshRuntime: com.promenar.infinity.data.ssh.SshRuntime? = null,
    compactionPipeline: ContextCompactionPipeline = ContextCompactionPipeline(),
    compactionService: ContextCompactionService? = null,
    sessionWorkspace: (suspend (String) -> com.promenar.infinity.data.workspace.SessionWorkspace)? = null,
    mediaContextLoader: ViewedMediaContextLoader? = null,
    sessionGraph: com.promenar.infinity.data.rag.SessionGraphScheduler? = null,
    subagentUsage: com.promenar.infinity.data.subagent.SubagentUsageLedger? = null,
    toolBuildDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
    sessionState: com.promenar.infinity.data.rag.SessionStateScheduler? = null,
    tailnetGate: com.promenar.infinity.data.tailnet.TailnetConnectGate? = null,
    composerQueueStore: com.promenar.infinity.data.chat.queue.ComposerQueueStore? = null,
    stateBoardRepository: com.promenar.infinity.data.repository.StateBoardRepository? = null,
    productionRepository: com.promenar.infinity.data.repository.ProductionRepository? = null,
    productionTurnEnd: (suspend (String) -> Unit)? = null,
    runModeCheck: (suspend (String) -> GenerationFailure?)? = null,
    linuxFiles: com.promenar.infinity.ui.chat.manager.skills.LinuxSessionExternalWorkspaceAccess? = null,
    builtinFiles: com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess? = null,
    askUserLedger: com.promenar.infinity.data.repository.AskUserLedgerRepository? = null,
    secretInputLedger: com.promenar.infinity.data.secret.SecretInputLedgerRepository? = null,
    subagentCompletions: com.promenar.infinity.data.trigger.SubagentCompletionSteering? = null,
    branchService: (() -> com.promenar.infinity.data.branch.BranchSessionService)? = null,
    branchPlans: com.promenar.infinity.data.branch.BranchPlanLedger? = null,
    sessionMailbox: com.promenar.infinity.data.branch.SessionMessageStore? = null,
    knowledgeCatalog: com.promenar.infinity.data.knowledge.KnowledgeCatalogSource? = null,
    knowledgeAccessPlanner: com.promenar.infinity.data.knowledge.KnowledgeAccessPlanner? = null,
    knowledgeTurns: com.promenar.infinity.data.knowledge.KnowledgeTurnState? = null,
    chatCitationRecorder: com.promenar.infinity.data.library.ask.ChatCitationRecorder? = null,
    timedGrants: com.promenar.infinity.data.approval.TimedApprovalGrantStore? = null,
    agentConfigService: (() -> com.promenar.infinity.data.agentconfig.AgentConfigService)? = null,
    attachmentWorkspaceStore: com.promenar.infinity.data.document.UserAttachmentWorkspaceStore? = null,
    cleanupGate: com.promenar.infinity.data.session.SessionExecutionGate? = null,
    cleanupDispatcher: kotlinx.coroutines.CoroutineDispatcher = generationCleanupDispatcher,
    comfyRepository: com.promenar.infinity.data.mediagen.comfy.ComfyRepository? = null,
): DefaultChatGenerationRunnerFactory = DefaultChatGenerationRunnerFactory(
    preferences = settings.asKeyValueStore("infinity_settings"),
    applicationScope = applicationScope,
    store = store,
    agentRepository = agentRepository,
    configResolver = configResolver,
    routeGate = routeGate,
    contextBuilder = contextBuilder,
    messageManager = messageManager,
    localProviderFactory = localProviderFactory,
    provider = provider,
    toolLedger = toolLedger,
    toolExecutor = toolExecutor,
    postProcessor = postProcessor,
    memoryManager = memoryManager?.generationPort(),
    summaryManager = summaryManager,
    sessionManager = sessionManager,
    skillRegistry = skillRegistry,
    toolResolver = toolResolver,
    presentationStore = presentationStore,
    skillCatalog = skillCatalog?.generationPort(),
    toolAllowlistStore = toolAllowlistStore,
    workspaceRepository = workspaceRepository,
    outputStore = outputStore,
    interactionStore = interactionStore,
    externalFolders = externalFolders,
    sshRuntime = sshRuntime,
    compactionPipeline = compactionPipeline,
    compactionService = compactionService,
    sessionWorkspace = sessionWorkspace,
    mediaContextLoader = mediaContextLoader,
    sessionGraph = sessionGraph?.let { graph -> GenerationExtractionPort { id, assistant, user -> graph.schedule(id, assistant, user) } },
    subagentUsage = subagentUsage,
    toolBuildDispatcher = toolBuildDispatcher,
    sessionState = sessionState?.let { state -> GenerationExtractionPort { id, assistant, user -> state.schedule(id, assistant, user) } },
    tailnetGate = tailnetGate,
    composerQueueStore = composerQueueStore,
    stateBoardRepository = stateBoardRepository,
    productionRepository = productionRepository,
    productionTurnEnd = productionTurnEnd,
    runModeCheck = runModeCheck,
    platformToolTarget = { session, tool, arguments -> resolveSessionToolTarget(
        session, tool, arguments, workspaceRepository, externalFolders, sshRuntime?.hostStore,
        sshRuntime?.let { runtime -> runtime::sessionHost }, linuxFiles, builtinFiles = builtinFiles,
    ) },
    builtinFiles = builtinFiles,
    askUserLedger = askUserLedger,
    secretInputLedger = secretInputLedger,
    subagentCompletions = subagentCompletions,
    branchService = branchService,
    branchPlans = branchPlans,
    sessionMailbox = sessionMailbox,
    knowledge = generationKnowledgePort(knowledgeCatalog, knowledgeAccessPlanner, knowledgeTurns, chatCitationRecorder),
    timedGrants = timedGrants,
    agentConfigService = agentConfigService,
    attachmentWorkspaceStore = attachmentWorkspaceStore,
    cleanupGate = cleanupGate,
    cleanupDispatcher = cleanupDispatcher,
    comfyRepository = comfyRepository,
)
