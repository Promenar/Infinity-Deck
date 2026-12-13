package com.promenar.infinity.ui.chat

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.background.generation.ForegroundServiceFailure
import com.promenar.infinity.background.generation.ForegroundStartResult
import com.promenar.infinity.background.generation.GenerationForegroundController
import com.promenar.infinity.data.approval.TimedApprovalGrantStore
import com.promenar.infinity.data.chat.queue.ComposerDraftRecoveryStore
import com.promenar.infinity.data.document.ComposerDocumentInbox
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.data.document.DocumentReadResult
import com.promenar.infinity.data.document.DocumentWorkspaceBytesSaveResult
import com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure
import com.promenar.infinity.data.document.DocumentWorkspaceSaveResult
import com.promenar.infinity.data.document.DocumentWorkspaceSaver
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.generation.ContextUsageEstimate
import com.promenar.infinity.data.generation.DefaultSessionToolResolver
import com.promenar.infinity.data.generation.DraftBudgetContext
import com.promenar.infinity.data.generation.DraftDocumentBudget
import com.promenar.infinity.data.generation.DraftDocumentBudgetEvaluator
import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.generation.GenerationPresentationStore
import com.promenar.infinity.data.generation.PromptWindow
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository
import com.promenar.infinity.data.media.annotation.ImageAnnotationStore
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.WorkspaceDocumentReference
import com.promenar.infinity.data.model.contentForModel
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.TaskRepository
import com.promenar.infinity.data.secret.DefaultSecretDestinationWriter
import com.promenar.infinity.data.secret.DefaultSecretOutputController
import com.promenar.infinity.data.secret.SecretInputLedgerRepository
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.data.session.BranchSessionUseCase
import com.promenar.infinity.data.subagent.SubagentApprovalBroker
import com.promenar.infinity.data.subagent.SubagentControls
import com.promenar.infinity.data.subagent.SubagentRunStore
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.secret.SecretInputCoordinator
import com.promenar.infinity.domain.secret.SecretOutputController
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.domain.usecase.ExportSessionUseCase
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_branch_title
import com.promenar.infinity.ui.browser.AgentBrowserHost
import java.io.File
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** 桌面端附件 URI 封装：统一承载 `file://` URI 或绝对文件路径，并容错解析本地路径。 */
actual abstract class PlatformChatUri {
    abstract val value: String
    actual abstract override fun toString(): String
}

private class DesktopPlatformChatUri(override val value: String) : PlatformChatUri() {
    override fun toString(): String = value
    override fun equals(other: Any?): Boolean = other is PlatformChatUri && value == other.value
    override fun hashCode(): Int = value.hashCode()
}

internal actual fun parsePlatformChatUri(value: String): PlatformChatUri = DesktopPlatformChatUri(value)

internal actual fun fileToPlatformChatUri(file: File): PlatformChatUri = DesktopPlatformChatUri(file.toURI().toString())

internal actual fun PlatformChatUri.pathOrNull(): String? = resolveDesktopChatFile(value)?.path

/** 安全解析 `file:` URI 或本地文件路径，避免非法字符/未编码空格击穿协程。 */
internal fun resolveDesktopChatFile(raw: String): File? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file:", ignoreCase = true)) {
        val parsed = runCatching { URI(trimmed) }.getOrNull()
        if (parsed != null && !parsed.isOpaque && parsed.scheme.equals("file", ignoreCase = true)) {
            return runCatching { File(parsed) }.getOrNull()
        }
        return null
    }
    return File(trimmed)
}

internal actual fun platformChatViewModelFactory(
    application: LegacyApplication,
    generationCoordinatorOverride: GenerationCoordinator?,
): ViewModelProvider.Factory =
    error("桌面端请使用 createDesktopChatViewModelFactory(graph) 创建 ChatViewModel")

/**
 * 桌面端运行时覆盖项：供主控在 `DesktopWave2S2Runtime` 暴露内部状态存储后无缝传入同一实例，
 * 未传时使用基于同一 [DesktopAppGraph] 与 Room 数据库的完整本地实装。
 */
data class DesktopChatRuntimeOverrides(
    val presentationStore: GenerationPresentationStore? = null,
    val timedApprovalGrants: TimedApprovalGrantStore? = null,
    val generationInteractions: GenerationInteractionStore? = null,
    val toolLiveOutputStore: ToolLiveOutputStore? = null,
    val sessionSecretVault: SessionSecretVault? = null,
    val secretInputCoordinator: SecretInputCoordinator? = null,
    val secretOutputController: SecretOutputController? = null,
    val subagentRunStore: SubagentRunStore? = null,
    val subagentControls: SubagentControls? = null,
    val subagentApprovalBroker: SubagentApprovalBroker? = null,
    val composerDocumentInbox: ComposerDocumentInbox? = null,
    val agentBrowserHost: AgentBrowserHost? = null,
    val onSelectSessionInteraction: ((String) -> Unit)? = null,
    val sshOwnerCloser: (suspend (String) -> Unit)? = null,
    val sshOwnerPauser: (suspend (String) -> Unit)? = null,
    val sshOwnerResumer: (suspend (String) -> Unit)? = null,
    val contextUsageEstimator: (suspend (String) -> ContextUsageEstimate)? = null,
    val draftDocumentBudgetEstimator: (suspend (String, String, List<MessageDocumentAttachment>) -> DraftDocumentBudget)? = null,
)

private object DesktopGenerationForegroundController : GenerationForegroundController {
    override val failures: Flow<ForegroundServiceFailure> = emptyFlow()
    override fun track(snapshot: GenerationTaskSnapshot): ForegroundStartResult =
        ForegroundStartResult.StartedWithNotifications
}

private object DesktopChatStringResolver : ChatViewModelStringResolver {
    override fun resolve(resource: StringResource): String = runBlocking { getString(resource) }
    override fun format(resource: StringResource, vararg args: Any): String = runBlocking {
        if (args.isEmpty()) getString(resource) else getString(resource, *args)
    }
}

private fun desktopDocumentWorkspaceSaver(graph: DesktopAppGraph): DocumentWorkspaceSaver = object : DocumentWorkspaceSaver {
    override suspend fun save(
        sessionId: String,
        document: MessageDocumentAttachment,
        relativeDirectory: String?,
    ): DocumentWorkspaceSaveResult = withContext(Dispatchers.IO) {
        if (document.workspaceReference != null) {
            return@withContext DocumentWorkspaceSaveResult.Failure(DocumentWorkspaceSaveFailure.AlreadySaved)
        }
        val bytes = document.content.toByteArray(Charsets.UTF_8)
        val lineCount = if (document.content.isEmpty()) 0 else document.content.lineSequence().count()
        when (val saved = saveBytes(sessionId, document.name, document.mimeType, bytes, lineCount, document.estimatedTokens, relativeDirectory)) {
            is DocumentWorkspaceBytesSaveResult.Success -> DocumentWorkspaceSaveResult.Success(
                document.copy(content = "", workspaceReference = saved.reference, inlineInCurrentTurn = false),
            )
            is DocumentWorkspaceBytesSaveResult.Failure -> DocumentWorkspaceSaveResult.Failure(saved.reason)
        }
    }

    override suspend fun saveBytes(
        sessionId: String,
        name: String,
        mimeType: String,
        bytes: ByteArray,
        lineCount: Int,
        estimatedTokens: Int,
        relativeDirectory: String?,
    ): DocumentWorkspaceBytesSaveResult = withContext(Dispatchers.IO) {
        val safeName = name.substringAfterLast('/').substringAfterLast('\\').trim()
            .takeIf { it.isNotEmpty() && it != "." && it != ".." }
            ?: return@withContext DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.InvalidPath)
        val resolved = runCatching { graph.resolveS2Workspace(sessionId) }.getOrNull()
        val (rootDir, workspaceId, isPrivate) = when (resolved) {
            is SessionWorkspace.Directory -> Triple(resolved.root, resolved.workspace.id, false)
            SessionWorkspace.Private -> {
                val privateRoot = runCatching { File(graph.ensurePrivateRoot(sessionId).physicalRootPath) }.getOrNull()
                    ?: return@withContext DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.WorkspaceUnavailable)
                Triple(privateRoot, null, true)
            }
            else -> return@withContext DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.WorkspaceUnavailable)
        }
        val subDir = relativeDirectory?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
            ?: "attachments/${LocalDate.now()}"
        val targetDir = File(rootDir, subDir).canonicalFile
        if (!targetDir.toPath().startsWith(rootDir.canonicalFile.toPath())) {
            return@withContext DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.InvalidPath)
        }
        runCatching {
            Files.createDirectories(targetDir.toPath())
            val candidate = uniqueChildFile(targetDir, safeName)
            Files.write(candidate.toPath(), bytes)
            val relative = rootDir.canonicalFile.toPath().relativize(candidate.canonicalFile.toPath())
                .toString().replace('\\', '/')
            DocumentWorkspaceBytesSaveResult.Success(
                WorkspaceDocumentReference(
                    path = "/$relative",
                    lineCount = lineCount,
                    estimatedTokens = estimatedTokens,
                    sourceSessionId = sessionId,
                    workspaceId = workspaceId,
                    isPrivate = isPrivate,
                    linuxNamespace = false,
                    sha256 = Sha256Utils.hash(bytes),
                ),
            )
        }.getOrElse {
            DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.SaveFailed)
        }
    }

    private fun uniqueChildFile(dir: File, name: String): File {
        val initial = File(dir, name)
        if (!initial.exists()) return initial
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        for (i in 1..999) {
            val candidate = File(dir, "${stem}_$i$ext")
            if (!candidate.exists()) return candidate
        }
        return File(dir, "${stem}_${System.currentTimeMillis()}$ext")
    }
}

private suspend fun estimateDesktopContextUsage(
    graph: DesktopAppGraph,
    configResolver: AgentConfigResolver,
    sessionId: String,
): ContextUsageEstimate = withContext(Dispatchers.Default) {
    val session = graph.wave2S2.store.getSession(sessionId) ?: graph.sessionRepository.getById(sessionId)
    if (session == null) return@withContext ContextUsageEstimate(0, 0, 0, 0, 0, 128_000)
    val agent = session.agentId.takeIf { it.isNotBlank() }?.let { graph.agentRepository.getById(it) }
    val resolved = configResolver.resolve(agent)
    val systemTokens = ApproximateTokenEstimator.estimate(
        listOfNotNull(resolved.systemPrompt, session.customPrompt).joinToString("\n\n"),
    )
    val summaryTokens = ApproximateTokenEstimator.estimate(session.summary.orEmpty())
    val conversationTokens = session.messages.sumOf { msg ->
        ApproximateTokenEstimator.estimate(msg.contentForModel())
    }
    val modelContext = graph.providerManager.providerModels.value
        .firstOrNull { it.id == session.modelId }
        ?.contextLength
        ?.takeIf { it > 0 }
        ?: 128_000
    ContextUsageEstimate(
        systemTokens = systemTokens,
        summaryTokens = summaryTokens,
        conversationTokens = conversationTokens,
        ragTokens = 0,
        foldedToolResults = 0,
        modelContextTokens = modelContext,
    )
}

private suspend fun estimateDesktopDraftBudget(
    graph: DesktopAppGraph,
    sessionId: String,
    draftText: String,
    documents: List<MessageDocumentAttachment>,
): DraftDocumentBudget = withContext(Dispatchers.Default) {
    val session = graph.wave2S2.store.getSession(sessionId) ?: graph.sessionRepository.getById(sessionId)
        ?: return@withContext DraftDocumentBudgetEvaluator.evaluate(
            Session(id = sessionId, agentId = "", title = ""),
            DraftBudgetContext("", PromptRequest(model = "", messages = emptyList()), PromptWindow(null, 0)),
            draftText,
            documents,
        )
    val modelId = session.modelId.orEmpty()
    val modelContext = graph.providerManager.providerModels.value
        .firstOrNull { it.id == modelId }
        ?.contextLength
        ?.takeIf { it > 0 }
    val historyMessages = session.messages.map { msg ->
        val role = when (msg.role) {
            MessageRole.USER -> "user"
            MessageRole.ASSISTANT -> "assistant"
            MessageRole.SYSTEM -> "system"
            MessageRole.TOOL -> "tool"
        }
        ProtocolMessage(role = role, content = msg.contentForModel())
    }
    DraftDocumentBudgetEvaluator.evaluate(
        session = session,
        model = DraftBudgetContext(
            modelId = modelId,
            prompt = PromptRequest(model = modelId, messages = historyMessages),
            window = PromptWindow(modelContext, 0),
        ),
        draftText = draftText,
        documents = documents,
    )
}

/**
 * 为桌面端组装直连 [DesktopAppGraph] 真实后端服务的 [ChatViewModel] 工厂。
 */
fun createDesktopChatViewModelFactory(
    graph: DesktopAppGraph,
    overrides: DesktopChatRuntimeOverrides = DesktopChatRuntimeOverrides(),
): ViewModelProvider.Factory = ChatViewModel.factory {
    createDesktopChatViewModel(graph, overrides)
}

internal fun createDesktopChatViewModel(
    graph: DesktopAppGraph,
    overrides: DesktopChatRuntimeOverrides = DesktopChatRuntimeOverrides(),
): ChatViewModel {
    val wave2 = graph.wave2S2
    val wave3 = graph.wave3
    val settingsStore = graph.preferences.open("infinity_settings")
    val configResolver = AgentConfigResolver(settingsStore)
    val toolResolver = DefaultSessionToolResolver(settingsStore, graph.skillRegistry)
    val fallbackLlmProvider = LlmProvider.resolving(ProtocolType.OpenAI_ChatCompletions) {
        error("请求缺少已配置的会话模型")
    }
    val auxScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val gitCredentials = SecretGitCredentialStore(graph.secretStore)
    val vault = overrides.sessionSecretVault ?: wave2.vault
    val destinations = DefaultSecretDestinationWriter(
        git = { gitCredentials },
        hosts = graph.sshHostStore,
        provider = { graph.providerManager },
        jobs = { graph.backgroundJobManager },
        vault = vault,
        githubLoginAvailable = true,
    )
    val secretInput = overrides.secretInputCoordinator ?: SecretInputLedgerRepository(graph.database, destinations)
    val secretOutput = overrides.secretOutputController ?: DefaultSecretOutputController(vault, destinations)
    val timedGrants = overrides.timedApprovalGrants ?: wave2.grants
    val presentationStore = overrides.presentationStore ?: wave2.presentations
    val draftRecovery = ComposerDraftRecoveryStore()
    val documentSaver = desktopDocumentWorkspaceSaver(graph)
    val citationRepo = RoomKnowledgeCitationRepository(graph.database)
    val askUserLedger = AskUserLedgerRepository(graph.database)
    val taskRepository = TaskRepository(graph.database.taskNodeDao(), graph.database)

    val host = ChatViewModelHost(
        store = wave2.store,
        composerQueueStore = graph.composerQueueStore,
        composerDraftRecovery = draftRecovery,
        generationCoordinator = graph.generationCoordinator,
        generationPresentationStore = presentationStore,
        generationForegroundController = DesktopGenerationForegroundController,
        sessionManager = graph.sessionManager,
        messageManager = graph.messageManager,
        toolExecutor = graph.toolExecutor,
        approvalManager = graph.approvalManager,
        taskPlanActions = TaskPlanActions(taskRepository),
        timedApprovalGrants = timedGrants,
        askUserLedger = askUserLedger,
        stateBoardRepository = graph.stateBoardRepository,
        productionRepository = graph.productionRepository,
        productionMediaQueueFlow = flowOf(null),
        sessionGraphPort = { wave3.sessionGraphPort },
        parameterSchemeRepository = { graph.parameterSchemeRepository },
        database = { graph.database },
        availableMcpServersFlow = graph.skillRepository.getAllMcpServers(),
        removeTurnMemory = { sessionId, assistantMessageId ->
            wave3.conversationMemoryLifecycle.removeTurn(sessionId, assistantMessageId)
        },
        rewriteTurnMemory = { sessionId, assistantMessageId ->
            wave3.conversationMemoryLifecycle.rewriteTurn(sessionId, assistantMessageId)
        },
        canEmbedMemory = { wave3.memoryManager.canEmbed },
        citationStore = { citationRepo },
        workspaceLookup = { id -> graph.database.workspaceDao().getById(id) },
        sessionWorkspaceRoot = { sessionId ->
            val root = graph.ensurePrivateRoot(sessionId)
            root.uuid to root.physicalRootPath
        },
        registerDirectoryBusyCheck = { null },
        onSelectSessionInteraction = { sessionId ->
            overrides.onSelectSessionInteraction?.invoke(sessionId) ?: wave2.interactions.selectSession(sessionId)
        },
        onCheckSessionRunMode = {},
        gitCredentialStore = { gitCredentials },
        saveTargetsLoader = {
            SecretSaveTargets(
                sshHosts = graph.sshHostStore.observeHosts().first().map { SecretSaveTargets.Target(it.id, it.alias) },
                providers = graph.providerManager.providers.value.map {
                    SecretSaveTargets.Target(it.id, it.name.ifBlank { it.protocolType.toString() })
                },
                gitHosts = gitCredentials.credentials.value.map { it.host to it.username },
            )
        },
        annotationStore = {
            ImageAnnotationStore(
                graph.s2WorkspaceFiles,
                graph.s2WorkspaceFiles,
                graph.paths.dataDir.resolve("image_annotation_previews"),
            )
        },
        canSaveImageAnnotation = { sessionId -> graph.s2WorkspaceFiles.canSave(sessionId) },
        openUriInputStream = { uri ->
            val file = resolveDesktopChatFile(uri.value)
            if (file != null && file.isFile) runCatching { file.inputStream() }.getOrNull() else null
        },
        ragSettingsStore = { graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME) },
        panelMessageListener = { null },
        panelMessageScope = { auxScope },
        documentReader = ChatDocumentReader { uri ->
            val file = resolveDesktopChatFile(uri.value)
                ?: return@ChatDocumentReader DocumentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
            graph.documentReader.read(file)
        },
        documentWorkspaceSaver = documentSaver,
        contextCompactionService = graph.contextCompactionService,
        contextUsageEstimator = overrides.contextUsageEstimator
            ?: { sessionId -> estimateDesktopContextUsage(graph, configResolver, sessionId) },
        draftDocumentBudgetEstimator = overrides.draftDocumentBudgetEstimator
            ?: { id, text, docs -> estimateDesktopDraftBudget(graph, id, text, docs) },
        secretInputCoordinator = secretInput,
        secretOutputController = secretOutput,
        sshOwnerCloser = overrides.sshOwnerCloser ?: wave2.ssh::closeOwner,
        sshOwnerPauser = overrides.sshOwnerPauser ?: wave2.ssh::pauseOwner,
        sshOwnerResumer = overrides.sshOwnerResumer ?: wave2.ssh::resumeOwner,
        onAnnounceKeptFiles = {},
        stringResolver = DesktopChatStringResolver,
        providerManager = { graph.providerManager },
        onCleared = { auxScope.cancel() },
    )

    return ChatViewModel(
        host = host,
        sessionRepository = graph.sessionRepository,
        messageRepository = graph.messageRepository,
        agentRepository = graph.agentRepository,
        llmProvider = fallbackLlmProvider,
        providerRequestRouter = graph.providerRouter,
        configResolver = configResolver,
        providerResolutionDispatcher = Dispatchers.IO,
        localLlmProviderFactory = { error("当前桌面端未启用本地 GGUF 模型推理") },
        memoryManager = wave3.memoryManager,
        kgProvider = wave3.kgProvider,
        skillRegistry = graph.skillRegistry,
        sessionToolResolver = toolResolver,
        exportSessionUseCase = ExportSessionUseCase(graph.messageRepository, graph.sessionRepository),
        branchSessionUseCase = BranchSessionUseCase(
            graph.database,
            canvasStore = graph.canvasStore,
            branchTitle = { title -> DesktopChatStringResolver.format(Res.string.chat_branch_title, title) },
        ),
    )
}
