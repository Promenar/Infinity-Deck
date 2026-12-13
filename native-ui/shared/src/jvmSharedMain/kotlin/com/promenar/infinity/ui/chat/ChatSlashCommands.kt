package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_context_compress_unavailable_generating
import com.promenar.infinity.resources.chat_context_compress_unavailable_running
import com.promenar.infinity.resources.common_mode_full_access
import com.promenar.infinity.resources.common_mode_workspace
import com.promenar.infinity.resources.session_export_running
import com.promenar.infinity.resources.slash_block_broken
import com.promenar.infinity.resources.slash_block_disabled
import com.promenar.infinity.resources.slash_block_pending_trust
import com.promenar.infinity.resources.slash_block_scan_failed
import com.promenar.infinity.resources.slash_feedback_compacting
import com.promenar.infinity.resources.slash_feedback_mode
import com.promenar.infinity.resources.slash_feedback_new_failed
import com.promenar.infinity.resources.slash_feedback_prompt_failed
import com.promenar.infinity.resources.slash_feedback_prompt_saved
import com.promenar.infinity.resources.slash_feedback_renamed
import com.promenar.infinity.resources.slash_feedback_tools_off
import com.promenar.infinity.resources.slash_feedback_tools_on
import com.promenar.infinity.resources.slash_reject_nothing_to_clear
import com.promenar.infinity.resources.slash_reject_nothing_to_export
import com.promenar.infinity.resources.slash_reject_unknown_format
import com.promenar.infinity.resources.slash_reject_unknown_mode
import com.promenar.infinity.resources.slash_reject_unknown_toggle
import com.promenar.infinity.ui.chat.command.SlashBlockReason
import com.promenar.infinity.ui.chat.command.SlashCommand
import com.promenar.infinity.ui.chat.command.SlashCommandAction
import com.promenar.infinity.ui.chat.command.SlashCommandCatalog
import com.promenar.infinity.ui.chat.command.SlashCommandContext
import com.promenar.infinity.ui.chat.command.SlashCommandController
import com.promenar.infinity.ui.chat.command.SlashCommandRejection
import com.promenar.infinity.ui.chat.command.rememberBuiltinSlashCommands
import com.promenar.infinity.ui.chat.command.rememberSlashCommandViewModel
import com.promenar.infinity.ui.chat.export.labelRes
import com.promenar.infinity.ui.common.SnackbarType
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** 聊天页的斜杠命令入口：命令目录、点选与发送拦截。 */
internal class ChatSlashCommands(
    val commands: List<SlashCommand>,
    val onPaletteShown: () -> Unit,
    val onPick: (SlashCommand) -> Unit,
    /** 代替直接发送：普通消息与可用技能命令调用 [send]，内置命令在本机执行。 */
    val submit: (text: String, send: () -> Unit) -> Unit,
)

/**
 * 把命令动作映射到聊天页现有的 ViewModel 方法、对话框与轻提示。
 * 不可逆的清空历史只打开现有确认框；结果统一用 snackbar 反馈。
 */
@Composable
internal fun rememberChatSlashCommands(
    sessionId: String,
    chatViewModel: ChatViewModel,
    uiState: ChatUiState,
    inputText: String,
    isCompressing: Boolean,
    requestOverlay: (ChatOverlay) -> Unit,
    onNavigateToSession: (String) -> Unit,
    showFeedback: (String, SnackbarType) -> Unit,
    sessionExportViewModel: com.promenar.infinity.ui.chat.export.SessionExportViewModel,
): ChatSlashCommands {
    val scope = rememberCoroutineScope()
    val slashViewModel = rememberSlashCommandViewModel()
    val skills by slashViewModel.skills.collectAsStateWithLifecycle()
    val builtins = rememberBuiltinSlashCommands()
    val commands = remember(builtins, skills) { SlashCommandCatalog.build(builtins, skills) }

    val latestState by rememberUpdatedState(uiState)
    val latestCompressing by rememberUpdatedState(isCompressing)
    val latestInput by rememberUpdatedState(inputText)
    val latestSessionId by rememberUpdatedState(sessionId)
    val latestFeedback by rememberUpdatedState(showFeedback)

    val perform: (SlashCommandAction) -> Unit = { action ->
        val feedback = latestFeedback
        when (action) {
            SlashCommandAction.CreateSession -> scope.launch {
                val created = chatViewModel.createSessionForCurrentAgent()
                if (created != null) onNavigateToSession(created)
                else feedback(getString(Res.string.slash_feedback_new_failed), SnackbarType.ERROR)
            }
            is SlashCommandAction.Rename -> {
                chatViewModel.renameSession(action.title)
                scope.launch { feedback(getString(Res.string.slash_feedback_renamed, action.title), SnackbarType.SUCCESS) }
            }
            SlashCommandAction.OpenRenameDialog -> requestOverlay(ChatOverlay.RenameSession)
            is SlashCommandAction.SetSessionPrompt -> scope.launch {
                val saved = chatViewModel.saveCustomPrompt(action.prompt).isSuccess
                feedback(
                    getString(if (saved) Res.string.slash_feedback_prompt_saved else Res.string.slash_feedback_prompt_failed),
                    if (saved) SnackbarType.SUCCESS else SnackbarType.ERROR,
                )
            }
            SlashCommandAction.OpenPromptEditor -> requestOverlay(ChatOverlay.PromptEditor)
            SlashCommandAction.Compact -> {
                chatViewModel.compactNow()
                scope.launch { feedback(getString(Res.string.slash_feedback_compacting), SnackbarType.INFO) }
            }
            SlashCommandAction.ConfirmClearHistory -> requestOverlay(ChatOverlay.ClearHistory)
            is SlashCommandAction.SetExecutionMode -> {
                chatViewModel.updateExecutionMode(ExecutionModeCodec.serialize(action.mode))
                scope.launch {
                    val label = getString(
                        when (action.mode) {
                            ExecutionMode.WORKSPACE -> Res.string.common_mode_workspace
                            ExecutionMode.FULL_ACCESS -> Res.string.common_mode_full_access
                        },
                    )
                    feedback(getString(Res.string.slash_feedback_mode, label), SnackbarType.SUCCESS)
                }
            }
            SlashCommandAction.OpenToolSettings -> requestOverlay(ChatOverlay.SessionTools)
            is SlashCommandAction.SetToolsEnabled -> {
                chatViewModel.toggleTool("toolsEnabled", action.enabled)
                scope.launch {
                    feedback(
                        getString(if (action.enabled) Res.string.slash_feedback_tools_on else Res.string.slash_feedback_tools_off),
                        SnackbarType.SUCCESS,
                    )
                }
            }
            SlashCommandAction.OpenExportSheet -> requestOverlay(ChatOverlay.ExportSession)
            // 按默认开关生成后让用户选保存位置；保存流程与结果提示由导出面板宿主负责。
            is SlashCommandAction.Export -> {
                // PDF 与长图需要后台渲染几秒，先提示正在生成。
                if (!action.format.supportsAttachments) {
                    scope.launch {
                        val label = getString(action.format.labelRes())
                        feedback(getString(Res.string.session_export_running, label), SnackbarType.INFO)
                    }
                }
                sessionExportViewModel.exportDirectly(action.format)
            }
            is SlashCommandAction.Reject -> scope.launch {
                feedback(
                    when (action.reason) {
                        SlashCommandRejection.COMPACT_GENERATING -> getString(Res.string.chat_context_compress_unavailable_generating)
                        SlashCommandRejection.COMPACT_RUNNING -> getString(Res.string.chat_context_compress_unavailable_running)
                        SlashCommandRejection.NOTHING_TO_CLEAR -> getString(Res.string.slash_reject_nothing_to_clear)
                        SlashCommandRejection.NOTHING_TO_EXPORT -> getString(Res.string.slash_reject_nothing_to_export)
                        SlashCommandRejection.UNKNOWN_MODE -> getString(Res.string.slash_reject_unknown_mode, action.argument)
                        SlashCommandRejection.UNKNOWN_TOGGLE -> getString(Res.string.slash_reject_unknown_toggle)
                        SlashCommandRejection.UNKNOWN_EXPORT_FORMAT -> getString(Res.string.slash_reject_unknown_format)
                    },
                    SnackbarType.INFO,
                )
            }
        }
    }

    val latestPerform by rememberUpdatedState(perform)
    val controller = remember(chatViewModel, slashViewModel) {
        SlashCommandController(
            scope = scope,
            scanSkills = { slashViewModel.scan(latestSessionId) },
            context = {
                val state = latestState
                SlashCommandContext(
                    isGenerating = state.isGenerating,
                    isCompressing = latestCompressing,
                    hasMessages = state.messages.isNotEmpty(),
                    toolsEnabled = state.session?.options?.toolsEnabled ?: true,
                    executionMode = ExecutionModeCodec.parseOrWorkspace(state.session?.executionMode),
                )
            },
            perform = { latestPerform(it) },
            block = { reason, name ->
                scope.launch {
                    val message = when (reason) {
                        SlashBlockReason.DISABLED -> getString(Res.string.slash_block_disabled, name)
                        SlashBlockReason.PENDING_TRUST -> getString(Res.string.slash_block_pending_trust, name)
                        SlashBlockReason.BROKEN -> getString(Res.string.slash_block_broken, name)
                        SlashBlockReason.SCAN_FAILED -> getString(Res.string.slash_block_scan_failed)
                    }
                    latestFeedback(message, SnackbarType.INFO)
                }
            },
            setInput = chatViewModel::updateInputText,
        )
    }
    return remember(commands, controller) {
        ChatSlashCommands(
            commands = commands,
            onPaletteShown = { slashViewModel.refresh(latestSessionId) },
            onPick = { command -> controller.pick(command, latestInput) },
            submit = controller::submit,
        )
    }
}
