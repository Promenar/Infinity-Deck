package com.promenar.infinity.data.generation

import com.promenar.infinity.data.trigger.deliver
import com.promenar.infinity.data.branch.BranchPlanProtocol
import com.promenar.infinity.data.repository.interactiveToolNames
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.tool.hasAsyncInteractiveWait
import com.promenar.infinity.ui.chat.manager.AskUserProtocol
import com.promenar.infinity.ui.chat.manager.skills.SecretRequestProtocol

import com.promenar.infinity.data.generation.ContextCompactionOutcome.Failure
import com.promenar.infinity.data.generation.ContextCompactionOutcome.Success
import com.promenar.infinity.data.remote.protocol.canonicalizedForRequest

import kotlinx.serialization.encodeToString

import com.promenar.infinity.data.model.TurnMemoryState
import android.content.SharedPreferences
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.document.ContextBudgetDecision
import com.promenar.infinity.data.model.ApprovalRequest
import com.promenar.infinity.domain.usecase.resolvedKeepRecentTurns
import com.promenar.infinity.domain.usecase.inferenceDefaults
import com.promenar.infinity.domain.usecase.withDefaults
import com.promenar.infinity.domain.usecase.resolvedReasoningEffort
import com.promenar.infinity.data.model.contentForModel
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.PhaseStatus
import com.promenar.infinity.data.model.PostProcessStatus
import com.promenar.infinity.data.model.PostProcessType
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagPhase
import com.promenar.infinity.data.model.RagProgress
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.model.UpdateMessageOptions
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.StreamConfig
import com.promenar.infinity.data.remote.middleware.StreamTextParams
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ReasoningReplayCodec
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolToolChoice
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.remote.protocol.toGenerationFailure
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.ToolApprovalCreation
import com.promenar.infinity.data.repository.RolledBackSummaryUsageRecord
import com.promenar.infinity.data.repository.RolledBackSummaryUsageStore
import com.promenar.infinity.data.repository.ApprovalCallCandidate
import com.promenar.infinity.data.repository.ToolApprovalRequestFactory
import com.promenar.infinity.data.repository.ToolExecutionLedger
import com.promenar.infinity.data.repository.ToolInvocationIdentityFactory
import com.promenar.infinity.data.repository.ToolInvocationIdentityResolution
import com.promenar.infinity.data.security.SecretMutationRevision
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.generation.GenerationChunk
import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.generation.GenerationFailureCodec
import com.promenar.infinity.domain.generation.GenerationPreparationOutcome
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationSnapshot
import com.promenar.infinity.domain.generation.GenerationTerminalStatus
import com.promenar.infinity.domain.generation.DEFAULT_TOOL_ROUNDS_PER_GENERATION
import com.promenar.infinity.domain.generation.GenerationToolBudget
import com.promenar.infinity.domain.generation.GenerationToolCall
import com.promenar.infinity.domain.generation.GenerationToolUsage
import com.promenar.infinity.domain.generation.MAX_CONFIGURABLE_TOOL_ROUNDS
import com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY
import com.promenar.infinity.domain.generation.GenerationToolDecision
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.ContextBuilderParams
import com.promenar.infinity.ui.chat.manager.ContextBuilderResult
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.PostProcessor
import com.promenar.infinity.ui.chat.manager.PostProcessorParams
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.SummaryManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.data.trigger.isUnstartedCompletionPlaceholder
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import com.promenar.infinity.domain.trigger.usesSteeringDelivery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.domain.ports.GenerationExtractionPort

internal fun DefaultChatGenerationRuntime(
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
    contentStrategy: ChatGenerationContentStrategy,
    ui: GenerationUiPort,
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
    toolProgressReminder: ToolProgressReminder = ToolProgressReminder(),
    timedGrants: com.promenar.infinity.data.approval.TimedApprovalGrantStore? = null,
    agentConfigService: (() -> com.promenar.infinity.data.agentconfig.AgentConfigService)? = null,
    attachmentWorkspaceStore: com.promenar.infinity.data.document.UserAttachmentWorkspaceStore? = null,
    productionRepository: com.promenar.infinity.data.repository.ProductionRepository? = null,
    productionTurnEnd: (suspend (String) -> Unit)? = null,
    comfyRepository: com.promenar.infinity.data.mediagen.comfy.ComfyRepository? = null,
    runtimeHostIdentity: (() -> RuntimeHostIdentity?)? = null,
    prepareLocalContext: (suspend (String) -> Int)? = null,
): DefaultChatGenerationRuntime = DefaultChatGenerationRuntime(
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
    contentStrategy = contentStrategy,
    ui = ui,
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
    toolProgressReminder = toolProgressReminder,
    timedGrants = timedGrants,
    agentConfigService = agentConfigService,
    attachmentWorkspaceStore = attachmentWorkspaceStore,
    productionRepository = productionRepository,
    productionTurnEnd = productionTurnEnd,
    comfyRepository = comfyRepository,
    runtimeHostIdentity = runtimeHostIdentity,
    prepareLocalContext = prepareLocalContext,
)
