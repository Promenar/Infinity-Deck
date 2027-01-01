package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.shape.RoundedCornerShape
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_long_image
import com.promenar.infinity.domain.media.ImageAnnotation
import com.promenar.infinity.ui.media.FilmCaption
import com.promenar.infinity.ui.media.FilmRecord
import com.promenar.infinity.ui.media.FilmRecordIcon
import com.promenar.infinity.ui.media.Filmstrip
import com.promenar.infinity.ui.media.rememberFilmstripState
import com.promenar.infinity.ui.renderer.ImageLightboxGallery
import com.promenar.infinity.ui.renderer.ImageLightboxPage
import com.promenar.infinity.resources.chat_action_branch
import com.promenar.infinity.resources.chat_action_cancel_read_aloud
import com.promenar.infinity.resources.chat_action_copy
import com.promenar.infinity.resources.chat_action_delete
import com.promenar.infinity.resources.chat_action_edit
import com.promenar.infinity.resources.chat_action_read_aloud
import com.promenar.infinity.resources.chat_action_regenerate
import com.promenar.infinity.resources.chat_action_resend
import com.promenar.infinity.resources.chat_action_select_text
import com.promenar.infinity.resources.chat_action_stop_read_aloud
import com.promenar.infinity.resources.chat_cd_add_image
import com.promenar.infinity.resources.chat_cd_attached_image
import com.promenar.infinity.resources.chat_cd_remove_document
import com.promenar.infinity.resources.chat_cd_remove_image
import com.promenar.infinity.resources.chat_cd_tool_image
import com.promenar.infinity.resources.chat_context_compacted_title
import com.promenar.infinity.resources.chat_edit_add_attachment
import com.promenar.infinity.resources.chat_edit_adding_attachments
import com.promenar.infinity.resources.chat_menu_attach_document
import com.promenar.infinity.resources.chat_runtime_handoff_device_switched
import com.promenar.infinity.resources.chat_runtime_handoff_mode_switched
import com.promenar.infinity.resources.chat_runtime_handoff_platform_transition
import com.promenar.infinity.resources.chat_runtime_label_android
import com.promenar.infinity.resources.chat_runtime_label_android_builtin
import com.promenar.infinity.resources.chat_runtime_label_android_linux
import com.promenar.infinity.resources.chat_runtime_label_macos
import com.promenar.infinity.resources.chat_edit_branch_and_generate
import com.promenar.infinity.resources.chat_edit_message_title
import com.promenar.infinity.resources.chat_edit_regenerate_here
import com.promenar.infinity.resources.chat_failure_code_meta
import com.promenar.infinity.resources.chat_failure_copied
import com.promenar.infinity.resources.chat_failure_copy_raw
import com.promenar.infinity.resources.chat_failure_http_meta
import com.promenar.infinity.resources.chat_failure_raw_details
import com.promenar.infinity.resources.chat_failure_retry
import com.promenar.infinity.resources.chat_failure_switch_model
import com.promenar.infinity.resources.chat_failure_toggle_collapse_cd
import com.promenar.infinity.resources.chat_failure_toggle_expand_cd
import com.promenar.infinity.resources.chat_legacy_attachment_unreadable
import com.promenar.infinity.resources.chat_legacy_attachments_title
import com.promenar.infinity.resources.chat_runtime_changes_more
import com.promenar.infinity.resources.chat_runtime_changes_title
import com.promenar.infinity.resources.chat_step_browser_done
import com.promenar.infinity.resources.chat_step_browser_name
import com.promenar.infinity.resources.chat_step_browser_running
import com.promenar.infinity.resources.chat_step_calculate_done
import com.promenar.infinity.resources.chat_step_calculate_name
import com.promenar.infinity.resources.chat_step_calculate_running
import com.promenar.infinity.resources.chat_step_collapse_all
import com.promenar.infinity.resources.chat_step_command_done
import com.promenar.infinity.resources.chat_step_command_name
import com.promenar.infinity.resources.chat_step_command_running
import com.promenar.infinity.resources.chat_step_command_running_titled
import com.promenar.infinity.resources.chat_step_duration_ms
import com.promenar.infinity.resources.chat_step_duration_seconds
import com.promenar.infinity.resources.chat_step_expand_all
import com.promenar.infinity.resources.chat_step_failed_count
import com.promenar.infinity.resources.chat_step_file_edit_done
import com.promenar.infinity.resources.chat_step_file_edit_name
import com.promenar.infinity.resources.chat_step_file_edit_running
import com.promenar.infinity.resources.chat_step_file_read_done
import com.promenar.infinity.resources.chat_step_file_read_name
import com.promenar.infinity.resources.chat_step_file_read_running
import com.promenar.infinity.resources.chat_step_file_transfer_done
import com.promenar.infinity.resources.chat_step_file_transfer_name
import com.promenar.infinity.resources.chat_step_file_transfer_running
import com.promenar.infinity.resources.chat_step_image_done
import com.promenar.infinity.resources.chat_step_image_name
import com.promenar.infinity.resources.chat_step_image_running
import com.promenar.infinity.resources.chat_step_interrupted_count
import com.promenar.infinity.resources.chat_step_job_input_name
import com.promenar.infinity.resources.chat_step_job_status_name
import com.promenar.infinity.resources.chat_step_job_stop_name
import com.promenar.infinity.resources.chat_step_job_unknown
import com.promenar.infinity.resources.chat_step_job_wait_elapsed
import com.promenar.infinity.resources.chat_step_job_wait_limit_minutes
import com.promenar.infinity.resources.chat_step_job_wait_limit_seconds
import com.promenar.infinity.resources.chat_step_job_wait_name
import com.promenar.infinity.resources.chat_step_job_wait_running
import com.promenar.infinity.resources.chat_step_knowledge_done
import com.promenar.infinity.resources.chat_step_knowledge_name
import com.promenar.infinity.resources.chat_step_knowledge_running
import com.promenar.infinity.resources.chat_step_media_fetch_done
import com.promenar.infinity.resources.chat_step_media_fetch_name
import com.promenar.infinity.resources.chat_step_media_fetch_running
import com.promenar.infinity.resources.chat_step_media_view_done
import com.promenar.infinity.resources.chat_step_media_view_name
import com.promenar.infinity.resources.chat_step_media_view_running
import com.promenar.infinity.resources.chat_step_memory_done
import com.promenar.infinity.resources.chat_step_memory_name
import com.promenar.infinity.resources.chat_step_memory_running
import com.promenar.infinity.resources.chat_step_memory_write_done
import com.promenar.infinity.resources.chat_step_memory_write_name
import com.promenar.infinity.resources.chat_step_memory_write_running
import com.promenar.infinity.resources.chat_step_more_actions
import com.promenar.infinity.resources.chat_step_music_done
import com.promenar.infinity.resources.chat_step_music_name
import com.promenar.infinity.resources.chat_step_music_running
import com.promenar.infinity.resources.chat_step_other_done
import com.promenar.infinity.resources.chat_step_other_name
import com.promenar.infinity.resources.chat_step_other_running
import com.promenar.infinity.resources.chat_step_pending_count
import com.promenar.infinity.resources.chat_step_pet_done
import com.promenar.infinity.resources.chat_step_pet_name
import com.promenar.infinity.resources.chat_step_pet_running
import com.promenar.infinity.resources.chat_step_plan_done
import com.promenar.infinity.resources.chat_step_plan_name
import com.promenar.infinity.resources.chat_step_plan_running
import com.promenar.infinity.resources.chat_step_schedule_done
import com.promenar.infinity.resources.chat_step_schedule_name
import com.promenar.infinity.resources.chat_step_schedule_running
import com.promenar.infinity.resources.chat_step_secret_done
import com.promenar.infinity.resources.chat_step_secret_name
import com.promenar.infinity.resources.chat_step_secret_running
import com.promenar.infinity.resources.chat_step_skill_done
import com.promenar.infinity.resources.chat_step_skill_name
import com.promenar.infinity.resources.chat_step_skill_running
import com.promenar.infinity.resources.chat_step_speech_done
import com.promenar.infinity.resources.chat_step_speech_name
import com.promenar.infinity.resources.chat_step_speech_running
import com.promenar.infinity.resources.chat_step_subagent_done
import com.promenar.infinity.resources.chat_step_subagent_name
import com.promenar.infinity.resources.chat_step_subagent_running
import com.promenar.infinity.resources.chat_step_summary_separator
import com.promenar.infinity.resources.chat_step_theater_done
import com.promenar.infinity.resources.chat_step_theater_name
import com.promenar.infinity.resources.chat_step_theater_running
import com.promenar.infinity.resources.chat_step_thought
import com.promenar.infinity.resources.chat_step_thought_duration
import com.promenar.infinity.resources.chat_step_time_done
import com.promenar.infinity.resources.chat_step_time_name
import com.promenar.infinity.resources.chat_step_time_running
import com.promenar.infinity.resources.chat_step_web_read_done
import com.promenar.infinity.resources.chat_step_web_read_name
import com.promenar.infinity.resources.chat_step_web_read_running
import com.promenar.infinity.resources.chat_step_web_search_done
import com.promenar.infinity.resources.chat_step_web_search_name
import com.promenar.infinity.resources.chat_step_web_search_once
import com.promenar.infinity.resources.chat_step_web_search_running
import com.promenar.infinity.resources.chat_tool_full_output
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_collapse
import com.promenar.infinity.resources.common_cd_expand
import com.promenar.infinity.resources.common_state_collapsed
import com.promenar.infinity.resources.common_state_expanded
import com.promenar.infinity.resources.exec_steer_check_now
import com.promenar.infinity.resources.exec_steer_empty_reply_retry
import com.promenar.infinity.resources.exec_steer_empty_reply_switch_model
import com.promenar.infinity.resources.generation_failure_provider_detail
import com.promenar.infinity.resources.generation_stats_open_action
import com.promenar.infinity.resources.linux_output_empty
import com.promenar.infinity.resources.linux_runner_name
import com.promenar.infinity.resources.live_step_thinking_elapsed
import com.promenar.infinity.resources.tailnet_failure_action_enable
import com.promenar.infinity.resources.tailnet_failure_action_login
import com.promenar.infinity.resources.tailnet_failure_action_retry
import com.promenar.infinity.resources.tailnet_failure_action_settings
import com.promenar.infinity.resources.tailnet_failure_action_switch_model
import com.promenar.infinity.resources.tailnet_failure_more_cd
import com.promenar.infinity.resources.tool_card_job_state_backgrounded
import com.promenar.infinity.resources.tool_card_job_state_completed
import com.promenar.infinity.resources.tool_card_job_state_failed
import com.promenar.infinity.resources.tool_card_job_state_interrupted
import com.promenar.infinity.resources.tool_card_job_state_running
import com.promenar.infinity.resources.tool_card_run_duration
import com.promenar.infinity.resources.tool_card_run_exit_code
import com.promenar.infinity.resources.tool_step_image_edit_title
import com.promenar.infinity.resources.turn_collapse_copy_all_process
import com.promenar.infinity.resources.ux2_quote_action
import com.promenar.infinity.resources.ux2_quote_remove_cd
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.material.icons.rounded.TextFields
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.data.generation.isContextCompactionNotice
import com.promenar.infinity.data.workspace.isWorkspaceSwitchNotice
import com.promenar.infinity.ui.chat.manager.RuntimeHandoff
import com.promenar.infinity.ui.chat.manager.TurnRuntimeSnapshot
import com.promenar.infinity.ui.chat.manager.detectRuntimeHandoff
import com.promenar.infinity.ui.chat.manager.turnContextMetadata
import androidx.compose.animation.*
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.promenar.infinity.desktop.dragdrop.appendDroppedPathsToDraft
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InlineEditorKeyAction
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.desktopEditablePasteContextMenu
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityImeSafeKeyEvent
import com.promenar.infinity.ui.common.resolveInlineEditorKeyAction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.utils.PlatformMonotonicClock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.turnMemory
import com.promenar.infinity.data.model.TurnMemoryState
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageQuote
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.session.EditedUserMessagePayload
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.MessageMarkdownText
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.status.UiStatusNotice
import com.promenar.infinity.ui.renderer.ImageLightbox
import com.promenar.infinity.ui.common.InfinityInlineFailureStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.data.chat.queue.ComposerQuotes
import com.promenar.infinity.ui.chat.quote.LocalMessageQuoteActions
import com.promenar.infinity.ui.chat.quote.QuotableSelectionContainer
import com.promenar.infinity.ui.chat.quote.UserMessageQuotes
import com.promenar.infinity.ui.common.DesktopMessageContextMenuActions
import com.promenar.infinity.ui.common.desktopMessageContextMenu
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.common.infinityMenuTouch
import com.promenar.infinity.ui.common.InfinityMenuTouch
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Settings
import com.promenar.infinity.ui.common.InfinityPillTone
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import com.promenar.infinity.ui.theme.InfinityShapeTokens

// ─────────────────────────────────────────────────────────────────
//  Pipeline 数据结构
// ─────────────────────────────────────────────────────────────────

/**
 * 将连续 ASSISTANT+TOOL 消息合并为一组。
 * USER 消息始终独立成组。
 */
data class PipelineGroup(
    val messages: List<Message>,
    val isUser: Boolean,
    /** 工作区切换提示：独立成组，居中显示为一行说明。 */
    val isNotice: Boolean = false,
    /** 由用户轮次 `turn_context` 派生的跨平台/跨设备/跨运行模式切换锚点；非空时在用户气泡上方渲染细分割线。 */
    val runtimeHandoff: RuntimeHandoff? = null,
) {
    /** 组内所有 ASSISTANT 消息 */
    val assistantMessages: List<Message>
        get() = messages.filter { it.role == MessageRole.ASSISTANT }
}

/** 在分页窗口截断之前的完整会话消息中，逆序查找首条可见消息之前的最近一次运行环境快照。 */
internal fun lastRuntimeSnapshotBefore(
    allMessages: List<Message>,
    firstVisibleMessageId: String?,
): TurnRuntimeSnapshot? {
    if (firstVisibleMessageId.isNullOrBlank()) return null
    val cutoff = allMessages.indexOfFirst { it.id == firstVisibleMessageId }
    if (cutoff <= 0) return null
    for (index in cutoff - 1 downTo 0) {
        val candidate = allMessages[index]
        if (candidate.role == MessageRole.USER && !candidate.isSessionTimelineRecord) {
            val snapshot = turnContextMetadata(candidate.turnContext)?.runtime
            if (snapshot != null) return snapshot
        }
    }
    return null
}

fun buildPipelineGroups(
    allMessages: List<Message>,
    initialRuntimeSnapshot: TurnRuntimeSnapshot? = null,
): List<PipelineGroup> {
    // 送达回执、唤醒与 worktree 授权等内部记录不显示。
    val messages = allMessages.filterNot { com.promenar.infinity.data.branch.SessionMessageStore.isInternal(it.name) }
    val groups = mutableListOf<PipelineGroup>()
    var lastRuntime = initialRuntimeSnapshot
    var i = 0
    while (i < messages.size) {
        val msg = messages[i]
        if (msg.isWorkspaceSwitchNotice || msg.isContextCompactionNotice) {
            groups.add(PipelineGroup(listOf(msg), isUser = false, isNotice = true))
            i++
        } else if (msg.role == MessageRole.USER && !msg.isSessionTimelineRecord) {
            // USER 消息：每个独立成组（与后续 AI 回复分离以保持锚定语义）
            val currentRuntime = turnContextMetadata(msg.turnContext)?.runtime
            val handoff = detectRuntimeHandoff(lastRuntime, currentRuntime)
            if (currentRuntime != null) lastRuntime = currentRuntime
            groups.add(PipelineGroup(listOf(msg), isUser = true, runtimeHandoff = handoff))
            i++
        } else {
            // ASSISTANT / TOOL：视作同一轮 AI 响应，全部合并到一组
            val groupMsgs = mutableListOf<Message>()
            // 会话消息发送副本写在工具调用与结果之间，留在本轮内，不切分。
            while (i < messages.size && (messages[i].role != MessageRole.USER || messages[i].isSessionTimelineRecord) &&
                !messages[i].isWorkspaceSwitchNotice && !messages[i].isContextCompactionNotice) {
                val candidate = messages[i]
                val candidateIsError = candidate.isError || candidate.errorMessage != null
                if (candidateIsError && groupMsgs.isNotEmpty()) break
                groupMsgs.add(candidate)
                i++
                if (candidateIsError) break
            }
            groups.add(PipelineGroup(groupMsgs, isUser = false))
        }
    }
    return groups
}

internal fun messageCopyOverride(
    onCopy: ((String) -> Unit)?,
    content: String
): (() -> Unit)? = onCopy?.let { copyHandler ->
    { copyHandler(content) }
}

internal fun pipelineReplyCopyText(steps: List<PipelineStep>): String =
    steps.filterIsInstance<PipelineStep.Content>().map { it.content }.filter(String::isNotBlank).joinToString("\n\n")

internal fun historicalGenerationFailureNotice(errorMessage: String?): UiStatusNotice =
    GenerationFailureNotice.fromPersisted(errorMessage)

internal fun streamingReasoningPreview(reasoning: String, maxChars: Int = 180): String =
    reasoning.takeLast(maxChars.coerceAtLeast(1))
        .dropWhile { it.isLowSurrogate() }
        .replace(Regex("\\s+"), " ")
        .trim()

/**
 * 计算 [ExecutionStep] 列表的轻量内容签名（不遍历比较 `FileChangeHunk` 逐行 diff），
 * 配合引用快速路径，避免 `remember(steps)` 在重组或副本重建时触发主线程 `ExecutionStep.equals` / `FileChangeHunk.equals`。
 */
internal fun executionStepsShallowSignature(steps: List<ExecutionStep>): Long {
    var hash = 1125899906842597L
    fun mix(value: Long) {
        hash = (hash * 31L) xor value
    }
    fun mixStr(value: String?) {
        if (value == null) {
            mix(-1L)
        } else {
            mix(value.length.toLong())
            mix(value.hashCode().toLong())
        }
    }
    mix(steps.size.toLong())
    for (step in steps) {
        mixStr(step.id)
        mixStr(step.type)
        mixStr(step.toolName)
        mixStr(step.toolArgs)
        mixStr(step.toolCallId)
        mixStr(step.content)
        mixStr(step.data)
        mix(step.timestamp)
        mix(step.throttledUntil ?: -1L)
        mixStr(step.taskStepId)
        val changes = step.fileChanges
        if (changes == null) {
            mix(-1L)
        } else {
            mix(changes.size.toLong())
            for (change in changes) {
                mixStr(change.path)
                mix(change.change.ordinal.toLong())
                mixStr(change.fromPath)
                mix(change.added?.toLong() ?: -1L)
                mix(change.removed?.toLong() ?: -1L)
                mix(
                    (if (change.binary) 1L else 0L) or
                        (if (change.large) 2L else 0L) or
                        (if (change.approximate) 4L else 0L) or
                        (if (change.directory) 8L else 0L),
                )
                mix(change.hunks?.size?.toLong() ?: -1L)
                mix(change.hunksOmitted?.ordinal?.toLong() ?: -1L)
            }
        }
        mix(step.media?.size?.toLong() ?: -1L)
    }
    return hash
}

internal class StableExecutionStepsHolder {
    private var lastInput: List<ExecutionStep>? = null
    private var lastCanonical: List<ExecutionStep>? = null
    private var lastSignature: Long = 0L

    fun resolve(steps: List<ExecutionStep>): List<ExecutionStep> {
        val canonical = lastCanonical
        if (canonical != null && lastInput === steps) return canonical
        val previousInput = lastInput
        if (canonical != null && previousInput != null &&
            previousInput.size == steps.size &&
            steps.indices.all { steps[it] === previousInput[it] }
        ) {
            lastInput = steps
            return canonical
        }
        val signature = executionStepsShallowSignature(steps)
        if (canonical != null && signature == lastSignature && canonical.size == steps.size) {
            lastInput = steps
            return canonical
        }
        lastInput = steps
        lastCanonical = steps
        lastSignature = signature
        return steps
    }
}

@Composable
internal fun rememberStableExecutionSteps(steps: List<ExecutionStep>): List<ExecutionStep> {
    val holder = remember { StableExecutionStepsHolder() }
    return holder.resolve(steps)
}

internal class StableMessagesHolder {
    private var lastInput: List<Message>? = null
    private var lastCanonical: List<Message>? = null

    fun resolve(messages: List<Message>): List<Message> {
        val canonical = lastCanonical
        if (canonical != null && lastInput === messages) return canonical
        val previousInput = lastInput
        if (canonical != null && previousInput != null &&
            previousInput.size == messages.size &&
            messages.indices.all { messages[it] === previousInput[it] }
        ) {
            lastInput = messages
            return canonical
        }
        lastInput = messages
        lastCanonical = messages
        return messages
    }
}

@Composable
internal fun rememberStableMessages(messages: List<Message>): List<Message> {
    val holder = remember { StableMessagesHolder() }
    return holder.resolve(messages)
}

// ─────────────────────────────────────────────────────────────────
//  PipelineBubble — 单轮 AI 对话的线性格局
// ─────────────────────────────────────────────────────────────────

/**
 * 将一轮助手响应渲染为通栏内容，步骤相邻排列，正文边界保留阅读间距。
 * 检索、思考与工具详情由对应步骤按需展开。
 */
@Composable
fun PipelineBubble(
    group: PipelineGroup,
    isGenerating: Boolean,
    status: GenerationStatus = GenerationStatus.IDLE,
    streamingContent: String,
    streamingMessageId: String? = null,
    fontSize: Int,
    modelDisplayNames: Map<String, String> = emptyMap(),
    /** 服务商 ID → 显示名，用于生成统计浮卡。 */
    providerDisplayNames: Map<String, String> = emptyMap(),
    onContentChange: ((String) -> Unit)? = null,
    onCopy: ((String) -> Unit)? = null,
    onReadAloud: ((String, String) -> Unit)? = null,
    readAloudPhase: ReadAloudPhase = ReadAloudPhase.IDLE,
    onRegenerate: ((String) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    onBranch: ((String) -> Unit)? = null,
    subsequentUserTurns: Int = 0,
    onEditUserMessage: ((String, EditedUserMessagePayload) -> Unit)? = null,
    onBranchWithEdit: ((String, EditedUserMessagePayload) -> Unit)? = null,
    editAttachmentBridge: UserMessageEditAttachmentBridge? = null,
    modifier: Modifier = Modifier,
    hasRagContent: Boolean = false,
    onMessageContentChange: ((String, String) -> Unit)? = null,
    /** 外观设置“完成后折叠过程”；关闭时保持逐步平铺。 */
    collapseFinishedTurn: Boolean = false,
    /** 本组存在等待用户审批的工具调用，此时不进入完成态。 */
    hasPendingApproval: Boolean = false,
    /** 本组因紧随其后的错误消息被提前截断，此时不进入完成态。 */
    interruptedByError: Boolean = false,
    /** 完成态时间线的初始展开状态，仅供预览使用。 */
    initialProcessExpanded: Boolean = false,
    /** 点按记忆写入状态时以该轮记忆所在的助手消息 ID 回调；为 null 时不显示记忆状态（会话关闭了记忆）。 */
    onOpenTurnMemory: ((String) -> Unit)? = null,
    /** 本会话各轮的图谱抽取状态，键为该轮最后一条助手消息。 */
    turnGraphStates: Map<String, com.promenar.infinity.data.rag.TurnGraphState> = emptyMap(),
    /** 最新一轮的失败入口；只传给最后一组，历史失败不提供操作。 */
    failureActions: GenerationFailureActions? = null,
    /** 本组当前唯一的进行中元素；会话页按生成阶段判定后只传给最后一组，预览按消息内容推断。 */
    liveStep: LiveStep? = previewLiveStep(group, isGenerating, streamingContent),
    /** 本组内联呈现的保密输入回执与输出卡（停留在对应步骤位置，不再黏在消息流底部）。 */
    secretReceipts: List<SecretInputReceipt> = emptyList(),
    secretOutputCards: List<com.promenar.infinity.domain.secret.SecretOutputCard> = emptyList(),
    secretOutputActions: ((com.promenar.infinity.domain.secret.SecretOutputCard) -> SecretOutputActions)? = null,
    ragContent: @Composable () -> Unit = {},
) {
    if (group.isNotice) {
        val first = group.messages.first()
        if (first.isContextCompactionNotice) {
            ContextCompactionTimelineDivider(delta = first.content, modifier = modifier)
        } else {
            WorkspaceSwitchNoticeRow(text = first.content, modifier = modifier)
        }
        return
    }
    if (group.isUser) {
        val msg = group.messages.first()
        msg.systemTrigger?.let { trigger ->
            if (trigger.kind == com.promenar.infinity.domain.trigger.SystemTurnKind.SESSION_MESSAGE) SessionRecordRows(msg, modifier)
            else SystemTriggerRow(trigger = trigger, modifier = modifier)
            return
        }
        if (msg.name == com.promenar.infinity.data.branch.BranchPlanLedger.PLAN_MESSAGE_NAME) {
            val access = LocalBranchAccess.current
            BranchOriginCard(
                parentTitle = access?.parentTitle,
                goal = access?.branchPlanTitle.orEmpty(),
                modifier = modifier,
                onOpenParent = access?.parentSessionId?.let { parent -> { access.onOpenSession(parent) } },
            )
            return
        }
        val handoff = group.runtimeHandoff
        if (handoff != null) {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                RuntimeHandoffTimelineDivider(handoff = handoff)
                UserMessageBubble(
                    message = msg,
                    fontSize = fontSize,
                    subsequentUserTurns = subsequentUserTurns,
                    onDelete = { onDelete?.invoke(msg.id) },
                    onCopy = messageCopyOverride(onCopy, msg.content),
                    onRegenerate = onRegenerate?.let { handler -> { handler(msg.id) } },
                    onBranch = onBranch?.let { handler -> { handler(msg.id) } },
                    onEditSubmit = onEditUserMessage?.let { handler -> { payload -> handler(msg.id, payload) } },
                    onBranchWithEdit = onBranchWithEdit?.let { handler -> { payload -> handler(msg.id, payload) } },
                    editAttachmentBridge = editAttachmentBridge,
                )
            }
        } else {
            UserMessageBubble(
                message = msg,
                fontSize = fontSize,
                modifier = modifier,
                subsequentUserTurns = subsequentUserTurns,
                onDelete = { onDelete?.invoke(msg.id) },
                onCopy = messageCopyOverride(onCopy, msg.content),
                onRegenerate = onRegenerate?.let { handler -> { handler(msg.id) } },
                onBranch = onBranch?.let { handler -> { handler(msg.id) } },
                onEditSubmit = onEditUserMessage?.let { handler -> { payload -> handler(msg.id, payload) } },
                onBranchWithEdit = onBranchWithEdit?.let { handler -> { payload -> handler(msg.id, payload) } },
                editAttachmentBridge = editAttachmentBridge,
            )
        }
        return
    }

    val stableMessages = rememberStableMessages(group.messages)
    val effectiveHasStreamingContent = isGenerating && streamingContent.isNotEmpty()
    val effectiveStreamingMessageId = if (isGenerating) streamingMessageId else null
    val renderPlan = remember(
        stableMessages,
        isGenerating,
        effectiveHasStreamingContent,
        effectiveStreamingMessageId,
        hasPendingApproval,
    ) {
        buildPipelineRenderPlan(
            messages = stableMessages,
            isGenerating = isGenerating,
            hasStreamingContent = effectiveHasStreamingContent,
            hasPendingApproval = hasPendingApproval,
            streamingMessageId = effectiveStreamingMessageId,
        )
    }
    val allSteps = renderPlan.steps
    val finalAssistantId = stableMessages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
    val knownUuidPaths = remember(stableMessages) { extractKnownUuidPaths(stableMessages) }
    val rawSecretCallIds = remember(stableMessages) { rawToolCallIdMap(stableMessages) }
    val unrecordedStreamingCalls = remember(stableMessages) { unrecordedStreamingToolCalls(stableMessages) }
    val lastStepIsToolExec = allSteps.lastOrNull() is PipelineStep.ToolExec
    // 首轮尚未落库成 ToolExec 时的流式文件编辑行：直接替代流末尾“正在准备工具调用”，与落库后的 ToolExec 等高接棒。
    val standaloneStreamingFileBatch = remember(
        lastStepIsToolExec, unrecordedStreamingCalls, knownUuidPaths, isGenerating, hasPendingApproval, liveStep,
    ) {
        if (lastStepIsToolExec || !isGenerating || hasPendingApproval) null
        else buildLiveFileEditBatch(
            invocations = emptyList(),
            streamingCalls = unrecordedStreamingCalls,
            knownUuidPaths = knownUuidPaths,
            isTurnGenerating = isGenerating,
            isLastStepInTurn = true,
            hasPendingApproval = hasPendingApproval,
            liveStep = liveStep,
        )?.takeIf { it.isLiveBatch && it.hasActiveRow }
    }
    val tailToolExecFileBatch = remember(
        allSteps, unrecordedStreamingCalls, knownUuidPaths, isGenerating, hasPendingApproval, liveStep,
    ) {
        val lastToolStep = allSteps.lastOrNull() as? PipelineStep.ToolExec ?: return@remember null
        val asks = askUserSteps(lastToolStep.steps)
        val branches = branchPlanSteps(lastToolStep.steps)
        val secrets = inlineSecretSteps(lastToolStep.steps, secretReceipts, secretOutputCards, rawSecretCallIds)
        val hidden = asks.hidden + branches.hidden + secrets.hidden + sessionSendHiddenSteps(lastToolStep.steps)
        val toolSteps = if (hidden.isEmpty()) lastToolStep.steps else lastToolStep.steps.filterNot { it.id in hidden }
        if (toolSteps.isEmpty()) return@remember null
        buildLiveFileEditBatch(
            invocations = toolInvocations(toolSteps),
            streamingCalls = unrecordedStreamingCalls,
            knownUuidPaths = knownUuidPaths,
            isTurnGenerating = isGenerating,
            isLastStepInTurn = true,
            hasPendingApproval = hasPendingApproval,
            liveStep = liveStep,
        )
    }
    val liveFileEditOwnsTail = standaloneStreamingFileBatch != null ||
        (tailToolExecFileBatch?.let { it.isLiveBatch && it.hasActiveRow } == true)
    val collapsePlan = remember(allSteps, stableMessages, isGenerating, hasPendingApproval, interruptedByError, collapseFinishedTurn) {
        buildCollapsedTurnPlan(
            messages = stableMessages,
            steps = allSteps,
            isGenerating = isGenerating,
            hasPendingApproval = hasPendingApproval,
            enabled = collapseFinishedTurn,
            interruptedByError = interruptedByError,
        )
    }
    // 展开状态只保存在界面层，以组首条消息 ID 为稳定键，不写数据库。
    var processExpanded by rememberSaveable(group.messages.firstOrNull()?.id) { mutableStateOf(initialProcessExpanded) }
    // 本次组合中是否见过这一轮以平铺形式进行；只作结束收起时是否播放过渡的判断，不触发重组。
    val sawLiveTurn = remember(group.messages.firstOrNull()?.id) { LiveTurnFlag() }
    SideEffect { if (collapsePlan == null && isGenerating) sawLiveTurn.value = true }
    // 正文按所属消息保存为可移动内容：一轮结束收起时，最终正文从平铺列表换到收起布局的固定位置，
    // 仍沿用流式期间的放出进度、解析结果与横向滚动位置。
    val contentSegments = remember(group.messages.firstOrNull()?.id) {
        HashMap<String, @Composable (ContentSegmentArgs) -> Unit>()
    }

    val footerContent = collapsePlan?.finalContent
        ?: allSteps.filterIsInstance<PipelineStep.Content>().lastOrNull { it.content.isNotBlank() }
    val replyCopyText = remember(allSteps, collapsePlan) { collapsePlan?.finalCopyText ?: pipelineReplyCopyText(allSteps) }
    val allProcessCopyText = remember(collapsePlan) { collapsePlan?.distinctProcessCopyText() }
    val platformUiActions = LocalPlatformUiActions.current
    val quoteActions = LocalMessageQuoteActions.current
    val readAloudActionLabel = stringResource(
        when (readAloudPhase) {
            ReadAloudPhase.IDLE -> Res.string.chat_action_read_aloud
            ReadAloudPhase.LOADING -> Res.string.chat_action_cancel_read_aloud
            ReadAloudPhase.PLAYING -> Res.string.chat_action_stop_read_aloud
        },
    )
    val footerOwnerForActions = footerContent?.let { pipelineContentOwner(group.messages, it) }
    val branchTargetIdForActions = group.messages.lastOrNull()?.id ?: footerOwnerForActions?.id
    val assistantDesktopMenuActions: DesktopMessageContextMenuActions? = if (isGenerating || footerOwnerForActions == null) {
        null
    } else {
        val targetMsgId = footerOwnerForActions.id
        DesktopMessageContextMenuActions(
            onQuoteFullMessage = if (quoteActions != null && replyCopyText.isNotBlank()) {
                {
                    ComposerQuotes.draft(targetMsgId, replyCopyText)?.let { draft ->
                        quoteActions.onQuote(targetMsgId, draft.text)
                    }
                }
            } else {
                null
            },
            onCopyFullText = if (replyCopyText.isNotBlank()) {
                { onCopy?.invoke(replyCopyText) ?: platformUiActions.copyToClipboard(replyCopyText) }
            } else {
                null
            },
            onReadAloud = onReadAloud?.takeIf { replyCopyText.isNotBlank() }?.let { handler ->
                { handler(targetMsgId, replyCopyText) }
            },
            readAloudLabel = readAloudActionLabel,
            readAloudActive = readAloudPhase != ReadAloudPhase.IDLE,
            onRegenerate = onRegenerate?.let { handler -> { handler(targetMsgId) } },
            onBranch = onBranch?.let { handler ->
                branchTargetIdForActions?.let { branchId -> { handler(branchId) } }
            },
            onCopyAllProcess = allProcessCopyText?.let { text ->
                { onCopy?.invoke(text) ?: platformUiActions.copyToClipboard(text) }
            },
            onDelete = onDelete?.let { handler -> { handler(targetMsgId) } },
        )
    }
    val wallpaper = com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig.current
    val useReadingCard = wallpaper.effectiveAssistantCard &&
        (allSteps.isNotEmpty() || hasRagContent || collapsePlan != null || isGenerating)
    val darkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val turnBody: @Composable () -> Unit = {
    Column(modifier = if (useReadingCard) Modifier.fillMaxWidth() else modifier.fillMaxWidth()) {
        ragContent()
        if (collapsePlan != null) {
            // 实时生成刚结束进入收起态时，摘要行随过程收起同步平滑展开；翻看历史时首帧直接呈现。
            val summaryVisibility = remember(group.messages.firstOrNull()?.id) {
                MutableTransitionState(!sawLiveTurn.value)
            }
            SideEffect { summaryVisibility.targetState = true }
            AnimatedVisibility(
                visibleState = summaryVisibility,
                enter = InfinityMotion.expandIn,
                exit = ExitTransition.None,
            ) {
                FlowTraceSummary(
                    summary = collapsePlan.summary,
                    expanded = processExpanded,
                    onToggle = { processExpanded = !processExpanded },
                )
            }
            // 展开后由对应工具行显示，避免同一提示出现两次。
            AnimatedVisibility(
                visible = !processExpanded && (collapsePlan.summary.runtimeChanges.isNotEmpty() || collapsePlan.summary.memoryChanges.isNotEmpty()),
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                Column {
                    if (collapsePlan.summary.runtimeChanges.isNotEmpty()) {
                        RuntimeChangesNotice(collapsePlan.summary.runtimeChanges, Modifier.padding(top = 4.dp))
                    }
                    if (collapsePlan.summary.memoryChanges.isNotEmpty()) MemoryChangeRows(collapsePlan.summary.memoryChanges)
                }
            }
        }
        // 单步渲染：间距与“组内末步”按步骤在所属列表中的位置判定，平铺与收起两种布局共用。
        val renderStep: @Composable (Int, PipelineStep, List<PipelineStep>) -> Unit = { index, step, steps ->
            val followsContent = steps.getOrNull(index - 1) is PipelineStep.Content
            if ((index > 0 && (step is PipelineStep.Content || followsContent)) ||
                (index == 0 && (hasRagContent || collapsePlan != null) && step is PipelineStep.Content)
            ) {
                Spacer(Modifier.height(8.dp))
            }
            key(when (step) {
                is PipelineStep.Thinking -> "thinking:${step.messageId}"
                is PipelineStep.ToolExec -> "tools:${step.steps.firstOrNull()?.id}"
                // 最终正文在收起与展开之间位置会变，使用固定键避免重建正文。
                is PipelineStep.Content -> if (collapsePlan != null && step === collapsePlan.finalContent) "content:final" else "content:$index"
                is PipelineStep.SessionRecord -> "record:${step.message.id}"
            }) {
                when (step) {
                    is PipelineStep.Thinking -> ThinkingTrace(
                        reasoning = step.reasoning,
                        isGenerating = liveStep?.kind == LiveStepKind.THINKING && liveStep.targetId == step.messageId,
                        fontSize = fontSize,
                        clockKey = step.messageId,
                        livePhase = liveStep?.motionPhase,
                        trace = flowTracePosition(steps, index),
                    )
                    is PipelineStep.ToolExec -> Column {
                        val stableStepSteps = rememberStableExecutionSteps(step.steps)
                        // 已答的提问以摘要卡呈现，其余调用照常显示为工具行；待回答时提问卡在会话流底部，这里不重复。
                        val asks = remember(stableStepSteps) { askUserSteps(stableStepSteps) }
                        // 分支方案同理：已处理的显示为分支卡片或选择摘要，待处理时方案卡在会话流底部。
                        val branches = remember(stableStepSteps) { branchPlanSteps(stableStepSteps) }
                        // 保密输入回执与输出卡同样内联停留在发起调用的对应步骤。
                        val secrets = remember(stableStepSteps, secretReceipts, secretOutputCards, rawSecretCallIds) {
                            inlineSecretSteps(stableStepSteps, secretReceipts, secretOutputCards, rawSecretCallIds)
                        }
                        val hidden = remember(stableStepSteps, asks, branches, secrets) {
                            asks.hidden + branches.hidden + secrets.hidden + sessionSendHiddenSteps(stableStepSteps)
                        }
                        val toolSteps = remember(stableStepSteps, hidden) {
                            if (hidden.isEmpty()) stableStepSteps else stableStepSteps.filterNot { it.id in hidden }
                        }
                        val secretReceiptsLead = secrets.receipts.isNotEmpty() &&
                            stableStepSteps.firstOrNull()?.id in secrets.hidden
                        if (secretReceiptsLead) {
                            secrets.receipts.forEach { receipt ->
                                key("inline_secret_receipt", receipt.toolCallId) { SecretInputReceiptCard(receipt) }
                            }
                        }
                        if (toolSteps.isNotEmpty()) FlowTraceTools(
                            steps = toolSteps,
                            position = flowTracePosition(steps, index),
                            executing = step.isExecuting,
                            fontSize = fontSize,
                            turnActive = step.isTurnActive,
                            commandOutputTarget = { callStepId -> commandOutputTarget(group.messages, callStepId) },
                            live = liveStep?.takeIf { live -> live.kind == LiveStepKind.TOOL && toolSteps.any { it.id == live.targetId } },
                            fileBatch = if (collapsePlan == null && index == steps.lastIndex) tailToolExecFileBatch else null,
                        )
                        asks.answered.forEach { AskUserAnsweredCard(it) }
                        branches.resolved.forEach { BranchPlanResolvedView(it) }
                        if (!secretReceiptsLead) {
                            secrets.receipts.forEach { receipt ->
                                key("inline_secret_receipt", receipt.toolCallId) { SecretInputReceiptCard(receipt) }
                            }
                        }
                        if (secretOutputActions != null) {
                            secrets.cards.forEach { card ->
                                key("inline_secret_card", card.toolCallId, card.slot.name) {
                                    SecretOutputCardView(card, secretOutputActions(card))
                                }
                            }
                        }
                        // 生成中画布卡紧跟创建它的步骤；结束后改由正文下方的本轮产物区展示。
                        if (isGenerating) CanvasInvocationCards(step.steps, inline = true)
                    }
                    is PipelineStep.Content -> {
                        // 流式正文属于本组最后一条助手消息，且若提供了流式目标 ID，必须与之匹配才套用流式内容。
                        val streamingTarget = isGenerating &&
                            step.messageId == finalAssistantId &&
                            (streamingMessageId == null || streamingMessageId == step.messageId)
                        val displayContent = if (streamingTarget) {
                            streamingContent.ifEmpty { step.content }
                        } else step.content
                        val sourceMessage = pipelineContentOwner(group.messages, step)
                        val segment = contentSegments.getOrPut(step.messageId.ifEmpty { "content:$index" }, ::movableContentSegment)
                        segment(
                            ContentSegmentArgs(
                                content = displayContent,
                                isStreaming = streamingTarget,
                                showStreamingCursor = renderPlan.showContentCursor,
                                fontSize = fontSize,
                                onContentChange = sourceMessage?.let { msg ->
                                    onMessageContentChange?.let { handler -> { content: String -> handler(msg.id, content) } }
                                } ?: onContentChange,
                                sourceMessageId = sourceMessage?.id ?: group.messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id,
                                desktopContextActions = assistantDesktopMenuActions,
                            ),
                        )
                    }
                    is PipelineStep.SessionRecord -> SessionRecordRows(step.message)
                }
            }
        }
        if (collapsePlan == null) {
            allSteps.forEachIndexed { index, step -> renderStep(index, step, allSteps) }
        } else {
            val expandedSteps = remember(collapsePlan) { collapsePlan.processSteps + collapsePlan.finalContent }
            // 本次组合亲眼看着这一轮跑完时，过程先以展开态出现再动画收起；翻看历史时直接是收起态。
            val processVisibility = remember { MutableTransitionState(sawLiveTurn.value || processExpanded) }
            SideEffect { processVisibility.targetState = processExpanded }
            // 过程步骤随摘要行纵向展开、收起，最终正文始终留在下方原位，不随切换重建。
            AnimatedVisibility(visibleState = processVisibility, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                Column { collapsePlan.processSteps.forEachIndexed { index, step -> renderStep(index, step, expandedSteps) } }
            }
            renderStep(expandedSteps.lastIndex, collapsePlan.finalContent, expandedSteps)
            // 过程折叠时仍需保留尚未销毁的可用保密输出卡（如新生成的密码/令牌），展开过程后由步骤内联展示避免重复。
            if (secretOutputActions != null) {
                val activeCollapsedSecrets = remember(secretOutputCards) {
                    secretOutputCards.filter { it.slot.state == com.promenar.infinity.domain.secret.SecretSlotState.AVAILABLE }
                }
                AnimatedVisibility(
                    visible = !processExpanded && activeCollapsedSecrets.isNotEmpty(),
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Column {
                        activeCollapsedSecrets.forEach { card ->
                            key("collapsed_secret_card", card.toolCallId, card.slot.name) {
                                SecretOutputCardView(card, secretOutputActions(card))
                            }
                        }
                    }
                }
            }
        }
        if (collapsePlan == null && standaloneStreamingFileBatch != null) {
            if (allSteps.lastOrNull() is PipelineStep.Content) {
                Spacer(Modifier.height(8.dp))
            }
            LiveFileEditBatchRows(
                rows = standaloneStreamingFileBatch.rows,
                onOpenChange = {},
                modifier = Modifier.flowTrace(FlowTracePosition(false, false), live = true),
            )
        }
        val showLiveTail = isGenerating && !hasPendingApproval && !liveFileEditOwnsTail &&
            liveStep?.kind != LiveStepKind.APPROVAL && liveStep?.kind != LiveStepKind.QUESTION
        val immediateLiveTailExit = shouldExitLiveTailImmediately(isGenerating, liveStep, liveFileEditOwnsTail)
        val footerOwner = footerContent?.let { pipelineContentOwner(group.messages, it) }
        if (footerOwner == null) {
            LiveTailSlot(
                visible = showLiveTail,
                liveStep = liveStep,
                immediateExit = immediateLiveTailExit,
            )
        }
        val allStepsForCanvas = remember(allSteps) {
            allSteps.filterIsInstance<PipelineStep.ToolExec>().flatMap { it.steps }
        }
        val turnMessageIds = remember(stableMessages) { stableMessages.map { it.id }.toSet() }
        if (!isGenerating) CanvasInvocationCards(
            allStepsForCanvas,
            messageIds = turnMessageIds,
        )
        if (footerOwner != null) {
            val lastMsg = footerOwner
            val platformUiActions = LocalPlatformUiActions.current
            val timestamp = remember(lastMsg.createdAt) {
                java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(lastMsg.createdAt))
            }
            val modelDisplayName = if (lastMsg.modelId.isNullOrBlank()) "" else {
                modelDisplayNames[lastMsg.modelId]?.takeIf(String::isNotBlank)
                    ?: lastMsg.modelId.substringAfter("::", lastMsg.modelId)
            }
            val providerName = lastMsg.modelId?.substringBefore("::", "")
                ?.takeIf(String::isNotBlank)
                ?.let(providerDisplayNames::get)
            // 统计只在打开浮卡时计算，列表渲染时每个气泡只保留一个轻量工厂。
            val statsFactory = remember(stableMessages, modelDisplayName, providerName, lastMsg.createdAt) {
                {
                    GenerationStatsCardModel(
                        modelName = modelDisplayName,
                        providerName = providerName,
                        generatedAt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                            .format(java.util.Date(lastMsg.createdAt)),
                        summary = summarizeGenerationStats(stableMessages),
                    )
                }
            }
            val memoryOwner = if (onOpenTurnMemory == null) null
                else group.assistantMessages.lastOrNull { it.turnMemory != null || it.id in turnGraphStates }
            val branchTargetId = group.messages.lastOrNull()?.id ?: lastMsg.id
            val liveTailVisibleInFooter = showLiveTail && resolveLiveTailContent(liveStep) != LiveTailContent.NONE
            val footerSlotVisible = !isGenerating || liveTailVisibleInFooter
            val footerMinHeight = resolveAssistantFooterMinHeight(
                isGenerating = isGenerating,
                lastStepIsContent = allSteps.lastOrNull() is PipelineStep.Content,
            )
            // 已有正文时将生成中尾部状态位与完成态操作行合入同一槽位；被新思考/工具行接管时零帧交接，避免缩高动画与新行叠出列表上下晃动。
            val footerVisibility = remember(group.messages.firstOrNull()?.id) {
                MutableTransitionState(footerSlotVisible)
            }
            SideEffect { footerVisibility.targetState = footerSlotVisible }
            AnimatedVisibility(
                visibleState = footerVisibility,
                enter = InfinityMotion.expandIn,
                exit = if (immediateLiveTailExit) ExitTransition.None else InfinityMotion.shrinkOut,
            ) {
                AnimatedContent(
                    targetState = isGenerating,
                    transitionSpec = {
                        (fadeIn(tween(InfinityMotion.DurationMedium)) togetherWith fadeOut(tween(InfinityMotion.DurationFadeOut)))
                            .using(SizeTransform(clip = false))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = footerMinHeight),
                    contentAlignment = Alignment.TopStart,
                    label = "assistantFooterSlot",
                ) { generating ->
                    if (generating) {
                        // 用 wrapContentHeight(Alignment.Top) 阻断外层 44dp minHeight 向下传播，
                        // 保持点阵保持原 36dp 轨道内的垂直对齐位置，同时外层仍占满 44dp 实现零跳变淡换。
                        Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top)) {
                            LiveTailSlot(
                                visible = true,
                                liveStep = liveStep,
                                inlineInFooter = true,
                            )
                        }
                    } else {
                        AssistantActionRow(
                            modelDisplayName = modelDisplayName,
                            timestamp = timestamp,
                            isGenerating = false,
                            animateVisibility = false,
                            memoryState = memoryOwner?.turnMemory,
                            graphState = memoryOwner?.let { turnGraphStates[it.id] },
                            onOpenMemory = memoryOwner?.let { owner -> onOpenTurnMemory?.let { open -> { open(owner.id) } } },
                            stats = statsFactory,
                            onCopy = { onCopy?.invoke(replyCopyText) ?: platformUiActions.copyToClipboard(replyCopyText) },
                            onReadAloud = onReadAloud?.let { handler -> { handler(lastMsg.id, replyCopyText) } },
                            readAloudPhase = readAloudPhase,
                            onCopyAllProcess = allProcessCopyText?.let { text ->
                                { onCopy?.invoke(text) ?: platformUiActions.copyToClipboard(text) }
                            },
                            onRegenerate = onRegenerate?.let { handler -> { handler(lastMsg.id) } },
                            onBranch = onBranch?.let { handler -> { handler(branchTargetId) } },
                            onDelete = onDelete?.let { handler -> { handler(lastMsg.id) } },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
    }
    if (useReadingCard) {
        Surface(
            shape = InfinityShapeTokens.ListGroup,
            color = if (darkSurface) LocalDeckSurfaces.current.dialogContainer.copy(alpha = 0.78f)
            else InfinityPureWhite.copy(alpha = 0.82f),
            border = BorderStroke(
                0.6.dp,
                if (darkSurface) InfinityPureWhite.copy(alpha = 0.09f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
            modifier = modifier.fillMaxWidth().testTag("CHAT_ASSISTANT_WALLPAPER_CARD"),
        ) {
            Box(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                turnBody()
            }
        }
    } else {
        turnBody()
    }

    // ── 错误信息 ──
    val lastMsg = group.messages.lastOrNull()
    if (lastMsg != null && (lastMsg.isError || lastMsg.errorMessage != null)) {
        val notice = remember(lastMsg.errorMessage) {
            historicalGenerationFailureNotice(lastMsg.errorMessage)
        }
        val resolved = remember(notice) { GenerationFailureNotice.resourceTemplate(notice) }
        val tailnetKind = remember(notice) { GenerationFailureNotice.tailnetKind(notice) }
        val emptyReply = remember(notice) { GenerationFailureNotice.isEmptyReply(notice) }
        val visualKind = remember(notice) { GenerationFailureNotice.visualKind(notice) }
        val prefersSwitchModel = remember(notice) { GenerationFailureNotice.prefersSwitchModel(notice) }
        val noticeDetail = notice.detail
        ErrorMessageSegment(
            messageId = lastMsg.id,
            text = stringResource(resolved.resource, *resolved.args.toTypedArray()),
            detail = if (noticeDetail != null) stringResource(Res.string.generation_failure_provider_detail, noticeDetail) else null,
            httpStatus = notice.httpStatus,
            errorCode = notice.errorCode,
            rawDiagnostic = notice.rawDiagnostic,
            visualKind = visualKind,
            prefersSwitchModel = prefersSwitchModel,
            fontSize = fontSize,
            onDelete = onDelete,
            tailnetKind = tailnetKind,
            emptyReply = emptyReply,
            actions = failureActions,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ErrorMessageSegment(
    messageId: String,
    text: String,
    fontSize: Int,
    onDelete: ((String) -> Unit)?,
    detail: String? = null,
    httpStatus: Int? = null,
    errorCode: String? = null,
    rawDiagnostic: String? = null,
    visualKind: FailureVisualKind = FailureVisualKind.GENERAL,
    prefersSwitchModel: Boolean = false,
    tailnetKind: TailnetFailureKind? = null,
    emptyReply: Boolean = false,
    actions: GenerationFailureActions? = null,
) {
    val platformUiActions = LocalPlatformUiActions.current
    var showMenu by remember { mutableStateOf(false) }
    var rawExpanded by rememberSaveable(messageId) { mutableStateOf(false) }
    var copiedRaw by remember(messageId) { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val statusIcon = when (visualKind) {
        FailureVisualKind.QUOTA -> Icons.Rounded.AccountBalanceWallet
        FailureVisualKind.AUTH -> Icons.Rounded.VpnKey
        FailureVisualKind.NETWORK -> Icons.Rounded.CloudOff
        FailureVisualKind.TIMEOUT -> Icons.Rounded.Schedule
        FailureVisualKind.RATE_LIMIT -> Icons.Rounded.Speed
        FailureVisualKind.LIMIT -> Icons.Rounded.DataUsage
        FailureVisualKind.POLICY -> Icons.Rounded.Shield
        FailureVisualKind.TAILNET -> Icons.Rounded.WifiOff
        FailureVisualKind.GENERAL -> Icons.Rounded.ErrorOutline
    }
    val diagnosticBody = remember(rawDiagnostic, httpStatus, errorCode, detail) {
        rawDiagnostic?.takeIf { it.isNotBlank() }
            ?: if (httpStatus != null || !errorCode.isNullOrBlank()) {
                listOfNotNull(
                    httpStatus?.let { "HTTP $it" },
                    errorCode?.takeIf { it.isNotBlank() }?.let { "code $it" },
                    detail,
                ).joinToString("\n").ifBlank { null }
            } else {
                null
            }
    }
    val hasRawSection = diagnosticBody != null
    val httpLabel = if (httpStatus != null) stringResource(Res.string.chat_failure_http_meta, httpStatus) else null
    val nonBlankErrorCode = errorCode?.takeIf { it.isNotBlank() }
    val errorCodeLabel = if (nonBlankErrorCode != null) stringResource(Res.string.chat_failure_code_meta, nonBlankErrorCode) else null
    val rawDetailsLabel = stringResource(Res.string.chat_failure_raw_details)
    val diagnosticCopyHeader = listOfNotNull(httpLabel, errorCodeLabel).joinToString(" / ").ifBlank { rawDetailsLabel }
    val rawHeaderLabel = listOfNotNull(httpLabel, errorCodeLabel).joinToString(" $InfinityMetaSeparator ").ifBlank { rawDetailsLabel }
    val toggleCd = if (hasRawSection) {
        stringResource(
            if (rawExpanded) Res.string.chat_failure_toggle_collapse_cd else Res.string.chat_failure_toggle_expand_cd,
        )
    } else {
        null
    }
    val copyText = if (hasRawSection) {
        stringResource(if (copiedRaw) Res.string.chat_failure_copied else Res.string.chat_failure_copy_raw)
    } else {
        null
    }
    LaunchedEffect(copiedRaw) {
        if (copiedRaw) {
            delay(1_800)
            copiedRaw = false
        }
    }

    Box(modifier = Modifier.padding(top = InfinitySpacing.Small)) {
        InfinityInlineFailureStrip(
            icon = statusIcon,
            title = text,
            modifier = Modifier
                .testTag(UiTags.CHAT_FAILURE_CARD)
                // 长按或鼠标右键只弹菜单，不铺按压涟漪；菜单从按住或右键光标位置长出。
                .infinityMenuTouch(menuTouch)
                .infinityContextClickable(
                    interactionSource = null,
                    indication = null,
                    touch = menuTouch,
                    pointerHand = false,
                    onClick = {},
                    onLongClick = { showMenu = true },
                ),
            detail = detail,
            detailTestTag = UiTags.CHAT_FAILURE_PROVIDER_DETAIL,
            titleFontSize = (fontSize - 2).coerceAtLeast(10).sp,
            detailFontSize = (fontSize - 4).coerceAtLeast(10).sp,
            rawMetaLabel = if (hasRawSection) httpLabel else null,
            rawToggleLabel = if (hasRawSection) rawDetailsLabel else null,
            rawToggleContentDescription = toggleCd,
            rawToggleTestTag = if (hasRawSection) UiTags.CHAT_FAILURE_RAW_TOGGLE else null,
            rawExpanded = rawExpanded,
            onToggleRawExpanded = if (hasRawSection) {
                { rawExpanded = !rawExpanded }
            } else {
                null
            },
            rawHeaderLabel = if (hasRawSection) rawHeaderLabel else null,
            rawPayload = diagnosticBody,
            rawPanelTestTag = UiTags.CHAT_FAILURE_RAW_PANEL,
            rawCopyLabel = copyText,
            rawCopied = copiedRaw,
            rawCopyTestTag = UiTags.CHAT_FAILURE_RAW_COPY,
            onCopyRaw = if (hasRawSection) {
                {
                    platformUiActions.copyToClipboard("$diagnosticCopyHeader\n${diagnosticBody.orEmpty()}")
                    copiedRaw = true
                }
            } else {
                null
            },
            footerActions = if (actions != null) {
                {
                    when {
                        tailnetKind != null -> TailnetFailureActionRow(tailnetKind, actions)
                        emptyReply -> EmptyReplyActionRow(actions)
                        else -> StandardFailureActionRow(prefersSwitchModel, actions)
                    }
                }
            } else {
                null
            },
        )
        MessageContextMenu(
            expanded = showMenu,
            onDismiss = { showMenu = false },
            touch = menuTouch,
            onCopy = { platformUiActions.copyToClipboard(listOfNotNull(text, detail, diagnosticBody).joinToString("\n")) },
            onDelete = {
                onDelete?.invoke(messageId)
                showMenu = false
            },
        )
    }
}

/** 失败消息下方的操作；由聊天页提供，预览与历史组为 null。 */
data class GenerationFailureActions(
    val onRetry: () -> Unit,
    val onSwitchModel: () -> Unit,
    val onOpenTailscaleSettings: (() -> Unit)?,
)

/** 内网失败气泡下的处理方式。 */
internal enum class TailnetFailureAction { RETRY, SWITCH_MODEL, ENABLE, LOGIN, SETTINGS }

/** [row] 为底栏紧凑操作钮，从左到右排列、最后一个是主操作；[menu] 为行尾“⋯”菜单项，为空时不显示菜单。 */
internal data class TailnetFailureActions(val row: List<TailnetFailureAction>, val menu: List<TailnetFailureAction>)

/**
 * 最多两个紧凑操作钮并排，主操作在右；其余处理方式收进行尾“⋯”，避免三个按钮撑宽底栏。
 * 每种失败都同时提供重试与换用公网模型；有 Tailscale 设置入口时，开启、登录或设置也必须可达。
 */
internal fun tailnetFailureActions(kind: TailnetFailureKind, hasSettings: Boolean): TailnetFailureActions {
    val fix = when (kind) {
        TailnetFailureKind.DISABLED -> TailnetFailureAction.ENABLE
        TailnetFailureKind.NEEDS_LOGIN -> TailnetFailureAction.LOGIN
        TailnetFailureKind.UNREACHABLE -> null
    }
    return when {
        fix != null && hasSettings -> TailnetFailureActions(
            row = listOf(TailnetFailureAction.RETRY, fix),
            menu = listOf(TailnetFailureAction.SWITCH_MODEL),
        )
        else -> TailnetFailureActions(
            row = listOf(TailnetFailureAction.SWITCH_MODEL, TailnetFailureAction.RETRY),
            menu = if (kind == TailnetFailureKind.UNREACHABLE && hasSettings) listOf(TailnetFailureAction.SETTINGS) else emptyList(),
        )
    }
}

@Composable
private fun TailnetFailureActionRow(kind: TailnetFailureKind, actions: GenerationFailureActions) {
    val openSettings = actions.onOpenTailscaleSettings
    val layout = tailnetFailureActions(kind, hasSettings = openSettings != null)
    var menuExpanded by remember { mutableStateOf(false) }
    fun onClickOf(action: TailnetFailureAction): () -> Unit = when (action) {
        TailnetFailureAction.RETRY -> actions.onRetry
        TailnetFailureAction.SWITCH_MODEL -> actions.onSwitchModel
        TailnetFailureAction.ENABLE, TailnetFailureAction.LOGIN, TailnetFailureAction.SETTINGS -> openSettings ?: {}
    }
    Row(
        modifier = Modifier.testTag(UiTags.CHAT_TAILNET_FAILURE_ACTIONS),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        layout.row.forEachIndexed { index, action ->
            InfinityStripActionButton(
                text = stringResource(action.labelRes()),
                onClick = onClickOf(action),
                emphasized = index == layout.row.lastIndex,
                modifier = Modifier.testTag(action.testTag()),
            )
        }
        if (layout.menu.isNotEmpty()) {
            Box {
                InfinityIconButton(
                    onClick = { menuExpanded = true },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.tailnet_failure_more_cd),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    minWidth = 188.dp,
                ) {
                    layout.menu.forEach { action ->
                        InfinityMenuItem(
                            text = { Text(stringResource(action.labelRes())) },
                            leadingIcon = { Icon(action.menuIcon(), contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onClickOf(action)()
                            },
                            modifier = Modifier.testTag(action.testTag()),
                        )
                    }
                }
            }
        }
    }
}

/** 空回复失败没有正文，也就没有底部操作行；在失败条底栏右对齐给出重试与换模型，主操作在右。 */
@Composable
private fun EmptyReplyActionRow(actions: GenerationFailureActions) {
    Row(
        modifier = Modifier.testTag(UiTags.CHAT_EMPTY_REPLY_ACTIONS),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityStripActionButton(
            text = stringResource(Res.string.exec_steer_empty_reply_switch_model),
            onClick = actions.onSwitchModel,
            emphasized = false,
            modifier = Modifier.testTag(UiTags.CHAT_EMPTY_REPLY_SWITCH_MODEL),
        )
        InfinityStripActionButton(
            text = stringResource(Res.string.exec_steer_empty_reply_retry),
            onClick = actions.onRetry,
            emphasized = true,
            modifier = Modifier.testTag(UiTags.CHAT_EMPTY_REPLY_RETRY),
        )
    }
}

/** 标准失败条底栏动作组：余额/鉴权/参数类主推「换模型」，网络/超时/限流类主推「重试」，主操作始终在右。 */
@Composable
private fun StandardFailureActionRow(
    prefersSwitchModel: Boolean,
    actions: GenerationFailureActions,
) {
    Row(
        modifier = Modifier.testTag(UiTags.CHAT_FAILURE_ACTIONS),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (prefersSwitchModel) {
            InfinityStripActionButton(
                text = stringResource(Res.string.chat_failure_retry),
                onClick = actions.onRetry,
                emphasized = false,
                modifier = Modifier.testTag(UiTags.CHAT_FAILURE_RETRY),
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.chat_failure_switch_model),
                onClick = actions.onSwitchModel,
                emphasized = true,
                modifier = Modifier.testTag(UiTags.CHAT_FAILURE_SWITCH_MODEL),
            )
        } else {
            InfinityStripActionButton(
                text = stringResource(Res.string.chat_failure_switch_model),
                onClick = actions.onSwitchModel,
                emphasized = false,
                modifier = Modifier.testTag(UiTags.CHAT_FAILURE_SWITCH_MODEL),
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.chat_failure_retry),
                onClick = actions.onRetry,
                emphasized = true,
                modifier = Modifier.testTag(UiTags.CHAT_FAILURE_RETRY),
            )
        }
    }
}

private fun TailnetFailureAction.labelRes(): StringResource = when (this) {
    TailnetFailureAction.RETRY -> Res.string.tailnet_failure_action_retry
    TailnetFailureAction.SWITCH_MODEL -> Res.string.tailnet_failure_action_switch_model
    TailnetFailureAction.ENABLE -> Res.string.tailnet_failure_action_enable
    TailnetFailureAction.LOGIN -> Res.string.tailnet_failure_action_login
    TailnetFailureAction.SETTINGS -> Res.string.tailnet_failure_action_settings
}

private fun TailnetFailureAction.testTag(): String = when (this) {
    TailnetFailureAction.RETRY -> UiTags.CHAT_TAILNET_FAILURE_RETRY
    TailnetFailureAction.SWITCH_MODEL -> UiTags.CHAT_TAILNET_FAILURE_SWITCH
    TailnetFailureAction.ENABLE -> UiTags.CHAT_TAILNET_FAILURE_ENABLE
    TailnetFailureAction.LOGIN -> UiTags.CHAT_TAILNET_FAILURE_LOGIN
    TailnetFailureAction.SETTINGS -> UiTags.CHAT_TAILNET_FAILURE_SETTINGS
}

private fun TailnetFailureAction.menuIcon(): ImageVector = when (this) {
    TailnetFailureAction.RETRY -> Icons.Rounded.Refresh
    TailnetFailureAction.SWITCH_MODEL -> Icons.Rounded.SwapHoriz
    TailnetFailureAction.ENABLE, TailnetFailureAction.LOGIN, TailnetFailureAction.SETTINGS -> Icons.Rounded.Settings
}

// ─────────────────────────────────────────────────────────────────
//  Pipeline 步骤构建
// ─────────────────────────────────────────────────────────────────

internal sealed class PipelineStep {
    data class Thinking(
        val reasoning: String,
        val messageId: String = "",
    ) : PipelineStep()

    data class ToolExec(
        val steps: List<ExecutionStep>,
        val isExecuting: Boolean,
        /** 本轮是否仍在进行（生成中或等待审批）；结束后未完成的调用显示为已中断。 */
        val isTurnActive: Boolean = true,
    ) : PipelineStep()

    data class Content(
        val content: String,
        val messageId: String = "",
    ) : PipelineStep()

    /** 会话消息发送记录或自动处理暂停标记，按写入位置显示在本轮中。 */
    data class SessionRecord(val message: Message) : PipelineStep()
}

/** 正文的展示来源由消息 ID 定位，缺失来源时不猜测其它消息。 */
internal fun pipelineContentOwner(messages: List<Message>, content: PipelineStep.Content): Message? =
    messages.lastOrNull { it.role == MessageRole.ASSISTANT && it.id == content.messageId }

internal data class PipelineRenderPlan(
    val steps: List<PipelineStep>,
    val showContentCursor: Boolean
)

internal fun buildPipelineRenderPlan(
    messages: List<Message>,
    isGenerating: Boolean,
    hasStreamingContent: Boolean,
    hasPendingApproval: Boolean = false,
    streamingMessageId: String? = null,
): PipelineRenderPlan {
    val finalAssistant = messages.lastOrNull { it.role == MessageRole.ASSISTANT }
    // 正文已开始流式到达但尚未落盘且流式目标匹配本条助手消息时，才在正文位置补一个占位，排在它发起的工具之前。
    val matchesStreamingTarget = finalAssistant != null &&
        (streamingMessageId == null || streamingMessageId == finalAssistant.id)
    val streamingPlaceholderId = finalAssistant
        ?.takeIf { isGenerating && hasStreamingContent && matchesStreamingTarget && it.content.isBlank() }
        ?.id
    val steps = buildPipelineSteps(messages, streamingPlaceholderId).map { step ->
        if (step is PipelineStep.ToolExec) step.copy(
            isExecuting = isGenerating && finalAssistant != null && toolInvocations(step.steps).any { invocation ->
                !invocation.complete && (invocation.call?.timestamp ?: 0) > 0 &&
                    invocation.call?.id?.startsWith("${finalAssistant.id}::") == true
            },
            // 审批通过后的调用在生成任务外执行，审批请求清除前本轮仍算进行中。
            isTurnActive = isGenerating || hasPendingApproval,
        ) else step
    }

    // 生成指示挂在哪一步由进行中元素（见 resolveLiveStep）决定。
    return PipelineRenderPlan(
        steps = steps,
        showContentCursor = false
    )
}

/** 预览与测试未提供会话阶段时，按本组消息内容推断进行中元素。 */
internal fun previewLiveStep(group: PipelineGroup, isGenerating: Boolean, streamingContent: String): LiveStep? =
    if (!isGenerating || group.isUser || group.isNotice) null
    else resolveLiveStep(group.messages, LiveTurnSignals(phase = null, isGenerating = true, hasStreamingContent = streamingContent.isNotEmpty()))

// ── 工具内容嗅探：覆盖 JSON 代码块、裸 JSON、分隔符文本、XML 四种格式 ──
// 只认工具信封字段；name、query 等普通数据字段很常见，按它们嗅探会把正文里的 JSON 删掉并虚构出成批未完成调用。
private val TOOL_CONTENT_SNIFFER = Regex(
    """(?:
        ```(?:json)?\s*\n?\{[\s\S]*?"(?:tool_name|tool_call_id|tool|function|arguments)"[\s\S]*?\}\s*\n?```
        |\{[^}]*"(?:tool_name|tool_call_id)"[^}]*\}
        |---\s*(?:工具|tool|search)?\s*(?:调用|执行)?\s*结果\s*[：:]
        |<(?:tool_call|function_call|function_name)[\s\S]*?/>
    )""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.COMMENTS)
)

private fun hasInlineToolData(content: String): Boolean =
    TOOL_CONTENT_SNIFFER.containsMatchIn(content)

internal fun stripToolArtifacts(content: String): String {
    var clean = content
    clean = TOOL_CONTENT_SNIFFER.replace(clean, "")
    return clean.trim()
}

private fun buildSyntheticExecutionSteps(
    toolCalls: List<String>,
    toolResults: List<String>
): List<ExecutionStep> {
    if (toolCalls.isEmpty() && toolResults.isEmpty()) return emptyList()

    val steps = mutableListOf<ExecutionStep>()
    val identity = "${toolCalls.hashCode()}-${toolResults.hashCode()}"

    toolCalls.forEachIndexed { index, args ->
        val toolName = inferredToolName(ExecutionStep("source", "tool_call", toolArgs = args, timestamp = 0))

        steps.add(
            ExecutionStep(
                id = "synthetic-tool-$identity-$index",
                type = "tool_call",
                toolName = toolName,
                toolArgs = args,
                timestamp = 0
            )
        )
    }

    toolResults.forEachIndexed { index, result ->
        steps.add(
            ExecutionStep(
                id = "synthetic-result-$identity-$index",
                type = if (result.contains("error", ignoreCase = true)) "error" else "tool_result",
                content = result,
                timestamp = 0
            )
        )
    }

    return steps
}

private fun extractSyntheticExecutionSteps(content: String): List<ExecutionStep> {
    val jsonPattern = Regex("""\{[^{}]*"(?:tool_name|tool_call_id|tool|function|arguments)"[^{}]*\}""")
    val separatorPattern = Regex("""---\s*(?:工具|tool|search)?\s*(?:调用|执行)?\s*结果\s*[：:]""", RegexOption.IGNORE_CASE)

    val toolCalls = jsonPattern.findAll(content).map { it.value }.toList()
    val toolResults = separatorPattern.split(content).drop(1).map { it.trim() }

    return buildSyntheticExecutionSteps(toolCalls, toolResults)
}

/**
 * 展示副本中的调用步骤 id 形如 `消息id::原始步骤id`，工具调用 id 也被改写；
 * 完整输出页按原始记录定位，因此从所属消息取回持久化的工具调用 id。返回 (消息 id, 工具调用 id)。
 */
internal fun commandOutputTarget(messages: List<Message>, callStepId: String): Pair<String, String>? {
    val messageId = callStepId.substringBefore("::", "").takeIf(String::isNotEmpty) ?: return null
    val toolCallId = messages.firstOrNull { it.id == messageId }?.executionSteps
        ?.firstOrNull { it.id == unscopedStepId(callStepId) }?.toolCallId
    return toolCallId?.takeIf(String::isNotBlank)?.let { messageId to it }
}

/** 消息只在展示副本中限定作用域，避免跨工具轮次复用调用 ID 时混淆真实调用。 */
/** 界面按消息限定的步骤 id 还原为执行时登记的原始 id；消息 id 不含 `::`。 */
internal fun unscopedStepId(id: String): String = id.substringAfter("::", id)

private fun scopedToolSteps(messageId: String, steps: List<ExecutionStep>): List<ExecutionStep> =
    toolInvocations(steps).flatMapIndexed { index, invocation ->
        invocation.steps.map { step ->
            step.copy(id = "$messageId::${step.id}", toolCallId = "$messageId::invocation-$index")
        }
    }

/** 建立 `scopedToolSteps` 之后的步骤 ID 到原始 `toolCallId` 的映射，供内联保密回执与输出卡准确匹配发起调用。 */
internal fun rawToolCallIdMap(messages: List<Message>): Map<String, String> = buildMap {
    messages.forEach { msg ->
        msg.executionSteps.orEmpty().forEach { step ->
            val rawId = step.toolCallId?.takeIf(String::isNotBlank) ?: return@forEach
            put("${msg.id}::${step.id}", rawId)
            put(step.id, rawId)
        }
        msg.toolCalls.orEmpty().forEach { call ->
            put("${msg.id}::secret-${call.id}", call.id)
            put("${msg.id}::secret-${call.id}-result", call.id)
            put("secret-${call.id}", call.id)
            put("secret-${call.id}-result", call.id)
        }
    }
}

/**
 * 同一条助手消息按“思考 → 正文 → 工具”排列：模型先说明再发起调用，正在运行的工具出现在那句话下方。
 * [streamingPlaceholderId] 为正文尚未落盘的流式目标消息，在其正文位置放一个空占位。
 */
private fun buildPipelineSteps(messages: List<Message>, streamingPlaceholderId: String? = null): List<PipelineStep> {
    val steps = mutableListOf<PipelineStep>()
    for ((messageIndex, msg) in messages.withIndex()) {
        val followingTools = messages.subList(messageIndex + 1, messages.size)
            .takeWhile { it.role == MessageRole.TOOL || it.isSessionTimelineRecord }
            .filter { it.role == MessageRole.TOOL }
        val knownToolNames = buildMap {
            followingTools.forEach { tool ->
                if (!tool.toolCallId.isNullOrBlank() && !tool.name.isNullOrBlank()) put(tool.toolCallId, tool.name)
            }
            msg.executionSteps.orEmpty().forEach { execution ->
                if (!execution.toolCallId.isNullOrBlank()) inferredToolName(execution)?.let { put(execution.toolCallId, it) }
            }
            msg.toolCalls.orEmpty().forEach { put(it.id, it.name) }
        }
        if (msg.isSessionTimelineRecord) {
            steps.add(PipelineStep.SessionRecord(msg))
            continue
        }
        if (msg.role == MessageRole.ASSISTANT) {
            // 1. 推理 → Thinking step
            if (!msg.reasoning.isNullOrBlank()) {
                steps.add(PipelineStep.Thinking(reasoning = msg.reasoning!!, messageId = msg.id))
            }

            // 2. 正文 → Content step（含工具内容嗅探）
            if (msg.content.isNotBlank()) {
                // 渲染层最后防线：对 content 做工具特征检测
                if (hasInlineToolData(msg.content)) {
                    // 结构化执行事件是权威来源；正文嗅探仅兼容缺少执行事件的历史消息。
                    val hasStructuredTools = msg.executionSteps.orEmpty().any {
                        it.type == "tool_call" || it.type == "tool_result" || it.type == "error"
                    }
                    if (!hasStructuredTools) {
                        val syntheticSteps = scopedToolSteps(msg.id, extractSyntheticExecutionSteps(msg.content))
                        if (syntheticSteps.isNotEmpty()) steps.add(PipelineStep.ToolExec(
                            steps = syntheticSteps,
                            isExecuting = false,
                        ))
                    }
                    // 清洗后的剩余正文（移除工具 JSON/XML 部分）
                    val cleanContent = stripToolArtifacts(msg.content)
                    if (cleanContent.isNotBlank()) {
                        steps.add(PipelineStep.Content(content = cleanContent, messageId = msg.id))
                    }
                } else {
                    steps.add(PipelineStep.Content(content = msg.content, messageId = msg.id))
                }
            } else if (msg.id == streamingPlaceholderId) {
                steps.add(PipelineStep.Content(content = "", messageId = msg.id))
            }

            // 3. 工具执行 → ToolExec step
            val executionSteps = msg.executionSteps.orEmpty() + askUserSyntheticSteps(msg, followingTools) + secretSyntheticSteps(msg, followingTools)
            if (executionSteps.isNotEmpty()) {
                val namedSteps = executionSteps.map { execution ->
                    execution.copy(toolName = execution.toolName?.takeIf(String::isNotBlank)
                        ?: knownToolNames[execution.toolCallId] ?: inferredToolName(execution))
                }
                val scoped = scopedToolSteps(msg.id, namedSteps)
                if (scoped.isNotEmpty()) steps.add(PipelineStep.ToolExec(steps = scoped, isExecuting = false))
            }
        }
        // TOOL 消息的内容已经在 executionSteps 中展示，此处跳过
    }

    val merged = mutableListOf<PipelineStep>()
    steps.forEach { step ->
        val previous = merged.lastOrNull()
        if (step is PipelineStep.ToolExec && previous is PipelineStep.ToolExec) {
            merged[merged.lastIndex] = previous.copy(steps = previous.steps + step.steps)
        } else merged.add(step)
    }
    return merged
}

/**
 * 思考计时的进程内记录：起点按消息记第一次看到思考的时刻，结束时记下时长。
 * 会话页离开后组合被销毁，靠它让回来时继续计时；进程重启后没有记录，只显示“已思考”。
 */
internal class ThinkingClock(private val capacity: Int = 64) {
    private val starts = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>) = size > capacity
    }
    private val durations = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>) = size > capacity
    }

    @Synchronized fun start(key: String, now: Long): Long = starts.getOrPut(key) { now }

    @Synchronized fun finish(key: String, now: Long) {
        if (key in durations) return
        starts[key]?.let { durations[key] = (now - it).coerceAtLeast(0) }
    }

    @Synchronized fun duration(key: String): Long? = durations[key]

    /** 直接写入一段已结束思考的时长，覆盖已有记录；视觉实验室用它给脚本消息定下思考时长。 */
    @Synchronized fun record(key: String, durationMs: Long) {
        durations[key] = durationMs.coerceAtLeast(0)
    }

    /** 清掉某条消息的起点与时长；视觉实验室重放同一条脚本消息前调用，计时从这次出现重新开始。 */
    @Synchronized fun reset(key: String) {
        starts.remove(key)
        durations.remove(key)
    }

    companion object {
        val shared = ThinkingClock()
    }
}

// ─────────────────────────────────────────────────────────────────
//  ThinkingTrace — 紧凑思考指示器（气泡内联版本）
// ─────────────────────────────────────────────────────────────────

@Composable
internal fun ThinkingTrace(
    reasoning: String,
    isGenerating: Boolean,
    fontSize: Int,
    modifier: Modifier = Modifier,
    elapsedMs: Long? = null,
    initiallyExpanded: Boolean = false,
    /** 计时按此键（消息 id）记在进程内，离开会话再回来不从零开始；为空时只按本次组合计时。 */
    clockKey: String? = null,
    /** 思考进行中时标题前动画的阶段；为 null 时按流式。 */
    livePhase: com.promenar.infinity.ui.common.motion.GenerationMotionPhase? = null,
    trace: FlowTracePosition? = null,
) {
    var internalExpanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    var measuredElapsed by remember(clockKey) { mutableStateOf(clockKey?.let(ThinkingClock.shared::duration)) }
    // 本次组合是否亲眼看到思考进行：只有这样结束时刻才可信；不在场时结束的不补记，避免把离开的时间算进去。
    var sawThinking by remember(clockKey) { mutableStateOf(false) }
    LaunchedEffect(isGenerating, clockKey) {
        fun now() = PlatformMonotonicClock.elapsedRealtimeMs()
        if (isGenerating) {
            sawThinking = true
            val start = clockKey?.let { ThinkingClock.shared.start(it, now()) } ?: now()
            try {
                // 标题只显示到秒：按整秒边界每秒刷新一次。
                while (true) {
                    val elapsed = now() - start
                    measuredElapsed = elapsed
                    delay(1_000L - elapsed.mod(1_000L))
                }
            } finally {
                measuredElapsed = now() - start
            }
        } else if (clockKey != null) {
            if (sawThinking) ThinkingClock.shared.finish(clockKey, now())
            ThinkingClock.shared.duration(clockKey)?.let { measuredElapsed = it }
        }
    }
    val seconds = (elapsedMs ?: measuredElapsed)?.coerceAtLeast(0)?.div(1_000)?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
    val summary = when {
        isGenerating -> stringResource(Res.string.live_step_thinking_elapsed, liveClockText((seconds ?: 0).toLong()))
        seconds != null -> pluralStringResource(Res.plurals.chat_step_thought_duration, seconds, seconds)
        else -> stringResource(Res.string.chat_step_thought)
    }
    val previewRate = remember { ThinkingRateHolder() }
    Column(modifier = modifier.fillMaxWidth().testTag(UiTags.CHAT_THINKING_TRACE)
        .flowTrace(trace, live = isGenerating, expanded = internalExpanded)) {
        CompactStepRow(
            segments = listOf(summary),
            icon = Icons.Rounded.CheckCircle,
            active = isGenerating,
            fontSize = fontSize,
            expanded = internalExpanded,
            state = stringResource(if (internalExpanded) Res.string.common_state_expanded else Res.string.common_state_collapsed),
            tag = UiTags.CHAT_THINKING_TOGGLE,
            clickLabel = stringResource(if (internalExpanded) Res.string.common_cd_collapse else Res.string.common_cd_expand),
            onClick = { internalExpanded = !internalExpanded },
            shimmerSpeed = { thinkingShimmerSpeed(previewRate.value) },
            preview = if (isGenerating) {{ ThinkingPreview(reasoning, previewRate) }} else null,
            // 思考行本身就是进行中的一步：生成动画挂在标题前。
            leading = when {
                isGenerating -> {{ LiveStepLeading(livePhase ?: com.promenar.infinity.ui.common.motion.GenerationMotionPhase.STREAM) }}
                trace != null -> {{ FlowTraceGlyph(Icons.Rounded.Psychology) }}
                else -> null
            },
        )
        AnimatedVisibility(
            visible = internalExpanded && reasoning.isNotBlank(),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            val ruleColor = MaterialTheme.colorScheme.outlineVariant
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = ExpandedStepBottomPadding).testTag(UiTags.CHAT_THINKING_CONTENT)) {
                Box(Modifier.matchParentSize()) {
                    Spacer(Modifier.width(2.dp).fillMaxHeight().background(ruleColor))
                }
                MarkdownText(
                    markdown = reasoning,
                    fontSize = InfinityTypography.bodySmall.fontSize.value.toInt(),
                    overrideColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    showCursor = false,
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp),
                )
            }
        }
    }
}

/** 可见操作行 36dp，按钮使用独立的 48dp 触控区域。 */
@Composable
internal fun AssistantActionRow(
    modelDisplayName: String,
    timestamp: String,
    isGenerating: Boolean,
    onCopy: () -> Unit,
    /** 可选前置「绘制画面」主色图标按钮（由剧场正文消息传入，纳入同一 48dp 无底纹等距栅格，避免外部拼接与负出血重叠）。 */
    onVisualize: (() -> Unit)? = null,
    visualizeContentDescription: String? = null,
    onReadAloud: (() -> Unit)? = null,
    readAloudPhase: ReadAloudPhase = ReadAloudPhase.IDLE,
    onRegenerate: (() -> Unit)? = null,
    onBranch: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onSelectText: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    extraMenuItems: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** 完成态折叠后，在“更多”菜单中提供复制全部过程；为 null 时不显示该项。 */
    onCopyAllProcess: (() -> Unit)? = null,
    /** 生成统计工厂，打开浮卡时才调用；为 null 时模型名与时间不可点击。生成进行中整行不显示，因此不会弹出。 */
    stats: (() -> GenerationStatsCardModel)? = null,
    /** 本轮的记忆写入状态，显示在模型名之前；为 null 时不显示。 */
    memoryState: TurnMemoryState? = null,
    /** 本轮的图谱抽取状态；记忆已记入或未写入记忆时取代记忆状态显示。 */
    graphState: com.promenar.infinity.data.rag.TurnGraphState? = null,
    onOpenMemory: (() -> Unit)? = null,
    /** 为 false 时交由外层统一页脚槽位控制切换过渡，不再嵌套第二次显隐动画。 */
    animateVisibility: Boolean = true,
) {
    val content: @Composable () -> Unit = {
        val haptics = LocalInfinityHaptics.current
        var showMore by remember { mutableStateOf(false) }
        var showStats by remember { mutableStateOf(false) }
        // 锚点坐标只在打开浮卡时读取，用普通引用持有，滚动时不触发重组。
        val statsAnchor = remember { StatsAnchorHolder() }
        val metaStyle = InfinityTypography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().height(36.dp).testTag("CHAT_ASSISTANT_ACTIONS")) {
                Row(
                    modifier = Modifier.align(Alignment.Center).layout { measurable, constraints ->
                        val bleed = (if (onVisualize != null) 15.dp else 17.5.dp).roundToPx()
                        val row = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + bleed, maxWidth = constraints.maxWidth + bleed))
                        layout(constraints.maxWidth, row.height) { row.placeRelative(-bleed, 0) }
                    }.fillMaxWidth().wrapContentHeight(unbounded = true).height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onVisualize != null) {
                        InfinityIconButton(
                            onClick = { haptics.perform(InfinityHapticEvent.CONFIRM); onVisualize() },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = visualizeContentDescription,
                            modifier = Modifier.size(48.dp).testTag("THEATER_ASSISTANT_VISUALIZE"),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    InfinityIconButton(
                        onClick = { haptics.perform(InfinityHapticEvent.CONFIRM); onCopy() },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        contentDescription = stringResource(Res.string.chat_action_copy),
                        modifier = Modifier.size(48.dp).testTag("CHAT_ASSISTANT_COPY"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    if (onReadAloud != null) {
                        val readAloudDesc = stringResource(
                            when (readAloudPhase) {
                                ReadAloudPhase.IDLE -> Res.string.chat_action_read_aloud
                                ReadAloudPhase.LOADING -> Res.string.chat_action_cancel_read_aloud
                                ReadAloudPhase.PLAYING -> Res.string.chat_action_stop_read_aloud
                            },
                        )
                        InfinityIconButton(
                            onClick = { haptics.perform(InfinityHapticEvent.CONFIRM); onReadAloud() },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = readAloudDesc,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("CHAT_ASSISTANT_READ_ALOUD"),
                        ) {
                            AnimatedContent(
                                targetState = readAloudPhase,
                                transitionSpec = { InfinityMotion.fadeThrough() },
                                contentAlignment = Alignment.Center,
                                label = "assistant_read_aloud_icon",
                            ) { phase ->
                                when (phase) {
                                    ReadAloudPhase.IDLE -> Icon(
                                        Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    ReadAloudPhase.LOADING -> InfinityCircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    ReadAloudPhase.PLAYING -> Icon(
                                        Icons.Rounded.StopCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (onRegenerate != null) {
                        InfinityIconButton(
                            onClick = { haptics.perform(InfinityHapticEvent.CONFIRM); onRegenerate() },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = stringResource(Res.string.chat_action_regenerate),
                            modifier = Modifier.size(48.dp).testTag("CHAT_ASSISTANT_REGENERATE"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    Box {
                        InfinityIconButton(
                            onClick = { showMore = true },
                            enabled = onBranch != null || onDelete != null || onCopyAllProcess != null ||
                                onSelectText != null || onEdit != null || extraMenuItems != null,
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = stringResource(Res.string.chat_step_more_actions),
                            modifier = Modifier.size(48.dp).testTag("CHAT_ASSISTANT_MORE"),
                        ) {
                            Icon(Icons.Rounded.MoreHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        InfinityDropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                            if (onSelectText != null) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.chat_action_select_text)) },
                                    leadingIcon = { Icon(Icons.Rounded.TextFields, null, modifier = Modifier.size(18.dp)) },
                                    onClick = { onSelectText(); showMore = false },
                                )
                            }
                            if (onEdit != null) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.chat_action_edit)) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp)) },
                                    onClick = { onEdit(); showMore = false },
                                )
                            }
                            if (extraMenuItems != null) {
                                extraMenuItems { showMore = false }
                            }
                            if (onCopyAllProcess != null) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.turn_collapse_copy_all_process)) },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag(TURN_COPY_ALL_PROCESS_TAG),
                                    haptic = InfinityHapticEvent.CONFIRM,
                                    onClick = { onCopyAllProcess(); showMore = false },
                                )
                            }
                            if (onBranch != null) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.chat_action_branch)) },
                                    leadingIcon = { Icon(Icons.Rounded.ForkRight, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_BRANCH),
                                    onClick = { onBranch(); showMore = false },
                                )
                            }
                            if (onDelete != null) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.chat_action_delete), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                                    onClick = { onDelete(); showMore = false },
                                )
                            }
                        }
                    }
                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val footerStatus = TurnFooterStatus(memoryState, graphState)
                        val memoryLabel = footerStatus.label()
                        // 宽度不足时记忆状态只保留图标：时间始终完整，模型名其次，最后才是状态文字。
                        val memoryTextFits = memoryLabel != null && turnMemoryTextFits(
                            maxWidth = maxWidth, style = metaStyle, memoryLabel = memoryLabel,
                            modelDisplayName = modelDisplayName, timestamp = timestamp,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            if (!footerStatus.isEmpty && onOpenMemory != null) {
                                // “本轮记忆”面板由各轮共用，点按时把这一轮状态的位置交给面板。
                                val sharedMemoryAnchor = LocalChatPopoverAnchors.current?.turnMemory
                                val memoryAnchor = rememberInfinityPopoverAnchor()
                                TurnMemoryStatusLabel(
                                    footerStatus,
                                    onClick = {
                                        if (sharedMemoryAnchor?.consumeRecentDismiss() != true) {
                                            sharedMemoryAnchor?.pointAt(memoryAnchor)
                                            onOpenMemory()
                                        }
                                    },
                                    modifier = Modifier.infinityPopoverAnchor(memoryAnchor),
                                    showText = memoryTextFits,
                                )
                                Text(InfinityMetaSeparator, style = metaStyle, modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {})
                            }
                            val statsLabel = stringResource(Res.string.generation_stats_open_action)
                            Box(
                                modifier = if (stats != null) {
                                    Modifier.onGloballyPositioned { statsAnchor.coordinates = it }
                                } else Modifier,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                                        .then(
                                            if (stats != null) {
                                                val statsPress = remember { MutableInteractionSource() }
                                                Modifier.dimOnPress(statsPress)
                                                    .clickable(interactionSource = statsPress, indication = null, onClickLabel = statsLabel,
                                                        role = androidx.compose.ui.semantics.Role.Button) { showStats = true }
                                                    .testTag(UiTags.CHAT_ASSISTANT_STATS_TRIGGER)
                                            } else Modifier,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (modelDisplayName.isNotBlank()) {
                                        Text(
                                            text = modelDisplayName,
                                            style = metaStyle,
                                            modifier = Modifier.weight(1f, fill = false).testTag(UiTags.CHAT_ASSISTANT_MODEL_METADATA),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(InfinityMetaSeparator, style = metaStyle, modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics {})
                                    }
                                    Text(
                                        timestamp,
                                        style = metaStyle.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.testTag(UiTags.CHAT_ASSISTANT_TIME_METADATA),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                if (showStats && stats != null) {
                                    val model = remember { stats() }
                                    val anchorBounds = remember {
                                        statsAnchor.coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.let {
                                            androidx.compose.ui.unit.IntRect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
                                        }
                                    }
                                    GenerationStatsPopup(
                                        model = model,
                                        anchorBoundsInWindow = anchorBounds,
                                        onDismissRequest = { showStats = false },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (animateVisibility) {
        // 独立使用时生成结束后操作行淡入展开，重新生成时立即收起，不在流式输出期间占位。
        AnimatedVisibility(
            visible = !isGenerating,
            enter = fadeIn(tween(InfinityMotion.DurationMedium, delayMillis = InfinityMotion.DurationFadeOut)) +
                expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)),
            exit = ExitTransition.None,
        ) {
            content()
        }
    } else if (!isGenerating) {
        content()
    }
}

/** 记忆状态文字、模型名（至少保留一段）与时间能否在 [maxWidth] 内同时排下。 */
@Composable
private fun turnMemoryTextFits(
    maxWidth: androidx.compose.ui.unit.Dp,
    style: androidx.compose.ui.text.TextStyle,
    memoryLabel: String,
    modelDisplayName: String,
    timestamp: String,
): Boolean {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    return remember(maxWidth, style, memoryLabel, modelDisplayName, timestamp, density) {
        fun width(text: String) = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
        val separator = width(InfinityMetaSeparator) + 8.dp
        val model = if (modelDisplayName.isBlank()) 0.dp else minOf(width(modelDisplayName), 72.dp) + separator
        // 图标、间距与左右内边距见 TurnMemoryStatusLabel。
        24.dp + width(memoryLabel) + separator + model + width(timestamp) <= maxWidth
    }
}

private class StatsAnchorHolder {
    var coordinates: androidx.compose.ui.layout.LayoutCoordinates? = null
}

@Composable
private fun toolSummaryCompletedText(part: ToolSummaryPart): String {
    // 媒体调用全部失败时没有产出，只写动作名，失败数由后缀给出。
    if (part.count == 0) return stringResource(toolActionNameRes(part.action))
    val resId = when (part.action) {
        ToolSummaryAction.COMMAND -> Res.plurals.chat_step_command_done
        ToolSummaryAction.WEB_SEARCH -> if (part.count == 1) Res.plurals.chat_step_web_search_once else Res.plurals.chat_step_web_search_done
        ToolSummaryAction.WEB_READ -> Res.plurals.chat_step_web_read_done
        ToolSummaryAction.BROWSER -> Res.plurals.chat_step_browser_done
        ToolSummaryAction.FILE_READ -> Res.plurals.chat_step_file_read_done
        ToolSummaryAction.FILE_EDIT -> Res.plurals.chat_step_file_edit_done
        ToolSummaryAction.FILE_TRANSFER -> Res.plurals.chat_step_file_transfer_done
        ToolSummaryAction.KNOWLEDGE_SEARCH -> Res.plurals.chat_step_knowledge_done
        ToolSummaryAction.MEMORY_SEARCH -> Res.plurals.chat_step_memory_done
        ToolSummaryAction.MEMORY_WRITE -> Res.plurals.chat_step_memory_write_done
        ToolSummaryAction.IMAGE -> Res.plurals.chat_step_image_done
        ToolSummaryAction.SPEECH -> Res.plurals.chat_step_speech_done
        ToolSummaryAction.MUSIC -> Res.plurals.chat_step_music_done
        ToolSummaryAction.MEDIA_VIEW -> Res.plurals.chat_step_media_view_done
        ToolSummaryAction.MEDIA_FETCH -> Res.plurals.chat_step_media_fetch_done
        ToolSummaryAction.PLAN -> Res.plurals.chat_step_plan_done
        ToolSummaryAction.TIME -> Res.plurals.chat_step_time_done
        ToolSummaryAction.CALCULATE -> Res.plurals.chat_step_calculate_done
        ToolSummaryAction.PET -> Res.plurals.chat_step_pet_done
        ToolSummaryAction.THEATER -> Res.plurals.chat_step_theater_done
        ToolSummaryAction.SCHEDULE -> Res.plurals.chat_step_schedule_done
        ToolSummaryAction.SKILL -> Res.plurals.chat_step_skill_done
        ToolSummaryAction.SUBAGENT -> Res.plurals.chat_step_subagent_done
        ToolSummaryAction.SECRET -> Res.plurals.chat_step_secret_done
        ToolSummaryAction.OTHER -> Res.plurals.chat_step_other_done
    }
    return pluralStringResource(resId, part.count, part.count)
}

@Composable
internal fun toolFriendlyName(toolName: String?): String = stringResource(toolActionNameRes(toolSummaryAction(toolName)))

private fun toolActionNameRes(action: ToolSummaryAction): StringResource = when (action) {
    ToolSummaryAction.COMMAND -> Res.string.chat_step_command_name
    ToolSummaryAction.WEB_SEARCH -> Res.string.chat_step_web_search_name
    ToolSummaryAction.WEB_READ -> Res.string.chat_step_web_read_name
    ToolSummaryAction.BROWSER -> Res.string.chat_step_browser_name
    ToolSummaryAction.FILE_READ -> Res.string.chat_step_file_read_name
    ToolSummaryAction.FILE_EDIT -> Res.string.chat_step_file_edit_name
    ToolSummaryAction.FILE_TRANSFER -> Res.string.chat_step_file_transfer_name
    ToolSummaryAction.KNOWLEDGE_SEARCH -> Res.string.chat_step_knowledge_name
    ToolSummaryAction.MEMORY_SEARCH -> Res.string.chat_step_memory_name
    ToolSummaryAction.MEMORY_WRITE -> Res.string.chat_step_memory_write_name
    ToolSummaryAction.IMAGE -> Res.string.chat_step_image_name
    ToolSummaryAction.SPEECH -> Res.string.chat_step_speech_name
    ToolSummaryAction.MUSIC -> Res.string.chat_step_music_name
    ToolSummaryAction.MEDIA_VIEW -> Res.string.chat_step_media_view_name
    ToolSummaryAction.MEDIA_FETCH -> Res.string.chat_step_media_fetch_name
    ToolSummaryAction.PLAN -> Res.string.chat_step_plan_name
    ToolSummaryAction.TIME -> Res.string.chat_step_time_name
    ToolSummaryAction.CALCULATE -> Res.string.chat_step_calculate_name
    ToolSummaryAction.PET -> Res.string.chat_step_pet_name
    ToolSummaryAction.THEATER -> Res.string.chat_step_theater_name
    ToolSummaryAction.SCHEDULE -> Res.string.chat_step_schedule_name
    ToolSummaryAction.SKILL -> Res.string.chat_step_skill_name
    ToolSummaryAction.SUBAGENT -> Res.string.chat_step_subagent_name
    ToolSummaryAction.SECRET -> Res.string.chat_step_secret_name
    ToolSummaryAction.OTHER -> Res.string.chat_step_other_name
}

@Composable
internal fun toolGroupSummaryText(summary: ToolGroupSummary): String {
    if (summary.status == ToolSummaryStatus.PENDING) {
        return pluralStringResource(Res.plurals.chat_step_pending_count, summary.pendingCount, summary.pendingCount)
    }
    if (summary.status == ToolSummaryStatus.INTERRUPTED) {
        return pluralStringResource(Res.plurals.chat_step_interrupted_count, summary.pendingCount, summary.pendingCount)
    }
    val runningAction = summary.runningAction
    if (runningAction != null) {
        return stringResource(when (runningAction) {
            ToolSummaryAction.COMMAND -> Res.string.chat_step_command_running
            ToolSummaryAction.WEB_SEARCH -> Res.string.chat_step_web_search_running
            ToolSummaryAction.WEB_READ -> Res.string.chat_step_web_read_running
            ToolSummaryAction.BROWSER -> Res.string.chat_step_browser_running
            ToolSummaryAction.FILE_READ -> Res.string.chat_step_file_read_running
            ToolSummaryAction.FILE_EDIT -> Res.string.chat_step_file_edit_running
            ToolSummaryAction.FILE_TRANSFER -> Res.string.chat_step_file_transfer_running
            ToolSummaryAction.KNOWLEDGE_SEARCH -> Res.string.chat_step_knowledge_running
            ToolSummaryAction.MEMORY_SEARCH -> Res.string.chat_step_memory_running
            ToolSummaryAction.MEMORY_WRITE -> Res.string.chat_step_memory_write_running
            ToolSummaryAction.IMAGE -> Res.string.chat_step_image_running
            ToolSummaryAction.SPEECH -> Res.string.chat_step_speech_running
            ToolSummaryAction.MUSIC -> Res.string.chat_step_music_running
            ToolSummaryAction.MEDIA_VIEW -> Res.string.chat_step_media_view_running
            ToolSummaryAction.MEDIA_FETCH -> Res.string.chat_step_media_fetch_running
            ToolSummaryAction.PLAN -> Res.string.chat_step_plan_running
            ToolSummaryAction.TIME -> Res.string.chat_step_time_running
            ToolSummaryAction.CALCULATE -> Res.string.chat_step_calculate_running
            ToolSummaryAction.PET -> Res.string.chat_step_pet_running
            ToolSummaryAction.THEATER -> Res.string.chat_step_theater_running
            ToolSummaryAction.SCHEDULE -> Res.string.chat_step_schedule_running
            ToolSummaryAction.SKILL -> Res.string.chat_step_skill_running
            ToolSummaryAction.SUBAGENT -> Res.string.chat_step_subagent_running
            ToolSummaryAction.SECRET -> Res.string.chat_step_secret_running
            ToolSummaryAction.OTHER -> Res.string.chat_step_other_running
        })
    }
    if (summary.useGenericSummary || summary.parts.isEmpty()) {
        return pluralStringResource(Res.plurals.chat_step_other_done, summary.count, summary.count)
    }
    val separator = stringResource(Res.string.chat_step_summary_separator)
    return summary.parts.map { toolSummaryCompletedText(it) }.joinToString(separator)
}

@Composable
private fun stepDurationText(durationMs: Long): String = if (durationMs < 1_000) {
    pluralStringResource(Res.plurals.chat_step_duration_ms, durationMs.toInt(), durationMs)
} else {
    pluralStringResource(
        Res.plurals.chat_step_duration_seconds,
        (durationMs / 1_000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        String.format(java.util.Locale.ROOT, "%.1f", durationMs / 1_000.0),
    )
}

// ─────────────────────────────────────────────────────────────────
//  InlineToolRow — 工具摘要与按需展开的调用详情
// ─────────────────────────────────────────────────────────────────

/** 步骤展开内容的底部留白。 */
internal val ExpandedStepBottomPadding = 8.dp

@Composable
internal fun InlineToolRow(
    steps: List<ExecutionStep>,
    isExecuting: Boolean,
    fontSize: Int,
    initiallyExpanded: Boolean = false,
    /** 由调用步骤 id 取回完整输出页所需的 (消息 id, 工具调用 id)；取不到时不显示入口。 */
    commandOutputTarget: (callStepId: String) -> Pair<String, String>? = { null },
    /** 本轮是否仍在进行；为 false 时未完成的调用显示为已中断而不是等待处理。 */
    turnActive: Boolean = true,
    /** 本行持有本轮唯一的进行中元素时非 null：标题前显示工具阶段的生成动画，标题后显示从调用起算的计时。 */
    live: LiveStep? = null,
    /** 连续文件编辑的实时批次视图；活跃期间逐行列出文件名与滚动增删行数，全部完成后平滑折叠回单行汇总。 */
    liveFileEditBatch: LiveFileEditBatchState? = null,
    trace: FlowTracePosition? = null,
) {
    var isExpanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val stableSteps = rememberStableExecutionSteps(steps)
    val invocations = remember(stableSteps) { toolInvocations(stableSteps) }
    // 审批通过后的调用不在生成任务内执行，以实时输出通道判断它是否正在运行。
    val liveKeys = LocalToolLiveOutput.current?.activeKeys?.collectAsState()?.value.orEmpty()
    val liveInvocations = activeToolOutputs(invocations, liveKeys)
    val liveRunning = liveInvocations.isNotEmpty()
    val executing = isExecuting || liveRunning
    val liveEditActive = liveFileEditBatch?.isLiveBatch == true
    val pureLiveEditMode = liveEditActive && liveFileEditBatch?.isPureFileEditStep == true
    val mixedLiveEditMode = liveEditActive && liveFileEditBatch?.isPureFileEditStep == false
    // 混合工具组尾部存在活跃文件编辑批次时，上方汇总行仅保留前置非编辑工具，避免被“正在修改文件…”覆盖。
    val summaryInvocations = remember(invocations, mixedLiveEditMode, liveFileEditBatch?.trailingInvocationCount) {
        if (mixedLiveEditMode) invocations.dropLast((liveFileEditBatch?.trailingInvocationCount ?: 0).coerceAtMost(invocations.size))
        else invocations
    }
    val summary = remember(summaryInvocations, executing, turnActive, mixedLiveEditMode) {
        toolGroupDisplaySummary(summaryInvocations, executing && !mixedLiveEditMode, turnActive)
    }
    val fileChanges = remember(summaryInvocations) { toolGroupFileChanges(summaryInvocations) }
    val runtimeChanges = remember(invocations) { toolGroupRuntimeChanges(invocations) }
    var openedChange by remember { mutableStateOf<com.promenar.infinity.data.model.FileChangeSummary?>(null) }
    val showFileTitle = fileChanges.isNotEmpty() && summary.runningAction == null &&
        summary.status != ToolSummaryStatus.PENDING && summary.status != ToolSummaryStatus.INTERRUPTED
    val stateSummaries = invocations.mapNotNull(::stateToolSummary).map { stateToolSummaryText(it) }
    val stateOnly = stateSummaries.size == invocations.size && stateSummaries.isNotEmpty()
    val memoryChanges = remember(invocations) { invocations.mapNotNull(::memoryChange) }
    // 只有记忆写入时用逐条“已记住”行代替摘要，混合工具时追加在摘要下方。
    val memoryOnly = memoryChanges.isNotEmpty() && memoryChanges.size == invocations.size
    // 只有浏览器调用时逐条显示“打开网页 · 主机”等步骤行，点按打开浏览器。
    val browserSteps = remember(invocations) { invocations.mapNotNull(::browserStep) }
    val browserOnly = browserSteps.isNotEmpty() && browserSteps.size == invocations.size
    // 知识检索逐条显示结果数，点按打开检索详情；混合工具时追加在摘要下方。
    val knowledgeSteps = remember(invocations) { invocations.mapNotNull(::knowledgeSearchStep) }
    val knowledgeOnly = knowledgeSteps.isNotEmpty() && knowledgeSteps.size == invocations.size
    val jobLabels = LocalBackgroundJobLabels.current
    // 只有一条命令在跑时，摘要直接说它在做什么或在等哪个后台任务。
    val runningCommand = if (summary.runningAction == ToolSummaryAction.COMMAND) {
        summaryInvocations.singleOrNull { !it.complete }?.let { commandStepLabel(it.name, it.call?.toolArgs, jobLabels) }
    } else null
    val runningCommandText = if (runningCommand != null) runningCommandText(runningCommand) else null
    // 单个计划或任务查看调用：摘要直接说明这次改了什么、任务处于什么状态。
    val singleInvocation = summaryInvocations.singleOrNull()
    val singleJobCard = if (singleInvocation != null) rememberJobCardModel(singleInvocation) else null
    val cardSummaryText = toolCardSummaryText(summaryInvocations, jobLabels)
    val summaryHasJobElapsed = cardSummaryText != null && singleJobCard?.elapsedSeconds != null
    val summaryDurationText = if (summary.failedCount == 0 && summary.runningAction == null && !summaryHasJobElapsed && summary.durationMs != null) {
        stepDurationText(summary.durationMs)
    } else null
    val segments = buildList<CharSequence> {
        if (stateSummaries.isNotEmpty()) add(stateSummaries.joinToString("，"))
        // 文件改动只来自成功的文件工具：全是文件编辑时标题直接给出文件与行数，混合工具时作为补充段。
        if (!stateOnly && (!showFileTitle || !summary.isFileEditOnly)) add(runningCommandText ?: cardSummaryText ?: toolGroupSummaryText(summary))
        if (showFileTitle) add(com.promenar.infinity.ui.chat.diff.fileChangesStyledTitle(fileChanges))
        if (summary.backgroundedCount > 0 && summary.runningAction == null) add(stringResource(Res.string.tool_card_job_state_backgrounded))
        else if (summaryDurationText != null) add(summaryDurationText)
    }
    val activeOpenedChange = openedChange
    if (activeOpenedChange != null) {
        com.promenar.infinity.ui.chat.diff.FileChangeDiffSheet(activeOpenedChange, onDismissRequest = { openedChange = null })
    }
    val rowLive = live?.takeUnless { liveEditActive }
    val liveStartedAt = rowLive?.startedAt
    val lastLiveEditRows = remember { arrayOfNulls<List<LiveFileEditRowState>>(1) }
    if (liveFileEditBatch != null && liveFileEditBatch.rows.isNotEmpty()) {
        lastLiveEditRows[0] = liveFileEditBatch.rows
    }
    val animateEditCollapse = com.promenar.infinity.ui.common.rememberStreamAnimationsEnabled() == true &&
        !androidx.compose.ui.platform.LocalInspectionMode.current
    Column(
        modifier = Modifier.fillMaxWidth().flowTrace(
            trace,
            live = liveEditActive || rowLive != null || summary.status == ToolSummaryStatus.RUNNING,
            expanded = isExpanded,
            failed = summary.failedCount > 0,
        ),
    ) {
        // 逐条显示的工具没有标题行，进行中时在上方单独显示动画与计时。
        val tickerLive = rowLive?.takeIf { memoryOnly || browserOnly || knowledgeOnly }
        // 收起时仍需绘制最后一帧计时，用普通引用保留上一次的进行中步骤，不触发重组。
        val lastTicker = remember { arrayOfNulls<LiveStep>(1) }
        if (tickerLive != null) lastTicker[0] = tickerLive
        AnimatedVisibility(visible = tickerLive != null, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            (tickerLive ?: lastTicker[0])?.let { LiveToolTicker(it) }
        }
        if (memoryOnly) MemoryChangeRows(memoryChanges) else if (browserOnly) BrowserStepRows(browserSteps, fontSize)
        else if (knowledgeOnly) KnowledgeSearchStepRows(knowledgeSteps, fontSize) else {
            // 纯文件编辑批次在活跃态逐行呈现文件名与异向滚动计数，全部改完后平滑折叠成单行汇总。
            AnimatedContent(
                targetState = pureLiveEditMode,
                transitionSpec = {
                    if (!animateEditCollapse) {
                        (EnterTransition.None togetherWith ExitTransition.None)
                            .using(SizeTransform(clip = false))
                    } else {
                        (fadeIn(tween(InfinityMotion.DurationMedium)) togetherWith
                            fadeOut(tween(InfinityMotion.DurationFadeOut)))
                            .using(
                                SizeTransform(clip = true) { _, _ ->
                                    tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)
                                },
                            )
                    }
                },
                contentAlignment = Alignment.TopStart,
                label = "inlineFileEditBatchCollapse",
            ) { showLiveRows ->
                if (showLiveRows) {
                    val rows = liveFileEditBatch?.rows ?: lastLiveEditRows[0].orEmpty()
                    LiveFileEditBatchRows(
                        rows = rows,
                        onOpenChange = { openedChange = it },
                    )
                } else {
                    CompactStepRow(
                        segments = segments,
                        icon = Icons.Rounded.CheckCircle,
                        active = summary.status == ToolSummaryStatus.RUNNING,
                        fontSize = fontSize,
                        expanded = isExpanded,
                        state = stringResource(if (isExpanded) Res.string.common_state_expanded else Res.string.common_state_collapsed),
                        clickLabel = stringResource(if (isExpanded) Res.string.common_cd_collapse else Res.string.common_cd_expand),
                        tag = if (stateOnly) com.promenar.infinity.ui.testing.UiTags.CHAT_STATE_SUMMARY else "CHAT_TOOL_TOGGLE",
                        failureText = if (summary.failedCount > 0) pluralStringResource(Res.plurals.chat_step_failed_count, summary.failedCount, summary.failedCount) else null,
                        onClick = { isExpanded = !isExpanded },
                        leading = when {
                            rowLive != null -> {{ LiveStepLeading(rowLive.motionPhase) }}
                            trace != null -> {{ FlowTraceGlyph(if (singleInvocation != null) toolStepIcon(singleInvocation.name) else Icons.Rounded.Timeline) }}
                            else -> null
                        },
                        trailing = if (liveStartedAt != null) {{ LiveStepTrailing(liveStartedAt) }} else null,
                    )
                }
            }
            AnimatedVisibility(
                visible = mixedLiveEditMode,
                enter = if (animateEditCollapse) InfinityMotion.expandIn else EnterTransition.None,
                exit = if (animateEditCollapse) InfinityMotion.shrinkOut else ExitTransition.None,
            ) {
                val rows = liveFileEditBatch?.rows ?: lastLiveEditRows[0].orEmpty()
                LiveFileEditBatchRows(
                    rows = rows,
                    onOpenChange = { openedChange = it },
                )
            }
        }
        // 关键数据变化不随详情折叠，避免用户错过。
        if (runtimeChanges.isNotEmpty()) RuntimeChangesNotice(runtimeChanges)
        if (!memoryOnly && memoryChanges.isNotEmpty()) MemoryChangeRows(memoryChanges)
        if (!knowledgeOnly) knowledgeSteps.filter { it.data != null }.takeIf { it.isNotEmpty() }?.let { KnowledgeSearchStepRows(it, fontSize) }
        // 子代理分组卡始终跟在摘要下方，随轮次一起折叠。
        invocations.filter { it.name == com.promenar.infinity.data.subagent.SubagentLimits.TOOL_NAME }.forEach { invocation ->
            invocation.call?.id?.let { stepId -> key("subagent", stepId) { SubagentGroupCard(unscopedStepId(stepId)) } }
        }
        AnimatedVisibility(visible = isExpanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            // 展开内容底部 8dp，与流水线块间 8dp 合计 16dp，与段落间距一致。
            val liveIds = remember(executing, liveInvocations) {
                if (executing) liveInvocations.mapNotNullTo(HashSet()) { it.call?.id } else emptySet()
            }
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = ExpandedStepBottomPadding).testTag("CHAT_TOOL_DETAILS"), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                invocations.forEach { invocation ->
                    val liveStepId = invocation.call?.id?.takeIf { it in liveIds }?.let(::unscopedStepId)
                    key(invocation.steps.firstOrNull()?.id) {
                        ToolInvocationCard(
                            invocation = invocation,
                            jobLabels = jobLabels,
                            commandOutputTarget = commandOutputTarget,
                            turnActive = turnActive,
                            liveStepId = liveStepId,
                            onOpenChange = { openedChange = it },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 单次工具调用的详情卡，统一由 [ToolStepCard] 承载：标题行给出工具与状态，摘要标签给出用户关心的结果，
 * 正文依工具取媒体、命令输出、计划、字段表或原文。生图与查看媒体的原文只供模型阅读，收进“完整结果”。
 */
@Composable
private fun ToolInvocationCard(
    invocation: ToolInvocationPresentation,
    jobLabels: Map<String, String>,
    commandOutputTarget: (callStepId: String) -> Pair<String, String>?,
    turnActive: Boolean,
    liveStepId: String? = null,
    onOpenChange: (com.promenar.infinity.data.model.FileChangeSummary) -> Unit,
) {
    val liveState = rememberRunningToolLiveState(liveStepId)
    val openCommandOutput = rememberPlatformCommandOutputOpener()
    val commandStep = remember(invocation, jobLabels) { commandStepLabel(invocation.name, invocation.call?.toolArgs, jobLabels) }
    val heading = commandStep?.let { commandStepHeading(it) }
    val planCard = rememberPlanCardModel(invocation)
    val jobCard = if (planCard == null) rememberJobCardModel(invocation) else null
    val commandResult = remember(invocation, planCard, jobCard) {
        if (planCard != null || jobCard != null) null
        else invocation.results.firstOrNull { it.type != "error" && !it.content.isNullOrBlank() }
            ?.let { subagentCommandResult(invocation.name, it.content.orEmpty()) }
    }
    val outputTarget = remember(invocation) {
        invocation.call?.id?.takeIf { invocation.complete && invocation.isCommand }?.let(commandOutputTarget)
    }
    val openFullOutput: (() -> Unit)? = openCommandOutput?.let { opener ->
        outputTarget?.let { (messageId, callId) -> { opener(messageId, callId) } }
    }
    val waitLimit = commandStep?.waitLimitSeconds
    val action = toolSummaryAction(invocation.name)
    val arguments = invocation.call?.toolArgs
    val media = remember(invocation) { invocation.results.flatMap { it.media.orEmpty() } }
    val imageData = remember(invocation, action) {
        if (action == ToolSummaryAction.IMAGE) invocation.results.firstNotNullOfOrNull {
            com.promenar.infinity.data.model.ImageGenerationResultData.decode(it.data)
        } else null
    }
    val imageEdit = action == ToolSummaryAction.IMAGE && (imageData?.mode == "edit" || toolArgumentPresent(arguments, "images"))
    var fullResult by remember { mutableStateOf<ToolRawText?>(null) }
    val raw = remember(invocation) { toolRawText(arguments, invocation.results.mapNotNull { it.content?.takeIf(String::isNotBlank) }) }
    // 命令工具的结果不是结构化输出、而是纯文本时，按终端输出展示。
    val plainCommandOutput = remember(invocation, planCard, jobCard, commandResult) {
        if (planCard != null || jobCard != null || commandResult != null || action != ToolSummaryAction.COMMAND) null
        else invocation.results.filter { it.type != "error" }.mapNotNull { it.content?.takeIf(String::isNotBlank) }
            .takeIf { it.isNotEmpty() && it.none(::looksLikeJson) }?.joinToString("\n\n")
    }

    val waitLimitText = if (waitLimit != null) jobWaitLimitText(waitLimit) else null
    val commandSpec = when {
        jobCard != null -> rememberJobCardSpec(jobCard, onOpenFull = openFullOutput, waitLimit = waitLimitText)
        commandResult != null -> commandResultSpec(commandResult, invocation.durationMs, openFullOutput)
        plainCommandOutput != null -> commandResultSpec(SubagentCommandResult(plainCommandOutput, null), invocation.durationMs, openFullOutput)
        else -> null
    }
    val backgrounded = remember(invocation) { backgroundedJobId(invocation) != null }
    val tone = commandSpec?.tone ?: when {
        invocation.failed -> ToolStepTone.FAILED
        backgrounded -> ToolStepTone.NEUTRAL
        invocation.complete -> ToolStepTone.SUCCESS
        turnActive -> ToolStepTone.RUNNING
        else -> ToolStepTone.NEUTRAL
    }
    val invocationDurationMs = invocation.durationMs
    val status = commandSpec?.status ?: when {
        invocation.failed -> stringResource(Res.string.tool_card_job_state_failed)
        !invocation.complete -> stringResource(if (turnActive) Res.string.tool_card_job_state_running else Res.string.tool_card_job_state_interrupted)
        backgrounded -> stringResource(Res.string.tool_card_job_state_backgrounded)
        invocationDurationMs != null -> stepDurationText(invocationDurationMs)
        else -> stringResource(Res.string.tool_card_job_state_completed)
    }
    val summary = when (action) {
        ToolSummaryAction.IMAGE -> if (media.isEmpty() && imageData == null) emptyList()
            else mediaStepChips(remember(imageData, media) { imageGenerationFacts(imageData, media) }, viewed = false)
        ToolSummaryAction.MEDIA_VIEW -> if (media.isEmpty()) emptyList()
            else mediaStepChips(remember(media) { mediaViewFacts(media) }, viewed = true)
        else -> emptyList()
    }
    val title = when {
        imageEdit -> stringResource(Res.string.tool_step_image_edit_title)
        else -> toolFriendlyName(invocation.name)
    }
    ToolStepCard(
        tone = tone,
        status = status,
        icon = toolStepIcon(invocation.name),
        summary = summary,
        statusTag = if (commandSpec != null) COMMAND_STATUS_TAG else null,
        // 给模型的参数与结果原文不在卡内铺开：命令有完整输出页时进输出页，其余进“完整结果”面板。
        onOpenFull = (commandSpec?.onOpenFull ?: openFullOutput) ?: raw?.let { text -> { fullResult = text } },
        openFullLabel = if (commandSpec?.onOpenFull != null || openFullOutput != null) stringResource(Res.string.chat_tool_full_output) else null,
        footerMeta = commandSpec?.footerMeta,
        footerMetaColor = if (commandSpec?.footerFailed == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        footerActions = when {
            liveState != null -> { { EmbeddedToolLiveActions(liveState) } }
            commandSpec?.onStop != null -> { { JobStopButton(commandSpec.onStop) } }
            else -> null
        },
        modifier = if (jobCard != null) Modifier.testTag(JOB_CARD_TAG) else Modifier,
        title = {
            if (heading != null) {
                // 有短标题或能认出所操作的任务时，标题占主位，工具名退为小字。
                InfinityMetaLine(heading, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f), maxLines = 1)
            } else {
                ToolStepTitle(title, invocation.name)
            }
            if (invocation.ranInLinux) LinuxRuntimeChip()
        },
    ) {
        val invocationChanges = remember(invocation) { invocation.fileChanges }
        if (invocationChanges.isNotEmpty()) {
            com.promenar.infinity.ui.chat.diff.FileChangeList(invocationChanges, onOpen = onOpenChange)
        }
        val workspaceChanges = remember(invocation) { invocation.workspaceChanges }
        if (workspaceChanges != null) {
            com.promenar.infinity.ui.chat.diff.WorkspaceChangesList(workspaceChanges)
        }
        if (waitLimit != null && jobCard == null) {
            JobWaitProgress(waitLimit, startedAt = invocation.call?.timestamp, running = !invocation.complete,
                stepId = invocation.call?.id?.let(::unscopedStepId))
        }
        if (planCard != null) PlanToolCard(model = planCard)
        // 参数：生图只留提示词，查看媒体只留提问，命令只留命令本身，其余字段化为两行预览；
        // 文件编辑、子代理与保密输入输出由改动列表和专用卡说明，计划与任务操作的参数已在清单与标题里。
        val argumentsShown = planCard == null &&
            commandStep?.kind !in setOf(CommandStepKind.WAIT, CommandStepKind.STATUS, CommandStepKind.STOP) &&
            action !in setOf(ToolSummaryAction.FILE_EDIT, ToolSummaryAction.SUBAGENT, ToolSummaryAction.SECRET)
        when {
            !argumentsShown || arguments.isNullOrBlank() -> Unit
            action == ToolSummaryAction.IMAGE -> {
                val promptArg = toolArgumentText(arguments, "prompt")
                if (promptArg != null) ExpandableToolText(text = promptArg, collapsedLines = 2, arguments = true, code = false)
            }
            action == ToolSummaryAction.SPEECH -> {
                val textArg = toolArgumentText(arguments, "text")
                if (textArg != null) ExpandableToolText(text = textArg, collapsedLines = 2, arguments = true, code = false)
            }
            action == ToolSummaryAction.MUSIC -> {
                val promptArg = toolArgumentText(arguments, "prompt")
                if (promptArg != null) ExpandableToolText(text = promptArg, collapsedLines = 2, arguments = true, code = false)
            }
            action == ToolSummaryAction.MEDIA_VIEW -> {
                val questionArg = toolArgumentText(arguments, "question")
                if (questionArg != null) ExpandableToolText(text = questionArg, collapsedLines = 2, arguments = true, code = false)
            }
            action == ToolSummaryAction.COMMAND && commandStep?.kind != CommandStepKind.INPUT -> {
                val cmdArg = commandArgumentText(arguments)
                if (cmdArg != null) ExpandableToolText(text = cmdArg, collapsedLines = if (liveState != null) 1 else 3, arguments = true)
            }
            else -> {
                val fields = remember(arguments) { toolFieldRows(arguments) }
                if (fields != null) ToolArgumentsPreview(fields)
            }
        }
        val editInputPaths = if (imageEdit) imageData?.inputImages?.takeIf { it.isNotEmpty() } else null
        if (editInputPaths != null) {
            com.promenar.infinity.ui.media.ToolReferenceThumbnails(editInputPaths)
        }
        if (liveState != null) {
            EmbeddedToolLiveOutput(liveState.snapshot)
        } else if (commandSpec != null) {
            CommandOutputBox(commandSpec.output, commandSpec.emptyText, commandSpec.note)
        }
        invocation.results.forEach { result ->
            val resultMedia = result.media
            // 新结果以工作区媒体引用承载；旧数据仍从 data 字段取图片地址。
            val images = remember(result.data, resultMedia) {
                if (resultMedia.isNullOrEmpty()) extractToolImageModels(result.data) else emptyList()
            }
            if (!resultMedia.isNullOrEmpty()) {
                com.promenar.infinity.ui.media.ToolMediaList(media = resultMedia)
            }
            if (images.isNotEmpty()) {
                ChatImageGroup(
                    images = images,
                    description = stringResource(Res.string.chat_cd_tool_image),
                    singleModifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
                    singleScale = ContentScale.Fit,
                )
            }
            // 成功结果的文本是给模型的上下文，经“完整结果”查看；卡内只留错误说明。
            val errorText = if (result.type == "error") result.content?.takeIf(String::isNotBlank) else null
            if (errorText != null) ToolErrorBlock(errorText)
        }
    }
    ToolFullResultSheet(fullResult) { fullResult = null }
}

/** 运行中摘要：有短标题的命令说明在做什么，等待任务说明在等哪个；其余返回 null 沿用通用文案。 */
@Composable
private fun runningCommandText(step: CommandStepLabel): String? = when (step.kind) {
    CommandStepKind.RUN -> if (step.label != null) stringResource(Res.string.chat_step_command_running_titled, step.label) else null
    CommandStepKind.WAIT -> stringResource(Res.string.chat_step_job_wait_running, commandJobName(step))
    else -> null
}

/** 明细标题分段：命令为短标题；任务操作为“动作、任务名”两段，由 [InfinityMetaLine] 排版。没有可说的内容时返回 null，沿用工具通称。 */
@Composable
private fun commandStepHeading(step: CommandStepLabel): List<String>? = when (step.kind) {
    CommandStepKind.RUN -> step.label?.let(::listOf)
    else -> {
        val action = stringResource(when (step.kind) {
            CommandStepKind.WAIT -> Res.string.chat_step_job_wait_name
            CommandStepKind.STATUS -> Res.string.chat_step_job_status_name
            CommandStepKind.STOP -> Res.string.chat_step_job_stop_name
            else -> Res.string.chat_step_job_input_name
        })
        listOf(action, commandJobName(step))
    }
}

/** 任务名：找到记录时为短标题或命令原文，否则为短任务号。 */
@Composable
private fun commandJobName(step: CommandStepLabel): String = when {
    step.label != null -> step.label
    step.jobId != null -> stringResource(Res.string.chat_step_job_unknown, shortJobId(step.jobId))
    else -> stringResource(Res.string.chat_step_job_wait_name)
}

/** job_wait 的等待进度：运行中每秒刷新“已等待 / 最长”，结束后只留最长等待时间。 */
@Composable
private fun JobWaitProgress(limitSeconds: Int, startedAt: Long?, running: Boolean, stepId: String? = null) {
    val limit = jobWaitLimitText(limitSeconds)
    val elapsedSeconds by produceState(initialValue = -1L, running, startedAt) {
        if (!running || startedAt == null || startedAt <= 0) { value = -1L; return@produceState }
        while (true) {
            value = ((System.currentTimeMillis() - startedAt) / 1000).coerceIn(0, limitSeconds.toLong())
            delay(1_000)
        }
    }
    val text = if (elapsedSeconds >= 0) {
        stringResource(Res.string.chat_step_job_wait_elapsed, clockText(elapsedSeconds), clockText(limitSeconds.toLong()))
    } else limit
    val sessionId = com.promenar.infinity.ui.chat.components.LocalAgentActivity.current?.sessionId
    val control by remember(sessionId, stepId, running) {
        if (sessionId == null || stepId == null || !running) kotlinx.coroutines.flow.flowOf(null)
        else com.promenar.infinity.data.exec.ToolExecutionControls.observeStep(sessionId, stepId)
    }.collectAsState(initial = null)
    // 会话底部已有生成状态动画，等待行只写计时；可提前释放时给出“立即检查”。
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        val checkNowState = control?.takeIf {
            it.kind == com.promenar.infinity.data.exec.ToolExecutionControls.Kind.WAITING && it.canCheckNow
        }
        if (checkNowState != null) {
            InfinityPillButton(
                text = stringResource(Res.string.exec_steer_check_now),
                onClick = { com.promenar.infinity.data.exec.ToolExecutionControls.checkNow(checkNowState.sessionId, checkNowState.toolCallId) },
                compact = true,
                modifier = Modifier.testTag(UiTags.CHAT_JOB_WAIT_CHECK_NOW),
            )
        }
    }
}

/** “最长等待 5 分钟”：整分钟按分钟写，否则按秒。 */
@Composable
private fun jobWaitLimitText(limitSeconds: Int): String =
    if (limitSeconds % 60 == 0) stringResource(Res.string.chat_step_job_wait_limit_minutes, limitSeconds / 60)
    else stringResource(Res.string.chat_step_job_wait_limit_seconds, limitSeconds)

private fun clockText(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** 标明这条命令在内置 Linux 环境中运行，与系统 shell 的结果区分。 */
@Composable
private fun LinuxRuntimeChip() {
    Text(
        stringResource(Res.string.linux_runner_name),
        style = InfinityTypography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, InfinityShapeTokens.Small)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** 命令改动了运行时关键数据时的提醒：列出前几项位置，其余以数量概括。 */
@Composable
internal fun RuntimeChangesNotice(changes: List<String>, modifier: Modifier = Modifier) {
    val shown = changes.take(RuntimeChangesVisibleLimit)
    val dark = MaterialTheme.infinityDomainColors.isDark
    val accent = MaterialTheme.colorScheme.error
    val stripShape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(accent.copy(alpha = if (dark) 0.11f else 0.07f), stripShape)
            .border(0.75.dp, accent.copy(alpha = if (dark) 0.28f else 0.24f), stripShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(UiTags.CHAT_RUNTIME_CHANGES),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Rounded.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.chat_runtime_changes_title),
                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.error,
            )
            shown.forEach { change ->
                Text(
                    change,
                    style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (changes.size > shown.size) {
                val more = changes.size - shown.size
                Text(
                    pluralStringResource(Res.plurals.chat_runtime_changes_more, more, more),
                    style = InfinityTypography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val RuntimeChangesVisibleLimit = 5

@Composable
internal fun ExpandableToolText(
    text: String,
    collapsedLines: Int,
    arguments: Boolean = false,
    /** 以等宽字体放进底色卡片；参数与命令输出使用。 */
    code: Boolean = arguments,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    val explicitLineOverflow = remember(text, collapsedLines) {
        text.lineSequence().take(collapsedLines + 1).count() > collapsedLines
    }
    var overflows by remember(text, collapsedLines) { mutableStateOf(explicitLineOverflow) }
    val codeShape = InfinityShapeTokens.Small
    Column(
        modifier = if (code) Modifier.fillMaxWidth()
            .background(chatCardWellColor(), codeShape)
            .border(0.5.dp, chatCardBorderColor(darkAlpha = 0.35f, lightAlpha = 0.45f), codeShape)
            .padding(10.dp)
        else Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = if (code) InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp)
                else InfinityTypography.bodySmall.forReading(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = explicitLineOverflow || it.hasVisualOverflow },
            modifier = Modifier.testTag(if (arguments) "CHAT_TOOL_ARGUMENTS" else "CHAT_TOOL_RESULT"),
        )
        if (overflows || expanded) {
            ChatExpandLink(
                text = stringResource(if (expanded) Res.string.chat_step_collapse_all else Res.string.chat_step_expand_all),
                expanded = expanded,
                onClick = { expanded = !expanded }, modifier = Modifier.testTag("CHAT_TOOL_EXPAND_ALL"),
            )
        }
    }
}

/** 命令结果：退出码非零为失败；耗时与退出码进底栏。 */
@Composable
private fun commandResultSpec(command: SubagentCommandResult, durationMs: Long?, onOpenFull: (() -> Unit)?): CommandCardSpec {
    val failed = command.exitCode != null && command.exitCode != 0
    val duration = if (durationMs != null) stringResource(Res.string.tool_card_run_duration, stepDurationText(durationMs)) else null
    val exit = if (command.exitCode != null) stringResource(Res.string.tool_card_run_exit_code, command.exitCode.toString()) else null
    return CommandCardSpec(
        tone = if (failed) ToolStepTone.FAILED else ToolStepTone.SUCCESS,
        status = stringResource(if (failed) Res.string.tool_card_job_state_failed else Res.string.tool_card_job_state_completed),
        output = command.output,
        emptyText = stringResource(Res.string.linux_output_empty),
        footerMeta = listOfNotNull(duration, exit).joinToString(" · ").ifEmpty { null }, // wrap-check: allow 单行页脚
        footerFailed = failed,
        onOpenFull = onOpenFull,
    )
}

// ─────────────────────────────────────────────────────────────────
//  ContentSegment — 正文渲染
// ─────────────────────────────────────────────────────────────────

/**
 * 助手正文。生成结束后长按直接进入系统文字选择（复制、全选、引用），正文不再弹消息菜单：
 * 复制、重新生成、分支与删除由本轮末尾的操作栏提供。生成中不开放选择，避免选区随文字增长跳动。
 */
@Composable
internal fun ContentSegment(
    content: String,
    isStreaming: Boolean,
    showStreamingCursor: Boolean,
    fontSize: Int,
    onContentChange: ((String) -> Unit)?,
    /** 正文所属消息；引用时作为来源，为 null 时工具条不出现“引用”。 */
    sourceMessageId: String? = null,
    desktopContextActions: DesktopMessageContextMenuActions? = null,
) {
    // 生成中与结束后正文分处两个父布局。可移动内容让正文换入选区容器时保留放出进度、解析结果与代码块横向滚动位置，
    // 收尾时积压文字继续渐显，不会因重建一次涌出、让条目高度跳变。
    val body = remember {
        movableContentOf { args: AssistantBodyArgs ->
            MessageMarkdownText(
                markdown = args.content,
                isStreaming = args.isStreaming,
                showCursor = args.showCursor,
                fontSize = args.fontSize,
                onContentChange = args.onContentChange,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    val args = AssistantBodyArgs(content, isStreaming, showStreamingCursor, fontSize, onContentChange)
    Box(modifier = Modifier.fillMaxWidth().testTag("CHAT_ASSISTANT_BODY")) {
        if (isStreaming) {
            body(args)
        } else {
            QuotableSelectionContainer(
                sourceMessageId = sourceMessageId,
                modifier = Modifier.desktopMessageContextMenu(desktopContextActions),
            ) {
                body(args)
            }
        }
    }
}

private data class AssistantBodyArgs(
    val content: String,
    val isStreaming: Boolean,
    val showCursor: Boolean,
    val fontSize: Int,
    val onContentChange: ((String) -> Unit)?,
)

/** 一条消息正文的可移动内容；由按消息记住的表调用，每条消息只创建一次。 */
private fun movableContentSegment(): @Composable (ContentSegmentArgs) -> Unit =
    movableContentOf { args: ContentSegmentArgs ->
        ContentSegment(
            content = args.content,
            isStreaming = args.isStreaming,
            showStreamingCursor = args.showStreamingCursor,
            fontSize = args.fontSize,
            onContentChange = args.onContentChange,
            sourceMessageId = args.sourceMessageId,
            desktopContextActions = args.desktopContextActions,
        )
    }

/** 正文段的全部参数；结束收起时最终正文换到另一处调用位置，整体传给同一份可移动内容。 */
private data class ContentSegmentArgs(
    val content: String,
    val isStreaming: Boolean,
    val showStreamingCursor: Boolean,
    val fontSize: Int,
    val onContentChange: ((String) -> Unit)?,
    val sourceMessageId: String?,
    val desktopContextActions: DesktopMessageContextMenuActions? = null,
)

// ─────────────────────────────────────────────────────────────────
//  工具图片结果解析
// ─────────────────────────────────────────────────────────────────

internal fun extractToolImageModels(data: String?): List<String> {
    if (data.isNullOrBlank()) return emptyList()
    val raw = data.trim()
    if (raw.startsWith("data:image/") || raw.startsWith("http://") || raw.startsWith("https://") || raw.startsWith("/")) {
        return listOf(raw)
    }

    fun JsonObject.imageModel(): String? {
        val localPath = this["localPath"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        val url = this["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        val b64 = this["b64Json"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        return localPath ?: url ?: b64?.let { "data:image/png;base64,$it" }
    }

    return runCatching {
        when (val element = Json.parseToJsonElement(raw)) {
            is JsonArray -> element.mapNotNull { item -> (item as? JsonObject)?.imageModel() }
            is JsonObject -> listOfNotNull(element.imageModel())
            else -> emptyList()
        }
    }.getOrDefault(emptyList())
}

// ─────────────────────────────────────────────────────────────────
//  UserMessageBubble — 用户消息（从 ChatBubble 抽取）
// ─────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserMessageBubble(
    message: Message,
    fontSize: Int,
    modifier: Modifier = Modifier,
    subsequentUserTurns: Int = 0,
    onDelete: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onBranch: (() -> Unit)? = null,
    onEditSubmit: ((EditedUserMessagePayload) -> Unit)? = null,
    onBranchWithEdit: ((EditedUserMessagePayload) -> Unit)? = null,
    editAttachmentBridge: UserMessageEditAttachmentBridge? = null,
    extraMenuItems: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    topStrip: (@Composable ColumnScope.() -> Unit)? = null,
    borderOverride: BorderStroke? = null,
) {
    val platformUiActions = LocalPlatformUiActions.current
    var showMenu by remember { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    var showSelection by remember { mutableStateOf(false) }
    var isEditing by rememberSaveable(message.id) { mutableStateOf(false) }
    LaunchedEffect(onEditSubmit == null) {
        if (onEditSubmit == null) isEditing = false
    }
    val timestamp = remember(message.createdAt) {
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(message.createdAt))
    }
    val legacyAttachments by produceState(
        initialValue = emptyList(), key1 = message.legacyAttachmentsPayload, key2 = message.userImages,
    ) {
        val parsed = withContext(Dispatchers.Default) {
            parseChatLegacyAttachments(message.legacyAttachmentsPayload).filterNot { item ->
                item.type == "IMAGE" && item.uri in message.userImages.orEmpty()
            }
        }
        // 回到主线程再写状态：效果协程的调度器不保证切回主线程（测试环境为非受限调度器），
        // 后台线程的写入若恰好落在组合读取之间，变更通知会丢失，附件区永远停在空列表。
        withContext(Dispatchers.Main.immediate) { value = parsed }
    }
    AnimatedContent(
        targetState = isEditing && onEditSubmit != null,
        transitionSpec = {
            (fadeIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)))
                .togetherWith(
                    fadeOut(tween(InfinityMotion.DurationShort)) +
                        shrinkVertically(tween(InfinityMotion.DurationShort)),
                )
        },
        modifier = modifier.fillMaxWidth(),
        label = "user_message_edit_transition",
    ) { editing ->
        if (editing && onEditSubmit != null) {
            UserMessageInlineEditorCard(
                message = message,
                fontSize = fontSize,
                subsequentUserTurns = subsequentUserTurns,
                editAttachmentBridge = editAttachmentBridge,
                onCancel = { isEditing = false },
                onSubmit = { payload ->
                    isEditing = false
                    onEditSubmit(payload)
                },
                onBranchAndGenerate = onBranchWithEdit?.let { handler ->
                    { payload ->
                        isEditing = false
                        handler(payload)
                    }
                },
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bubbleMaxWidth = maxWidth * 0.82f
                Box(modifier = Modifier.align(Alignment.TopEnd).widthIn(max = bubbleMaxWidth)) {
                    Column(
                        modifier = Modifier
                            .infinityMenuTouch(menuTouch)
                            .infinityContextClickable(
                                interactionSource = null,
                                indication = null,
                                touch = menuTouch,
                                pointerHand = false,
                                onClick = {},
                                onLongClick = { showMenu = true },
                            ),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!message.userDocuments.isNullOrEmpty()) MessageDocumentSummary(message.userDocuments.orEmpty())
                        if (!message.userImages.isNullOrEmpty()) {
                            ChatImageGroup(
                                images = message.userImages.orEmpty(),
                                description = stringResource(Res.string.chat_cd_attached_image),
                                modifier = Modifier.widthIn(max = bubbleMaxWidth).testTag("CHAT_USER_IMAGES"),
                                singleModifier = Modifier.size(160.dp),
                                singleScale = ContentScale.Crop,
                                annotations = message.userImageAnnotations,
                            )
                        }
                        if (legacyAttachments.isNotEmpty()) LegacyAttachmentSummary(legacyAttachments)
                        UserMessageQuotes(message.quotes.orEmpty(), maxWidth = bubbleMaxWidth, fontSize = fontSize)
                        if (message.content.isNotBlank()) {
                            val wallpaper = com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig.current
                            val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            val bubbleColor = if (wallpaper.isActive) {
                                if (dark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f)
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val bubbleTextColor = if (wallpaper.isActive && !dark) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            val bubbleBorder = borderOverride ?: if (wallpaper.isActive) {
                                BorderStroke(
                                    0.5.dp,
                                    if (dark) InfinityPureWhite.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
                                )
                            } else if (topStrip != null) {
                                BorderStroke(
                                    0.5.dp,
                                    if (dark) InfinityPureWhite.copy(alpha = 0.08f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            } else {
                                null
                            }
                            Surface(
                                shape = InfinityShapeTokens.ListGroup,
                                color = bubbleColor,
                                border = bubbleBorder,
                                modifier = Modifier.widthIn(max = bubbleMaxWidth).testTag("CHAT_USER_BUBBLE"),
                            ) {
                                if (topStrip != null) {
                                    val stripDivider = if (dark) {
                                        InfinityPureWhite.copy(alpha = 0.08f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    }
                                    Column {
                                        topStrip()
                                        HorizontalDivider(thickness = 0.5.dp, color = stripDivider)
                                        Text(
                                            text = message.content,
                                            style = InfinityTypography.bodyLarge.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.5).sp).forReading(),
                                            color = bubbleTextColor,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = message.content,
                                        style = InfinityTypography.bodyLarge.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.5).sp).forReading(),
                                        color = bubbleTextColor,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                    val quoteActions = LocalMessageQuoteActions.current
                    MessageContextMenu(
                        expanded = showMenu,
                        onDismiss = { showMenu = false },
                        touch = menuTouch,
                        onCopy = { onCopy?.invoke() ?: platformUiActions.copyToClipboard(message.content); showMenu = false },
                        onQuote = if (quoteActions != null && message.content.isNotBlank()) {
                            {
                                ComposerQuotes.draft(message.id, message.content)?.let { draft ->
                                    quoteActions.onQuote(message.id, draft.text)
                                }
                            }
                        } else {
                            null
                        },
                        onSelectText = if (message.content.isNotBlank()) ({ showSelection = true }) else null,
                        onEdit = if (onEditSubmit != null) ({ isEditing = true }) else null,
                        onRegenerate = onRegenerate,
                        onBranch = onBranch,
                        onDelete = onDelete?.let { handler -> { handler(); showMenu = false } },
                        extraMenuItems = extraMenuItems,
                        isUser = true,
                        timestamp = timestamp,
                    )
                }
            }
        }
    }
    MessageTextSelectionSheet(
        show = showSelection, text = message.content, sourceMessageId = message.id, fontSize = fontSize,
        onDismiss = { showSelection = false },
    )
}

/**
 * 历史用户消息内联编辑态的附件桥接器：
 * 复用会话顶层图片/文件选择器、桌面剪贴板贴图编码与窗口拖放路由，绝不污染底部草稿栏。
 */
@Immutable
class UserMessageEditAttachmentBridge(
    val onPickImages: (
        onResult: (images: List<String>, documents: List<MessageDocumentAttachment>, error: String?) -> Unit,
        onBusyChange: (Boolean) -> Unit,
    ) -> Unit,
    val onPickDocuments: (
        onResult: (images: List<String>, documents: List<MessageDocumentAttachment>, error: String?) -> Unit,
        onBusyChange: (Boolean) -> Unit,
    ) -> Unit,
    val onPasteImages: ((
        uris: List<PlatformChatUri>,
        onResult: (images: List<String>, documents: List<MessageDocumentAttachment>, error: String?) -> Unit,
        onBusyChange: (Boolean) -> Unit,
    ) -> Unit)? = null,
    val onRegisterDropTarget: ((
        messageId: String,
        onDropPrepared: (
            images: List<String>,
            documents: List<MessageDocumentAttachment>,
            pathsToPaste: List<String>,
            error: String?,
        ) -> Unit,
        onBusyChange: (Boolean) -> Unit,
    ) -> (() -> Unit))? = null,
)

@Composable
private fun UserMessageInlineEditorCard(
    message: Message,
    fontSize: Int,
    subsequentUserTurns: Int,
    editAttachmentBridge: UserMessageEditAttachmentBridge?,
    onCancel: () -> Unit,
    onSubmit: (EditedUserMessagePayload) -> Unit,
    onBranchAndGenerate: ((EditedUserMessagePayload) -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val noticeController = LocalInfinityNoticeController.current
    val focusRequester = remember { FocusRequester() }
    var fieldValue by remember(message.id) {
        mutableStateOf(TextFieldValue(text = message.content, selection = TextRange(message.content.length)))
    }
    var retainedImages by remember(message.id) { mutableStateOf(message.userImages.orEmpty()) }
    var retainedDocuments by remember(message.id) { mutableStateOf(message.userDocuments.orEmpty()) }
    var retainedQuotes by remember(message.id) { mutableStateOf(message.quotes.orEmpty()) }
    var isAddingAttachments by remember(message.id) { mutableStateOf(false) }
    var showAttachmentMenu by remember(message.id) { mutableStateOf(false) }

    val mergePreparedAttachments: (List<String>, List<MessageDocumentAttachment>, String?) -> Unit = { newImages, newDocs, error ->
        if (newImages.isNotEmpty()) {
            retainedImages = (retainedImages + newImages).distinct()
        }
        if (newDocs.isNotEmpty()) {
            retainedDocuments = (retainedDocuments + newDocs).distinctBy { it.id }
        }
        if (!error.isNullOrBlank()) {
            noticeController?.show(InfinityNoticeSeverity.WARNING, error, source = InfinityNoticeSource.CHAT)
        }
    }
    val latestMergePrepared by rememberUpdatedState(mergePreparedAttachments)
    val latestFieldValue by rememberUpdatedState(fieldValue)

    DisposableEffect(message.id, editAttachmentBridge) {
        val unregister = editAttachmentBridge?.onRegisterDropTarget?.invoke(
            message.id,
            { newImages, newDocs, pathsToPaste, error ->
                latestMergePrepared(newImages, newDocs, error)
                if (pathsToPaste.isNotEmpty()) {
                    val merged = appendDroppedPathsToDraft(latestFieldValue.text, pathsToPaste)
                    fieldValue = TextFieldValue(text = merged, selection = TextRange(merged.length))
                }
            },
            { busy -> isAddingAttachments = busy },
        )
        onDispose { unregister?.invoke() }
    }

    LaunchedEffect(message.id) {
        focusRequester.requestFocus()
    }

    val hasAnyPayload = fieldValue.text.isNotBlank() ||
        retainedImages.isNotEmpty() ||
        retainedDocuments.isNotEmpty() ||
        retainedQuotes.isNotEmpty()
    val canSubmitNow = hasAnyPayload && !isAddingAttachments

    fun buildPayload() = EditedUserMessagePayload(
        content = fieldValue.text,
        userImages = retainedImages,
        userDocuments = retainedDocuments,
        quotes = retainedQuotes,
    )

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.CHAT_USER_EDIT_CARD),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(Res.string.chat_edit_message_title),
                        style = InfinityTypography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (editAttachmentBridge != null) {
                    Box {
                        if (isAddingAttachments) {
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerLowest,
                                border = BorderStroke(0.55.dp, scheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    InfinityCircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = stringResource(Res.string.chat_edit_adding_attachments),
                                        style = InfinityTypography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            InfinityButton(
                                text = stringResource(Res.string.chat_edit_add_attachment),
                                onClick = {
                                    if (isDesktop) {
                                        editAttachmentBridge.onPickDocuments(
                                            { imgs, docs, err -> latestMergePrepared(imgs, docs, err) },
                                            { busy -> isAddingAttachments = busy },
                                        )
                                    } else {
                                        showAttachmentMenu = true
                                    }
                                },
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.AttachFile,
                                trailingIcon = if (!isDesktop) Icons.Rounded.ExpandMore else null,
                                modifier = Modifier.testTag(UiTags.CHAT_USER_EDIT_ADD_ATTACHMENT),
                            )
                        }
                        if (!isDesktop) {
                            InfinityDropdownMenu(
                                expanded = showAttachmentMenu,
                                onDismissRequest = { showAttachmentMenu = false },
                            ) {
                                com.promenar.infinity.ui.common.InfinityMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.chat_cd_add_image),
                                            style = InfinityTypography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showAttachmentMenu = false
                                        editAttachmentBridge.onPickImages(
                                            { imgs, docs, err -> latestMergePrepared(imgs, docs, err) },
                                            { busy -> isAddingAttachments = busy },
                                        )
                                    },
                                )
                                com.promenar.infinity.ui.common.InfinityMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.chat_menu_attach_document),
                                            style = InfinityTypography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showAttachmentMenu = false
                                        editAttachmentBridge.onPickDocuments(
                                            { imgs, docs, err -> latestMergePrepared(imgs, docs, err) },
                                            { busy -> isAddingAttachments = busy },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (retainedImages.isNotEmpty() || retainedDocuments.isNotEmpty()) {
                var editViewerStart by remember(retainedImages) { mutableStateOf<Int?>(null) }
                val attachmentsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(attachmentsScroll)
                        .horizontalScroll(attachmentsScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    retainedImages.forEachIndexed { idx, dataUrl ->
                        Box(
                            modifier = Modifier
                                .size(width = 92.dp, height = 64.dp)
                                .clip(InfinityShapeTokens.Medium)
                                .background(scheme.surfaceContainerHighest)
                                .border(0.5.dp, scheme.outlineVariant, InfinityShapeTokens.Medium),
                        ) {
                            ChatImageThumbnail(
                                imageModel = dataUrl,
                                contentDescription = stringResource(Res.string.chat_cd_attached_image),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                onOpen = if (retainedImages.size > 1) ({ editViewerStart = idx }) else null,
                            )
                            val removeImageCd = stringResource(Res.string.chat_cd_remove_image)
                            val removePress = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(32.dp)
                                    .clickable(interactionSource = removePress, indication = null, role = Role.Button, onClickLabel = removeImageCd) {
                                        retainedImages = retainedImages.filterIndexed { i, _ -> i != idx }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.9f), CircleShape)
                                        .pressFeedback(removePress, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = removeImageCd,
                                        tint = scheme.onSurface,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                    retainedDocuments.forEach { doc ->
                        EditableUserDocumentChip(
                            document = doc,
                            onRemove = { retainedDocuments = retainedDocuments.filterNot { it.id == doc.id } },
                        )
                    }
                }
                val activeEditViewerStart = editViewerStart
                if (activeEditViewerStart != null) {
                    com.promenar.infinity.ui.renderer.ImageLightboxGallery(
                        pages = retainedImages.map { com.promenar.infinity.ui.renderer.ImageLightboxPage(imageUrl = it) },
                        startIndex = activeEditViewerStart.coerceIn(0, (retainedImages.size - 1).coerceAtLeast(0)),
                        onDismiss = { editViewerStart = null },
                    )
                }
            }

            retainedQuotes.forEachIndexed { idx, quote ->
                EditableUserQuoteCard(
                    quote = quote,
                    onRemove = { retainedQuotes = retainedQuotes.filterIndexed { i, _ -> i != idx } },
                )
            }

            val pasteImagesCallback = editAttachmentBridge?.onPasteImages
            Surface(
                shape = InfinityShapeTokens.Field,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .desktopEditablePasteContextMenu(
                            enabled = isDesktop,
                            allowImages = pasteImagesCallback != null,
                            onPasteImages = pasteImagesCallback?.let { handler ->
                                { pasted ->
                                    handler(
                                        pasted,
                                        { imgs, docs, err -> latestMergePrepared(imgs, docs, err) },
                                        { busy -> isAddingAttachments = busy },
                                    )
                                }
                            },
                            onPasteText = { pasted ->
                                val current = latestFieldValue
                                val start = current.selection.min.coerceIn(0, current.text.length)
                                val end = current.selection.max.coerceIn(start, current.text.length)
                                val merged = buildString(current.text.length - (end - start) + pasted.length) {
                                    append(current.text, 0, start)
                                    append(pasted)
                                    append(current.text, end, current.text.length)
                                }
                                fieldValue = TextFieldValue(text = merged, selection = TextRange(start + pasted.length))
                            },
                        ),
                ) {
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { fieldValue = it },
                        textStyle = InfinityTypography.bodyLarge.copy(
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.5).sp,
                            color = scheme.onSurface,
                        ).forInput(),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp, max = 220.dp)
                            .focusRequester(focusRequester)
                            .infinityImeSafeKeyEvent { keyEvent ->
                                val isComposing = fieldValue.composition != null
                                if (isDesktop && !isComposing && pasteImagesCallback != null &&
                                    keyEvent.type == KeyEventType.KeyDown &&
                                    (keyEvent.isMetaPressed || keyEvent.isCtrlPressed) &&
                                    !keyEvent.isShiftPressed && !keyEvent.isAltPressed &&
                                    keyEvent.key == Key.V
                                ) {
                                    val pastedImages = readPlatformClipboardImages()
                                    if (pastedImages.isNotEmpty()) {
                                        pasteImagesCallback(
                                            pastedImages,
                                            { imgs, docs, err -> latestMergePrepared(imgs, docs, err) },
                                            { busy -> isAddingAttachments = busy },
                                        )
                                        return@infinityImeSafeKeyEvent true
                                    }
                                }
                                when (
                                    resolveInlineEditorKeyAction(
                                        key = keyEvent.key,
                                        type = keyEvent.type,
                                        isShiftPressed = keyEvent.isShiftPressed,
                                        isCtrlPressed = keyEvent.isCtrlPressed,
                                        isAltPressed = keyEvent.isAltPressed,
                                        isMetaPressed = keyEvent.isMetaPressed,
                                        isComposing = isComposing,
                                        canSubmit = canSubmitNow,
                                    )
                                ) {
                                    InlineEditorKeyAction.CANCEL -> {
                                        onCancel()
                                        true
                                    }
                                    InlineEditorKeyAction.SUBMIT -> {
                                        onSubmit(buildPayload())
                                        true
                                    }
                                    InlineEditorKeyAction.CONSUME_NOOP -> true
                                    InlineEditorKeyAction.PASS_THROUGH -> false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag(UiTags.CHAT_USER_EDIT_INPUT),
                    )
                }
            }

            InfinityPillRow(
                modifier = Modifier.fillMaxWidth(),
                spacing = 8.dp,
                stackedSpacing = 8.dp,
                reverseWhenStacked = true,
            ) {
                InfinityPillButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = onCancel,
                    tone = InfinityPillTone.NEUTRAL,
                    modifier = Modifier.testTag(UiTags.CHAT_USER_EDIT_CANCEL),
                )
                if (subsequentUserTurns > 0 && onBranchAndGenerate != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.chat_edit_branch_and_generate),
                        onClick = { onBranchAndGenerate(buildPayload()) },
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.ForkRight,
                        enabled = canSubmitNow,
                        modifier = Modifier.testTag(UiTags.CHAT_USER_EDIT_BRANCH),
                    )
                }
                InfinityPillButton(
                    text = stringResource(
                        if (subsequentUserTurns > 0) Res.string.chat_edit_regenerate_here else Res.string.chat_action_regenerate,
                    ),
                    onClick = { onSubmit(buildPayload()) },
                    tone = InfinityPillTone.PRIMARY,
                    icon = Icons.Rounded.Refresh,
                    enabled = canSubmitNow,
                    modifier = Modifier.testTag(UiTags.CHAT_USER_EDIT_SUBMIT),
                )
            }
        }
    }
}

@Composable
private fun EditableUserDocumentChip(
    document: MessageDocumentAttachment,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val reference = document.workspaceReference
    Surface(
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (reference != null) Icons.Rounded.Folder else Icons.Rounded.Description,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.widthIn(max = 150.dp)) {
                Text(
                    text = document.name,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = reference?.let {
                        com.promenar.infinity.data.workspace.workspaceFileRelativePath(it.path).removePrefix("/")
                    } ?: formatMessageDocumentBytes(document.sizeBytes),
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
            InfinityIconButton(
                onClick = onRemove,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.chat_cd_remove_document),
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun EditableUserQuoteCard(
    quote: MessageQuote,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.FormatQuote,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = quote.text,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (quote.annotation.isNotBlank()) {
                    Text(
                        text = quote.annotation,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            InfinityIconButton(
                onClick = onRemove,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.ux2_quote_remove_cd),
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** 用户气泡的长按留给消息菜单，自由选字放进底部面板：长按或双击文字即可选择；选中后可以引用，引用后面板收起。 */
@Composable
internal fun MessageTextSelectionSheet(show: Boolean, text: String, sourceMessageId: String, fontSize: Int, onDismiss: () -> Unit) {
    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = stringResource(Res.string.chat_action_select_text),
        scrollContent = true,
        modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_SELECTION_SHEET),
    ) {
        QuotableSelectionContainer(sourceMessageId, onQuoted = onDismiss) {
            Text(
                text = text,
                style = InfinityTypography.bodyLarge.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.5).sp).forReading(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
            )
        }
    }
}

internal data class ChatLegacyAttachmentItem(
    val uri: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val type: String,
    val unreadableReason: String? = null,
)

internal expect fun parseChatLegacyAttachments(payload: String?): List<ChatLegacyAttachmentItem>

@Composable
internal expect fun rememberChatLegacyAttachmentOpener(): (ChatLegacyAttachmentItem) -> Unit

@Composable
internal expect fun rememberPlatformCommandOutputOpener(): ((messageId: String, callId: String) -> Unit)?

@Composable
private fun LegacyAttachmentSummary(items: List<ChatLegacyAttachmentItem>) {
    val openAttachment = rememberChatLegacyAttachmentOpener()
    Column(
        modifier = Modifier
            .testTag(UiTags.CHAT_LEGACY_ATTACHMENTS),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(stringResource(Res.string.chat_legacy_attachments_title), style = InfinityTypography.labelMedium)
        items.forEach { item ->
            ChatDocumentRecord(
                title = item.fileName,
                detail = if (item.unreadableReason == null) item.mimeType else stringResource(Res.string.chat_legacy_attachment_unreadable),
                icon = Icons.Rounded.AttachFile,
                modifier = Modifier.testTag(UiTags.CHAT_LEGACY_ATTACHMENT_ENTRY),
                onOpen = { openAttachment(item) },
            )
        }
    }
}

// 直接地址无尺寸时先预留宽度，仅可见项完成加载后按实际比例校准。
internal fun chatFilmAspect(annotation: ImageAnnotation?): Float =
    if (annotation != null && annotation.width > 0 && annotation.height > 0) {
        annotation.width.toFloat() / annotation.height
    } else 1.5f

internal fun isChatLongImage(width: Int, height: Int): Boolean = width > 0 && height > width * 2.2f

@Composable
private fun ChatImageGroup(
    images: List<String>,
    description: String,
    singleModifier: Modifier,
    singleScale: ContentScale,
    modifier: Modifier = Modifier,
    annotations: List<ImageAnnotation?>? = null,
) {
    if (images.isEmpty()) return
    if (images.size == 1) {
        ChatImageThumbnail(
            imageModel = images.first(),
            contentDescription = description,
            modifier = modifier.then(singleModifier).clip(InfinityShapeTokens.Large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentScale = singleScale,
        )
        return
    }
    val film = rememberFilmstripState(images.size)
    val ratios = remember(images) { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
    var chosen by remember(images) { mutableStateOf<Int?>(null) }
    Filmstrip(
        count = images.size,
        modifier = modifier,
        state = film,
        aspectRatio = { ratios[it] ?: chatFilmAspect(annotations?.getOrNull(it)) },
    ) { index, cell ->
        ChatImageThumbnail(
            imageModel = images[index],
            contentDescription = "$description ${index + 1} / ${images.size}",
            modifier = cell.clip(InfinityShapeTokens.Small).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentScale = ContentScale.Crop,
            onOpen = { chosen = index },
            onRatio = { ratios[index] = it },
        )
    }
    chosen?.let { start ->
        ImageLightboxGallery(
            pages = remember(images) { images.map { ImageLightboxPage(imageUrl = it) } },
            startIndex = start,
            onDismiss = { chosen = null },
            filmState = film,
        )
    }
}

@Composable
private fun ChatImageThumbnail(
    imageModel: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    onOpen: (() -> Unit)? = null,
    onRatio: ((Float) -> Unit)? = null,
) {
    var showLightbox by remember(imageModel) { mutableStateOf(false) }
    val press = remember { MutableInteractionSource() }
    // 缩略图按下整体变暗，不在图片上叠圆角状态层。
    var longImage by remember(imageModel) { mutableStateOf(false) }
    Box(modifier.dimOnPress(press).clickable(interactionSource = press, indication = null) {
        if (onOpen != null) onOpen() else showLightbox = true
    }, propagateMinConstraints = true) {
        coil3.compose.AsyncImage(
            model = imageModel,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = if (longImage) Alignment.TopCenter else Alignment.Center,
            onSuccess = { state ->
                val image = state.result.image
                longImage = isChatLongImage(image.width, image.height)
                if (image.width > 0 && image.height > 0) onRatio?.invoke(image.width.toFloat() / image.height)
            },
        )
        if (longImage) {
            Box(Modifier.matchParentSize().padding(6.dp), contentAlignment = Alignment.BottomEnd) {
                FilmCaption(stringResource(Res.string.media_long_image))
            }
        }
    }
    if (showLightbox) {
        ImageLightbox(imageUrl = imageModel, onDismiss = { showLightbox = false })
    }
}

@Composable
private fun MessageDocumentSummary(documents: List<MessageDocumentAttachment>) {
    Column(
        modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_DOCUMENTS),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.End,
    ) {
        documents.forEach { document ->
            val reference = document.workspaceReference
            ChatDocumentRecord(
                title = document.name,
                detail = reference?.let { com.promenar.infinity.data.workspace.workspaceFileRelativePath(it.path).removePrefix("/") }
                    ?: formatMessageDocumentBytes(document.sizeBytes),
                icon = if (reference != null) Icons.Rounded.Folder else Icons.Rounded.Description,
            )
        }
    }
}

@Composable
private fun ChatDocumentRecord(
    title: String,
    detail: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
) {
    FilmRecord(modifier = modifier, onClick = onOpen) {
        FilmRecordIcon(icon)
        Column(Modifier.weight(1f).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = InfinityTypography.bodyMedium, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = InfinityTypography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
    }
}

private fun formatMessageDocumentBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

// ─────────────────────────────────────────────────────────────────
//  GenerationIndicator — 本轮生成期间的生成状态指示
// ─────────────────────────────────────────────────────────────────

/** 普通引用标志位：写入不触发重组。 */
private class LiveTurnFlag { var value: Boolean = false }

/** 流末尾状态位的最小高度：取等待行（36dp）与正文末尾生成动画行（32dp）中较高者，内容贴顶，位置与原先一致。 */
internal val LiveTailSlotHeight = CompactStepRowHeight

/** 流末尾状态位里显示的内容类别；同类之间只更新内容，不同类之间淡入淡出。 */
private enum class LiveTailContent { NONE, CONTENT_DOTS, WAITING }

private fun resolveLiveTailContent(liveStep: LiveStep?): LiveTailContent = when {
    liveStep == null -> LiveTailContent.NONE
    liveStep.kind == LiveStepKind.CONTENT -> LiveTailContent.CONTENT_DOTS
    liveStep.isTailRow -> LiveTailContent.WAITING
    else -> LiveTailContent.NONE
}

/** 思考、工具行或实时文件编辑批次直接接管流末尾状态位时零帧交接（不播缩高动画），避免新步骤行与旧尾部槽位重叠把列表顶起再弹回。 */
internal fun shouldExitLiveTailImmediately(
    isGenerating: Boolean,
    liveStep: LiveStep?,
    liveFileEditOwnsTail: Boolean = false,
): Boolean = isGenerating && (liveFileEditOwnsTail || liveStep?.kind == LiveStepKind.THINKING || liveStep?.kind == LiveStepKind.TOOL)

/**
 * 已有正文时的底部槽位最小高度：
 * - 生成结束态或末步为正文时保留 44dp（8dp 正文段距 + 36dp 行高），结束淡换或正文后接工具行均保持 ΔH = 0；
 * - 生成期间末步为思考/工具步骤时取 36dp，与下一行思考/工具步骤严格等高交接。
 */
internal fun resolveAssistantFooterMinHeight(
    isGenerating: Boolean,
    lastStepIsContent: Boolean,
): androidx.compose.ui.unit.Dp = if (!isGenerating || lastStepIsContent) LiveTailSlotHeight + 8.dp else LiveTailSlotHeight

/**
 * 生成期间流末尾的一行状态位：正文流式时显示生成动画，等待模型或准备工具调用时显示等待行；
 * 思考块或工具行自带运行指示时不占空位；由新思考/工具行接管时直接交接（[immediateExit]），消除列表上下晃动。
 */
@Composable
private fun LiveTailSlot(
    visible: Boolean,
    liveStep: LiveStep?,
    inlineInFooter: Boolean = false,
    immediateExit: Boolean = false,
) {
    val kind = resolveLiveTailContent(liveStep)
    val active = visible && kind != LiveTailContent.NONE
    val livePayload = if (active) (kind to liveStep) else null
    val shown = com.promenar.infinity.ui.theme.rememberLastNonNull(livePayload)
    val body: @Composable () -> Unit = {
        val target = shown ?: (LiveTailContent.NONE to null)
        androidx.compose.animation.AnimatedContent(
            targetState = target,
            contentKey = { it.first },
            transitionSpec = {
                (fadeIn(tween(InfinityMotion.DurationMedium)) togetherWith fadeOut(tween(InfinityMotion.DurationFadeOut)))
                    .using(androidx.compose.animation.SizeTransform(clip = false))
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = LiveTailSlotHeight).testTag(LIVE_TAIL_SLOT_TAG),
            contentAlignment = Alignment.TopStart,
            label = "liveTailSlot",
        ) { (content, step) ->
            when (content) {
                LiveTailContent.CONTENT_DOTS -> GenerationIndicator(step?.motionPhase ?: com.promenar.infinity.ui.common.motion.GenerationMotionPhase.STREAM)
                LiveTailContent.WAITING -> if (step != null) LiveWaitingRow(step)
                LiveTailContent.NONE -> Spacer(Modifier.fillMaxWidth())
            }
        }
    }
    if (inlineInFooter) {
        body()
    } else {
        AnimatedVisibility(
            visible = active,
            enter = InfinityMotion.expandIn,
            exit = if (immediateExit) ExitTransition.None else InfinityMotion.shrinkOut,
        ) {
            body()
        }
    }
}

internal const val LIVE_TAIL_SLOT_TAG = "CHAT_LIVE_TAIL_SLOT"

@Composable
private fun GenerationIndicator(phase: com.promenar.infinity.ui.common.motion.GenerationMotionPhase) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .padding(vertical = 4.dp)
            .testTag(UiTags.CHAT_GENERATING_INDICATOR),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiveStepDots(phase, dotSize = 6.dp)
    }
}

// ─────────────────────────────────────────────────────────────────
//  MessageContextMenu — 原生 MD3 消息上下文菜单
// ─────────────────────────────────────────────────────────────────

@Composable
fun MessageContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onQuote: (() -> Unit)? = null,
    onSelectText: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onBranch: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    extraMenuItems: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    isUser: Boolean = false,
    offset: DpOffset = DpOffset.Zero,
    timestamp: String? = null,
    touch: InfinityMenuTouch? = null,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
        touch = touch,
    ) {
        if (timestamp != null) {
            InfinityMenuItem(text = { Text(timestamp, style = InfinityTypography.labelSmall) }, onClick = {}, enabled = false)
        }
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = { Text(stringResource(Res.string.chat_action_copy), style = InfinityTypography.labelLarge) },
            haptic = InfinityHapticEvent.CONFIRM,
            onClick = {
                onCopy()
                onDismiss()
            }
        )
        if (onQuote != null) {
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = { Text(stringResource(Res.string.ux2_quote_action), style = InfinityTypography.labelLarge) },
                haptic = InfinityHapticEvent.CONFIRM,
                onClick = {
                    onQuote()
                    onDismiss()
                },
            )
        }
        if (onSelectText != null) {
            InfinityMenuItem(
                modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_SELECT_TEXT),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = { Text(stringResource(Res.string.chat_action_select_text), style = InfinityTypography.labelLarge) },
                onClick = {
                    onSelectText()
                    onDismiss()
                },
            )
        }
        if (onEdit != null) {
            InfinityMenuItem(
                modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_EDIT),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = { Text(stringResource(Res.string.chat_action_edit), style = InfinityTypography.labelLarge) },
                onClick = {
                    onEdit()
                    onDismiss()
                },
            )
        }
        
        if (onRegenerate != null) {
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = { 
                    Text(
                        text = if (isUser) {
                            stringResource(Res.string.chat_action_resend)
                        } else {
                            stringResource(Res.string.chat_action_regenerate)
                        },
                        style = InfinityTypography.labelLarge,
                    ) 
                },
                onClick = {
                    onRegenerate()
                    onDismiss()
                }
            )
        }

        if (onBranch != null) {
            InfinityMenuItem(
                modifier = Modifier.testTag(UiTags.CHAT_MESSAGE_BRANCH),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.ForkRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Text(
                        stringResource(Res.string.chat_action_branch),
                        style = InfinityTypography.labelLarge,
                    )
                },
                onClick = {
                    onBranch()
                    onDismiss()
                },
            )
        }

        if (extraMenuItems != null) {
            extraMenuItems(onDismiss)
        }

        if (onDelete != null) {
            InfinityMenuDivider()
            InfinityMenuItem(
                destructive = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(Res.string.chat_action_delete),
                        style = InfinityTypography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    onDelete()
                    onDismiss()
                },
            )
        }
    }
}

/** 工作区切换提示：居中的一行次要文字，不带操作菜单。 */
@Composable
internal fun WorkspaceSwitchNoticeRow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small)
            .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
    )
}

/**
 * 居中极简细分割线骨架：上下文压缩的「进行中」「已锚定成功」「无需压缩」共用同一 36dp 轨道高度，
 * 确保原地淡换与锚定落位时零高度跳变。
 */
@Composable
internal fun CompactionTimelineDividerFrame(
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    center: @Composable () -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val reservedForLinesAndTrailing = if (trailing != null) 76.dp else 44.dp
        val maxCenterWidth = (maxWidth - reservedForLinesAndTrailing).coerceAtLeast(120.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.5.dp,
                color = lineColor,
            )
            Box(
                modifier = Modifier
                    .widthIn(max = maxCenterWidth)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                center()
            }
            androidx.compose.material3.HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.5.dp,
                color = lineColor,
            )
            if (trailing != null) {
                trailing()
            }
        }
    }
}

/**
 * 上下文已压缩的永久时间线锚点分割线：固定在触发压缩的历史位置，随消息自然滚走、不带关闭按钮。
 */
@Composable
internal fun ContextCompactionTimelineDivider(
    delta: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val title = stringResource(Res.string.chat_context_compacted_title)
    CompactionTimelineDividerFrame(
        modifier = modifier
            .testTag("context_compaction_timeline_divider")
            .semantics(mergeDescendants = true) {},
        trailing = trailing,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp),
            )
            InfinityMetaLine(
                segments = listOfNotNull(title, delta.takeIf(String::isNotBlank)),
                style = InfinityTypography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f),
                maxLines = 1,
            )
        }
    }
}

internal fun formatRuntimeLabel(
    platform: String,
    runMode: String,
    macosLabel: String,
    androidLinuxLabel: String,
    androidBuiltinLabel: String,
    androidLabel: String,
): String = when {
    platform == "macos" || runMode == "desktop_seatbelt" -> macosLabel
    platform == "android" && runMode == "linux" -> androidLinuxLabel
    platform == "android" && runMode == "builtin" -> androidBuiltinLabel
    platform == "android" -> androidLabel
    else -> platform.ifBlank { androidLabel }
}

internal fun formatRuntimeHandoffSegments(
    handoff: RuntimeHandoff,
    platformTransition: (String, String) -> String,
    deviceSwitchedLabel: String,
    modeSwitchedLabel: String,
    macosLabel: String,
    androidLinuxLabel: String,
    androidBuiltinLabel: String,
    androidLabel: String,
): List<String> {
    val previousLabel = formatRuntimeLabel(
        platform = handoff.previous.platform,
        runMode = handoff.previous.runMode,
        macosLabel = macosLabel,
        androidLinuxLabel = androidLinuxLabel,
        androidBuiltinLabel = androidBuiltinLabel,
        androidLabel = androidLabel,
    )
    val currentLabel = formatRuntimeLabel(
        platform = handoff.current.platform,
        runMode = handoff.current.runMode,
        macosLabel = macosLabel,
        androidLinuxLabel = androidLinuxLabel,
        androidBuiltinLabel = androidBuiltinLabel,
        androidLabel = androidLabel,
    )
    return when {
        handoff.platformChanged -> listOf(platformTransition(previousLabel, currentLabel))
        handoff.deviceChanged -> listOf(deviceSwitchedLabel, currentLabel)
        else -> listOf(modeSwitchedLabel, currentLabel)
    }
}

/**
 * 跨平台/跨设备/跨运行环境续作的轻量时间线分割线：仅展示平台与运行环境标签，
 * 与上下文压缩分割线共用同一 36dp 居中极简细轨，由用户轮次 `turn_context` 派生渲染，零额外数据库消息行。
 */
@Composable
internal fun RuntimeHandoffTimelineDivider(
    handoff: RuntimeHandoff,
    modifier: Modifier = Modifier,
) {
    val macosLabel = stringResource(Res.string.chat_runtime_label_macos)
    val androidLinuxLabel = stringResource(Res.string.chat_runtime_label_android_linux)
    val androidBuiltinLabel = stringResource(Res.string.chat_runtime_label_android_builtin)
    val androidLabel = stringResource(Res.string.chat_runtime_label_android)
    val deviceSwitchedLabel = stringResource(Res.string.chat_runtime_handoff_device_switched)
    val modeSwitchedLabel = stringResource(Res.string.chat_runtime_handoff_mode_switched)
    val segments = if (handoff.platformChanged) {
        val previousLabel = formatRuntimeLabel(
            handoff.previous.platform, handoff.previous.runMode,
            macosLabel, androidLinuxLabel, androidBuiltinLabel, androidLabel,
        )
        val currentLabel = formatRuntimeLabel(
            handoff.current.platform, handoff.current.runMode,
            macosLabel, androidLinuxLabel, androidBuiltinLabel, androidLabel,
        )
        listOf(stringResource(Res.string.chat_runtime_handoff_platform_transition, previousLabel, currentLabel))
    } else {
        formatRuntimeHandoffSegments(
            handoff = handoff,
            platformTransition = { _, _ -> "" },
            deviceSwitchedLabel = deviceSwitchedLabel,
            modeSwitchedLabel = modeSwitchedLabel,
            macosLabel = macosLabel,
            androidLinuxLabel = androidLinuxLabel,
            androidBuiltinLabel = androidBuiltinLabel,
            androidLabel = androidLabel,
        )
    }
    CompactionTimelineDividerFrame(
        modifier = modifier
            .testTag("runtime_handoff_timeline_divider")
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Devices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp),
            )
            InfinityMetaLine(
                segments = segments,
                style = InfinityTypography.labelSmall.copy(
                    fontSize = 12.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f),
                maxLines = 1,
            )
        }
    }
}
