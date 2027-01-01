package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.MimeTypes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.background.generation.NotificationPermissionOverlayState
import com.promenar.infinity.background.generation.shouldShowNotificationPermissionDialog
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.data.artifact.WorkspaceChangedFile
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.data.canvas.CanvasStore
import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.document.ComposerDocumentInbox
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.generation.ContextCompactionFailureReason
import com.promenar.infinity.data.generation.GenerationFailureSurface
import com.promenar.infinity.data.generation.GenerationInteractionKind
import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.git.GitStatusCache
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.data.model.turnMemory
import com.promenar.infinity.data.rag.EmbeddingSetupHint
import com.promenar.infinity.data.memory.LongTermMemoryRepository
import com.promenar.infinity.data.session.BranchSessionRejectReason
import com.promenar.infinity.data.session.BranchSessionResult
import com.promenar.infinity.data.session.EditedUserMessagePayload
import com.promenar.infinity.data.state.StateBoardSnapshot
import com.promenar.infinity.data.subagent.SubagentApprovalBroker
import com.promenar.infinity.data.subagent.SubagentControls
import com.promenar.infinity.data.subagent.SubagentRunStore
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceSwitchResult
import com.promenar.infinity.desktop.dragdrop.appendDroppedPathsToDraft
import com.promenar.infinity.desktop.dragdrop.classifyDesktopChatDrop
import com.promenar.infinity.domain.branch.BranchControls
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.jobs.BackgroundJobController
import com.promenar.infinity.domain.media.ImageAnnotation
import com.promenar.infinity.domain.media.ImageAnnotationKind
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.repository.ITaskRepository
import com.promenar.infinity.domain.schedule.ScheduledTaskController
import com.promenar.infinity.platform.PlatformKeepScreenOnEffect
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_branch_failed
import com.promenar.infinity.resources.chat_branch_failed_unstable
import com.promenar.infinity.resources.chat_btn_undo
import com.promenar.infinity.resources.chat_confirm_truncate_message
import com.promenar.infinity.resources.chat_confirm_truncate_title
import com.promenar.infinity.resources.chat_context_compacted_title
import com.promenar.infinity.resources.chat_context_compaction_failed_title
import com.promenar.infinity.resources.chat_context_compaction_retry
import com.promenar.infinity.resources.chat_copy_success
import com.promenar.infinity.resources.chat_dialog_clear_history_msg
import com.promenar.infinity.resources.chat_dialog_clear_history_title
import com.promenar.infinity.resources.chat_embedding_setup_action
import com.promenar.infinity.resources.chat_embedding_setup_hint
import com.promenar.infinity.resources.chat_queue_edit_blocked
import com.promenar.infinity.resources.chat_session_prompt_placeholder
import com.promenar.infinity.resources.chat_session_prompt_title
import com.promenar.infinity.resources.chat_task_continue_prompt
import com.promenar.infinity.resources.chat_task_marked_completed
import com.promenar.infinity.resources.chat_title_new
import com.promenar.infinity.resources.chat_undo_delete_count
import com.promenar.infinity.resources.chat_undo_delete_with_memory
import com.promenar.infinity.resources.common_btn_confirm
import com.promenar.infinity.resources.desktop_drop_chat_edit_hint
import com.promenar.infinity.resources.desktop_drop_chat_edit_title
import com.promenar.infinity.resources.desktop_drop_chat_pure_hint
import com.promenar.infinity.resources.desktop_drop_chat_pure_title
import com.promenar.infinity.resources.desktop_drop_chat_hint
import com.promenar.infinity.resources.desktop_drop_chat_title
import com.promenar.infinity.resources.desktop_drop_chat_workspace_hint
import com.promenar.infinity.resources.desktop_drop_chat_workspace_title
import com.promenar.infinity.resources.desktop_drop_notice_oversized_paths
import com.promenar.infinity.resources.desktop_drop_notice_paths_pasted
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_browser_image
import com.promenar.infinity.resources.desktop_drop_pill_external_paths
import com.promenar.infinity.resources.desktop_drop_pill_files
import com.promenar.infinity.resources.desktop_drop_pill_folders
import com.promenar.infinity.resources.desktop_drop_pill_images
import com.promenar.infinity.resources.desktop_drop_pill_workspace_refs
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.resources.generation_failure_provider_detail
import com.promenar.infinity.resources.generation_notification_stop
import com.promenar.infinity.resources.interactive_submitting_ask_queued
import com.promenar.infinity.resources.interactive_submitting_branch_queued
import com.promenar.infinity.resources.interactive_submitting_secret_queued
import com.promenar.infinity.resources.p0_auto_confirm_body
import com.promenar.infinity.resources.p0_auto_confirm_title
import com.promenar.infinity.resources.p0_continue
import com.promenar.infinity.resources.p0_loop_body
import com.promenar.infinity.resources.p0_loop_title
import com.promenar.infinity.resources.secret_input_cancelled
import com.promenar.infinity.resources.secret_input_expired
import com.promenar.infinity.resources.secret_input_saved
import com.promenar.infinity.resources.secret_input_saved_plain
import com.promenar.infinity.resources.secret_input_saved_username
import com.promenar.infinity.startup.StartupIssue
import com.promenar.infinity.ui.annotation.AnnotationTarget
import com.promenar.infinity.ui.annotation.AnnotationTargetSaver
import com.promenar.infinity.ui.annotation.ImageAnnotationEditor
import com.promenar.infinity.ui.annotation.LocalImageAnnotationLauncher
import com.promenar.infinity.ui.annotation.parseAnnotationImageUri
import com.promenar.infinity.ui.browser.BrowserPage
import com.promenar.infinity.ui.canvas.CanvasSessionHost
import com.promenar.infinity.ui.chat.components.AgentActivityAccess
import com.promenar.infinity.ui.chat.components.BackgroundJobLogDialog
import com.promenar.infinity.ui.chat.components.LocalAgentActivity
import com.promenar.infinity.ui.chat.export.SessionExportHost
import com.promenar.infinity.ui.chat.export.SessionExportViewModel
import com.promenar.infinity.ui.chat.export.rememberSessionExportViewModel
import com.promenar.infinity.ui.chat.runmode.RunModeBadge
import com.promenar.infinity.ui.common.EditorMode
import com.promenar.infinity.ui.common.InfinityAdaptivePaneHost
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPopoverAlign
import com.promenar.infinity.ui.common.InfinityPopoverSide
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.LocalInfinityInspectorLayout
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.UnifiedPromptEditor
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.rememberInfinityWideWindow
import com.promenar.infinity.ui.git.GitChangeRef
import com.promenar.infinity.ui.git.GitChangesPage
import com.promenar.infinity.ui.git.gitChangeRefs
import com.promenar.infinity.ui.git.GitEntrySummary
import com.promenar.infinity.ui.startup.affectsSession
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.workspace.AgentReachSheet
import com.promenar.infinity.ui.workspace.AgentReachSheetBody
import com.promenar.infinity.ui.workspace.DeleteSessionDialog
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import com.promenar.infinity.ui.workspace.SessionWorkspaceUi
import com.promenar.infinity.ui.workspace.WorkspacePickerSheet
import com.promenar.infinity.ui.workspace.WorkspaceSwitchStatus
import java.io.File
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal sealed interface ChatOverlay {
    data object ModelSettings : ChatOverlay
    /** 宽窗口下贴着输入区模型按钮弹出的模型速选；窗口变窄时改为会话设置的“模型”页。 */
    data object ModelQuickPick : ChatOverlay
    /** 会话设置的“参数”页（模型速选的“更多会话设置”）。 */
    data object SessionParams : ChatOverlay
    /** 会话设置的“工具”页（斜杠命令 /mode 不带参数时打开）。 */
    data object SessionTools : ChatOverlay
    data object PromptEditor : ChatOverlay
    data object ClearHistory : ChatOverlay
    data object DeleteSession : ChatOverlay
    data object RenameSession : ChatOverlay
    /** 导出会话面板（会话菜单或不带参数的 /export）。 */
    data object ExportSession : ChatOverlay
    data class Truncate(val messageId: String) : ChatOverlay
    data class TurnMemory(val messageId: String) : ChatOverlay
}

internal data class ChatOverlayQueueState(
    val active: ChatOverlay? = null,
    val queued: ChatOverlay? = null,
)

/** 聊天页只展示一个模态层，冲突时保留最早的一个待展示请求。 */
internal fun enqueueChatOverlay(
    state: ChatOverlayQueueState,
    requested: ChatOverlay,
    hasPendingNotificationPermission: Boolean,
): ChatOverlayQueueState = when {
    state.active == null && !hasPendingNotificationPermission -> state.copy(active = requested)
    state.queued == null -> state.copy(queued = requested)
    else -> state
}

internal fun advanceChatOverlay(
    state: ChatOverlayQueueState,
    hasPendingNotificationPermission: Boolean,
): ChatOverlayQueueState = if (
    state.active == null && state.queued != null && !hasPendingNotificationPermission
) {
    ChatOverlayQueueState(active = state.queued)
} else {
    state
}

private const val TRUNCATE_OVERLAY_PREFIX = "truncate:"
private const val TURN_MEMORY_OVERLAY_PREFIX = "turn_memory:"

internal fun saveChatOverlay(overlay: ChatOverlay?): String? = when (overlay) {
    null -> null
    ChatOverlay.ModelSettings -> "model_settings"
    ChatOverlay.ModelQuickPick -> "model_quick_pick"
    ChatOverlay.SessionParams -> "session_params"
    ChatOverlay.SessionTools -> "session_tools"
    ChatOverlay.PromptEditor -> "prompt_editor"
    ChatOverlay.ClearHistory -> "clear_history"
    ChatOverlay.DeleteSession -> "delete_session"
    ChatOverlay.RenameSession -> "rename_session"
    ChatOverlay.ExportSession -> "export_session"
    is ChatOverlay.Truncate -> TRUNCATE_OVERLAY_PREFIX + overlay.messageId
    is ChatOverlay.TurnMemory -> TURN_MEMORY_OVERLAY_PREFIX + overlay.messageId
}

internal fun restoreChatOverlay(token: String?): ChatOverlay? = when {
    token == "model_settings" -> ChatOverlay.ModelSettings
    token == "model_quick_pick" -> ChatOverlay.ModelQuickPick
    token == "session_params" -> ChatOverlay.SessionParams
    token == "session_tools" -> ChatOverlay.SessionTools
    token == "prompt_editor" -> ChatOverlay.PromptEditor
    token == "clear_history" -> ChatOverlay.ClearHistory
    token == "delete_session" -> ChatOverlay.DeleteSession
    token == "rename_session" -> ChatOverlay.RenameSession
    token == "export_session" -> ChatOverlay.ExportSession
    token?.startsWith(TRUNCATE_OVERLAY_PREFIX) == true ->
        ChatOverlay.Truncate(token.removePrefix(TRUNCATE_OVERLAY_PREFIX))
    token?.startsWith(TURN_MEMORY_OVERLAY_PREFIX) == true ->
        ChatOverlay.TurnMemory(token.removePrefix(TURN_MEMORY_OVERLAY_PREFIX))
    else -> null
}

internal fun shouldShowGenerationFailureSnackbar(uiState: ChatUiState): Boolean =
    uiState.generationNotice != null &&
        uiState.generationFailureSurface != GenerationFailureSurface.INLINE_MESSAGE

internal enum class NotificationPermissionDisposition {
    GRANTED,
    SHOW_EXPLANATION,
    WAIT_FOR_SYSTEM_RESULT,
    REJECTED,
}

internal fun notificationPermissionDisposition(
    requestTaskId: String,
    granted: Boolean,
    shouldExplain: Boolean,
    inFlightTaskId: String?,
): NotificationPermissionDisposition = when {
    granted -> NotificationPermissionDisposition.GRANTED
    inFlightTaskId == requestTaskId -> NotificationPermissionDisposition.WAIT_FOR_SYSTEM_RESULT
    shouldExplain -> NotificationPermissionDisposition.SHOW_EXPLANATION
    else -> NotificationPermissionDisposition.REJECTED
}

internal fun notificationPermissionResultTaskId(
    inFlightTaskId: String?,
    explanationTaskId: String?,
): String? = inFlightTaskId ?: explanationTaskId

internal fun SessionWorkspace.toChatWorkspaceUi(): SessionWorkspaceUi = when (this) {
    SessionWorkspace.Private -> SessionWorkspaceUi.Private
    is SessionWorkspace.Directory -> SessionWorkspaceUi.Directory(
        workspaceId = workspace.id,
        name = workspace.displayName,
        kind = workspace.kind,
        location = workspace.location,
    )
    is SessionWorkspace.Unavailable -> SessionWorkspaceUi.Unavailable(
        workspaceId = workspaceId,
        name = workspace?.displayName,
        kind = workspace?.kind,
        location = workspace?.location,
        reason = reason,
    )
}

/** 平台可选的运行模式宿主状态（Android 侧载版用于 Linux/内置模式切换与检查点；桌面端返回 null）。 */
class ChatRunModeState(
    val badge: RunModeBadge?,
    val currentMode: SessionRunMode?,
    val blocksMotion: Boolean,
    val onOpen: () -> Unit,
    val menuExpanded: Boolean = false,
    val linuxSupported: Boolean = true,
    val onDismissMenu: () -> Unit = {},
    val onSelectMode: (mode: SessionRunMode, showError: (String) -> Unit) -> Unit = { _, _ -> },
    val overlays: @Composable (
        workspaceId: String?,
        popoverAnchors: ChatPopoverAnchors,
        showError: (String) -> Unit,
    ) -> Unit,
)

/** 平台可选的通知权限引导宿主（Android 13+ 后台生成通知权限；桌面端返回 null，自动视为已授权）。 */
class ChatNotificationPermissionController(
    val hasPendingRequest: Boolean,
    val hasInFlightRequest: Boolean,
    val dialog: @Composable (visible: Boolean) -> Unit,
)

/** 平台可选的精确闹钟授权状态（Android 侧载版用于后台调度精确授权；桌面端返回已授权且无跳转动作）。 */
class ChatExactAlarmState(
    val granted: Boolean,
    val onGrant: (() -> Unit)?,
)

/** 跨平台会话路由的显式依赖宿主：Android 由 `ChatRouteAndroid` 桥接，Desktop 由 `DesktopChatRoute` 直连 `DesktopAppGraph`。 */
class ChatRouteHost(
    val viewModelFactory: ViewModelProvider.Factory,
    val taskRepository: ITaskRepository,
    val copyToClipboard: (String) -> Unit,
    val composerDocumentInbox: ComposerDocumentInbox = ComposerDocumentInbox(),
    val startupIssuesFlow: StateFlow<List<StartupIssue>> = MutableStateFlow(emptyList()),
    val startupIssuesSheetSlot: (@Composable (
        onDismiss: () -> Unit,
        diagnosisAgentId: (List<StartupIssue>) -> String?,
        onOpenSession: (String) -> Unit,
    ) -> Unit)? = null,
    val resolveSessionWorkspace: suspend (String) -> SessionWorkspace = { SessionWorkspace.Private },
    val resolveSessionTerminalDir: suspend (String) -> File? = { null },
    val generationInteractions: GenerationInteractionStore = GenerationInteractionStore(),
    val generationCoordinator: GenerationCoordinator,
    val subagentApprovalBroker: SubagentApprovalBroker = SubagentApprovalBroker(),
    val themePreferencesFlow: StateFlow<InfinityThemePreferences> = MutableStateFlow(InfinityThemePreferences()),
    val providerManager: ProviderManager,
    val rememberActiveLocalModel: @Composable () -> ModelInfo? = { null },
    val rememberVisibleLocalModels: @Composable () -> List<ModelInfo> = { listOfNotNull(rememberActiveLocalModel()) },
    val localRuntimeProviderDisplayName: Pair<String, String>? = null,
    val readAloudBackend: () -> GeminiMediaGenerationBackend,
    val executionLedger: com.promenar.infinity.data.local.db.dao.ToolExecutionLedgerDao? = null,
    val executionPreferences: com.promenar.infinity.platform.KeyValueStore? = null,
    val chatInspectorPreferenceStore: ChatInspectorPreferenceStore,
    val gitStatusCache: GitStatusCache,
    val embeddingSetupHint: EmbeddingSetupHint,
    val subagentRunStore: SubagentRunStore? = null,
    val subagentControls: SubagentControls? = null,
    val canvasStore: CanvasStore,
    val sessionArtifacts: SessionArtifactRepository,
    val backgroundJobController: BackgroundJobController,
    val scheduledTaskController: ScheduledTaskController,
    val agentBrowserSessionIds: StateFlow<Set<String>> = MutableStateFlow(emptySet()),
    val agentBrowserSessionIdsProvider: (() -> StateFlow<Set<String>>)? = null,
    val agentBrowserState: (String) -> StateFlow<BrowserUiState>? = { null },
    val observeSessionTitle: (String) -> Flow<String?> = { flowOf(null) },
    val branchControls: BranchControls,
    val toolLiveOutputStore: ToolLiveOutputStore = ToolLiveOutputStore(),
    val longTermMemoryRepository: LongTermMemoryRepository,
    val loadDeleteSessionSummary: (suspend (String) -> DeleteSessionFileSummary?)? = null,
    val loadDeleteWorktreeBranch: (suspend (String) -> String?)? = null,
    val removeBranchWorktree: (suspend (String) -> Unit)? = null,
    val coordinatedWorktreeDeletion: Boolean = false,
    val backgroundKeepAliveAvailable: Boolean = false,
    val exactAlarmAvailable: Boolean = false,
    val rememberExactAlarmState: @Composable () -> ChatExactAlarmState = { ChatExactAlarmState(granted = true, onGrant = null) },
    val rememberRunModeState: @Composable (sessionId: String) -> ChatRunModeState? = { null },
    val rememberNotificationPermission: @Composable (ChatViewModel) -> ChatNotificationPermissionController? = { null },
    val rememberImagePicker: @Composable (onPicked: (List<String>) -> Unit) -> () -> Unit = { {} },
    val rememberDocumentPicker: @Composable (onPicked: (List<PlatformChatUri>) -> Unit) -> () -> Unit = { {} },
)

internal data class DesktopAttachmentSelection(val images: List<String>, val documents: List<PlatformChatUri>)

/** 主动选择的文件始终作为附件处理。与拖放不同，工作区内的文档也要读取正文。 */
internal fun desktopAttachmentSelection(
    draftImages: List<String>,
    picked: List<PlatformChatUri>,
): DesktopAttachmentSelection {
    val (images, documents) = picked.distinct().partition { uri ->
        val path = uri.pathOrNull() ?: return@partition false
        MimeTypes.fromExtension(File(path).extension)?.startsWith("image/") == true
    }
    return DesktopAttachmentSelection((draftImages + images.map { it.toString() }).distinct(), documents)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedChatRoute(
    sessionId: String,
    host: ChatRouteHost,
    onNavigateBack: () -> Unit = {},
    onNavigateToSession: (String) -> Unit = {},
    onOpenDefaultModels: () -> Unit = {},
    /** 打开知识图谱页并搜索给定实体（“本轮记忆”面板的“在图谱中查看”）。 */
    onOpenKnowledgeGraph: ((String) -> Unit)? = null,
    /** 打开子代理只读查看页。 */
    onOpenSubagent: ((sessionId: String, stepId: String, index: Int) -> Unit)? = null,
    /** 打开 Tailscale 设置（模型选择器的 Tailscale 灯、tailnet 失败提示的“Tailscale 设置”与“去登录”）。 */
    onOpenTailscaleSettings: (() -> Unit)? = null,
) {
    CompositionLocalProvider(
        LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
    ) {
        SharedChatRouteBody(
            sessionId = sessionId,
            host = host,
            onNavigateBack = onNavigateBack,
            onNavigateToSession = onNavigateToSession,
            onOpenDefaultModels = onOpenDefaultModels,
            onOpenKnowledgeGraph = onOpenKnowledgeGraph,
            onOpenSubagent = onOpenSubagent,
            onOpenTailscaleSettings = onOpenTailscaleSettings,
        )
    }
}

@Composable
private fun SharedChatRouteBody(
    sessionId: String,
    host: ChatRouteHost,
    onNavigateBack: () -> Unit,
    onNavigateToSession: (String) -> Unit,
    onOpenDefaultModels: () -> Unit,
    onOpenKnowledgeGraph: ((String) -> Unit)?,
    onOpenSubagent: ((sessionId: String, stepId: String, index: Int) -> Unit)?,
    onOpenTailscaleSettings: (() -> Unit)?,
) {
    var gitSummary by remember(sessionId) { mutableStateOf<GitEntrySummary.Repository?>(null) }
    // 最近一次读出的完整状态（不是仓库、读取失败也记下）；为 null 表示还没读出，功能面板显示“读取中”。
    var gitEntry by remember(sessionId) { mutableStateOf<GitEntrySummary?>(null) }
    var gitRefresh by remember(sessionId) { mutableIntStateOf(0) }
    val chatViewModel: ChatViewModel = viewModel(factory = host.viewModelFactory)
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    // 制作面板的“发送”：只发给定的审核消息，不读取也不清空输入框草稿；开轮或入队时为 true。
    val sendProductionReview: suspend (String, PanelMessageOrigin) -> PanelSendResult = remember(chatViewModel, sessionId) {
        { text, origin -> chatViewModel.sendPanelMessage(sessionId, text, origin) }
    }
    val sendProductionPrompt: suspend (String) -> PanelSendResult = remember(chatViewModel, sessionId) {
        { text -> chatViewModel.sendPanelMessage(sessionId, text, origin = null) }
    }
    // 外部文档查看器送来的附件：只由前台的聊天页取走，并等本会话草稿恢复完成后再并入，避免被恢复覆盖。
    val inboxPending by host.composerDocumentInbox.pending.collectAsStateWithLifecycle()
    val pendingForSession = inboxPending[sessionId]
    val loadedSessionId = uiState.session?.id
    var hadLoadedSession by remember(sessionId) { mutableStateOf(false) }
    var locallyDeletingSession by remember(sessionId) { mutableStateOf(false) }
    var exitedOnRemoteDelete by remember(sessionId) { mutableStateOf(false) }
    val latestOnNavigateBack by rememberUpdatedState(onNavigateBack)
    LaunchedEffect(sessionId, loadedSessionId, locallyDeletingSession) {
        if (loadedSessionId == sessionId) {
            hadLoadedSession = true
        } else if (hadLoadedSession && loadedSessionId == null && !locallyDeletingSession && !exitedOnRemoteDelete) {
            // 远端实时同步删除当前打开的会话时，自动退出避免残留在空白会话面板。
            exitedOnRemoteDelete = true
            ChatSessionDockCache.shared.remove(sessionId)
            latestOnNavigateBack()
        }
    }
    LaunchedEffect(loadedSessionId, pendingForSession) {
        if (loadedSessionId == sessionId && !pendingForSession.isNullOrEmpty()) {
            chatViewModel.addDraftDocuments(host.composerDocumentInbox.take(sessionId))
        }
    }
    val startupIssues by host.startupIssuesFlow.collectAsStateWithLifecycle()
    val startupWritePaused = startupIssues.affectsSession(sessionId, uiState.session?.workspaceRootUuid)
    var showStartupIssues by remember(sessionId) { mutableStateOf(false) }

    val runModeState = host.rememberRunModeState(sessionId)

    // 顶栏状态行的工作区：进入会话、切换工作区与每轮生成结束时解析一次；解析失败时不显示。
    var workspaceRefresh by remember(sessionId) { mutableIntStateOf(0) }
    val boundWorkspaceId = uiState.session?.workspaceId
    val workspaceStatus by produceState<SessionWorkspaceUi?>(null, sessionId, boundWorkspaceId, workspaceRefresh, uiState.isGenerating) {
        if (uiState.isGenerating) return@produceState
        value = try {
            withContext(Dispatchers.IO) { host.resolveSessionWorkspace(sessionId) }.toChatWorkspaceUi()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    // 桌面端右侧检视器第 8 页签（Terminal）绑定的当前会话真实工作区目录。
    val terminalWorkspaceDir by produceState<File?>(null, sessionId, boundWorkspaceId, workspaceRefresh, uiState.isGenerating) {
        if (uiState.isGenerating) return@produceState
        value = try {
            withContext(Dispatchers.IO) { host.resolveSessionTerminalDir(sessionId) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    val terminalWorkspaceLabel = when (val ws = workspaceStatus) {
        is SessionWorkspaceUi.Directory -> ws.name
        SessionWorkspaceUi.Private -> uiState.session?.title?.takeIf { it.isNotBlank() }
        else -> null
    }
    var showAgentReach by remember(sessionId) { mutableStateOf(false) }
    var pickingWorkspace by remember(sessionId) { mutableStateOf(false) }
    var workspaceSwitchFailed by remember(sessionId) { mutableStateOf(false) }
    // 与执行层一致：生成进行中或有待审批的操作时不允许切换工作区。
    val workspaceBusy = uiState.isGenerating || uiState.session?.approvalRequest != null
    val onWorkspaceSwitched: (WorkspaceSwitchResult) -> Unit = { result ->
        workspaceSwitchFailed = result is WorkspaceSwitchResult.Failed ||
            result is WorkspaceSwitchResult.RejectedBusy
        if (result is WorkspaceSwitchResult.Switched) workspaceRefresh++
    }
    val turnGraphStates by chatViewModel.turnGraphStates.collectAsStateWithLifecycle()
    val composerQueue by chatViewModel.composerQueue.collectAsStateWithLifecycle()
    val timedGrants by chatViewModel.activeTimedGrants.collectAsStateWithLifecycle()
    val interaction by host.generationInteractions.pending.collectAsStateWithLifecycle()
    val generationProgress by remember(sessionId, host.generationCoordinator) {
        host.generationCoordinator.observe(sessionId)
    }.collectAsStateWithLifecycle()
    val activeInteraction = interaction?.takeIf { it.sessionId == sessionId }
    if (activeInteraction != null) {
        val unlimited = activeInteraction.kind == GenerationInteractionKind.UNLIMITED_AUTO
        InfinityConfirmDialog(
            onDismissRequest = { host.generationInteractions.respond(activeInteraction.id, false) },
            title = stringResource(if (unlimited) Res.string.p0_auto_confirm_title else Res.string.p0_loop_title),
            message = stringResource(if (unlimited) Res.string.p0_auto_confirm_body else Res.string.p0_loop_body),
            confirmText = stringResource(Res.string.p0_continue),
            cancelText = stringResource(Res.string.generation_notification_stop),
            onConfirm = { host.generationInteractions.respond(activeInteraction.id, true) },
            onCancel = { host.generationInteractions.respond(activeInteraction.id, false) },
            confirmButtonModifier = Modifier.heightIn(min = 48.dp),
            cancelButtonModifier = Modifier.heightIn(min = 48.dp),
        )
    }
    val cachedDock = remember(sessionId) { ChatSessionDockCache.shared.get(sessionId) }
    val activeTaskTree by key(sessionId, host.taskRepository) {
        remember(sessionId, host.taskRepository) {
            host.taskRepository.observeActiveTree(sessionId)
                .onEach { ChatSessionDockCache.shared.putTaskTree(sessionId, it) }
        }.collectAsStateWithLifecycle(initialValue = cachedDock?.activeTaskTree.orEmpty())
    }
    val activeTaskGoal by key(sessionId, host.taskRepository) {
        remember(sessionId, host.taskRepository) {
            host.taskRepository.observeGoal(sessionId)
                .onEach { ChatSessionDockCache.shared.putTaskGoal(sessionId, it) }
        }.collectAsStateWithLifecycle(initialValue = cachedDock?.activeTaskGoal)
    }
    val taskPanel = remember(activeTaskTree, activeTaskGoal, uiState.isGenerating) {
        taskPanelUiState(activeTaskTree, uiState.isGenerating, activeTaskGoal)
    }
    val liveStateBoard by chatViewModel.stateBoard.collectAsStateWithLifecycle()
    // ViewModel.stateBoard 是以 null 为初值的 StateFlow：热态重进会话在首次 Room 回源落定前先保留进程缓存，
    // 消除首帧运行坞闪没后再回弹引起的高度跳变。
    var stateBoardSettledForSession by remember(sessionId) { mutableStateOf(false) }
    LaunchedEffect(sessionId, loadedSessionId, liveStateBoard) {
        if (loadedSessionId != sessionId) return@LaunchedEffect
        if (liveStateBoard != null) {
            stateBoardSettledForSession = true
            ChatSessionDockCache.shared.putStateBoard(sessionId, liveStateBoard)
        } else if (!stateBoardSettledForSession) {
            if (cachedDock?.stateBoard != null) {
                delay(150L)
            }
            stateBoardSettledForSession = true
            ChatSessionDockCache.shared.putStateBoard(sessionId, null)
        } else {
            ChatSessionDockCache.shared.putStateBoard(sessionId, null)
        }
    }
    val stateBoard = if (loadedSessionId == sessionId && (liveStateBoard != null || stateBoardSettledForSession)) {
        liveStateBoard
    } else {
        cachedDock?.stateBoard
    }
    val productionEntry by chatViewModel.productionEntry.collectAsStateWithLifecycle()
    val subagentApprovals by host.subagentApprovalBroker.pending.collectAsStateWithLifecycle()
    val sessionSubagentApprovals = remember(subagentApprovals, sessionId) {
        subagentApprovals.filter { it.sessionId == sessionId }
    }
    val inputText by chatViewModel.inputText.collectAsStateWithLifecycle()
    val pendingQuestion by chatViewModel.pendingQuestion.collectAsStateWithLifecycle()
    val pendingSecretInput by chatViewModel.pendingSecretInput.collectAsStateWithLifecycle()
    val secretInputSubmission by chatViewModel.secretInputSubmission.collectAsStateWithLifecycle()
    val interactiveSubmission by chatViewModel.interactiveSubmission.collectAsStateWithLifecycle()
    val secretInputReceipts by chatViewModel.secretInputReceipts.collectAsStateWithLifecycle()
    val secretOutputCards by chatViewModel.secretOutputCards.collectAsStateWithLifecycle()
    var showSecretGitHubLogin by remember { mutableStateOf(false) }
    val tokenState by chatViewModel.tokenIndicatorState.collectAsStateWithLifecycle()
    val ragPhases by chatViewModel.ragPhases.collectAsStateWithLifecycle()
    val compressionState by chatViewModel.compressionState.collectAsStateWithLifecycle()
    val postProcessTasks by chatViewModel.postProcessTasks.collectAsStateWithLifecycle()
    val generationRetry by chatViewModel.generationRetry.collectAsStateWithLifecycle()
    val generationPhase by chatViewModel.generationPhase.collectAsStateWithLifecycle()
    val tailnetWait by chatViewModel.tailnetWait.collectAsStateWithLifecycle()
    val draftDocuments by chatViewModel.draftDocuments.collectAsStateWithLifecycle()
    val draftDocumentBudget by chatViewModel.draftDocumentBudget.collectAsStateWithLifecycle()
    val draftQuotes by chatViewModel.draftQuotes.collectAsStateWithLifecycle()
    val themePreferences by host.themePreferencesFlow.collectAsStateWithLifecycle()
    val isImportingDocument by chatViewModel.isImportingDocument.collectAsStateWithLifecycle()
    val draftConsumptionEpoch by chatViewModel.draftConsumptionEpoch.collectAsStateWithLifecycle()
    val haptics by rememberUpdatedState(LocalInfinityHaptics.current)
    val statusHaptics = remember(chatViewModel) { ChatStatusHapticTracker() }
    val hapticSnapshot = ChatHapticSnapshot(uiState.session?.id, uiState.status, uiState.approvalRequest?.hapticKey())
    LaunchedEffect(statusHaptics, hapticSnapshot) {
        statusHaptics.next(hapticSnapshot, System.currentTimeMillis())?.let(haptics::perform)
    }
    LaunchedEffect(statusHaptics) {
        chatViewModel.generationOutcomes.collect { outcome ->
            statusHaptics.onOutcome(outcome, System.currentTimeMillis())?.let(haptics::perform)
        }
    }
    val persistedProviderModels by host.providerManager.providerModels.collectAsStateWithLifecycle()
    val visibleLocalModels = host.rememberVisibleLocalModels()
    val providerModels = remember(persistedProviderModels, visibleLocalModels) {
        if (visibleLocalModels.isEmpty()) {
            persistedProviderModels
        } else {
            val existingIds = persistedProviderModels.mapTo(mutableSetOf()) { it.id }
            persistedProviderModels + visibleLocalModels.filterNot { it.id in existingIds }
        }
    }
    val modelDisplayNames = remember(providerModels, uiState.session?.modelId, uiState.messages) {
        resolveModelDisplayNames(
            sessionModelId = uiState.session?.modelId,
            messageModelIds = uiState.messages.map { it.modelId },
            providerModels = providerModels,
        )
    }
    val providers by host.providerManager.providers.collectAsStateWithLifecycle()
    val providerDisplayNames = remember(providers, visibleLocalModels, host.localRuntimeProviderDisplayName) {
        val localPair = host.localRuntimeProviderDisplayName
        providers.filter { it.name.isNotBlank() }.associate { it.id to it.name } +
            (if (visibleLocalModels.isNotEmpty() && localPair != null) mapOf(localPair) else emptyMap())
    }
    val agentReasoningEffort by chatViewModel.agentReasoningEffort.collectAsStateWithLifecycle()
    val sessionReasoningEffort = uiState.session?.inferenceParams?.reasoningEffort
    val reasoningControl = remember(providers, providerModels, uiState.session?.modelId, sessionReasoningEffort, agentReasoningEffort) {
        chatReasoningControl(uiState.session?.modelId, providers, providerModels, sessionReasoningEffort, agentReasoningEffort)
    }

    val globalNotice = LocalInfinityNoticeController.current
    val latestGlobalNotice by rememberUpdatedState(globalNotice)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarData by remember { mutableStateOf<InfinitySnackbarData?>(null) }
    var snackbarAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val showNotice: (InfinityNoticeSeverity, String, String?, (() -> Unit)?, Long?) -> Unit = remember(scope, snackbarHostState) {
        { severity, message, actionLabel, actionHandler, durationMs ->
            val currentNotice = latestGlobalNotice
            if (currentNotice != null) {
                currentNotice.show(
                    severity = severity,
                    message = message,
                    action = if (actionLabel != null && actionHandler != null) InfinityNoticeAction(actionLabel, actionHandler) else null,
                    durationMillis = durationMs,
                    source = InfinityNoticeSource.CHAT,
                )
            } else {
                val legacyType = when (severity) {
                    InfinityNoticeSeverity.SUCCESS -> SnackbarType.SUCCESS
                    InfinityNoticeSeverity.ERROR -> SnackbarType.ERROR
                    InfinityNoticeSeverity.INFO, InfinityNoticeSeverity.WARNING -> SnackbarType.INFO
                }
                snackbarAction = actionHandler
                snackbarData = InfinitySnackbarData(message, legacyType, actionLabel)
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = actionLabel,
                        duration = if ((durationMs ?: 0L) >= 4_000L || actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                }
            }
        }
    }
    val readAloudController = rememberChatReadAloudController(
        sessionId = sessionId,
        providerManager = host.providerManager,
        cloudModels = remember(host.providerManager) { ProviderCloudMediaModelSource(host.providerManager) },
        backend = host.readAloudBackend,
        noticeController = { globalNotice },
        onOpenDefaultModels = onOpenDefaultModels,
    )
    var selectedImageUriStrings by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val selectedImageUris = remember(selectedImageUriStrings) { selectedImageUriStrings.map(::parsePlatformChatUri) }
    // 画板：打开的对象与完成后替换的输入框图片下标（null 表示追加）。
    val imageAnnotationAvailable by chatViewModel.imageAnnotationAvailable.collectAsStateWithLifecycle()
    var annotationTarget by rememberSaveable(stateSaver = AnnotationTargetSaver) {
        mutableStateOf<AnnotationTarget?>(null)
    }
    var annotationReplaceIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val selectedImageAnnotations by produceState(
        initialValue = emptyMap<String, ImageAnnotation?>(),
        selectedImageUriStrings,
    ) {
        value = selectedImageUriStrings.distinct().associateWith {
            chatViewModel.readImageAnnotation(parsePlatformChatUri(it))
        }
    }
    val latestSelectedImageAnnotations by rememberUpdatedState(selectedImageAnnotations)
    val openComposerImageEditor: (Int) -> Unit = remember(sessionId) {
        { index ->
            selectedImageUriStrings.getOrNull(index)?.let { uriString ->
                val annotation = latestSelectedImageAnnotations[uriString]
                val source = annotation?.sourcePath
                annotationTarget = when {
                    annotation?.kind == ImageAnnotationKind.SKETCH ->
                        AnnotationTarget.Sketch(annotation)
                    annotation != null && source != null ->
                        AnnotationTarget.WorkspaceImage(source, annotation)
                    else -> AnnotationTarget.ComposerImage(parseAnnotationImageUri(uriString))
                }
                annotationReplaceIndex = index
            }
        }
    }
    var activeOverlayToken by rememberSaveable { mutableStateOf<String?>(null) }
    var externalTurnAnchorRequest by remember(sessionId) { mutableStateOf<ChatTurnAnchorRequest?>(null) }
    val popoverAnchors = remember { ChatPopoverAnchors() }
    val wideWindow = rememberInfinityWideWindow()
    // 媒体不可用占位请求定位的工作区目录；资源管理器打开后消费。
    // 定位请求只在当前仓库有效，不跨工作区恢复到同名文件；保持按 sessionId 稳定引用，避免 setChatPages/inspectorPageSlot 捕获陈旧 MutableState。
    val repositoryKey = Triple(boundWorkspaceId, uiState.session?.worktreeDirectory, workspaceRefresh)
    val fileServices = rememberPlatformResourceExplorerServices(sessionId).fileManagerServices
    val workbench = remember(sessionId, repositoryKey, fileServices, workspaceStatus) {
        WorkbenchFiles(fileServices, sessionId, workspaceStatus)
    }
    val currentWorkbench by rememberUpdatedState(workbench)
    var pendingChange by remember(sessionId) { mutableStateOf<GitChangeRef?>(null) }
    var pendingFile by remember(sessionId) { mutableStateOf<String?>(null) }
    var gitSnapshot by remember(sessionId) {
        mutableStateOf<com.promenar.infinity.data.git.GitStatusSnapshot?>(null)
    }
    LaunchedEffect(sessionId, repositoryKey) {
        pendingChange = null
        pendingFile = null
        gitSnapshot = null
    }
    var revealArtifact by rememberSaveable(sessionId) { mutableStateOf(false) }
    var workspaceLocatePath by rememberSaveable(sessionId) { mutableStateOf<String?>(null) }
    var queuedOverlayToken by rememberSaveable { mutableStateOf<String?>(null) }
    var chatPagesToken by rememberSaveable(sessionId) { mutableStateOf("") }
    var wideInspectorRestored by rememberSaveable(sessionId) { mutableStateOf(false) }
    val cachedInspectorPrefs = remember(sessionId, host.chatInspectorPreferenceStore) {
        readCachedChatInspectorPrefs(host.chatInspectorPreferenceStore, sessionId)
    }
    var loadedInspectorPrefs by remember(sessionId, host.chatInspectorPreferenceStore) {
        mutableStateOf(cachedInspectorPrefs)
    }
    LaunchedEffect(sessionId, host.chatInspectorPreferenceStore) {
        if (loadedInspectorPrefs != null) return@LaunchedEffect
        val loaded = withContext(chatInspectorIoDispatcher) {
            CachedChatInspectorPrefs(
                initialPagesToken = host.chatInspectorPreferenceStore.initialPagesToken(sessionId),
                lastRootToken = host.chatInspectorPreferenceStore.lastRootToken(sessionId),
            )
        }
        putCachedChatInspectorPrefs(host.chatInspectorPreferenceStore, sessionId, loaded)
        loadedInspectorPrefs = loaded
    }
    val inspectorPrefsSettled = loadedInspectorPrefs != null
    val persistedWideInspectorToken = loadedInspectorPrefs?.initialPagesToken.orEmpty()
    val persistedLastInspectorRoot = loadedInspectorPrefs?.lastRootToken
    val chatPages = remember(chatPagesToken) { restoreChatPages(chatPagesToken) }
    // 二级页面由检视器还是整页承载，以会话宿主自身的宽度为准：内屏三列的会话列虽在宽窗口里，自身仍是窄窗口。
    var paneInspector by remember { mutableStateOf(wideWindow) }
    // 远程面板请求打开后台任务列表的次数，交给会话页打开运行详情的“后台”页。
    var backgroundJobsRequest by remember(sessionId) { mutableIntStateOf(0) }
    val setChatPages: (List<ChatPage>) -> Unit = remember(sessionId, host, scope) {
        { next ->
            val pages = restoreChatPages(chatPagesToken)
            wideInspectorRestored = true
            chatPagesToken = saveChatPages(next)
            if (paneInspector) {
                val root = next.firstOrNull() ?: pages.firstOrNull()
                val nextOpen = next.isNotEmpty()
                val resolvedRootToken = root?.token ?: loadedInspectorPrefs?.lastRootToken
                val updated = CachedChatInspectorPrefs(
                    initialPagesToken = if (nextOpen) {
                        saveChatPages(openChatPageRoot(root ?: ChatPage.Run))
                    } else {
                        ""
                    },
                    lastRootToken = resolvedRootToken,
                )
                putCachedChatInspectorPrefs(host.chatInspectorPreferenceStore, sessionId, updated)
                loadedInspectorPrefs = updated
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    withContext(chatInspectorIoDispatcher + NonCancellable) {
                        host.chatInspectorPreferenceStore.record(
                            sessionId = sessionId,
                            open = nextOpen,
                            root = root,
                        )
                    }
                }
            }
            // 离开 Git 后刷新顶栏与资源管理器入口的分支与改动；离开资源管理器后不再定位目录。
            if (ChatPage.Git in pages && ChatPage.Git !in next) {
                host.gitStatusCache.invalidate(sessionId)
                gitRefresh++
            }
            if (ChatPage.Explorer !in next) workspaceLocatePath = null
            if (next.lastOrNull() != ChatPage.Git) pendingChange = null
            if (next.lastOrNull() != ChatPage.Explorer) {
                pendingFile = null
                currentWorkbench.linked = null
            }
        }
    }
    val openChatPage: (ChatPage) -> Unit = remember(setChatPages) {
        { page -> setChatPages(openChatPageRoot(page)) }
    }
    val closeTopChatPage: () -> Unit = remember(setChatPages) {
        { setChatPages(popChatPage(restoreChatPages(chatPagesToken))) }
    }
    LaunchedEffect(sessionId, host.chatInspectorPreferenceStore) {
        host.chatInspectorPreferenceStore.consumePendingOpenPage(sessionId)?.let(openChatPage)
    }
    val hasGenerationInteraction = activeInteraction != null
    val activeOverlay = if (hasGenerationInteraction) null else restoreChatOverlay(activeOverlayToken)
    val notificationPermission = host.rememberNotificationPermission(chatViewModel)
    val hasPendingNotificationPermission = (notificationPermission?.hasPendingRequest == true) ||
        (notificationPermission?.hasInFlightRequest == true)
    val continueTaskPrompt = stringResource(Res.string.chat_task_continue_prompt)
    val queueEditBlockedLabel = stringResource(Res.string.chat_queue_edit_blocked)

    val hasBlockingOverlay = activeOverlay != null || hasGenerationInteraction
    val permissionDialogVisible = shouldShowNotificationPermissionDialog(
        NotificationPermissionOverlayState(
            hasPendingRequest = notificationPermission?.hasPendingRequest == true,
            hasBlockingOverlay = hasBlockingOverlay,
        ),
    )
    // 无平台通知权限引导器（如桌面端）时自动放行，避免后台通知请求悬空。
    if (notificationPermission == null) {
        LaunchedEffect(chatViewModel) {
            chatViewModel.notificationPermissionRequests.collect { request ->
                if (request != null) {
                    chatViewModel.onNotificationPermissionResult(request.taskId, true)
                }
            }
        }
    }

    val platformCapabilities = LocalPlatformCapabilities.current
    val launchImagePicker = host.rememberImagePicker { pickedUris ->
        selectedImageUriStrings = pickedUris
    }
    val launchDocumentPicker = host.rememberDocumentPicker { pickedUris ->
        if (platformCapabilities.isDesktop) {
            val selection = desktopAttachmentSelection(selectedImageUriStrings, pickedUris)
            selectedImageUriStrings = selection.images
            if (selection.documents.isNotEmpty()) chatViewModel.importFullContextDocuments(selection.documents)
        } else {
            chatViewModel.importFullContextDocuments(pickedUris)
        }
    }

    var pendingEditAttachmentCallback by remember(sessionId) {
        mutableStateOf<Pair<(List<String>, List<com.promenar.infinity.data.model.MessageDocumentAttachment>, String?) -> Unit, (Boolean) -> Unit>?>(null)
    }
    val launchEditImagePicker = host.rememberImagePicker { pickedUris ->
        val callback = pendingEditAttachmentCallback
        pendingEditAttachmentCallback = null
        if (callback == null || pickedUris.isEmpty()) return@rememberImagePicker
        val (onResult, onBusyChange) = callback
        scope.launch {
            onBusyChange(true)
            try {
                val prepared = chatViewModel.prepareAttachmentsForMessageEdit(
                    imageUris = pickedUris.map(::parsePlatformChatUri),
                )
                onResult(prepared.imageDataUrls, prepared.documents, prepared.errorMessage)
            } finally {
                onBusyChange(false)
            }
        }
    }
    val launchEditDocumentPicker = host.rememberDocumentPicker { pickedUris ->
        val callback = pendingEditAttachmentCallback
        pendingEditAttachmentCallback = null
        if (callback == null || pickedUris.isEmpty()) return@rememberDocumentPicker
        val (onResult, onBusyChange) = callback
        scope.launch {
            onBusyChange(true)
            try {
                val prepared = if (platformCapabilities.isDesktop) {
                    val selection = desktopAttachmentSelection(emptyList(), pickedUris)
                    chatViewModel.prepareAttachmentsForMessageEdit(
                        imageUris = selection.images.map(::parsePlatformChatUri),
                        documentUris = selection.documents,
                    )
                } else {
                    chatViewModel.prepareAttachmentsForMessageEdit(documentUris = pickedUris)
                }
                onResult(prepared.imageDataUrls, prepared.documents, prepared.errorMessage)
            } finally {
                onBusyChange(false)
            }
        }
    }

    LaunchedEffect(draftConsumptionEpoch) {
        if (draftConsumptionEpoch > 0L) selectedImageUriStrings = emptyList()
    }
    // 已选图片只在界面持有；同步给 ViewModel，编辑排队消息前据此确认输入区为空。
    LaunchedEffect(sessionId, loadedSessionId, selectedImageUriStrings) {
        // 快查切换时，旧会话可能尚未完成草稿保存。
        if (loadedSessionId != sessionId) return@LaunchedEffect
        chatViewModel.updateComposerImages(selectedImageUriStrings.map(::parsePlatformChatUri))
    }
    val restoredDraftImages by chatViewModel.restoredDraftImages.collectAsStateWithLifecycle()
    LaunchedEffect(sessionId, loadedSessionId, restoredDraftImages) {
        if (loadedSessionId != sessionId) return@LaunchedEffect
        // 发送被回滚时把图片放回输入框；用户已重新选择图片则保留新的选择。
        restoredDraftImages?.let { uris ->
            if (selectedImageUriStrings.isEmpty()) selectedImageUriStrings = uris
            chatViewModel.consumeRestoredDraftImages()
        }
    }
    val latestHasPendingNotificationPermission by rememberUpdatedState(hasPendingNotificationPermission)
    val latestHasGenerationInteraction by rememberUpdatedState(hasGenerationInteraction)
    val requestOverlay: (ChatOverlay) -> Unit = remember {
        { requested ->
            val next = enqueueChatOverlay(
                state = ChatOverlayQueueState(
                    active = restoreChatOverlay(activeOverlayToken),
                    queued = restoreChatOverlay(queuedOverlayToken),
                ),
                requested = requested,
                hasPendingNotificationPermission = latestHasPendingNotificationPermission || latestHasGenerationInteraction,
            )
            activeOverlayToken = saveChatOverlay(next.active)
            queuedOverlayToken = saveChatOverlay(next.queued)
        }
    }

    LaunchedEffect(
        activeOverlayToken,
        queuedOverlayToken,
        hasPendingNotificationPermission,
        hasGenerationInteraction,
    ) {
        val next = advanceChatOverlay(
            state = ChatOverlayQueueState(
                active = restoreChatOverlay(activeOverlayToken),
                queued = restoreChatOverlay(queuedOverlayToken),
            ),
            hasPendingNotificationPermission = hasPendingNotificationPermission || hasGenerationInteraction,
        )
        activeOverlayToken = saveChatOverlay(next.active)
        queuedOverlayToken = saveChatOverlay(next.queued)
    }

    DisposableEffect(sessionId) {
        onDispose(chatViewModel::saveCurrentDraft)
    }
    LaunchedEffect(sessionId) { chatViewModel.loadSession(sessionId) }
    // 回复生成期间保持屏幕常亮（Android 生效，桌面端由系统电源策略托管）。
    PlatformKeepScreenOnEffect(uiState.isGenerating)

    // 触摸锁定状态：移动端在防误触时生效，桌面端按能力位隐藏入口。
    var touchLocked by rememberSaveable(sessionId) { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val copiedLabel = stringResource(Res.string.chat_copy_success)
    val branchFailedLabel = stringResource(Res.string.chat_branch_failed)
    val branchUnstableLabel = stringResource(Res.string.chat_branch_failed_unstable)
    ChatRouteNoticeAndUndoEffects(
        sessionId = sessionId,
        chatViewModel = chatViewModel,
        host = host,
        uiState = uiState,
        compressionState = compressionState,
        touchLocked = touchLocked,
        permissionDialogVisible = permissionDialogVisible,
        globalNotice = globalNotice,
        snackbarHostState = snackbarHostState,
        onLegacySnackbar = { data, action ->
            snackbarAction = action
            snackbarData = data
        },
        showNotice = showNotice,
        onOpenDefaultModels = onOpenDefaultModels,
    )

    val showCommandFeedback: (String, SnackbarType) -> Unit = remember(showNotice) {
        { message, type ->
            val severity = when (type) {
                SnackbarType.SUCCESS -> InfinityNoticeSeverity.SUCCESS
                SnackbarType.ERROR -> InfinityNoticeSeverity.ERROR
                SnackbarType.INFO -> InfinityNoticeSeverity.INFO
            }
            showNotice(severity, message, null, null, null)
        }
    }
    val sessionExportViewModel = rememberSessionExportViewModel(sessionId)
    val slashCommands = rememberChatSlashCommands(
        sessionId = sessionId,
        chatViewModel = chatViewModel,
        uiState = uiState,
        inputText = inputText,
        isCompressing = compressionState.isCompressing,
        requestOverlay = requestOverlay,
        onNavigateToSession = onNavigateToSession,
        showFeedback = showCommandFeedback,
        sessionExportViewModel = sessionExportViewModel,
    )

    val latestProviderModels by rememberUpdatedState(providerModels)
    val subagentRuns = remember(host.subagentRunStore, sessionId, onOpenSubagent) {
        val runStore = host.subagentRunStore ?: return@remember null
        SubagentRunsAccess(
            observe = { stepId -> runStore.observe(sessionId, stepId) },
            snapshot = { stepId -> runStore.snapshot(sessionId, stepId) },
            onOpen = { stepId, index -> onOpenSubagent?.invoke(sessionId, stepId, index) },
            modelName = { modelId -> resolveModelDisplayName(modelId, latestProviderModels) },
        )
    }
    // 只在消息或其步骤数变化时增量解析工具结果，流式正文更新不触发；未命中缓存的消息移至后台线程解析，避免首帧阻塞主线程。
    val sessionMessages = if (loadedSessionId == null || loadedSessionId == sessionId) {
        uiState.messages
    } else {
        emptyList()
    }
    val stepsKey = remember(sessionMessages) {
        sessionMessages.map { it.id to (it.executionSteps?.size ?: 0) }
    }
    val cachedWorkspaceChanges = remember(sessionId, stepsKey) {
        IncrementalWorkspaceChangesIndex.shared.getIfAllCached(sessionMessages)
    }
    var asyncWorkspaceChanges by remember(sessionId) {
        mutableStateOf(cachedWorkspaceChanges.orEmpty())
    }
    LaunchedEffect(sessionId, stepsKey) {
        val hit = cachedWorkspaceChanges
        if (hit != null) {
            asyncWorkspaceChanges = hit
            return@LaunchedEffect
        }
        val snapshot = sessionMessages
        asyncWorkspaceChanges = withContext(Dispatchers.Default) {
            for (message in snapshot) {
                val steps = message.executionSteps
                if (!steps.isNullOrEmpty() && hasPotentialCanvasOrArtifactResult(steps)) {
                    CanvasInvocationCache.shared.getOrPut(steps)
                }
            }
            IncrementalWorkspaceChangesIndex.shared.resolveAll(snapshot)
        }
    }
    val workspaceChanges = cachedWorkspaceChanges ?: asyncWorkspaceChanges
    // 绑定制作项目时排除该项目根目录，避免制作面板已托管的文件在产物页重复提示未收录。
    val productionRootPath by remember(sessionId, chatViewModel.productionSource, productionEntry.hasProduction) {
        if (!productionEntry.hasProduction) flowOf<String?>(null)
        else chatViewModel.productionSource.observe(sessionId)
            .map { it?.production?.rootPath }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val excludedArtifactPrefixes = remember(productionRootPath) {
        productionRootPath?.takeIf(String::isNotBlank)?.let(::setOf).orEmpty()
    }
    CanvasSessionHost(
        sessionId = sessionId,
        store = host.canvasStore,
        artifactRepository = host.sessionArtifacts,
        workspaceChanges = workspaceChanges,
        excludedPathPrefixes = excludedArtifactPrefixes,
        onInsertText = { text -> chatViewModel.appendCanvasText(sessionId, text) },
        onOpenList = { openChatPage(ChatPage.Canvas) },
        onRevealInWorkspace = { path ->
            revealArtifact = true
            workspaceLocatePath = path
            openChatPage(ChatPage.Explorer)
        },
        primaryWorkspaceId = uiState.session?.workspaceId,
    ) {
        val exactAlarmState = host.rememberExactAlarmState()
        var jobLogReference by remember(sessionId) { mutableStateOf<String?>(null) }
        val activeJobLogReference = jobLogReference
        if (activeJobLogReference != null) {
            BackgroundJobLogDialog(
                controller = host.backgroundJobController,
                sessionId = sessionId,
                reference = activeJobLogReference,
                onDismiss = { jobLogReference = null },
            )
        }
        val agentActivity = remember(host, sessionId, exactAlarmState.granted, exactAlarmState.onGrant) {
            AgentActivityAccess(
                sessionId = sessionId,
                executionLedger = host.executionLedger,
                executionPreferences = host.executionPreferences,
                executionRuns = host.subagentRunStore,
                jobs = host.backgroundJobController,
                schedules = host.scheduledTaskController,
                keepAliveAvailable = host.backgroundKeepAliveAvailable,
                exactAlarmAvailable = host.exactAlarmAvailable,
                onOpenLog = { reference -> jobLogReference = reference },
                onGrantExact = if (exactAlarmState.granted) null else exactAlarmState.onGrant,
                liveOutput = { job -> RunningToolLiveOutput(job.liveOutputKey, showStop = false) },
            )
        }
        // 会话顶栏在前台时观察缓存，生成结束后重新订阅；退到后台即停止轮询仓库元数据。
        // 顶栏只看分支与改动数，写入由工具结束与手动刷新失效，不靠 30 秒过期反复启动解释器。
        val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
        val gitVisible = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
        LaunchedEffect(sessionId, repositoryKey, uiState.isGenerating, gitRefresh, gitVisible) {
            if (uiState.isGenerating || !gitVisible) return@LaunchedEffect
            host.gitStatusCache.observe(sessionId, GIT_HEADER_MAX_AGE_MILLIS).collect { snapshot ->
                gitSnapshot = snapshot
                snapshot.result?.let { status ->
                    val entry = GitEntrySummary.from(status)
                    gitEntry = entry
                    gitSummary = entry as? GitEntrySummary.Repository
                }
            }
        }
        // 本会话打开过 Agent 浏览器时才有状态；顶栏入口、检视器页签与浏览器步骤行据此显示。
        val browserIds by if (host.agentBrowserSessionIdsProvider != null) {
            produceState<Set<String>>(initialValue = emptySet(), host) {
                // 延迟到首帧后再按需解析浏览器宿主，避免进入普通会话首帧提前初始化浏览器基础设施。
                withFrameNanos { }
                host.agentBrowserSessionIdsProvider.invoke().collect { value = it }
            }
        } else {
            host.agentBrowserSessionIds.collectAsStateWithLifecycle()
        }
        val browserFlow = remember(browserIds, sessionId, host) {
            if (sessionId in browserIds) host.agentBrowserState(sessionId) else null
        }
        val browserState by produceState<BrowserUiState?>(null, browserFlow) {
            if (browserFlow == null) value = null else browserFlow.collect { value = it }
        }
        // 供三形态统一检视器（内屏固定/扩大抽屉与竖屏 93% 熏黑上滑抽屉）按页签按需渲染的页面槽位。
        val inspectorPageSlot: @Composable (ChatPage, (() -> Unit)?) -> Unit = remember(
            sessionId,
            chatViewModel,
            setChatPages,
            openChatPage,
            platformCapabilities.supportsBuiltInBrowser,
        ) {
            { page, back ->
                val currentPages = restoreChatPages(chatPagesToken)
                when (page) {
                    ChatPage.Explorer -> ResourceExplorerPage(
                        onBack = back,
                        // 三形态底部均已有 Git 页签，直接切到 Git 根页。
                        onOpenGit = { setChatPages(openChatPageRoot(ChatPage.Git)) },
                        gitRefreshKey = gitRefresh,
                        sessionId = sessionId,
                        chatViewModel = chatViewModel,
                        initialFolderPath = workspaceLocatePath,
                        revealArtifact = revealArtifact,
                        onOpenArtifacts = { openChatPage(ChatPage.Canvas) },
                        gitStatus = (gitSnapshot?.result as? com.promenar.infinity.data.git.GitInspectResult.Success)?.value,
                        gitChanges = remember(gitSnapshot?.result) { gitChangeRefs(gitSnapshot) },
                        onOpenChange = { ref ->
                            pendingChange = ref
                            openChatPage(ChatPage.Git)
                        },
                        repositoryPath = pendingFile,
                        onFileConsumed = {
                            pendingFile = null
                            workspaceLocatePath = null
                        },
                    )
                    ChatPage.Git -> GitChangesPage(
                        sessionId = sessionId,
                        onExit = back,
                        isActive = currentPages.lastOrNull() == ChatPage.Git,
                        pendingChange = pendingChange.takeIf { currentPages.lastOrNull() == ChatPage.Git },
                        onChangeConsumed = { pendingChange = null },
                        onOpenWorkspace = { openChatPage(ChatPage.Explorer) },
                        onLocateFile = { path ->
                            pendingFile = path
                            workspaceLocatePath = null
                            openChatPage(ChatPage.Explorer)
                        },
                    )
                    ChatPage.Browser -> if (platformCapabilities.supportsBuiltInBrowser) {
                        BrowserPage(
                            sessionId = sessionId,
                            onBack = back,
                        )
                    }
                    ChatPage.Canvas, ChatPage.Production, ChatPage.Run, ChatPage.Execution, ChatPage.State -> Unit
                }
            }
        }
        // 窗口宽度判定仍交由 InfinityAdaptivePaneHost 统一提供 LocalInfinityInspectorLayout，
        // 竖屏二级内容改由会话同窗口 93% 熏黑毛玻璃上滑抽屉承载，折叠开合瞬间状态零重建。
        InfinityAdaptivePaneHost(
            paneVisible = false,
            onBack = closeTopChatPage,
            coverSuspended = hasGenerationInteraction,
            pane = {},
        ) {
            val hostInspector = LocalInfinityInspectorLayout.current
            val effectiveChatPages = remember(
                hostInspector,
                wideInspectorRestored,
                chatPagesToken,
                persistedWideInspectorToken,
                chatPages,
                platformCapabilities.supportsBuiltInBrowser,
            ) {
                val base = if (
                    hostInspector &&
                    !wideInspectorRestored &&
                    chatPagesToken.isEmpty() &&
                    persistedWideInspectorToken.isNotEmpty()
                ) {
                    restoreChatPages(persistedWideInspectorToken)
                } else {
                    chatPages
                }
                if (platformCapabilities.supportsBuiltInBrowser) base else base.filterNot { it == ChatPage.Browser }
            }
            SideEffect {
                if (paneInspector != hostInspector) paneInspector = hostInspector
                if (hostInspector && !wideInspectorRestored && inspectorPrefsSettled) {
                    wideInspectorRestored = true
                    if (chatPagesToken.isEmpty() && persistedWideInspectorToken.isNotEmpty()) {
                        chatPagesToken = persistedWideInspectorToken
                    }
                }
            }
            val branchParentId = uiState.session?.parentSessionId
            val branchParentTitle = remember(branchParentId, host) {
                branchParentId?.let { id -> host.observeSessionTitle(id) } ?: flowOf(null)
            }.collectAsStateWithLifecycle(initialValue = null).value
            val branchPlanJson = uiState.session?.branchPlanJson
            val branchAccess = remember(chatViewModel, sessionId, branchParentId, branchParentTitle, branchPlanJson, host.branchControls) {
                BranchAccess(
                    sessionId = sessionId,
                    controls = chatViewModel.interactiveBranchControls(host.branchControls),
                    onOpenSession = onNavigateToSession,
                    parentSessionId = branchParentId,
                    parentTitle = branchParentTitle,
                    branchPlanTitle = branchPlanJson?.let(::branchPlanTitleOf),
                )
            }
            val currentOpenChatPage by rememberUpdatedState(openChatPage)
            val openBrowserFromLocal = remember { { currentOpenChatPage(ChatPage.Browser) } }
            val chatBrowserAccess = remember(browserState, openBrowserFromLocal) {
                ChatBrowserAccess(browserState, openBrowserFromLocal)
            }
            val imageAnnotationLauncher: ((String) -> Unit)? = remember(imageAnnotationAvailable) {
                if (imageAnnotationAvailable) {
                    { path: String ->
                        annotationTarget = AnnotationTarget.WorkspaceImage(path)
                        annotationReplaceIndex = null
                    }
                } else {
                    null
                }
            }
            val selectedImageAnnotationKinds = remember(selectedImageUriStrings, selectedImageAnnotations) {
                selectedImageUriStrings.map { selectedImageAnnotations[it]?.kind }
            }
            val resolvedExecutionMode = remember(uiState.session?.options?.toolsEnabled, uiState.session?.executionMode) {
                uiState.session?.takeIf { it.options.toolsEnabled }?.let { session ->
                    com.promenar.infinity.ui.common.ExecutionMode.valueOf(
                        ExecutionModeCodec.parseOrWorkspace(session.executionMode).name,
                    )
                }
            }
            val chatMotionPaused = activeOverlay != null ||
                pickingWorkspace ||
                (runModeState?.blocksMotion == true) ||
                showAgentReach ||
                showStartupIssues ||
                showSecretGitHubLogin ||
                annotationTarget != null
            CompositionLocalProvider(
                LocalChatPopoverAnchors provides popoverAnchors,
                LocalToolLiveOutput provides host.toolLiveOutputStore,
                LocalMemoryChangeHost provides rememberMemoryChangeHost(host.longTermMemoryRepository),
                LocalSubagentRuns provides subagentRuns,
                LocalSubagentControls provides host.subagentControls,
                LocalBranchAccess provides branchAccess,
                LocalAgentActivity provides agentActivity,
                LocalChatBrowser provides chatBrowserAccess,
                LocalImageAnnotationLauncher provides imageAnnotationLauncher,
                LocalMotionPaused provides (chatMotionPaused || LocalMotionPaused.current),
            ) {
                val latestOnNavigateToSession by rememberUpdatedState(onNavigateToSession)
                val latestBranchFailedLabel by rememberUpdatedState(branchFailedLabel)
                val latestBranchUnstableLabel by rememberUpdatedState(branchUnstableLabel)
                val launchBranch: (String, EditedUserMessagePayload?) -> Unit = remember(chatViewModel, scope, showNotice) {
                    { messageId, editedUser ->
                        scope.launch {
                            val result = try {
                                chatViewModel.branchFromMessage(messageId, editedUser)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                showNotice(InfinityNoticeSeverity.ERROR, latestBranchFailedLabel, null, null, null)
                                return@launch
                            }
                            when (result) {
                                is BranchSessionResult.Success ->
                                    latestOnNavigateToSession(result.sessionId)
                                is BranchSessionResult.Rejected -> {
                                    val message = if (
                                        result.reason == BranchSessionRejectReason.TargetNotStable
                                    ) latestBranchUnstableLabel else latestBranchFailedLabel
                                    showNotice(InfinityNoticeSeverity.ERROR, message, null, null, null)
                                }
                            }
                        }
                    }
                }
                val toolsEnabled = uiState.session?.options?.toolsEnabled != false
                var desktopDropPreview by remember(sessionId) { mutableStateOf<DesktopDropPreview?>(null) }
                val latestSelectedImages by rememberUpdatedState(selectedImageUriStrings)
                val latestWorkspaceDir by rememberUpdatedState(terminalWorkspaceDir)
                val latestToolsEnabled by rememberUpdatedState(toolsEnabled)

                val dropEnabled = activeOverlay == null && annotationTarget == null && !pickingWorkspace && !showSecretGitHubLogin
                val dropScope = key(sessionId, boundWorkspaceId, workspaceRefresh) { rememberCoroutineScope() }
                var activeEditDropReceiver by remember(sessionId) {
                    mutableStateOf<Triple<String, (List<String>, List<com.promenar.infinity.data.model.MessageDocumentAttachment>, List<String>, String?) -> Unit, (Boolean) -> Unit>?>(null)
                }
                val editAttachmentBridge = remember(
                    sessionId,
                    chatViewModel,
                    launchEditImagePicker,
                    launchEditDocumentPicker,
                    scope,
                ) {
                    UserMessageEditAttachmentBridge(
                        onPickImages = { onResult, onBusyChange ->
                            pendingEditAttachmentCallback = onResult to onBusyChange
                            launchEditImagePicker()
                        },
                        onPickDocuments = { onResult, onBusyChange ->
                            pendingEditAttachmentCallback = onResult to onBusyChange
                            launchEditDocumentPicker()
                        },
                        onPasteImages = { pasted, onResult, onBusyChange ->
                            if (pasted.isEmpty()) return@UserMessageEditAttachmentBridge
                            scope.launch {
                                onBusyChange(true)
                                try {
                                    val prepared = chatViewModel.prepareAttachmentsForMessageEdit(imageUris = pasted)
                                    onResult(prepared.imageDataUrls, prepared.documents, prepared.errorMessage)
                                } finally {
                                    onBusyChange(false)
                                }
                            }
                        },
                        onRegisterDropTarget = { messageId, onDropPrepared, onBusyChange ->
                            val entry = Triple(messageId, onDropPrepared, onBusyChange)
                            activeEditDropReceiver = entry
                            {
                                if (activeEditDropReceiver?.first == messageId) {
                                    activeEditDropReceiver = null
                                }
                            }
                        },
                    )
                }
                val receiveFilesForActiveEdit: (List<File>, File?) -> Boolean = { droppedFiles, workspace ->
                    val receiver = activeEditDropReceiver
                    if (receiver == null) {
                        false
                    } else {
                        val (_, onDropPrepared, onBusyChange) = receiver
                        dropScope.launch {
                            onBusyChange(true)
                            try {
                                val plan = withContext(Dispatchers.IO) {
                                    classifyDesktopChatDrop(
                                        files = droppedFiles,
                                        activeWorkspaceRoot = workspace,
                                        toolsEnabled = latestToolsEnabled,
                                    )
                                }
                                val prepared = chatViewModel.prepareAttachmentsForMessageEdit(
                                    imageUris = plan.imageFiles.map(::fileToPlatformChatUri),
                                    documentUris = plan.externalFiles.map(::fileToPlatformChatUri),
                                )
                                val pathsToPaste = buildList {
                                    addAll(plan.folderPathsToPaste)
                                    addAll(plan.workspaceFilePathsToPaste)
                                    addAll(plan.oversizedExternalPathsToPaste)
                                }
                                onDropPrepared(prepared.imageDataUrls, prepared.documents, pathsToPaste, prepared.errorMessage)
                                when {
                                    plan.oversizedExternalPathsToPaste.isNotEmpty() -> showNotice(
                                        InfinityNoticeSeverity.INFO,
                                        getString(Res.string.desktop_drop_notice_oversized_paths, plan.oversizedExternalPathsToPaste.size),
                                        null, null, null,
                                    )
                                    pathsToPaste.isNotEmpty() && plan.imageFiles.isEmpty() && plan.externalFiles.isEmpty() -> showNotice(
                                        InfinityNoticeSeverity.SUCCESS,
                                        getString(Res.string.desktop_drop_notice_paths_pasted, pathsToPaste.size),
                                        null, null, null,
                                    )
                                    plan.imageFiles.isEmpty() && plan.externalFiles.isEmpty() && pathsToPaste.isEmpty() -> showNotice(
                                        InfinityNoticeSeverity.WARNING,
                                        getString(Res.string.desktop_drop_notice_unsupported),
                                        null, null, null,
                                    )
                                }
                            } finally {
                                onBusyChange(false)
                            }
                        }
                        true
                    }
                }
                val receiveFiles: (List<File>, File?) -> Boolean = { droppedFiles, workspace ->
                    dropScope.launch {
                        val plan = withContext(Dispatchers.IO) {
                            classifyDesktopChatDrop(
                                files = droppedFiles,
                                activeWorkspaceRoot = workspace,
                                toolsEnabled = latestToolsEnabled,
                            )
                        }
                        if (plan.imageFiles.isNotEmpty()) {
                            val addedUris = plan.imageFiles.map { fileToPlatformChatUri(it).toString() }
                            selectedImageUriStrings = (latestSelectedImages + addedUris).distinct()
                        }
                        if (plan.externalFiles.isNotEmpty()) {
                            chatViewModel.importFullContextDocuments(plan.externalFiles.map(::fileToPlatformChatUri))
                        }
                        val pathsToPaste = buildList {
                            addAll(plan.folderPathsToPaste)
                            addAll(plan.workspaceFilePathsToPaste)
                            addAll(plan.oversizedExternalPathsToPaste)
                        }
                        if (pathsToPaste.isNotEmpty()) {
                            chatViewModel.updateInputText(appendDroppedPathsToDraft(chatViewModel.inputText.value, pathsToPaste))
                        }
                        when {
                            plan.oversizedExternalPathsToPaste.isNotEmpty() -> showNotice(
                                InfinityNoticeSeverity.INFO,
                                getString(Res.string.desktop_drop_notice_oversized_paths, plan.oversizedExternalPathsToPaste.size),
                                null, null, null,
                            )
                            pathsToPaste.isNotEmpty() && plan.imageFiles.isEmpty() && plan.externalFiles.isEmpty() -> showNotice(
                                InfinityNoticeSeverity.SUCCESS,
                                getString(Res.string.desktop_drop_notice_paths_pasted, pathsToPaste.size),
                                null, null, null,
                            )
                            plan.imageFiles.isEmpty() && plan.externalFiles.isEmpty() && pathsToPaste.isEmpty() -> showNotice(
                                InfinityNoticeSeverity.WARNING,
                                getString(Res.string.desktop_drop_notice_unsupported),
                                null, null, null,
                            )
                        }
                    }
                    true
                }
                val extras = LocalConversationExtras.current
                if (extras is TouchConversationTools && extras.sessionId == sessionId) {
                    extras.BindDraft(
                        draftImages = latestSelectedImages,
                        active = dropEnabled && uiState.session?.id == sessionId,
                        workspace = boundWorkspaceId, refresh = workspaceRefresh,
                        linux = runModeState?.currentMode == SessionRunMode.LINUX, tools = toolsEnabled,
                    ) { picked ->
                        if (picked.images.isNotEmpty()) {
                            selectedImageUriStrings = (latestSelectedImages + picked.images).distinct()
                        }
                        if (picked.documents.isNotEmpty()) chatViewModel.addDraftDocuments(picked.documents)
                        if (picked.imports.isNotEmpty()) {
                            chatViewModel.importFullContextDocuments(picked.imports.map(::parsePlatformChatUri))
                        }
                        if (picked.paths.isNotEmpty()) {
                            chatViewModel.updateInputText(appendDroppedPathsToDraft(chatViewModel.inputText.value, picked.paths))
                        }
                        if (!hostInspector) setChatPages(emptyList())
                    }
                } else extras?.BindDrop(dropEnabled, terminalWorkspaceDir, receiveFiles)
                RegisterDesktopDropTarget(
                    enabled = dropEnabled,
                    priority = 10,
                    onDragChanged = { desktopDropPreview = it },
                    onDrop = { droppedFiles ->
                        if (activeEditDropReceiver != null) {
                            receiveFilesForActiveEdit(droppedFiles, latestWorkspaceDir)
                        } else {
                            receiveFiles(droppedFiles, latestWorkspaceDir)
                        }
                    },
                )

                val previewPlan by produceState<com.promenar.infinity.desktop.dragdrop.DesktopChatDropPlan?>(
                    null, desktopDropPreview, terminalWorkspaceDir, toolsEnabled,
                ) {
                    val files = desktopDropPreview?.files
                    value = if (files.isNullOrEmpty()) null else withContext(Dispatchers.IO) {
                        classifyDesktopChatDrop(files, terminalWorkspaceDir, toolsEnabled)
                    }
                }
                val onlyWorkspaceRefs = previewPlan != null &&
                    previewPlan!!.workspaceFilePathsToPaste.isNotEmpty() &&
                    previewPlan!!.imageFiles.isEmpty() &&
                    previewPlan!!.externalFiles.isEmpty() &&
                    previewPlan!!.folderPathsToPaste.isEmpty() &&
                    previewPlan!!.oversizedExternalPathsToPaste.isEmpty()
                val isEditingHistoryMessage = activeEditDropReceiver != null
                val dropTitle = when {
                    isEditingHistoryMessage -> stringResource(Res.string.desktop_drop_chat_edit_title)
                    onlyWorkspaceRefs -> stringResource(Res.string.desktop_drop_chat_workspace_title)
                    !toolsEnabled -> stringResource(Res.string.desktop_drop_chat_pure_title)
                    else -> stringResource(Res.string.desktop_drop_chat_title)
                }
                val dropSubtitle = when {
                    isEditingHistoryMessage -> stringResource(Res.string.desktop_drop_chat_edit_hint)
                    onlyWorkspaceRefs -> stringResource(Res.string.desktop_drop_chat_workspace_hint)
                    !toolsEnabled -> stringResource(Res.string.desktop_drop_chat_pure_hint)
                    else -> stringResource(Res.string.desktop_drop_chat_hint)
                }
                val dropPills = buildList {
                    val plan = previewPlan
                    if (plan != null) {
                        if (plan.imageFiles.isNotEmpty()) {
                            add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_images, plan.imageFiles.size), accent = true))
                        }
                        if (plan.externalFiles.isNotEmpty()) {
                            add(DesktopDropOverlayPill(Icons.Rounded.Description, stringResource(Res.string.desktop_drop_pill_files, plan.externalFiles.size), accent = true))
                        }
                        if (plan.workspaceFilePathsToPaste.isNotEmpty()) {
                            add(DesktopDropOverlayPill(Icons.Rounded.Folder, stringResource(Res.string.desktop_drop_pill_workspace_refs, plan.workspaceFilePathsToPaste.size), accent = true))
                        }
                        if (plan.folderPathsToPaste.isNotEmpty()) {
                            add(DesktopDropOverlayPill(Icons.Rounded.Folder, stringResource(Res.string.desktop_drop_pill_folders, plan.folderPathsToPaste.size)))
                        }
                        if (plan.oversizedExternalPathsToPaste.isNotEmpty()) {
                            add(DesktopDropOverlayPill(Icons.Rounded.Description, stringResource(Res.string.desktop_drop_pill_external_paths, plan.oversizedExternalPathsToPaste.size)))
                        }
                    } else if (desktopDropPreview?.hasImageFlavor == true) {
                        add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_browser_image), accent = true))
                    }
                }

                // 稳定化传给 ChatScreenContent 的动作集引用，减少切会话初期多路状态陆续落定导致的整屏无谓重组。
                val latestRunModeState by rememberUpdatedState(runModeState)
                val latestWideWindow by rememberUpdatedState(wideWindow)
                val latestCopiedLabel by rememberUpdatedState(copiedLabel)
                val latestReadAloudController by rememberUpdatedState(readAloudController)
                val latestOnOpenTailscaleSettings by rememberUpdatedState(onOpenTailscaleSettings)
                val latestSlashCommands by rememberUpdatedState(slashCommands)
                val latestLaunchImagePicker by rememberUpdatedState(launchImagePicker)
                val latestLaunchDocumentPicker by rememberUpdatedState(launchDocumentPicker)
                val latestIsGenerating by rememberUpdatedState(uiState.isGenerating)
                val latestContinueTaskPrompt by rememberUpdatedState(continueTaskPrompt)
                val latestQueueEditBlockedLabel by rememberUpdatedState(queueEditBlockedLabel)
                val hasTailscaleSettings = onOpenTailscaleSettings != null
                val screenActions = remember(
                    sessionId,
                    host,
                    chatViewModel,
                    sendProductionReview,
                    sendProductionPrompt,
                    editAttachmentBridge,
                    imageAnnotationAvailable,
                    hasTailscaleSettings,
                    snackbarHostState,
                    popoverAnchors,
                    showNotice,
                    setChatPages,
                    openChatPage,
                    closeTopChatPage,
                    requestOverlay,
                    launchBranch,
                    openComposerImageEditor,
                ) {
                    ChatScreenActions(
                        onOpenStartupIssues = { showStartupIssues = true },
                        onOpenRunMode = { latestRunModeState?.onOpen?.invoke() },
                        onDismissRunModeMenu = { latestRunModeState?.onDismissMenu?.invoke() },
                        onSelectRunMode = { mode ->
                            latestRunModeState?.onSelectMode?.invoke(mode) { errorMessage ->
                                showNotice(InfinityNoticeSeverity.ERROR, errorMessage, null, null, null)
                            }
                        },
                        onNavigateBack = { latestOnNavigateBack() },
                        onResolveSubagentApproval = { id, approved -> host.subagentApprovalBroker.resolve(id, approved) },
                        onOpenWorkspace = { openChatPage(ChatPage.Explorer) },
                        onExecutionModeChange = { mode ->
                            chatViewModel.updateExecutionMode(
                                ExecutionModeCodec.serialize(ExecutionMode.valueOf(mode.name)),
                            )
                        },
                        onOpenWorkspaceStatus = {
                            workspaceSwitchFailed = false
                            pickingWorkspace = true
                        },
                        onOpenGit = { openChatPage(ChatPage.Git) },
                        onOpenBrowser = { openChatPage(ChatPage.Browser) },
                        onOpenProduction = { openChatPage(ChatPage.Production) },
                        onSetInspectorPages = setChatPages,
                        onInspectorBack = closeTopChatPage,
                        onLocateWorkspacePath = { path ->
                            revealArtifact = false
                            workspaceLocatePath = path
                            openChatPage(ChatPage.Explorer)
                        },
                        onSendProductionReview = sendProductionReview,
                        onSendProductionPrompt = sendProductionPrompt,
                        onOpenSettings = { requestOverlay(ChatOverlay.ModelSettings) },
                        onOpenModelPicker = {
                            val anchor = popoverAnchors.model
                            if (!anchor.consumeRecentDismiss()) {
                                requestOverlay(if (latestWideWindow && anchor.bounds != null) ChatOverlay.ModelQuickPick else ChatOverlay.ModelSettings)
                            }
                        },
                        onOpenPromptEditor = { requestOverlay(ChatOverlay.PromptEditor) },
                        onOpenClearDialog = { requestOverlay(ChatOverlay.ClearHistory) },
                        onOpenRenameDialog = { requestOverlay(ChatOverlay.RenameSession) },
                        onOpenExport = { requestOverlay(ChatOverlay.ExportSession) },
                        onOpenDeleteDialog = { requestOverlay(ChatOverlay.DeleteSession) },
                        onContentChange = chatViewModel::updateMessageContentOnly,
                        onCopy = { text ->
                            host.copyToClipboard(text)
                            showNotice(InfinityNoticeSeverity.SUCCESS, latestCopiedLabel, null, null, null)
                        },
                        onReadAloud = { messageId, text -> latestReadAloudController.toggle(messageId, text) },
                        onDeleteMessage = chatViewModel::deleteMessage,
                        onRegenerateMessage = { messageId ->
                            if (chatViewModel.countSubsequentUserTurns(messageId) > 0) {
                                requestOverlay(ChatOverlay.Truncate(messageId))
                            } else {
                                chatViewModel.regenerateMessage(messageId)
                            }
                        },
                        onRetryLastMessage = chatViewModel::retryLastMessage,
                        onOpenTailscaleSettings = if (hasTailscaleSettings) {
                            { latestOnOpenTailscaleSettings?.invoke() }
                        } else {
                            null
                        },
                        onOpenTurnMemory = { requestOverlay(ChatOverlay.TurnMemory(it)) },
                        onBranchMessage = { messageId -> launchBranch(messageId, null) },
                        onEditUserMessage = { messageId, payload ->
                            chatViewModel.editAndRegenerateMessage(
                                messageId = messageId,
                                newContent = payload.content,
                                userImages = payload.userImages,
                                userDocuments = payload.userDocuments,
                                quotes = payload.quotes,
                            )
                        },
                        onBranchWithEditMessage = { messageId, payload -> launchBranch(messageId, payload) },
                        editAttachmentBridge = editAttachmentBridge,
                        onApprove = { request -> chatViewModel.approveRequest(request) },
                        onApproveAll = chatViewModel::approveAllRequests,
                        onApproveTimed = chatViewModel::approveWithTimedGrant,
                        onRevokeTimedGrants = chatViewModel::revokeTimedGrants,
                        onDecline = chatViewModel::rejectRequest,
                        onRemovePostProcessTask = chatViewModel::removePostProcessTask,
                        onManualSummary = chatViewModel::compactNow,
                        onReasoningEffortChange = chatViewModel::updateReasoningEffort,
                        onDismissCompressionResult = chatViewModel::dismissCompressionResult,
                        onTextChange = chatViewModel::updateInputText,
                        onSend = { text, images ->
                            latestSlashCommands.submit(text) { chatViewModel.sendMessage(text, images) }
                        },
                        onStop = chatViewModel::stopGeneration,
                        onDismissGenerationError = chatViewModel::acknowledgeGenerationFailure,
                        onPickImages = { latestLaunchImagePicker() },
                        onPickDocuments = { latestLaunchDocumentPicker() },
                        onRemoveDocument = chatViewModel::removeDraftDocument,
                        onSaveDraftDocumentToWorkspace = { id -> chatViewModel.saveDraftDocumentToWorkspace(id) },
                        onQuote = chatViewModel::addQuote,
                        onQuoteAnnotationChange = chatViewModel::updateQuoteAnnotation,
                        onRemoveQuote = chatViewModel::removeQuote,
                        onEditImage = openComposerImageEditor.takeIf { imageAnnotationAvailable },
                        onSketch = if (imageAnnotationAvailable) {
                            {
                                annotationTarget = AnnotationTarget.Sketch()
                                annotationReplaceIndex = null
                            }
                        } else {
                            null
                        },
                        onRemoveImage = { index ->
                            selectedImageUriStrings = selectedImageUriStrings.toMutableList().apply {
                                if (index in indices) removeAt(index)
                            }
                        },
                        onSnackbarAction = {
                            snackbarAction?.invoke()
                            snackbarHostState.currentSnackbarData?.dismiss()
                        },
                        onContinueTask = {
                            if (!latestIsGenerating) {
                                chatViewModel.sendMessage(latestContinueTaskPrompt)
                            }
                        },
                        onCompleteTask = chatViewModel::completeActivePlan,
                        onLoadOlderHistory = chatViewModel::loadOlderHistory,
                        onEnsureMessageVisible = chatViewModel::ensureMessageVisible,
                        onClearCompletedTask = chatViewModel::clearCompletedPlan,
                        onEditState = chatViewModel::editStateField,
                        onRemoveState = chatViewModel::removeStateBoard,
                        onSteerQueued = chatViewModel::steerQueuedMessage,
                        onSendSteering = { text, images ->
                            latestSlashCommands.submit(text) { chatViewModel.sendMessageSteering(text, images) }
                        },
                        onStopAndSend = { text, images ->
                            latestSlashCommands.submit(text) { chatViewModel.stopAndSendNow(text, images) }
                        },
                        onAnswerQuestion = { question, answer -> chatViewModel.answerQuestion(question, answer) },
                        onSubmitSecretInput = chatViewModel::submitSecretInput,
                        onCancelSecretInput = chatViewModel::cancelSecretInput,
                        onGitHubBrowserLogin = { showSecretGitHubLogin = true },
                        secretOutputActions = { card ->
                            SecretOutputActions(
                                onReveal = { chatViewModel.revealSecret(card) },
                                onSaveAs = { destination, username, onResult -> chatViewModel.saveSecretAs(card, destination, username, onResult) },
                                onDestroy = { chatViewModel.destroySecret(card) },
                                loadSaveTargets = chatViewModel::secretSaveTargets,
                            )
                        },
                        onSaveComposerGitToken = chatViewModel::saveComposerGitToken,
                        loadSecretSaveTargets = chatViewModel::secretSaveTargets,
                        onEditQueued = { id ->
                            if (!chatViewModel.editQueuedMessage(id)) {
                                showNotice(InfinityNoticeSeverity.INFO, latestQueueEditBlockedLabel, null, null, null)
                            }
                        },
                        onMoveQueuedToFront = chatViewModel::moveQueuedMessageToFront,
                        onRemoveQueued = chatViewModel::removeQueuedMessage,
                        onResumeQueue = chatViewModel::resumeComposerQueue,
                        onLockTouch = { touchLocked = true },
                        onUnlockTouch = { touchLocked = false },
                        onSlashCommandPicked = { latestSlashCommands.onPick(it) },
                        onSlashPaletteShown = { latestSlashCommands.onPaletteShown() },
                        onPasteImages = { pasted ->
                            if (pasted.isNotEmpty()) {
                                selectedImageUriStrings = (selectedImageUriStrings + pasted.map(PlatformChatUri::toString)).distinct()
                            }
                        },
                    )
                }

                Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalWorkbenchFiles provides workbench) {
                ChatScreenContent(
                    state = ChatScreenState(
                        sessionId = sessionId,
                        uiState = uiState,
                        inputText = inputText,
                        pendingQuestion = pendingQuestion,
                        pendingSecretInput = pendingSecretInput,
                        secretInputSubmission = secretInputSubmission,
                        interactiveSubmission = interactiveSubmission,
                        secretInputReceipts = secretInputReceipts,
                        secretOutputCards = secretOutputCards,
                        tokenState = tokenState,
                        ragPhases = ragPhases,
                        compressionState = compressionState,
                        postProcessTasks = postProcessTasks,
                        generationRetry = generationRetry,
                        generationPhase = generationPhase,
                        tailnetWait = tailnetWait,
                        selectedImageUris = selectedImageUris,
                        selectedImageAnnotationKinds = selectedImageAnnotationKinds,
                        draftDocuments = draftDocuments,
                        draftDocumentBudget = draftDocumentBudget,
                        draftQuotes = draftQuotes,
                        isImportingDocument = isImportingDocument,
                        modelDisplayNames = modelDisplayNames,
                        reasoningControl = reasoningControl,
                        providerDisplayNames = providerDisplayNames,
                        taskPanel = taskPanel,
                        generationStartedAt = generationProgress?.startedAt,
                        collapseFinishedTurns = themePreferences.collapseFinishedTurns,
                        turnTopAnchorEnabled = themePreferences.turnTopAnchorEnabled,
                        streamScrollMode = themePreferences.resolveStreamScrollMode(toolsEnabled),
                        turnAnchorExternalRequest = externalTurnAnchorRequest,
                        turnGraphStates = turnGraphStates,
                        composerQueue = composerQueue,
                        touchLocked = touchLocked,
                        touchLockUnlock = themePreferences.touchLockUnlock,
                        slashCommands = slashCommands.commands,
                        stateBoard = stateBoard,
                        production = productionEntry,
                        productionSource = chatViewModel.productionSource,
                        subagentApprovals = sessionSubagentApprovals,
                        gitSummary = gitSummary,
                        gitEntry = gitEntry,
                        startupWritePaused = startupWritePaused,
                        runMode = runModeState?.badge,
                        runModeMenuExpanded = runModeState?.menuExpanded == true,
                        runModeLinuxSupported = runModeState?.linuxSupported == true,
                        workspace = workspaceStatus,
                        executionMode = resolvedExecutionMode,
                        timedGrants = timedGrants,
                        inspectorPages = effectiveChatPages,
                        initialLastInspectorRoot = persistedLastInspectorRoot,
                        browser = browserState,
                        backgroundJobsRequest = backgroundJobsRequest,
                        portraitDrawerSuspended = hasGenerationInteraction,
                        readAloudState = readAloudController.uiState,
                        terminalWorkspaceDir = terminalWorkspaceDir,
                        terminalWorkspaceLabel = terminalWorkspaceLabel,
                    ),
                    actions = screenActions,
                    streamingOverlayFlow = chatViewModel.streamingOverlay,
                    snackbarHostState = snackbarHostState,
                    snackbarData = snackbarData,
                    inspectorPageSlot = inspectorPageSlot,
                )
                }
                DesktopDropOverlay(
                    visible = desktopDropPreview != null,
                    icon = if (onlyWorkspaceRefs) Icons.Rounded.Folder else Icons.Rounded.UploadFile,
                    title = dropTitle,
                    subtitle = dropSubtitle,
                    pills = dropPills,
                )
                }
            }
        }
    }

    ChatRouteOverlays(
        sessionId = sessionId,
        host = host,
        chatViewModel = chatViewModel,
        uiState = uiState,
        activeOverlay = activeOverlay,
        onOverlayTokenChange = { activeOverlayToken = it },
        annotationTarget = annotationTarget,
        annotationReplaceIndex = annotationReplaceIndex,
        onAnnotationExported = { uri, replace ->
            selectedImageUriStrings = selectedImageUriStrings.toMutableList().apply {
                if (replace != null && replace in indices) set(replace, uri) else add(uri)
            }
            annotationTarget = null
            annotationReplaceIndex = null
        },
        onDismissAnnotation = {
            annotationTarget = null
            annotationReplaceIndex = null
        },
        notificationPermission = notificationPermission,
        permissionDialogVisible = permissionDialogVisible,
        onMarkLocallyDeletingSession = { locallyDeletingSession = true },
        onNavigateBack = onNavigateBack,
        onNavigateToSession = onNavigateToSession,
        sessionExportViewModel = sessionExportViewModel,
        showCommandFeedback = showCommandFeedback,
        turnGraphStates = turnGraphStates,
        onOpenKnowledgeGraph = onOpenKnowledgeGraph,
        popoverAnchors = popoverAnchors,
        onRequestTurnAnchor = { targetUserKey ->
            externalTurnAnchorRequest = ChatTurnAnchorRequest(
                nonce = (externalTurnAnchorRequest?.nonce ?: 0) + 1,
                userGroupKey = targetUserKey,
            )
        },
        showStartupIssues = showStartupIssues,
        onDismissStartupIssues = { showStartupIssues = false },
        runModeState = runModeState,
        showNotice = showNotice,
        pickingWorkspace = pickingWorkspace,
        onDismissPickingWorkspace = { pickingWorkspace = false },
        workspaceBusy = workspaceBusy,
        workspaceSwitchFailed = workspaceSwitchFailed,
        onClearWorkspaceSwitchFailed = { workspaceSwitchFailed = false },
        onWorkspaceSwitched = onWorkspaceSwitched,
        showAgentReach = showAgentReach,
        onOpenAgentReach = {
            pickingWorkspace = false
            showAgentReach = true
        },
        onDismissAgentReach = { showAgentReach = false },
        boundWorkspaceId = boundWorkspaceId,
        workspaceRefresh = workspaceRefresh,
        wideWindow = wideWindow,
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        showSecretGitHubLogin = showSecretGitHubLogin,
        onDismissSecretGitHubLogin = { showSecretGitHubLogin = false },
    )
}

@Composable
private fun ChatRouteNoticeAndUndoEffects(
    sessionId: String,
    chatViewModel: ChatViewModel,
    host: ChatRouteHost,
    uiState: ChatUiState,
    compressionState: ChatViewModel.CompressionState,
    touchLocked: Boolean,
    permissionDialogVisible: Boolean,
    globalNotice: InfinityNoticeController?,
    snackbarHostState: SnackbarHostState,
    onLegacySnackbar: (InfinitySnackbarData, (() -> Unit)?) -> Unit,
    showNotice: (InfinityNoticeSeverity, String, String?, (() -> Unit)?, Long?) -> Unit,
    onOpenDefaultModels: () -> Unit,
) {
    val haptics by rememberUpdatedState(LocalInfinityHaptics.current)
    val streamHapticLifecycle = LocalLifecycleOwner.current.lifecycle
    val streamingHaptics = remember(chatViewModel) { ChatStreamingHapticTracker() }
    val latestSessionId by rememberUpdatedState(uiState.session?.id)
    val latestStatus by rememberUpdatedState(uiState.status)
    val latestApprovalPending by rememberUpdatedState(uiState.approvalRequest != null)
    val latestTouchLocked by rememberUpdatedState(touchLocked)
    LaunchedEffect(streamingHaptics, chatViewModel) {
        kotlinx.coroutines.flow.combine(
            chatViewModel.streamingOverlay,
            androidx.compose.runtime.snapshotFlow {
                Triple(latestSessionId, latestStatus, latestApprovalPending to latestTouchLocked)
            },
        ) { overlay, meta -> overlay to meta }.collect { (overlay, meta) ->
            val (sessionId, status, flags) = meta
            val (approvalPending, locked) = flags
            val foreground = streamHapticLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            val pulse = streamingHaptics.onStreamSnapshot(
                sessionId = sessionId,
                messageId = overlay.messageId,
                status = status,
                content = overlay.content,
                isForeground = foreground,
                touchLocked = locked,
                nowMs = System.currentTimeMillis(),
                approvalPending = approvalPending,
            )
            if (pulse != null) {
                haptics.performStreamTick(accent = pulse == StreamHapticPulse.ACCENT)
            }
        }
    }

    val generationNotice = uiState.generationNotice
    val generationTemplate = generationNotice?.let(GenerationFailureNotice::resourceTemplate)
    val generationBaseMessage = if (generationTemplate != null) {
        if (generationTemplate.args.isEmpty()) {
            stringResource(generationTemplate.resource)
        } else {
            stringResource(generationTemplate.resource, *generationTemplate.args.toTypedArray())
        }
    } else {
        null
    }
    val generationDetail = generationNotice?.detail
    val generationErrorMessage = if (generationBaseMessage != null && generationDetail != null) {
        generationBaseMessage + "\n" + stringResource(Res.string.generation_failure_provider_detail, generationDetail)
    } else {
        generationBaseMessage
    }
    LaunchedEffect(
        uiState.generationNotice,
        generationErrorMessage,
        uiState.error,
        permissionDialogVisible,
    ) {
        if (permissionDialogVisible) {
            globalNotice?.dismiss()
            snackbarHostState.currentSnackbarData?.dismiss()
            return@LaunchedEffect
        }
        val message = when {
            uiState.error != null -> uiState.error
            shouldShowGenerationFailureSnackbar(uiState) -> generationErrorMessage
            else -> null
        } ?: return@LaunchedEffect
        showNotice(InfinityNoticeSeverity.ERROR, message, null, null, null)
        chatViewModel.clearError()
    }
    LaunchedEffect(
        uiState.backgroundWarning,
        uiState.generationNotice,
        uiState.error,
        permissionDialogVisible,
    ) {
        if (
            permissionDialogVisible ||
            uiState.generationNotice != null ||
            uiState.error != null
        ) return@LaunchedEffect
        val warning = uiState.backgroundWarning ?: return@LaunchedEffect
        showNotice(InfinityNoticeSeverity.INFO, warning.message, null, null, 4_500L)
        chatViewModel.clearBackgroundWarning(warning.taskId)
    }

    // 未选择嵌入模型时检索静默跳过；首次遇到时给一次指向“默认模型”的引导，之后不再提醒。
    val embeddingSetupHintPending by host.embeddingSetupHint.pending.collectAsStateWithLifecycle()
    val embeddingSetupMessage = stringResource(Res.string.chat_embedding_setup_hint)
    val embeddingSetupAction = stringResource(Res.string.chat_embedding_setup_action)
    LaunchedEffect(
        embeddingSetupHintPending,
        uiState.generationNotice,
        uiState.error,
        permissionDialogVisible,
    ) {
        if (
            !embeddingSetupHintPending ||
            permissionDialogVisible ||
            uiState.generationNotice != null ||
            uiState.error != null
        ) return@LaunchedEffect
        host.embeddingSetupHint.markShown()
        showNotice(InfinityNoticeSeverity.INFO, embeddingSetupMessage, embeddingSetupAction, onOpenDefaultModels, 5_500L)
    }

    // 保密输入提交 / 取消 / 过期瞬间通过顶部悬浮胶囊短暂确认，不再在消息列表底部残留孤儿回执卡。
    LaunchedEffect(chatViewModel, sessionId, globalNotice) {
        val noticeHost = globalNotice ?: return@LaunchedEffect
        chatViewModel.secretInputNoticeEvents.collect { receipt ->
            if (receipt.sessionId != sessionId) return@collect
            when (receipt.status) {
                SecretInputReceipt.Status.SAVED -> noticeHost.show(
                    severity = InfinityNoticeSeverity.SUCCESS,
                    message = getString(Res.string.secret_input_saved, receipt.destinationLabel),
                    subtitle = if (receipt.username != null) {
                        getString(Res.string.secret_input_saved_username, receipt.username)
                    } else {
                        getString(Res.string.secret_input_saved_plain)
                    },
                    source = InfinityNoticeSource.SECRET,
                )
                SecretInputReceipt.Status.CANCELLED -> noticeHost.show(
                    severity = InfinityNoticeSeverity.INFO,
                    message = getString(Res.string.secret_input_cancelled),
                    source = InfinityNoticeSource.SECRET,
                )
                SecretInputReceipt.Status.EXPIRED -> noticeHost.show(
                    severity = InfinityNoticeSeverity.WARNING,
                    message = getString(Res.string.secret_input_expired),
                    source = InfinityNoticeSource.SECRET,
                )
            }
        }
    }

    // 异步交互（提问 / 分支方案）落盘后即刻收起底部过渡条，改由顶部悬浮胶囊短暂确认。
    LaunchedEffect(chatViewModel, sessionId, globalNotice) {
        val noticeHost = globalNotice ?: return@LaunchedEffect
        chatViewModel.asyncInteractiveNotices.collect { notice ->
            if (notice.sessionId != sessionId) return@collect
            val titleRes = when (notice.kind) {
                InteractiveSubmissionKind.ASK_USER -> Res.string.interactive_submitting_ask_queued
                InteractiveSubmissionKind.SECRET_INPUT -> Res.string.interactive_submitting_secret_queued
                InteractiveSubmissionKind.BRANCH_PLAN -> Res.string.interactive_submitting_branch_queued
            }
            noticeHost.show(
                severity = InfinityNoticeSeverity.SUCCESS,
                message = getString(titleRes),
                subtitle = notice.summary.takeIf { it.isNotBlank() },
                source = if (notice.kind == InteractiveSubmissionKind.SECRET_INPUT) InfinityNoticeSource.SECRET else InfinityNoticeSource.CHAT,
            )
        }
    }

    // 上下文压缩终态（无可压缩 / 失败带重试 / 无时间线锚点完成）收口至顶部悬浮胶囊，与剧场页对齐，消除列表底部滞留卡。
    LaunchedEffect(compressionState, globalNotice) {
        val noticeHost = globalNotice ?: return@LaunchedEffect
        if (compressionState.isCompressing) return@LaunchedEffect
        val compressionEvent = "compression:$sessionId"
        if (compressionState.result != null && compressionState.failureReason == null) {
            noticeHost.history.recover(InfinityNoticeSource.CHAT, compressionEvent)
        }
        when {
            compressionState.isNoOp && compressionState.detail.isNotBlank() -> {
                noticeHost.show(
                    severity = InfinityNoticeSeverity.INFO,
                    message = compressionState.detail,
                    source = InfinityNoticeSource.CHAT,
                )
                chatViewModel.dismissCompressionResult()
            }
            compressionState.failureReason != null || (compressionState.result == null && compressionState.detail.isNotBlank()) -> {
                val retryAction = if (compressionState.failureReason != ContextCompactionFailureReason.GENERATION_ACTIVE) {
                    InfinityNoticeAction(
                        label = getString(Res.string.chat_context_compaction_retry),
                        onClick = chatViewModel::compactNow,
                    )
                } else null
                noticeHost.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = getString(Res.string.chat_context_compaction_failed_title),
                    subtitle = compressionState.detail.takeIf { it.isNotBlank() },
                    action = retryAction,
                    source = InfinityNoticeSource.CHAT,
                    eventId = compressionEvent,
                )
                chatViewModel.dismissCompressionResult()
            }
            compressionState.result != null && compressionState.anchoredNoticeId == null -> {
                noticeHost.show(
                    severity = InfinityNoticeSeverity.SUCCESS,
                    message = getString(Res.string.chat_context_compacted_title),
                    subtitle = compressionState.result,
                    source = InfinityNoticeSource.CHAT,
                )
                chatViewModel.dismissCompressionResult()
            }
        }
    }

    val deletionUndo by chatViewModel.deletionUndo.collectAsStateWithLifecycle()
    val taskCompletionUndo by chatViewModel.taskCompletionUndo.collectAsStateWithLifecycle()
    val undoLabel = stringResource(Res.string.chat_btn_undo)
    val currentDeletionUndo = deletionUndo
    val deletedLabel = if (currentDeletionUndo != null) {
        pluralStringResource(
            if (currentDeletionUndo.withMemory) Res.plurals.chat_undo_delete_with_memory else Res.plurals.chat_undo_delete_count,
            currentDeletionUndo.count,
            currentDeletionUndo.count,
        )
    } else {
        ""
    }
    LaunchedEffect(deletionUndo) {
        val undo = deletionUndo ?: return@LaunchedEffect
        if (globalNotice != null) {
            globalNotice.show(
                severity = InfinityNoticeSeverity.INFO,
                message = deletedLabel,
                action = InfinityNoticeAction(undoLabel, chatViewModel::undoLastDeletion),
                durationMillis = 6_000L,
                source = InfinityNoticeSource.CHAT,
            )
            delay(6_200L)
            chatViewModel.dismissDeletionUndo(undo.token)
        } else {
            onLegacySnackbar(InfinitySnackbarData(deletedLabel, SnackbarType.INFO, undoLabel), chatViewModel::undoLastDeletion)
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = deletedLabel,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.Dismissed) chatViewModel.dismissDeletionUndo(undo.token)
        }
    }
    val taskCompletedLabel = stringResource(Res.string.chat_task_marked_completed)
    LaunchedEffect(taskCompletionUndo) {
        val undo = taskCompletionUndo ?: return@LaunchedEffect
        if (globalNotice != null) {
            globalNotice.show(
                severity = InfinityNoticeSeverity.INFO,
                message = taskCompletedLabel,
                action = InfinityNoticeAction(undoLabel, chatViewModel::undoTaskCompletion),
                durationMillis = 6_000L,
                source = InfinityNoticeSource.CHAT,
            )
            delay(6_200L)
            chatViewModel.dismissTaskCompletionUndo(undo.token)
        } else {
            onLegacySnackbar(InfinitySnackbarData(taskCompletedLabel, SnackbarType.INFO, undoLabel), chatViewModel::undoTaskCompletion)
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = taskCompletedLabel,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.Dismissed) chatViewModel.dismissTaskCompletionUndo(undo.token)
        }
    }
}

@Composable
private fun ChatRouteOverlays(
    sessionId: String,
    host: ChatRouteHost,
    chatViewModel: ChatViewModel,
    uiState: ChatUiState,
    activeOverlay: ChatOverlay?,
    onOverlayTokenChange: (String?) -> Unit,
    annotationTarget: AnnotationTarget?,
    annotationReplaceIndex: Int?,
    onAnnotationExported: (uri: String, replaceIndex: Int?) -> Unit,
    onDismissAnnotation: () -> Unit,
    notificationPermission: ChatNotificationPermissionController?,
    permissionDialogVisible: Boolean,
    onMarkLocallyDeletingSession: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSession: (String) -> Unit,
    sessionExportViewModel: SessionExportViewModel,
    showCommandFeedback: (String, SnackbarType) -> Unit,
    turnGraphStates: Map<String, com.promenar.infinity.data.rag.TurnGraphState>,
    onOpenKnowledgeGraph: ((String) -> Unit)?,
    popoverAnchors: ChatPopoverAnchors,
    onRequestTurnAnchor: (userGroupKey: String?) -> Unit,
    showStartupIssues: Boolean,
    onDismissStartupIssues: () -> Unit,
    runModeState: ChatRunModeState?,
    showNotice: (InfinityNoticeSeverity, String, String?, (() -> Unit)?, Long?) -> Unit,
    pickingWorkspace: Boolean,
    onDismissPickingWorkspace: () -> Unit,
    workspaceBusy: Boolean,
    workspaceSwitchFailed: Boolean,
    onClearWorkspaceSwitchFailed: () -> Unit,
    onWorkspaceSwitched: (WorkspaceSwitchResult) -> Unit,
    showAgentReach: Boolean,
    onOpenAgentReach: () -> Unit,
    onDismissAgentReach: () -> Unit,
    boundWorkspaceId: String?,
    workspaceRefresh: Int,
    wideWindow: Boolean,
    onOpenTailscaleSettings: (() -> Unit)?,
    showSecretGitHubLogin: Boolean,
    onDismissSecretGitHubLogin: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (annotationTarget != null) {
        ImageAnnotationEditor(
            target = annotationTarget,
            readWorkspaceImage = chatViewModel::readAnnotationSourceImage,
            onExport = { export ->
                val uri = chatViewModel.saveImageAnnotation(export).toString()
                onAnnotationExported(uri, annotationReplaceIndex)
            },
            onDismiss = onDismissAnnotation,
        )
    }

    if (notificationPermission != null) {
        notificationPermission.dialog(permissionDialogVisible)
    }

    if (activeOverlay == ChatOverlay.ClearHistory) {
        InfinityConfirmDialog(
            onDismissRequest = { onOverlayTokenChange(null) },
            title = stringResource(Res.string.chat_dialog_clear_history_title),
            message = stringResource(Res.string.chat_dialog_clear_history_msg),
            confirmText = stringResource(Res.string.common_btn_confirm),
            onConfirm = { chatViewModel.clearHistory(); onOverlayTokenChange(null) },
            onCancel = { onOverlayTokenChange(null) },
        )
    }
    if (activeOverlay == ChatOverlay.DeleteSession) {
        DeleteSessionDialog(
            sessionId = sessionId,
            loadSummary = host.loadDeleteSessionSummary,
            onConfirm = { retentionMode, removeWorktree ->
                onMarkLocallyDeletingSession()
                onOverlayTokenChange(null)
                ChatSessionDockCache.shared.remove(sessionId)
                val remover = host.removeBranchWorktree
                if (host.coordinatedWorktreeDeletion) {
                    chatViewModel.deleteSession(onNavigateBack, retentionMode = retentionMode, removeWorktree = removeWorktree)
                } else if (removeWorktree && remover != null) {
                    scope.launch {
                        withContext(NonCancellable) {
                            remover(sessionId)
                        }
                        chatViewModel.deleteSession(onNavigateBack, retentionMode = retentionMode)
                    }
                } else {
                    chatViewModel.deleteSession(onNavigateBack, retentionMode = retentionMode)
                }
            },
            onCancel = { onOverlayTokenChange(null) },
            loadWorktreeBranch = host.loadDeleteWorktreeBranch,
        )
    }
    // 导出面板始终在场：面板关闭时也负责 /export <格式> 的保存与分享流程；条数取完整会话而非当前展示窗口。
    val exportSourceMessages = uiState.session?.messages?.takeIf { it.isNotEmpty() } ?: uiState.messages
    val exportableMessageCount = remember(exportSourceMessages) {
        exportSourceMessages.count {
            it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT
        }
    }
    SessionExportHost(
        viewModel = sessionExportViewModel,
        show = activeOverlay == ChatOverlay.ExportSession,
        sessionTitle = uiState.session?.title ?: stringResource(Res.string.chat_title_new),
        messageCount = exportableMessageCount,
        onDismiss = { if (activeOverlay == ChatOverlay.ExportSession) onOverlayTokenChange(null) },
        showFeedback = showCommandFeedback,
    )
    if (activeOverlay == ChatOverlay.RenameSession) {
        RenameDialog(
            currentName = uiState.session?.title ?: stringResource(Res.string.chat_title_new),
            onDismiss = { onOverlayTokenChange(null) },
            onConfirm = { chatViewModel.renameSession(it); onOverlayTokenChange(null) },
        )
    }
    val turnMemoryOverlay = activeOverlay as? ChatOverlay.TurnMemory
    if (turnMemoryOverlay != null) {
        // 状态随消息实时更新；消息被删除或状态被清空时关闭面板。进程重建后会话尚未载入时保持打开。
        val session = uiState.session
        val message = session?.messages?.firstOrNull { it.id == turnMemoryOverlay.messageId }
        val state = message?.turnMemory
        val graph = message?.let { turnGraphStates[it.id] }
        if (state == null && graph == null) {
            if (session != null) LaunchedEffect(turnMemoryOverlay) { onOverlayTokenChange(null) }
        } else {
            TurnMemorySheet(
                state = state,
                loadDetails = { chatViewModel.loadTurnMemory(turnMemoryOverlay.messageId) },
                onRemove = { chatViewModel.removeTurnMemory(turnMemoryOverlay.messageId) },
                onRewrite = { chatViewModel.rewriteTurnMemory(turnMemoryOverlay.messageId) },
                onDismiss = { onOverlayTokenChange(null) },
                graph = graph,
                loadGraph = { chatViewModel.loadTurnGraph(turnMemoryOverlay.messageId) },
                onRetryGraph = { chatViewModel.retryTurnGraph(turnMemoryOverlay.messageId) },
                onOpenGraph = onOpenKnowledgeGraph?.let { open ->
                    { query: String -> onOverlayTokenChange(null); open(query) }
                },
                popover = InfinityPopoverSpec(popoverAnchors.turnMemory, InfinityPopoverSide.Above, InfinityPopoverAlign.Auto, TurnMemoryPopoverWidth),
            )
        }
    }
    val truncateOverlay = activeOverlay as? ChatOverlay.Truncate
    if (truncateOverlay != null) {
        InfinityConfirmDialog(
            onDismissRequest = { onOverlayTokenChange(null) },
            title = stringResource(Res.string.chat_confirm_truncate_title),
            message = stringResource(Res.string.chat_confirm_truncate_message),
            confirmText = stringResource(Res.string.common_btn_confirm),
            onConfirm = {
                val targetIdx = uiState.messages.indexOfFirst { it.id == truncateOverlay.messageId }
                val targetUserKey = if (targetIdx >= 0) {
                    uiState.messages.take(targetIdx + 1).lastOrNull { it.role == MessageRole.USER }?.id
                } else {
                    null
                }
                onRequestTurnAnchor(targetUserKey)
                chatViewModel.regenerateMessage(truncateOverlay.messageId)
                onOverlayTokenChange(null)
            },
            onCancel = { onOverlayTokenChange(null) },
            isDestructive = true,
        )
    }
    val startupSlot = host.startupIssuesSheetSlot
    if (showStartupIssues && startupSlot != null) {
        startupSlot(
            onDismissStartupIssues,
            { uiState.session?.agentId },
            onNavigateToSession,
        )
    }
    if (runModeState != null) {
        runModeState.overlays(uiState.session?.workspaceId, popoverAnchors) { errorMessage ->
            showNotice(InfinityNoticeSeverity.ERROR, errorMessage, null, null, null)
        }
    }
    // 顶栏状态行的工作区打开选择器；选择器顶部“可达范围”入口在同一弹层内切页展示，严禁双 Large Sheet 堆叠。
    // 生成进行中或有待审批时选择器照常打开，说明原因并只保留当前工作区可点。切换失败时选择器保持打开并提示。
    val closePickerAfter: (WorkspaceSwitchResult) -> Unit = { result ->
        onWorkspaceSwitched(result)
        if (result is WorkspaceSwitchResult.Switched ||
            result is WorkspaceSwitchResult.Unchanged
        ) onDismissPickingWorkspace()
    }
    WorkspacePickerSheet(
        show = pickingWorkspace,
        onDismiss = onDismissPickingWorkspace,
        currentWorkspaceId = uiState.session?.workspaceId,
        runMode = runModeState?.currentMode,
        onPicked = { picked ->
            onClearWorkspaceSwitchFailed()
            if (picked.id == uiState.session?.workspaceId) onDismissPickingWorkspace()
            else chatViewModel.switchSessionWorkspace(picked.id, closePickerAfter)
        },
        onPickPrivate = {
            onClearWorkspaceSwitchFailed()
            if (uiState.session?.workspaceId == null) onDismissPickingWorkspace()
            else chatViewModel.switchSessionWorkspace(null, closePickerAfter)
        },
        switchStatus = WorkspaceSwitchStatus(
            executionMode = ExecutionModeCodec.parseOrWorkspace(uiState.session?.executionMode),
            busy = workspaceBusy,
            failed = workspaceSwitchFailed,
            onOpenReach = onOpenAgentReach,
            // 与输入区停止按钮同一入口；只在本会话确有生成进行时提供，待审批造成的停用不显示。
            onStopGeneration = if (uiState.isGenerating) chatViewModel::stopGeneration else null,
        ),
        reachPageContent = {
            AgentReachSheetBody(
                sessionId = sessionId,
                executionMode = uiState.session?.executionMode,
                onNavigateAway = onDismissPickingWorkspace,
                onOpenTailscaleSettings = onOpenTailscaleSettings,
                workspaceKey = boundWorkspaceId to workspaceRefresh,
            )
        },
    )
    if (showAgentReach && !pickingWorkspace) {
        AgentReachSheet(
            sessionId = sessionId,
            executionMode = uiState.session?.executionMode,
            onDismiss = onDismissAgentReach,
            onOpenTailscaleSettings = onOpenTailscaleSettings,
            workspaceKey = boundWorkspaceId to workspaceRefresh,
        )
    }
    // 模型速选只在宽窗口且量到模型按钮时贴着按钮弹出；否则（例如折叠后变窄）落到会话设置的“模型”页。
    val quickPickPopover = activeOverlay == ChatOverlay.ModelQuickPick && wideWindow && popoverAnchors.model.bounds != null
    if (quickPickPopover) {
        ModelQuickPickPopover(
            anchor = popoverAnchors.model,
            chatViewModel = chatViewModel,
            onDismiss = { onOverlayTokenChange(null) },
            onMoreSettings = { onOverlayTokenChange(saveChatOverlay(ChatOverlay.SessionParams)) },
            onOpenTailscaleSettings = onOpenTailscaleSettings,
        )
    }
    SessionSettingsSheet(
        show = activeOverlay == ChatOverlay.ModelSettings || activeOverlay == ChatOverlay.SessionTools ||
            activeOverlay == ChatOverlay.SessionParams || (activeOverlay == ChatOverlay.ModelQuickPick && !quickPickPopover),
        onDismiss = { onOverlayTokenChange(null) },
        chatViewModel = chatViewModel,
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        initialPage = when (activeOverlay) {
            ChatOverlay.SessionTools -> 2
            ChatOverlay.SessionParams -> 1
            else -> 0
        },
    )
    if (showSecretGitHubLogin) {
        SecretGitHubLoginHost(
            onLoggedIn = chatViewModel::completeSecretInputWithGitHubLogin,
            onClose = onDismissSecretGitHubLogin,
        )
    }
    UnifiedPromptEditor(
        show = activeOverlay == ChatOverlay.PromptEditor,
        onDismiss = { onOverlayTokenChange(null) },
        onSave = chatViewModel::saveCustomPrompt,
        initialText = uiState.session?.customPrompt.orEmpty(),
        title = stringResource(Res.string.chat_session_prompt_title),
        placeholder = stringResource(Res.string.chat_session_prompt_placeholder),
        mode = EditorMode.DIALOG,
    )
}

private val TurnMemoryPopoverWidth = 340.dp

/** 会话顶栏的 Git 状态最长复用时间：仓库元数据变化与工具写入另行失效。 */
private const val GIT_HEADER_MAX_AGE_MILLIS = 5 * 60_000L

internal data class ChatSessionDockSnapshot(
    val activeTaskTree: List<TaskStep> = emptyList(),
    val activeTaskGoal: String? = null,
    val stateBoard: StateBoardSnapshot? = null,
)

/**
 * 进程级会话运行坞首帧快照缓存（LRU 上限 32 个会话）。
 * 热态切回已访问过的会话时，首帧直接供给最近一次的计划树、计划目标与状态面板，
 * 避免 Room 异步回源窗口导致的运行坞迟到与消息列表高度跳变。
 */
internal class ChatSessionDockCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val entries = object : LinkedHashMap<String, ChatSessionDockSnapshot>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ChatSessionDockSnapshot>?,
        ): Boolean = size > maxEntries
    }

    fun get(sessionId: String): ChatSessionDockSnapshot? = synchronized(lock) { entries[sessionId] }

    fun put(sessionId: String, snapshot: ChatSessionDockSnapshot) = synchronized(lock) {
        entries[sessionId] = snapshot
    }

    fun putTaskTree(sessionId: String, tree: List<TaskStep>) = synchronized(lock) {
        val current = entries[sessionId] ?: ChatSessionDockSnapshot()
        entries[sessionId] = current.copy(activeTaskTree = tree)
    }

    fun putTaskGoal(sessionId: String, goal: String?) = synchronized(lock) {
        val current = entries[sessionId] ?: ChatSessionDockSnapshot()
        entries[sessionId] = current.copy(activeTaskGoal = goal)
    }

    fun putStateBoard(sessionId: String, board: StateBoardSnapshot?) = synchronized(lock) {
        val current = entries[sessionId] ?: ChatSessionDockSnapshot()
        entries[sessionId] = current.copy(stateBoard = board)
    }

    fun remove(sessionId: String) = synchronized(lock) { entries.remove(sessionId) }

    fun clear() = synchronized(lock) { entries.clear() }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 32
        val shared = ChatSessionDockCache()
    }
}

/**
 * 按 `(messageId, executionSteps.size)` 增量缓存单条消息的工作区改动扫描结果。
 * 已有缓存的消息直接 O(1) 复用，未缓存的消息在后台线程解析后写入缓存，彻底消除长会话进页时的主线程 JSON/正则扫描。
 */
internal class IncrementalWorkspaceChangesIndex(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val parser: (String, List<ExecutionStep>) -> List<WorkspaceChangedFile> = ::workspaceChangedFiles,
) {
    private data class CacheKey(val messageId: String, val stepCount: Int)

    private val lock = Any()
    private val entries = object : LinkedHashMap<CacheKey, List<WorkspaceChangedFile>>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<CacheKey, List<WorkspaceChangedFile>>?,
        ): Boolean = size > maxEntries
    }

    /** 所有含步骤消息均命中缓存时直接同步返回汇总列表；存在未命中消息时返回 null，交由后台线程增量补算。 */
    fun getIfAllCached(
        messages: List<Message>,
    ): List<WorkspaceChangedFile>? {
        if (messages.isEmpty()) return emptyList()
        synchronized(lock) {
            var total = 0
            val perMessage = arrayOfNulls<List<WorkspaceChangedFile>>(messages.size)
            for (i in messages.indices) {
                val msg = messages[i]
                val steps = msg.executionSteps
                if (steps.isNullOrEmpty()) {
                    perMessage[i] = emptyList()
                    continue
                }
                val hit = entries[CacheKey(msg.id, steps.size)] ?: return null
                perMessage[i] = hit
                total += hit.size
            }
            if (total == 0) return emptyList()
            val merged = ArrayList<WorkspaceChangedFile>(total)
            for (list in perMessage) {
                if (!list.isNullOrEmpty()) merged.addAll(list)
            }
            return merged
        }
    }

    /** 增量解析并汇总：命中的消息 O(1) 复用，仅解析未命中的消息并写回缓存（应在后台线程调用）。 */
    fun resolveAll(
        messages: List<Message>,
    ): List<WorkspaceChangedFile> {
        if (messages.isEmpty()) return emptyList()
        val perMessage = arrayOfNulls<List<WorkspaceChangedFile>>(messages.size)
        val misses = mutableListOf<Int>()
        synchronized(lock) {
            for (i in messages.indices) {
                val msg = messages[i]
                val steps = msg.executionSteps
                if (steps.isNullOrEmpty()) {
                    perMessage[i] = emptyList()
                } else {
                    val hit = entries[CacheKey(msg.id, steps.size)]
                    if (hit != null) {
                        perMessage[i] = hit
                    } else {
                        misses.add(i)
                    }
                }
            }
        }
        if (misses.isNotEmpty()) {
            val computed = ArrayList<Pair<CacheKey, List<WorkspaceChangedFile>>>(misses.size)
            for (index in misses) {
                val msg = messages[index]
                val steps = msg.executionSteps.orEmpty()
                val parsed = parser(msg.id, steps)
                perMessage[index] = parsed
                computed.add(CacheKey(msg.id, steps.size) to parsed)
            }
            synchronized(lock) {
                for ((key, value) in computed) {
                    entries[key] = value
                }
            }
        }
        val merged = ArrayList<WorkspaceChangedFile>()
        for (list in perMessage) {
            if (!list.isNullOrEmpty()) merged.addAll(list)
        }
        return merged
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 512
        val shared = IncrementalWorkspaceChangesIndex()
    }
}

/** 缓存最近一次精确闹钟授权探测结果，避免进入会话首帧在主线程同步执行系统 Binder IPC。 */
internal object ChatExactAlarmCache {
    @Volatile
    private var cached: Boolean? = null

    fun initial(): Boolean = cached ?: false

    fun update(granted: Boolean) {
        cached = granted
    }

    internal fun resetForTesting() {
        cached = null
    }
}

private val chatInspectorIoDispatcher = Dispatchers.IO.limitedParallelism(1)

private data class CachedChatInspectorPrefs(
    val initialPagesToken: String,
    val lastRootToken: String?,
)

private val chatInspectorPrefsCacheLock = Any()
private val chatInspectorPrefsCache =
    WeakHashMap<ChatInspectorPreferenceStore, ConcurrentHashMap<String, CachedChatInspectorPrefs>>()

private fun readCachedChatInspectorPrefs(
    store: ChatInspectorPreferenceStore,
    sessionId: String,
): CachedChatInspectorPrefs? {
    val bucket = synchronized(chatInspectorPrefsCacheLock) { chatInspectorPrefsCache[store] }
    return bucket?.get(sessionId)
}

private fun putCachedChatInspectorPrefs(
    store: ChatInspectorPreferenceStore,
    sessionId: String,
    entry: CachedChatInspectorPrefs,
) {
    val bucket = synchronized(chatInspectorPrefsCacheLock) {
        chatInspectorPrefsCache.getOrPut(store) { ConcurrentHashMap() }
    }
    bucket[sessionId] = entry
}
