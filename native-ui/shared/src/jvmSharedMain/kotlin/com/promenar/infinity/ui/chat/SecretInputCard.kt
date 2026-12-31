package com.promenar.infinity.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.domain.secret.PendingSecretInput
import com.promenar.infinity.domain.secret.SecretDestination
import com.promenar.infinity.domain.secret.SecretExposure
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.secret.SecretKind
import com.promenar.infinity.domain.secret.SecretOutputCard
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.secret_input_cancel
import com.promenar.infinity.resources.secret_input_cancelled
import com.promenar.infinity.resources.secret_input_command_readable
import com.promenar.infinity.resources.secret_input_dest_env
import com.promenar.infinity.resources.secret_input_dest_job
import com.promenar.infinity.resources.secret_input_dest_saved_to
import com.promenar.infinity.resources.secret_input_expired
import com.promenar.infinity.resources.secret_input_expires_in
import com.promenar.infinity.resources.secret_input_failed
import com.promenar.infinity.resources.secret_input_field_api_key
import com.promenar.infinity.resources.secret_input_field_other
import com.promenar.infinity.resources.secret_input_field_passphrase
import com.promenar.infinity.resources.secret_input_field_password
import com.promenar.infinity.resources.secret_input_field_token
import com.promenar.infinity.resources.secret_input_github_browser
import com.promenar.infinity.resources.secret_input_hint
import com.promenar.infinity.resources.secret_input_keep
import com.promenar.infinity.resources.secret_input_keep_once
import com.promenar.infinity.resources.secret_input_lifetime
import com.promenar.infinity.resources.secret_input_lifetime_session
import com.promenar.infinity.resources.secret_input_saved
import com.promenar.infinity.resources.secret_input_saved_plain
import com.promenar.infinity.resources.secret_input_saved_username
import com.promenar.infinity.resources.secret_input_scope
import com.promenar.infinity.resources.secret_input_scope_session
import com.promenar.infinity.resources.secret_input_submit_credential
import com.promenar.infinity.resources.secret_input_submit_env
import com.promenar.infinity.resources.secret_input_submit_job
import com.promenar.infinity.resources.secret_input_submitting
import com.promenar.infinity.resources.secret_input_title
import com.promenar.infinity.resources.secret_input_username
import com.promenar.infinity.resources.secret_input_visibility
import com.promenar.infinity.resources.secret_input_visibility_job
import com.promenar.infinity.resources.secret_input_visibility_saved
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.SecretField
import com.promenar.infinity.ui.common.PrecisionActions
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// ── 展示逻辑（纯函数，界面与测试共用）──

/** 保密输入卡跨轮次唯一状态键，避免服务商复用短 toolCallId 或外层复用保存槽位时残留用户名。 */
internal fun secretInputStateKey(pending: PendingSecretInput): String =
    "${pending.sessionId}:${pending.assistantMessageId}:${pending.toolCallId}"

internal fun secretInputListItemKey(stateKey: String): String =
    if (stateKey.isNotBlank()) "secret_input:$stateKey" else "secret_input"

@Composable
internal fun rememberSecretInputUsername(stateKey: String, defaultUsername: String): MutableState<String> =
    key(stateKey) {
        rememberSaveable(stateKey) { mutableStateOf(defaultUsername) }
    }

/**
 * `request_secret` 与 `show_secret` 不一定产生常规执行步骤，这里仿照 [askUserSyntheticSteps] 补成步骤，
 * 使已提交回执与输出卡内联停留在发起调用的那一步，不再黏在整组消息最底部。
 */
internal fun secretSyntheticSteps(
    message: Message,
    followingTools: List<Message>,
): List<ExecutionStep> {
    val recorded = message.executionSteps.orEmpty().mapNotNullTo(mutableSetOf()) { it.toolCallId }
    val names = setOf(
        SecretIoLimits.REQUEST_TOOL_NAME,
        SecretIoLimits.SHOW_TOOL_NAME,
    )
    return message.toolCalls.orEmpty()
        .filter { it.name in names && it.id !in recorded }
        .flatMap { call ->
            val result = followingTools.firstOrNull { it.toolCallId == call.id }
            listOfNotNull(
                ExecutionStep(
                    id = "secret-${call.id}",
                    type = "tool_call",
                    toolName = call.name,
                    toolArgs = call.arguments,
                    toolCallId = call.id,
                    timestamp = message.createdAt,
                ),
                result?.let {
                    ExecutionStep(
                        id = "secret-${call.id}-result",
                        type = if (it.status == "error") "error" else "tool_result",
                        toolName = call.name,
                        toolCallId = call.id,
                        content = it.content,
                        timestamp = it.createdAt,
                    )
                },
            )
        }
}

/** 一组工具步骤中内联呈现的保密回执与输出卡，以及应从工具折叠行隐藏的步骤 ID。 */
internal data class InlineSecretSteps(
    val receipts: List<SecretInputReceipt>,
    val cards: List<SecretOutputCard>,
    val hidden: Set<String>,
)

internal fun inlineSecretSteps(
    steps: List<ExecutionStep>,
    receipts: List<SecretInputReceipt>,
    cards: List<SecretOutputCard>,
    rawToolCallIds: Map<String, String> = emptyMap(),
): InlineSecretSteps {
    val requestName = SecretIoLimits.REQUEST_TOOL_NAME
    val showName = SecretIoLimits.SHOW_TOOL_NAME
    val invocations = toolInvocations(steps).filter { it.name == requestName || it.name == showName }
    if (invocations.isEmpty()) return InlineSecretSteps(emptyList(), emptyList(), emptySet())
    val receiptByCallId = receipts.associateBy { it.toolCallId }
    val cardsByCallId = cards.groupBy { it.toolCallId }
    val matchedReceipts = mutableListOf<SecretInputReceipt>()
    val matchedCards = mutableListOf<SecretOutputCard>()
    val hidden = mutableSetOf<String>()
    invocations.forEach { invocation ->
        val callId = invocation.steps.firstNotNullOfOrNull { rawToolCallIds[it.id] }
            ?: invocation.call?.toolCallId
            ?: invocation.steps.firstNotNullOfOrNull { it.toolCallId }
            ?: return@forEach
        if (invocation.name == requestName) {
            val receipt = receiptByCallId[callId]
            if (receipt != null) {
                matchedReceipts += receipt
                invocation.steps.mapTo(hidden) { it.id }
            } else if (!invocation.complete) {
                // 等待用户填写中的请求由输入卡展示，不重复显示工具行。
                invocation.steps.mapTo(hidden) { it.id }
            }
        } else if (invocation.name == showName) {
            val matched = cardsByCallId[callId].orEmpty()
            if (matched.isNotEmpty()) {
                matchedCards += matched
                invocation.steps.mapTo(hidden) { it.id }
            }
        }
    }
    return InlineSecretSteps(matchedReceipts, matchedCards, hidden)
}

/** 距失效的剩余时间（分、秒）；已到期返回 null。 */
internal fun secretInputRemaining(expiresAtMillis: Long, nowMillis: Long): Pair<Int, Int>? {
    val left = expiresAtMillis - nowMillis
    if (left <= 0) return null
    val seconds = ((left + 999) / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return seconds / 60 to seconds % 60
}

/** 去向在卡片上的三种呈现：持久凭据、写入任务终端、本会话环境变量。 */
internal enum class SecretInputStyle { CREDENTIAL, JOB, SESSION_ENV }

internal fun secretInputStyle(destination: SecretDestination): SecretInputStyle = when (destination) {
    is SecretDestination.GitCredential, is SecretDestination.SshHost, is SecretDestination.ProviderApiKey -> SecretInputStyle.CREDENTIAL
    is SecretDestination.JobInput -> SecretInputStyle.JOB
    is SecretDestination.SessionEnv -> SecretInputStyle.SESSION_ENV
}

/** 必填项都已填写：值不为空，需要用户名时用户名不为空白。 */
internal fun secretInputReady(valueLength: Int, needsUsername: Boolean, username: String): Boolean =
    valueLength > 0 && (!needsUsername || username.isNotBlank())

private fun secretFieldLabel(kind: SecretKind): StringResource = when (kind) {
    SecretKind.PASSWORD -> Res.string.secret_input_field_password
    SecretKind.TOKEN -> Res.string.secret_input_field_token
    SecretKind.API_KEY -> Res.string.secret_input_field_api_key
    SecretKind.PASSPHRASE -> Res.string.secret_input_field_passphrase
    SecretKind.OTHER -> Res.string.secret_input_field_other
}

// ── 待输入卡 ──

/**
 * 保密输入卡：说明用途、去向与 Agent 可见性，用户填写后由 [onSubmit] 交给协调器落地。
 *
 * 值只在本卡的 Compose 状态里（不进 rememberSaveable，旋转或进程重建即丢弃），提交时转成 [CharArray]
 * 交出并立即清空输入框；数组由接收方清零。Compose 文本输入只能用 String，输入期间存在平台无法原地擦除的
 * 短生命周期字符串，这一点与 [SecretField] 相同。卡片获得焦点或有内容时窗口禁止截屏。
 */
@Composable
internal fun SecretInputCard(
    pending: PendingSecretInput,
    onSubmit: (value: CharArray, username: String?) -> Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    submitting: Boolean = false,
    error: String? = null,
    /** 去向是 github.com 且应用配置了浏览器登录时显示；为 null 时不显示入口。 */
    onGitHubBrowserLogin: (() -> Unit)? = null,
    nowMillis: () -> Long = System::currentTimeMillis,
    isAsync: Boolean = false,
    agentRunning: Boolean = false,
    onInputFocusChanged: ((Boolean) -> Unit)? = null,
    onInputInteract: (() -> Unit)? = null,
) {
    val haptics = LocalInfinityHaptics.current
    val warning = MaterialTheme.infinityDomainColors.warning
    val key = secretInputStateKey(pending)
    var value by remember(key) { mutableStateOf("") }
    var focused by remember(key) { mutableStateOf(false) }
    var usernameFocused by remember(key) { mutableStateOf(false) }
    var reportedFocus by remember(key) { mutableStateOf(false) }
    fun updateInputFocus(secret: Boolean = focused, user: Boolean = usernameFocused) {
        focused = secret
        usernameFocused = user
        val anyFocused = secret || user
        if (reportedFocus != anyFocused) {
            reportedFocus = anyFocused
            onInputFocusChanged?.invoke(anyFocused)
        }
    }
    DisposableEffect(key) {
        onDispose {
            if (reportedFocus) {
                reportedFocus = false
                onInputFocusChanged?.invoke(false)
            }
        }
    }
    var username by rememberSecretInputUsername(
        stateKey = key,
        defaultUsername = (pending.request.destination as? SecretDestination.GitCredential)?.username.orEmpty(),
    )
    var now by remember(key) { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(key, pending.expiresAtMillis) {
        while (now < pending.expiresAtMillis) {
            delay(1_000)
            now = nowMillis()
        }
        value = ""
    }
    val remaining = secretInputRemaining(pending.expiresAtMillis, now)
    SecureWindowEffect(active = remaining != null && (focused || value.isNotEmpty()))
    if (remaining == null) {
        SecretInputReceiptRow(
            icon = Icons.Rounded.RemoveCircleOutline,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(Res.string.secret_input_expired),
            detail = null,
            modifier = modifier,
        )
        return
    }
    val style = secretInputStyle(pending.request.destination)
    val animate = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    PrecisionActions {
        DecisionFlowLayout(
            icon = Icons.Rounded.Key,
            accent = warning,
            modifier = modifier.padding(vertical = 8.dp)
                .then(if (animate) Modifier.animateContentSize() else Modifier)
                .testTag(UiTags.CHAT_SECRET_INPUT_CARD),
        ) {
            DecisionFlowColumns(
                lead = {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.secret_input_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = warning,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Text(
                            text = stringResource(
                                Res.string.secret_input_expires_in,
                                remaining.first,
                                remaining.second.toString().padStart(2, '0'),
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isAsync) {
                        InteractiveAsyncBadge(agentRunning = agentRunning, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text(
                        pending.request.purpose,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DecisionDetail(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                        when (style) {
                            SecretInputStyle.CREDENTIAL -> {
                                SecretInfoRow(stringResource(Res.string.secret_input_dest_saved_to), pending.destinationLabel)
                                DetailRule()
                                SecretInfoRow(stringResource(Res.string.secret_input_visibility), stringResource(Res.string.secret_input_visibility_saved))
                            }
                            SecretInputStyle.JOB -> {
                                SecretInfoRow(stringResource(Res.string.secret_input_dest_job), pending.destinationLabel)
                                DetailRule()
                                SecretInfoRow(stringResource(Res.string.secret_input_keep), stringResource(Res.string.secret_input_keep_once))
                                SecretInfoRow(stringResource(Res.string.secret_input_visibility), stringResource(Res.string.secret_input_visibility_job))
                            }
                            SecretInputStyle.SESSION_ENV -> {
                                SecretInfoRow(stringResource(Res.string.secret_input_dest_env), pending.destinationLabel, monospace = true)
                                DetailRule()
                                SecretInfoRow(stringResource(Res.string.secret_input_scope), stringResource(Res.string.secret_input_scope_session))
                                SecretInfoRow(stringResource(Res.string.secret_input_lifetime), stringResource(Res.string.secret_input_lifetime_session))
                            }
                        }
                        if (pending.exposure == SecretExposure.COMMAND_READABLE) {
                            SecretWarningNote(stringResource(Res.string.secret_input_command_readable))
                        }
                    }
                },
                actions = {
                    if (pending.needsUsername) {
                        InfinityTextField(
                            value = username,
                            textStyle = LocalTextStyle.current.forInput(),
                            onValueChange = { next ->
                                if (next != username) {
                                    username = next
                                    onInputInteract?.invoke()
                                }
                            },
                            label = { Text(stringResource(Res.string.secret_input_username)) },
                            singleLine = true,
                            enabled = !submitting,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                            onInputInteract?.invoke()
                                        }
                                    }
                                }
                                .onFocusChanged { updateInputFocus(user = it.isFocused) }
                                .semantics { contentType = ContentType.Username }
                                .testTag(UiTags.CHAT_SECRET_INPUT_USERNAME),
                        )
                    }
                    SecretField(
                        value = value,
                        onValueChange = { next ->
                            if (next != value) {
                                value = next
                                onInputInteract?.invoke()
                            }
                        },
                        hasStoredSecret = false,
                        onRevealRequest = { null },
                        onClear = { value = "" },
                        label = stringResource(secretFieldLabel(pending.request.kind)),
                        placeholder = stringResource(secretFieldLabel(pending.request.kind)),
                        isError = error != null,
                        modifier = Modifier
                            .padding(top = if (pending.needsUsername) 8.dp else 0.dp)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                        onInputInteract?.invoke()
                                    }
                                }
                            }
                            .onFocusChanged { updateInputFocus(secret = it.isFocused) }
                            .semantics { contentType = ContentType.Password }
                            .testTag(UiTags.CHAT_SECRET_INPUT_FIELD),
                    )
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(Res.string.secret_input_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (error != null) {
                        Text(
                            stringResource(Res.string.secret_input_failed, error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    DetailRule(Modifier.padding(top = 8.dp))
                    if (pending.offersGitHubBrowserLogin && onGitHubBrowserLogin != null) {
                        InfinityPillRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            InfinityPillButton(
                                text = stringResource(Res.string.secret_input_github_browser),
                                onClick = onGitHubBrowserLogin,
                                enabled = !submitting,
                                compact = true,
                                icon = Icons.Rounded.OpenInBrowser,
                                modifier = Modifier.testTag(UiTags.CHAT_SECRET_INPUT_GITHUB_LOGIN),
                            )
                        }
                    }
                    InfinityPillRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), spacing = 8.dp) {
                        InfinityPillButton(
                            compact = true,
                            text = stringResource(Res.string.secret_input_cancel),
                            onClick = {
                                value = ""
                                onCancel()
                            },
                            enabled = !submitting,
                            modifier = Modifier.testTag(UiTags.CHAT_SECRET_INPUT_CANCEL),
                        )
                        InfinityPillButton(
                            compact = true,
                            text = stringResource(
                                when {
                                    submitting -> Res.string.secret_input_submitting
                                    style == SecretInputStyle.CREDENTIAL -> Res.string.secret_input_submit_credential
                                    style == SecretInputStyle.JOB -> Res.string.secret_input_submit_job
                                    else -> Res.string.secret_input_submit_env
                                },
                            ),
                            onClick = {
                                haptics.perform(InfinityHapticEvent.CONFIRM)
                                val chars = value.toCharArray()
                                value = ""
                                onSubmit(chars, username.takeIf { pending.needsUsername || it.isNotBlank() })
                            },
                            tone = InfinityPillTone.PRIMARY,
                            enabled = !submitting && secretInputReady(value.length, pending.needsUsername, username),
                            modifier = Modifier.testTag(UiTags.CHAT_SECRET_INPUT_SUBMIT),
                        )
                    }
                },
            )
        }
    }
}

/** 卡片里“标题 · 值”的一行。 */
@Composable
internal fun SecretInfoRow(head: String, value: String, monospace: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            head,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 76.dp, max = 132.dp),
        )
        Text(
            value,
            style = if (monospace) MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace) else MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 警示色风险提示块。 */
@Composable
internal fun SecretWarningNote(text: String, modifier: Modifier = Modifier) {
    InfinityStatusStrip(
        kind = InfinityStatusKind.Warning,
        message = text,
        modifier = modifier,
    )
}

// ── 提交后的单行回执 ──

@Composable
internal fun SecretInputReceiptCard(receipt: SecretInputReceipt, modifier: Modifier = Modifier) {
    when (receipt.status) {
        SecretInputReceipt.Status.SAVED -> {
            val savedUsername = receipt.username
            val detail = if (savedUsername != null) {
                stringResource(Res.string.secret_input_saved_username, savedUsername)
            } else {
                stringResource(Res.string.secret_input_saved_plain)
            }
            SecretInputReceiptRow(
                icon = Icons.Rounded.CheckCircle,
                tint = MaterialTheme.infinityDomainColors.success,
                title = stringResource(Res.string.secret_input_saved, receipt.destinationLabel),
                detail = detail,
                modifier = modifier,
            )
        }
        SecretInputReceipt.Status.CANCELLED -> SecretInputReceiptRow(
            icon = Icons.Rounded.RemoveCircleOutline,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(Res.string.secret_input_cancelled),
            detail = null,
            modifier = modifier,
        )
        SecretInputReceipt.Status.EXPIRED -> SecretInputReceiptRow(
            icon = Icons.Rounded.RemoveCircleOutline,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(Res.string.secret_input_expired),
            detail = null,
            modifier = modifier,
        )
    }
}

@Composable
private fun SecretInputReceiptRow(icon: ImageVector, tint: Color, title: String, detail: String?, modifier: Modifier = Modifier) {
    PrecisionActions {
        DecisionFlowLayout(
            icon = icon,
            accent = tint,
            modifier = modifier.padding(vertical = 4.dp).testTag(UiTags.CHAT_SECRET_INPUT_RECEIPT),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
