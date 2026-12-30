package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.domain.ask.AskUserAnswer
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.ask.AskUserQuestion
import com.promenar.infinity.domain.ask.AskUserRequest
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ask_card_answer_separator
import com.promenar.infinity.resources.ask_card_answered_other
import com.promenar.infinity.resources.ask_card_answered_skipped
import com.promenar.infinity.resources.ask_card_answered_skipped_head
import com.promenar.infinity.resources.ask_card_answered_title
import com.promenar.infinity.resources.ask_card_answered_title_skipped
import com.promenar.infinity.resources.ask_card_answered_with_custom
import com.promenar.infinity.resources.ask_card_custom_multi_desc
import com.promenar.infinity.resources.ask_card_custom_multi_label
import com.promenar.infinity.resources.ask_card_custom_multi_placeholder
import com.promenar.infinity.resources.ask_card_custom_single_desc
import com.promenar.infinity.resources.ask_card_custom_single_label
import com.promenar.infinity.resources.ask_card_custom_single_placeholder
import com.promenar.infinity.resources.ask_card_custom_too_long
import com.promenar.infinity.resources.ask_card_multi_hint
import com.promenar.infinity.resources.ask_card_next
import com.promenar.infinity.resources.ask_card_single_hint
import com.promenar.infinity.resources.ask_card_skip
import com.promenar.infinity.resources.ask_card_submit
import com.promenar.infinity.resources.ask_card_tab_done
import com.promenar.infinity.resources.ask_card_title
import com.promenar.infinity.resources.ask_card_title_many
import com.promenar.infinity.ui.chat.manager.AskUserValidation
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// ── 选择与逐题自定义回答逻辑（纯函数，界面与测试共用）──

/** 提问卡跨轮次唯一状态键：绑定会话、助手消息与工具调用 ID，防止服务商复用短 toolCallId 串态。 */
internal fun askUserStateKey(
    sessionId: String,
    assistantMessageId: String,
    toolCallId: String,
): String = "$sessionId:$assistantMessageId:$toolCallId"

/** `LazyColumn` 列表项键：每次新提问独立分桶，避免 `LazySaveableStateHolder` 复用旧桶状态。 */
internal fun askUserListItemKey(stateKey: String): String =
    if (stateKey.isNotBlank()) "ask_question:$stateKey" else "ask_question"

/**
 * 单道题目的作答草稿：
 * - [selected] 为已勾选的预设选项索引集合；
 * - [customSelected] 表示是否选中「其他（自定义回答 / 补充说明）」；
 * - [customText] 为该题对应的自定义输入原文（未选中或空白时不进入提交结果）。
 */
internal data class AskUserQuestionDraft(
    val selected: Set<Int> = emptySet(),
    val customSelected: Boolean = false,
    val customText: String = "",
)

/** 计算自定义回答的 Unicode 码点数，与 [AskUserValidation] 保持一致。 */
internal fun askUserCustomCodePoints(text: String): Int = text.codePointCount(0, text.length)

/** 当前题目的自定义回答是否超出 [AskUserLimits.MAX_CUSTOM_ANSWER_CODE_POINTS] 上限。 */
internal fun AskUserQuestionDraft.isCustomOverLimit(): Boolean =
    customSelected && askUserCustomCodePoints(customText) > AskUserLimits.MAX_CUSTOM_ANSWER_CODE_POINTS

/** 点选第 [index] 个预设选项：单选替换为该项并取消自定义选中；多选独立切换，保留自定义选中态。 */
internal fun askUserTogglePreset(
    question: AskUserQuestion,
    current: AskUserQuestionDraft,
    index: Int,
): AskUserQuestionDraft = if (!question.multiSelect) {
    current.copy(selected = setOf(index), customSelected = false)
} else {
    val nextSelected = if (index in current.selected) current.selected - index else current.selected + index
    current.copy(selected = nextSelected)
}

/** 点选「其他」卡：单选清空预设并选中自定义；多选独立切换自定义选中态，不影响预设勾选。 */
internal fun askUserToggleCustom(
    question: AskUserQuestion,
    current: AskUserQuestionDraft,
): AskUserQuestionDraft = if (!question.multiSelect) {
    current.copy(selected = emptySet(), customSelected = true)
} else {
    current.copy(customSelected = !current.customSelected)
}

/** 更新该题的自定义回答原文（完整保留空格与换行）。 */
internal fun askUserUpdateCustomText(
    current: AskUserQuestionDraft,
    text: String,
): AskUserQuestionDraft = current.copy(customText = text)

/**
 * 单题是否已有效作答：预设已选非空，或选中「其他」且输入非空白；
 * 只要选中「其他」且超过码点上限，该题即视为未通过校验，阻止提交。
 */
internal fun askUserQuestionAnswered(draft: AskUserQuestionDraft): Boolean {
    if (draft.isCustomOverLimit()) return false
    return draft.selected.isNotEmpty() || (draft.customSelected && draft.customText.isNotBlank())
}

/** 每道题均有效作答且通过 [AskUserValidation.answer] 校验时才允许提交。 */
internal fun askUserIsComplete(request: AskUserRequest, drafts: List<AskUserQuestionDraft>): Boolean {
    if (drafts.size < request.questions.size) return false
    if (!request.questions.indices.all { askUserQuestionAnswered(drafts[it]) }) return false
    return AskUserValidation.answer(request, askUserAnswerOf(request, drafts)) == null
}

/** 单选题选定预设后跳到的下一题：当前题之后第一道未答的题，其次是之前未答的题；都答完时为 null。 */
internal fun askUserNextUnanswered(request: AskUserRequest, drafts: List<AskUserQuestionDraft>, current: Int): Int? {
    val order = (current + 1 until request.questions.size) + (0 until current)
    return order.firstOrNull { index ->
        val draft = drafts.getOrNull(index) ?: return@firstOrNull true
        !askUserQuestionAnswered(draft)
    }
}

/**
 * 草稿转成交回 Agent 的回答：
 * - [AskUserAnswer.answers] 收集各题非空预设 label（按原选项顺序）；
 * - [AskUserAnswer.customAnswers] 收集各题勾选且非空白的自定义原文（保留空格与换行）。
 */
internal fun askUserAnswerOf(request: AskUserRequest, drafts: List<AskUserQuestionDraft>): AskUserAnswer {
    val answers = linkedMapOf<String, List<String>>()
    val customAnswers = linkedMapOf<String, String>()
    request.questions.forEachIndexed { index, question ->
        val draft = drafts.getOrNull(index) ?: return@forEachIndexed
        val hasCustom = draft.customSelected && draft.customText.isNotBlank()
        // 单选题预设与自定义互斥；多选题允许同题共存。
        if (question.multiSelect || !hasCustom) {
            val labels = question.options.indices
                .filter { it in draft.selected }
                .map { question.options[it].label }
            if (labels.isNotEmpty()) {
                answers[question.header] = labels
            }
        }
        if (hasCustom) {
            customAnswers[question.header] = draft.customText
        }
    }
    return AskUserAnswer(answers = answers, customAnswers = customAnswers)
}

/** 组合单题已答摘要文字：仅有预设或仅有自定义时直接展示，两者共存时交由 [combine] 格式化。 */
internal fun askUserAnsweredValue(
    presetLabels: List<String>?,
    customText: String?,
    separator: String,
    combine: (preset: String, custom: String) -> String,
): String? {
    val preset = presetLabels?.filter(String::isNotBlank)?.takeIf { it.isNotEmpty() }?.joinToString(separator)
    val custom = customText?.takeIf(String::isNotBlank)
    return when {
        preset != null && custom != null -> combine(preset, custom)
        preset != null -> preset
        custom != null -> custom
        else -> null
    }
}

internal fun encodeAskUserDrafts(drafts: List<AskUserQuestionDraft>): ArrayList<String> =
    ArrayList<String>(drafts.size * 3).apply {
        drafts.forEach { draft ->
            add(draft.selected.sorted().joinToString(","))
            add(if (draft.customSelected) "1" else "0")
            add(draft.customText)
        }
    }

internal fun decodeAskUserDrafts(saved: List<String>): List<AskUserQuestionDraft> =
    saved.chunked(3).map { chunk ->
        val selected = chunk.getOrNull(0)
            ?.takeIf { it.isNotEmpty() }
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            .orEmpty()
        AskUserQuestionDraft(
            selected = selected,
            customSelected = chunk.getOrNull(1) == "1",
            customText = chunk.getOrNull(2).orEmpty(),
        )
    }

/** 已答提问的摘要数据：关联原始问题列表与用户回答。 */
internal data class AskUserAnswered(val request: AskUserRequest, val answer: AskUserAnswer)

private val askJson = Json { ignoreUnknownKeys = true }

/** 从 `ask_user` 调用的参数与成功结果还原已答提问；任一部分无法解析或仍为异步受理回执时返回 null，回退为普通工具行。 */
internal fun askUserAnswered(invocation: ToolInvocationPresentation): AskUserAnswered? {
    if (invocation.name != AskUserLimits.TOOL_NAME || invocation.failed || !invocation.complete) return null
    val request = invocation.call?.toolArgs
        ?.let { runCatching { askJson.decodeFromString(AskUserRequest.serializer(), it) }.getOrNull() }
        ?: return null
    val answer = invocation.results.firstNotNullOfOrNull { result ->
        val content = result.content ?: return@firstNotNullOfOrNull null
        if (hasAskUserStatusField(content)) return@firstNotNullOfOrNull null
        runCatching { askJson.decodeFromString(AskUserAnswer.serializer(), content) }
            .getOrNull()
            ?.takeIf {
                it.answers.isNotEmpty() ||
                    it.customAnswers.values.any(String::isNotBlank) ||
                    !it.other.isNullOrBlank() ||
                    it.skipped
            }
    } ?: return null
    return AskUserAnswered(request, answer)
}

/** 带有 `status` 字段的回执（如 `error` 或异步受理 `pending`）不是最终用户回答 JSON。 */
private fun hasAskUserStatusField(content: String): Boolean = runCatching {
    (askJson.parseToJsonElement(content) as? JsonObject)
        ?.containsKey("status") == true
}.getOrDefault(false)

/**
 * 提问不经工具执行器，助手消息里只有工具调用、回答是随后的 TOOL 消息；这里补成执行步骤，
 * 让提问与普通工具一样进入工具步骤，再由 [askUserSteps] 换成摘要卡。已有执行步骤的调用不重复补。
 */
internal fun askUserSyntheticSteps(
    message: Message,
    followingTools: List<Message>,
): List<ExecutionStep> {
    val recorded = message.executionSteps.orEmpty().mapNotNullTo(mutableSetOf()) { it.toolCallId }
    return message.toolCalls.orEmpty()
        .filter { it.name == AskUserLimits.TOOL_NAME && it.id !in recorded }
        .flatMap { call ->
            val result = followingTools.firstOrNull { it.toolCallId == call.id }
            listOfNotNull(
                ExecutionStep(
                    id = "ask-${call.id}",
                    type = "tool_call",
                    toolName = AskUserLimits.TOOL_NAME,
                    toolArgs = call.arguments,
                    toolCallId = call.id,
                    timestamp = message.createdAt,
                ),
                result?.let {
                    ExecutionStep(
                        id = "ask-${call.id}-result",
                        type = if (isAskUserFailure(it.content)) "error" else "tool_result",
                        toolName = AskUserLimits.TOOL_NAME,
                        toolCallId = call.id,
                        content = it.content,
                        timestamp = it.createdAt,
                    )
                },
            )
        }
}

/** 失败结果是 `{"status":"error",…}`；回答 JSON 没有 status 字段。 */
private fun isAskUserFailure(content: String): Boolean = runCatching {
    (askJson.parseToJsonElement(content) as? JsonObject)
        ?.get("status")?.let { (it as? JsonPrimitive)?.content } == "error"
}.getOrDefault(false)

/** 一组工具步骤中的提问：[answered] 渲染为摘要卡，[hidden] 是不再显示为工具行的步骤 ID（已答或仍待回答）。 */
internal data class AskUserSteps(val answered: List<AskUserAnswered>, val hidden: Set<String>)

internal fun askUserSteps(steps: List<ExecutionStep>): AskUserSteps {
    val invocations = toolInvocations(steps).filter { it.name == AskUserLimits.TOOL_NAME }
    if (invocations.isEmpty()) return AskUserSteps(emptyList(), emptySet())
    val answered = mutableListOf<AskUserAnswered>()
    val hidden = mutableSetOf<String>()
    invocations.forEach { invocation ->
        val parsed = askUserAnswered(invocation)
        // 失败的提问（参数不合法、被停止）保留为工具行，展示错误；成功与待回答的不再重复成工具行。
        if (parsed != null || !invocation.complete) invocation.steps.mapTo(hidden) { it.id }
        parsed?.let(answered::add)
    }
    return AskUserSteps(answered, hidden)
}

// ── 待回答提问卡 ──

/**
 * 待回答的提问卡：多题时以页签切换，单选题选定预设后自动跳到下一道未答题；
 * 每题末尾提供内联「其他（自定义回答 / 补充说明）」卡，单选与预设互斥、多选与预设共存。
 * [onSubmit] 交回各题预设与自定义回答，[onSkip] 跳过整次提问。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AskUserCard(
    request: AskUserRequest,
    onSubmit: (AskUserAnswer) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** 区分不同提问的键（建议传入 [askUserStateKey]），换题时作答草稿与保存槽位均完全隔离。 */
    stateKey: String = "",
    isAsync: Boolean = false,
    agentRunning: Boolean = false,
    /** 内联自定义输入框获得或失去焦点时通知外层聊天列表，便于随软键盘抬升保持输入框可见。 */
    onCustomInputFocusChanged: ((Boolean) -> Unit)? = null,
    /** 展开自定义输入区或编辑自定义内容时通知外层聊天列表，必要时将卡片滚回输入浮岛上方。 */
    onCustomInputInteract: (() -> Unit)? = null,
) {
    val haptics = LocalInfinityHaptics.current
    val animationsEnabled = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    val accent = MaterialTheme.colorScheme.primary
    val count = request.questions.size
    if (count == 0) return
    val draftState = rememberAskUserDraftState(stateKey = stateKey, count = count)
    var tab by draftState.tabState
    var drafts by draftState.draftsState
    val safeTab = tab.coerceIn(0, count - 1)
    fun draftAt(index: Int): AskUserQuestionDraft = drafts.getOrElse(index) { AskUserQuestionDraft() }
    fun updateDraft(index: Int, transform: (AskUserQuestionDraft) -> AskUserQuestionDraft): List<AskUserQuestionDraft> =
        List(count) { i ->
            val base = draftAt(i)
            if (i == index) transform(base) else base
        }

    val normalizedDrafts = List(count) { draftAt(it) }
    val complete = askUserIsComplete(request, normalizedDrafts)
    val last = safeTab == count - 1
    DecisionFlowLayout(
        icon = Icons.AutoMirrored.Rounded.HelpOutline,
        accent = accent,
        modifier = modifier.padding(vertical = 8.dp).testTag(UiTags.CHAT_ASK_CARD),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (count > 1) {
                    pluralStringResource(Res.plurals.ask_card_title_many, count, count)
                } else {
                    stringResource(Res.string.ask_card_title)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (isAsync) InteractiveAsyncBadge(agentRunning = agentRunning)
            if (count > 1) {
                Text(
                    text = "${(safeTab + 1).toString().padStart(2, '0')} / ${count.toString().padStart(2, '0')}",
                    color = accent,
                    fontFamily = InfinityMonospace,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
        if (count > 1) {
            val doneLabel = stringResource(Res.string.ask_card_tab_done)
            InfinitySegmentedControl(
                segments = request.questions.mapIndexed { index, item ->
                    val done = askUserQuestionAnswered(draftAt(index))
                    InfinitySegment(
                        value = index,
                        label = "${index + 1} ${item.header}",
                        tag = UiTags.CHAT_ASK_TAB_PREFIX + index,
                        // 已作答的题目在名称前加勾，读屏随页签一起读出“已回答”。
                        leading = if (done) {
                            { Icon(Icons.Rounded.Check, contentDescription = doneLabel, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                    )
                },
                selected = safeTab,
                onSelect = { tab = it },
                compact = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val compactQuestions = request.questions.all { item ->
            item.options.size <= 3 && item.options.all { it.description.isBlank() }
        }
        DecisionFlowColumns(allowSplit = compactQuestions, lead = {
            AnimatedContent(
                targetState = safeTab,
                transitionSpec = {
                    if (animationsEnabled) {
                        InfinityMotion.sharedAxisX(targetState > initialState)
                    } else {
                        ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
                    }
                },
                label = "ask_card_question",
            ) { shown ->
                val current = request.questions[shown]
                val draft = draftAt(shown)
                Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text(current.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = stringResource(if (current.multiSelect) Res.string.ask_card_multi_hint else Res.string.ask_card_single_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    val scheme = MaterialTheme.colorScheme
                    val optionTitleStyle = MaterialTheme.typography.titleSmall
                    val optionDescStyle = MaterialTheme.typography.bodySmall
                    // 每题末尾固定提供带副标的「其他」卡，全题选项统一按双行卡最小高度垂直居中，确保等高齐整。
                    val optionMinHeight = with(LocalDensity.current) {
                        maxOf(
                            InfinitySpacing.RowTwoLineHeight,
                            optionTitleStyle.lineHeight.toDp() + 3.dp + optionDescStyle.lineHeight.toDp() + 20.dp,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .then(if (!current.multiSelect) Modifier.selectableGroup() else Modifier),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        fun selectPreset(index: Int) {
                            val updated = updateDraft(shown) { askUserTogglePreset(current, it, index) }
                            drafts = updated
                            if (!current.multiSelect) askUserNextUnanswered(request, updated, shown)?.let { tab = it }
                        }
                        // 保留选项原有的语义和草稿。仅当短标签能完整显示时，才收为一行。
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val brief = current.options.size in 2..3 &&
                                current.options.all { it.label.length <= 3 && it.description.isBlank() } &&
                                maxWidth >= 90.dp * current.options.size.toFloat() * LocalDensity.current.fontScale
                            when {
                                brief && !current.multiSelect -> InfinitySegmentedControl(
                                    segments = current.options.mapIndexed { index, option ->
                                        InfinitySegment(index, option.label, tag = "${UiTags.CHAT_ASK_OPTION_PREFIX}${shown}_$index")
                                    },
                                    selected = draft.selected.singleOrNull(),
                                    onSelect = ::selectPreset,
                                    enabled = enabled,
                                    fillWidth = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                brief -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    current.options.forEachIndexed { index, option ->
                                        InfinityFilterChip(
                                            selected = index in draft.selected,
                                            onClick = { selectPreset(index) },
                                            label = { Text(option.label) },
                                            enabled = enabled,
                                            showSelectedCheck = true,
                                            modifier = Modifier.weight(1f).testTag("${UiTags.CHAT_ASK_OPTION_PREFIX}${shown}_$index"),
                                        )
                                    }
                                }
                                else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    current.options.forEachIndexed { index, option ->
                                        val checked = index in draft.selected
                                        val pick = {
                                            haptics.perform(InfinityHapticEvent.SELECTION)
                                            selectPreset(index)
                                        }
                                        val rowModifier = if (current.multiSelect) {
                                            Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { pick() })
                                        } else {
                                            Modifier.selectable(selected = checked, enabled = enabled, role = Role.RadioButton, onClick = pick)
                                        }
                                        Surface(
                                            shape = InfinityShapeTokens.Medium,
                                            color = if (checked) scheme.primaryContainer.copy(alpha = 0.28f) else chatCardWellColor(),
                                            border = BorderStroke(
                                                width = if (checked) 1.dp else 0.5.dp,
                                                color = if (checked) scheme.primary else chatCardBorderColor(),
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(InfinityShapeTokens.Medium)
                                                .then(rowModifier)
                                                .testTag("${UiTags.CHAT_ASK_OPTION_PREFIX}${shown}_$index"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = optionMinHeight)
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                                        Text(
                                                            text = option.label,
                                                            style = optionTitleStyle,
                                                            color = scheme.onSurface,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                    if (option.description.isNotBlank()) {
                                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                                            Text(
                                                                text = option.description,
                                                                style = optionDescStyle,
                                                                color = scheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                            )
                                                        }
                                                    }
                                                }
                                                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                                    if (current.multiSelect) Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
                                                    else RadioButton(selected = checked, onClick = null, enabled = enabled)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 逐题「其他（自定义回答 / 补充说明）」卡：与预设选项卡同尺寸同外观，选中后展开内联输入框。
                        val customSelected = draft.customSelected
                        val customCodePoints = askUserCustomCodePoints(draft.customText)
                        val customOverLimit = draft.isCustomOverLimit()
                        val customLabel = stringResource(
                            if (current.multiSelect) Res.string.ask_card_custom_multi_label else Res.string.ask_card_custom_single_label,
                        )
                        val customDesc = stringResource(
                            if (current.multiSelect) Res.string.ask_card_custom_multi_desc else Res.string.ask_card_custom_single_desc,
                        )
                        val customPlaceholder = stringResource(
                            if (current.multiSelect) Res.string.ask_card_custom_multi_placeholder else Res.string.ask_card_custom_single_placeholder,
                        )
                        val pickCustom = {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            val expanding = !draft.customSelected
                            drafts = updateDraft(shown) { askUserToggleCustom(current, it) }
                            if (expanding) onCustomInputInteract?.invoke()
                        }
                        val customRowModifier = if (current.multiSelect) {
                            Modifier.toggleable(value = customSelected, enabled = enabled, role = Role.Checkbox, onValueChange = { pickCustom() })
                        } else {
                            Modifier.selectable(selected = customSelected, enabled = enabled, role = Role.RadioButton, onClick = pickCustom)
                        }
                        Surface(
                            shape = InfinityShapeTokens.Medium,
                            color = if (customSelected) scheme.primaryContainer.copy(alpha = 0.28f) else chatCardWellColor(),
                            border = BorderStroke(
                                width = if (customSelected) 1.dp else 0.5.dp,
                                color = if (customSelected) scheme.primary else chatCardBorderColor(),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(customRowModifier)
                                        .heightIn(min = optionMinHeight)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("${UiTags.CHAT_ASK_CUSTOM_OPTION_PREFIX}$shown"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = null,
                                                tint = if (customSelected) scheme.primary else scheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            InfinityScrollingLine(Modifier.weight(1f)) {
                                                Text(
                                                    text = customLabel,
                                                    style = optionTitleStyle,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                text = customDesc,
                                                style = optionDescStyle,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                        if (current.multiSelect) Checkbox(checked = customSelected, onCheckedChange = null, enabled = enabled)
                                        else RadioButton(selected = customSelected, onClick = null, enabled = enabled)
                                    }
                                }
                                AnimatedVisibility(
                                    visible = customSelected,
                                    enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                                    exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
                                ) {
                                    var customFieldFocused by remember { mutableStateOf(false) }
                                    DisposableEffect(Unit) {
                                        onDispose {
                                            if (customFieldFocused) {
                                                customFieldFocused = false
                                                onCustomInputFocusChanged?.invoke(false)
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        InfinityTextField(
                                            value = draft.customText,
                                            onValueChange = { text ->
                                                if (text != draft.customText) {
                                                    drafts = updateDraft(shown) { askUserUpdateCustomText(it, text) }
                                                    onCustomInputInteract?.invoke()
                                                }
                                            },
                                            enabled = enabled,
                                            isError = customOverLimit,
                                            placeholder = {
                                                Text(
                                                    text = customPlaceholder,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .pointerInput(Unit) {
                                                    awaitEachGesture {
                                                        awaitFirstDown(
                                                            requireUnconsumed = false,
                                                            pass = PointerEventPass.Initial,
                                                        )
                                                        if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                                            onCustomInputInteract?.invoke()
                                                        }
                                                    }
                                                }
                                                .onFocusChanged { focusState ->
                                                    if (customFieldFocused != focusState.isFocused) {
                                                        customFieldFocused = focusState.isFocused
                                                        onCustomInputFocusChanged?.invoke(focusState.isFocused)
                                                    }
                                                }
                                                .testTag("${UiTags.CHAT_ASK_CUSTOM_INPUT_PREFIX}$shown"),
                                        )
                                        AnimatedVisibility(
                                            visible = customOverLimit,
                                            enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                                            exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    Res.string.ask_card_custom_too_long,
                                                    customCodePoints,
                                                    AskUserLimits.MAX_CUSTOM_ANSWER_CODE_POINTS,
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.error,
                                                modifier = Modifier
                                                    .padding(start = 2.dp)
                                                    .semantics { liveRegion = LiveRegionMode.Polite }
                                                    .testTag("${UiTags.CHAT_ASK_CUSTOM_ERROR_PREFIX}$shown"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }, actions = {
            // 未到最后一题时主按钮是“下一题”；到最后一题时提交，所有题均有效作答且通过校验才可用。
            val primaryEnabled = enabled && if (last) complete else askUserQuestionAnswered(draftAt(safeTab))
            InfinityPillRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), spacing = 8.dp) {
                InfinityPillButton(
                    text = stringResource(Res.string.ask_card_skip),
                    onClick = onSkip,
                    enabled = enabled,
                    modifier = Modifier.testTag(UiTags.CHAT_ASK_SKIP),
                )
                InfinityPillButton(
                    text = stringResource(if (last) Res.string.ask_card_submit else Res.string.ask_card_next),
                    onClick = {
                        if (last) {
                            val answer = askUserAnswerOf(request, normalizedDrafts)
                            if (AskUserValidation.answer(request, answer) == null) {
                                haptics.perform(InfinityHapticEvent.CONFIRM)
                                onSubmit(answer)
                            }
                        } else {
                            tab = safeTab + 1
                        }
                    },
                    tone = InfinityPillTone.PRIMARY,
                    enabled = primaryEnabled,
                    modifier = Modifier.testTag(UiTags.CHAT_ASK_SUBMIT),
                )
            }
        })
    }
}

internal class AskUserDraftState(
    val tabState: MutableIntState,
    val draftsState: MutableState<List<AskUserQuestionDraft>>,
) {
    var tab: Int by tabState
    var drafts: List<AskUserQuestionDraft> by draftsState
}

@Composable
internal fun rememberAskUserDraftState(stateKey: String, count: Int): AskUserDraftState =
    key(stateKey) {
        val tabState = rememberSaveable(stateKey) { mutableIntStateOf(0) }
        val draftsState = rememberSaveable(stateKey, saver = DraftsSaver) {
            mutableStateOf(List(count) { AskUserQuestionDraft() })
        }
        remember(tabState, draftsState) {
            AskUserDraftState(tabState = tabState, draftsState = draftsState)
        }
    }

private val DraftsSaver = Saver<MutableState<List<AskUserQuestionDraft>>, ArrayList<String>>(
    save = { state -> encodeAskUserDrafts(state.value) },
    restore = { saved -> mutableStateOf(decodeAskUserDrafts(saved)) },
)

// ── 已答提问摘要 ──

/** 回合中已答的提问：按原题顺序回显每题的预设选项与逐题自定义原文，旧整单补充与跳过各自保留展示。 */
@Composable
internal fun AskUserAnsweredCard(answered: AskUserAnswered, modifier: Modifier = Modifier) {
    val answer = answered.answer
    val separator = stringResource(Res.string.ask_card_answer_separator)
    val rows: List<Pair<String, String>> = if (answer.skipped) {
        listOf(stringResource(Res.string.ask_card_answered_skipped_head) to stringResource(Res.string.ask_card_answered_skipped))
    } else {
        val built = mutableListOf<Pair<String, String>>()
        for (question in answered.request.questions) {
            val cleanPreset = answer.answers[question.header]?.filter(String::isNotBlank)?.takeIf { it.isNotEmpty() }
            val cleanCustom = answer.customAnswers[question.header]?.takeIf(String::isNotBlank)
            val combined = if (cleanPreset != null && cleanCustom != null) {
                stringResource(Res.string.ask_card_answered_with_custom, cleanPreset.joinToString(separator), cleanCustom)
            } else {
                null
            }
            val value = askUserAnsweredValue(
                presetLabels = cleanPreset,
                customText = cleanCustom,
                separator = separator,
                combine = { _, _ -> combined.orEmpty() },
            )
            if (value != null) built += question.header to value
        }
        val other = answer.other?.takeIf(String::isNotBlank)
        if (other != null) {
            built += stringResource(Res.string.ask_card_answered_other) to other
        }
        built
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).testTag(UiTags.CHAT_ASK_ANSWERED),
        shape = InfinityShapeTokens.Medium,
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, chatCardBorderColor()),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(
                    if (answer.skipped) Res.string.ask_card_answered_title_skipped else Res.string.ask_card_answered_title,
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            rows.forEach { (head, value) ->
                Row {
                    Text(
                        head,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(88.dp),
                    )
                    Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
