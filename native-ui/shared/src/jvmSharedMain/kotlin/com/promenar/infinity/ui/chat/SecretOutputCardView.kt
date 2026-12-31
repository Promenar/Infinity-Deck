package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.domain.secret.SecretDestination
import com.promenar.infinity.domain.secret.SecretInputOutcome
import com.promenar.infinity.domain.secret.SecretOutputCard
import com.promenar.infinity.domain.secret.SecretSlotState
import com.promenar.infinity.domain.secret.SecretSource
import com.promenar.infinity.domain.secret.SshSecretField
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.secret_input_visibility
import com.promenar.infinity.resources.secret_output_bytes
import com.promenar.infinity.resources.secret_output_cleared
import com.promenar.infinity.resources.secret_output_clip_label
import com.promenar.infinity.resources.secret_output_copied
import com.promenar.infinity.resources.secret_output_copy
import com.promenar.infinity.resources.secret_output_destroy
import com.promenar.infinity.resources.secret_output_destroy_message
import com.promenar.infinity.resources.secret_output_destroy_title
import com.promenar.infinity.resources.secret_output_destroyed
import com.promenar.infinity.resources.secret_output_hide
import com.promenar.infinity.resources.secret_output_hide_in
import com.promenar.infinity.resources.secret_output_more_cd
import com.promenar.infinity.resources.secret_output_replaced
import com.promenar.infinity.resources.secret_output_retain
import com.promenar.infinity.resources.secret_output_retain_value
import com.promenar.infinity.resources.secret_output_reveal
import com.promenar.infinity.resources.secret_output_revealed_note
import com.promenar.infinity.resources.secret_output_save_as
import com.promenar.infinity.resources.secret_output_source
import com.promenar.infinity.resources.secret_output_source_command
import com.promenar.infinity.resources.secret_output_source_file
import com.promenar.infinity.resources.secret_output_source_user
import com.promenar.infinity.resources.secret_output_title
import com.promenar.infinity.resources.secret_output_unavailable
import com.promenar.infinity.resources.secret_output_visibility_value
import com.promenar.infinity.resources.secret_save_as_confirm
import com.promenar.infinity.resources.secret_save_as_failed
import com.promenar.infinity.resources.secret_save_as_git
import com.promenar.infinity.resources.secret_save_as_host
import com.promenar.infinity.resources.secret_save_as_no_provider
import com.promenar.infinity.resources.secret_save_as_no_ssh
import com.promenar.infinity.resources.secret_save_as_provider
import com.promenar.infinity.resources.secret_save_as_saved
import com.promenar.infinity.resources.secret_save_as_ssh
import com.promenar.infinity.resources.secret_save_as_ssh_passphrase
import com.promenar.infinity.resources.secret_save_as_ssh_password
import com.promenar.infinity.resources.secret_save_as_title
import com.promenar.infinity.resources.secret_save_as_username
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillMenuButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.PrecisionActions
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 显示原文后自动隐藏的秒数。 */
internal const val SECRET_OUTPUT_REVEAL_SECONDS = 30

private const val SECRET_MASK = "••••••••••••••••••••••••"

internal const val SENSITIVE_CLIPBOARD_CLEAR_DELAY_MILLIS = 60_000L

/**
 * 到期时是否清空剪贴板：能读到剪贴板描述时，只有标签与时间戳都与写入时一致才清；
 * 应用在后台读不到描述时无法确认，按保密优先清空。
 */
internal fun shouldClearSensitiveClip(
    readable: Boolean,
    currentLabel: CharSequence?,
    currentStamp: Long?,
    ownLabel: String,
    ownStamp: Long?,
): Boolean = if (!readable) true else currentLabel?.toString() == ownLabel && (ownStamp == null || currentStamp == ownStamp)

/** 平台敏感剪贴板写入器；写入后自动在 [SENSITIVE_CLIPBOARD_CLEAR_DELAY_MILLIS] 后尝试清空。 */
@Composable
internal expect fun rememberSensitiveClipboardCopy(): (label: String, value: CharArray) -> Unit

// ── 设备验证 ──

/** 设备验证入口：通过后调用 onSuccess；不可用或出错时 onError 带可显示的说明，用户主动取消时不回调。 */
internal fun interface SecretAuthenticator {
    fun authenticate(subtitle: String, onSuccess: () -> Unit, onError: (String) -> Unit)
}

/** 平台设备验证器（Android 使用框架 BiometricPrompt；桌面端复用已解锁桌面会话）。 */
@Composable
internal expect fun rememberSecretAuthenticator(): SecretAuthenticator

// ── 保密输出卡 ──

/** 输出卡的操作入口；值只经 [onReveal] 的返回值取用，调用方用完清零。 */
data class SecretOutputActions(
    val onReveal: () -> CharArray? = { null },
    val onSaveAs: (SecretDestination, String?, (SecretInputOutcome) -> Unit) -> Unit = { _, _, _ -> },
    val onDestroy: () -> Unit = {},
    val loadSaveTargets: suspend () -> SecretSaveTargets = { SecretSaveTargets() },
)

/**
 * `show_secret` 交给用户的保密输出卡。默认遮蔽；“验证后显示”与“复制”都先过设备验证。
 * 原文显示 [SECRET_OUTPUT_REVEAL_SECONDS] 秒后自动隐藏，应用进入后台或卡片离开组合时立即隐藏并清零；
 * 显示期间窗口禁止截屏。渲染原文需要短生命周期字符串，这一点与 [com.promenar.infinity.ui.common.SecretField] 相同。
 */
@Composable
internal fun SecretOutputCardView(
    card: SecretOutputCard,
    actions: SecretOutputActions,
    modifier: Modifier = Modifier,
    authenticator: SecretAuthenticator = rememberSecretAuthenticator(),
) {
    val copySensitive = rememberSensitiveClipboardCopy()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val key = card.toolCallId + "/" + card.slot.name
    var revealed by remember(key) { mutableStateOf<CharArray?>(null) }
    var secondsLeft by remember(key) { mutableIntStateOf(0) }
    var copied by remember(key) { mutableStateOf(false) }
    var notice by remember(key) { mutableStateOf<String?>(null) }
    var destroyedLocally by remember(key) { mutableStateOf(false) }
    var confirmingDestroy by remember(key) { mutableStateOf(false) }
    var savingAs by remember(key) { mutableStateOf(false) }
    val unavailable = stringResource(Res.string.secret_output_unavailable)
    val clipLabel = stringResource(Res.string.secret_output_clip_label)
    // 值已不在（销毁、重启清除或被同名新值替换）时卡片收成一行记录。
    val spentState = if (destroyedLocally) SecretSlotState.DESTROYED else card.slot.state.takeIf { it != SecretSlotState.AVAILABLE }
    val destroyed = spentState != null

    fun hide() {
        revealed?.fill('\u0000')
        revealed = null
    }
    DisposableEffect(lifecycleOwner, key) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) hide() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            hide()
        }
    }
    LaunchedEffect(revealed) {
        if (revealed == null) return@LaunchedEffect
        secondsLeft = SECRET_OUTPUT_REVEAL_SECONDS
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
        hide()
    }
    LaunchedEffect(copied) {
        if (copied) {
            delay(6_000)
            copied = false
        }
    }
    LaunchedEffect(destroyed) { if (destroyed) hide() }
    SecureWindowEffect(active = revealed != null)

    fun withValue(use: (CharArray) -> Unit) {
        revealed?.let { shown ->
            val copy = shown.copyOf()
            try {
                use(copy)
            } finally {
                copy.fill('\u0000')
            }
            return
        }
        authenticator.authenticate(
            subtitle = card.slot.label,
            onSuccess = {
                val value = actions.onReveal()
                if (value == null) {
                    notice = unavailable
                } else {
                    try {
                        use(value)
                    } finally {
                        value.fill('\u0000')
                    }
                }
            },
            onError = { notice = it },
        )
    }

    val currentRevealed = revealed
    val revealedText = remember(currentRevealed) { currentRevealed?.let(::String) }

    AnimatedContent(targetState = spentState, contentKey = { it != null }, label = "secretOutputSpent") { spent ->
        if (spent != null) {
            SecretOutputSpentRow(card, spent, modifier)
            return@AnimatedContent
        }
        SecretOutputCardContent(
            card = card,
            revealedText = revealedText,
            secondsLeft = secondsLeft,
            copied = copied,
            notice = notice,
            onReveal = {
                notice = null
                authenticator.authenticate(
                    subtitle = card.slot.label,
                    onSuccess = {
                        val value = actions.onReveal()
                        if (value == null) {
                            notice = unavailable
                        } else {
                            revealed?.fill('\u0000')
                            revealed = value
                        }
                    },
                    onError = { notice = it },
                )
            },
            onHide = ::hide,
            onCopy = {
                notice = null
                withValue { value ->
                    copySensitive(clipLabel, value)
                    copied = true
                }
            },
            onSaveAs = { savingAs = true },
            onDestroy = { confirmingDestroy = true },
            modifier = modifier,
        )
    }
    if (savingAs && !destroyed) {
        SecretSaveAsSheet(
            card = card,
            loadTargets = actions.loadSaveTargets,
            onSave = actions.onSaveAs,
            onSaved = { label ->
                savingAs = false
                scope.launch {
                    notice = getString(Res.string.secret_save_as_saved, label)
                }
            },
            onDismiss = { savingAs = false },
        )
    }
    if (confirmingDestroy) {
        PrecisionActions {
            InfinityConfirmDialog(
                title = stringResource(Res.string.secret_output_destroy_title),
                message = stringResource(Res.string.secret_output_destroy_message, card.slot.name),
                confirmText = stringResource(Res.string.secret_output_destroy),
                onConfirm = {
                    confirmingDestroy = false
                    hide()
                    destroyedLocally = true
                    actions.onDestroy()
                },
                onCancel = { confirmingDestroy = false },
                isDestructive = true,
                confirmButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(UiTags.CHAT_SECRET_OUTPUT_DESTROY_CONFIRM),
            )
        }
    }
}

/** 来源的显示文案。 */
@Composable
internal fun secretSourceText(source: SecretSource): String = when (source) {
    is SecretSource.CommandStdout -> stringResource(Res.string.secret_output_source_command, source.commandSummary)
    is SecretSource.File -> stringResource(Res.string.secret_output_source_file, source.path)
    SecretSource.UserInput -> stringResource(Res.string.secret_output_source_user)
}

/** 无状态的输出卡外观，供状态包装与截图预览共用。[revealedText] 为 null 时遮蔽。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SecretOutputCardContent(
    card: SecretOutputCard,
    revealedText: String?,
    secondsLeft: Int,
    copied: Boolean,
    notice: String?,
    onReveal: () -> Unit,
    onHide: () -> Unit,
    onCopy: () -> Unit,
    onSaveAs: () -> Unit,
    onDestroy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val animate = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    PrecisionActions {
        DecisionFlowLayout(
            icon = Icons.Rounded.Lock,
            accent = accent,
            modifier = modifier.padding(vertical = 8.dp)
                .then(if (animate) Modifier.animateContentSize() else Modifier)
                .testTag(UiTags.CHAT_SECRET_OUTPUT_CARD),
        ) {
            DecisionFlowColumns(
                lead = {
                    Text(
                        text = if (revealedText != null) card.slot.label else stringResource(Res.string.secret_output_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier.padding(vertical = 6.dp).semantics { heading() },
                    )
                    if (card.purpose.isNotBlank()) {
                        Text(card.purpose, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    DecisionDetail(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                        SecretInfoRow(
                            stringResource(Res.string.secret_output_source),
                            pluralStringResource(
                                Res.plurals.secret_output_bytes,
                                card.slot.byteLength,
                                secretSourceText(card.slot.source),
                                card.slot.byteLength,
                            ),
                        )
                        DetailRule()
                        SecretInfoRow(stringResource(Res.string.secret_input_visibility), stringResource(Res.string.secret_output_visibility_value))
                        SecretInfoRow(stringResource(Res.string.secret_output_retain), stringResource(Res.string.secret_output_retain_value))
                    }
                },
                actions = {
                    // 原文和遮罩原位替换，隐藏时不让原文停留在退场动画中。
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (revealedText != null) Icons.Rounded.Visibility else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (revealedText != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DisableSelection {
                            Text(
                                text = revealedText ?: SECRET_MASK,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).testTag(UiTags.CHAT_SECRET_OUTPUT_VALUE),
                            )
                        }
                    }
                    if (revealedText != null) {
                        Text(
                            pluralStringResource(Res.plurals.secret_output_hide_in, secondsLeft, secondsLeft),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = accent,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    DetailRule()
                    if (revealedText == null) {
                        // 保存为凭据与销毁是低频操作，收进复制旁的“更多”菜单，不与主操作抢位置；竖排时复制与“更多”仍同行。
                        InfinityPillRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            spacing = 8.dp,
                            reverseWhenStacked = false,
                        ) {
                            InfinityPillButton(
                                compact = true,
                                text = stringResource(Res.string.secret_output_reveal),
                                onClick = onReveal,
                                tone = InfinityPillTone.PRIMARY,
                                modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_REVEAL),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                InfinityPillButton(
                                    compact = true,
                                    text = stringResource(Res.string.secret_output_copy),
                                    onClick = onCopy,
                                    modifier = Modifier.weight(1f).testTag(UiTags.CHAT_SECRET_OUTPUT_COPY),
                                )
                                InfinityPillMenuButton(
                                    contentDescription = stringResource(Res.string.secret_output_more_cd),
                                    modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_MORE),
                                ) { dismiss ->
                                    SecretOutputMoreMenuItems(
                                        onSaveAs = { dismiss(); onSaveAs() },
                                        onDestroy = { dismiss(); onDestroy() },
                                    )
                                }
                            }
                        }
                    } else {
                        InfinityPillRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            spacing = 8.dp,
                            reverseWhenStacked = false,
                        ) {
                            InfinityPillButton(
                                compact = true,
                                text = stringResource(Res.string.secret_output_copy),
                                onClick = onCopy,
                                tone = InfinityPillTone.PRIMARY,
                                modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_COPY),
                            )
                            InfinityPillButton(
                                compact = true,
                                text = stringResource(Res.string.secret_output_hide),
                                onClick = onHide,
                                modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_HIDE),
                            )
                        }
                    }
                    if (copied) {
                        Text(
                            stringResource(Res.string.secret_output_copied),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.infinityDomainColors.success,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    } else if (revealedText != null) {
                        Text(
                            stringResource(Res.string.secret_output_revealed_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    if (notice != null) {
                        Text(
                            notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                },
            )
        }
    }
}

/** 值已不在的输出卡：只留一行记录，样式与保密输入回执一致。 */
@Composable
internal fun SecretOutputSpentRow(card: SecretOutputCard, state: SecretSlotState, modifier: Modifier = Modifier) {
    val status = stringResource(
        when (state) {
            SecretSlotState.CLEARED -> Res.string.secret_output_cleared
            SecretSlotState.REPLACED -> Res.string.secret_output_replaced
            else -> Res.string.secret_output_destroyed
        },
    )
    PrecisionActions {
        DecisionFlowLayout(
            icon = Icons.Rounded.Key,
            accent = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 4.dp).testTag(UiTags.CHAT_SECRET_OUTPUT_CARD),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        card.slot.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "\$${card.slot.name} · ${card.purpose.ifBlank { secretSourceText(card.slot.source) }}", // wrap-check: allow 单行省略的保密输出回执
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                // 状态限宽可折行，窄屏大字号时把宽度留给标题。
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 112.dp),
                )
            }
        }
    }
}

// ── 保存为凭据 ──

/** 另存为去向的三种类别。 */
internal enum class SecretSaveAsKind { GIT, SSH, PROVIDER }

/** 当前选择能否组成一个去向；字段不全时为 null。 */
internal fun secretSaveAsDestination(
    kind: SecretSaveAsKind,
    gitHost: String,
    sshHostId: String?,
    sshField: SshSecretField,
    providerId: String?,
): SecretDestination? = when (kind) {
    SecretSaveAsKind.GIT -> gitHost.trim().takeIf { it.isNotEmpty() }?.let { SecretDestination.GitCredential(it) }
    SecretSaveAsKind.SSH -> sshHostId?.let { SecretDestination.SshHost(it, sshField) }
    SecretSaveAsKind.PROVIDER -> providerId?.let { SecretDestination.ProviderApiKey(it) }
}

@Composable
private fun SecretSaveAsSheet(
    card: SecretOutputCard,
    loadTargets: suspend () -> SecretSaveTargets,
    onSave: (SecretDestination, String?, (SecretInputOutcome) -> Unit) -> Unit,
    onSaved: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var targets by remember(card.toolCallId) { mutableStateOf<SecretSaveTargets?>(null) }
    LaunchedEffect(card.toolCallId) { targets = loadTargets() }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    InfinityBottomSheet(
        show = true,
        onDismiss = { if (!saving) onDismiss() },
        title = stringResource(Res.string.secret_save_as_title),
        height = InfinitySheetHeight.Content,
    ) {
        SecretSaveAsContent(
            targets = targets ?: SecretSaveTargets(),
            saving = saving,
            error = error,
            onConfirm = { destination, username, label ->
                saving = true
                error = null
                onSave(destination, username) { outcome ->
                    scope.launch {
                        saving = false
                        when (outcome) {
                            is SecretInputOutcome.Saved -> onSaved(label)
                            is SecretInputOutcome.Failed -> error = outcome.message
                            else -> onDismiss()
                        }
                    }
                }
            },
        )
    }
}

/** 另存为面板内容：选去向类别，再选主机或服务商；Git 凭据填主机与用户名。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SecretSaveAsContent(
    targets: SecretSaveTargets,
    saving: Boolean,
    error: String?,
    onConfirm: (destination: SecretDestination, username: String?, label: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var kind by remember { mutableStateOf(SecretSaveAsKind.GIT) }
    val defaultGit = targets.gitHosts.firstOrNull()
    var gitHost by remember(defaultGit) { mutableStateOf(defaultGit?.first ?: "github.com") }
    var gitUsername by remember(defaultGit) { mutableStateOf(defaultGit?.second.orEmpty()) }
    var sshHostId by remember(targets) { mutableStateOf(targets.sshHosts.firstOrNull()?.id) }
    var sshField by remember { mutableStateOf(SshSecretField.PASSWORD) }
    var providerId by remember(targets) { mutableStateOf(targets.providers.firstOrNull()?.id) }
    val gitLabel = stringResource(Res.string.secret_save_as_git)
    val destination = secretSaveAsDestination(kind, gitHost, sshHostId, sshField, providerId)
    val ready = destination != null && (kind != SecretSaveAsKind.GIT || gitUsername.isNotBlank())
    PrecisionActions {
        Column(modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 8.dp)) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(
                        SecretSaveAsKind.GIT,
                        stringResource(Res.string.secret_save_as_git),
                        tag = UiTags.chatSecretSaveAsTarget(SecretSaveAsKind.GIT.name.lowercase()),
                    ),
                    InfinitySegment(
                        SecretSaveAsKind.SSH,
                        stringResource(Res.string.secret_save_as_ssh),
                        tag = UiTags.chatSecretSaveAsTarget(SecretSaveAsKind.SSH.name.lowercase()),
                    ),
                    InfinitySegment(
                        SecretSaveAsKind.PROVIDER,
                        stringResource(Res.string.secret_save_as_provider),
                        tag = UiTags.chatSecretSaveAsTarget(SecretSaveAsKind.PROVIDER.name.lowercase()),
                    ),
                ),
                selected = kind,
                onSelect = { kind = it },
                enabled = !saving,
                fillWidth = true,
            )
            when (kind) {
                SecretSaveAsKind.GIT -> {
                    InfinityTextField(
                        value = gitHost,
                        textStyle = LocalTextStyle.current.forInput(),
                        onValueChange = { gitHost = it },
                        label = { Text(stringResource(Res.string.secret_save_as_host)) },
                        singleLine = true,
                        enabled = !saving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    InfinityTextField(
                        value = gitUsername,
                        textStyle = LocalTextStyle.current.forInput(),
                        onValueChange = { gitUsername = it },
                        label = { Text(stringResource(Res.string.secret_save_as_username)) },
                        singleLine = true,
                        enabled = !saving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                SecretSaveAsKind.SSH -> {
                    if (targets.sshHosts.isEmpty()) {
                        SecretEmptyNote(stringResource(Res.string.secret_save_as_no_ssh))
                    } else {
                        SecretTargetDropdown(
                            title = stringResource(Res.string.secret_save_as_ssh),
                            targets = targets.sshHosts,
                            selected = sshHostId,
                            enabled = !saving,
                        ) { sshHostId = it }
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(SshSecretField.PASSWORD, stringResource(Res.string.secret_save_as_ssh_password)),
                                InfinitySegment(SshSecretField.KEY_PASSPHRASE, stringResource(Res.string.secret_save_as_ssh_passphrase)),
                            ),
                            selected = sshField,
                            onSelect = { sshField = it },
                            enabled = !saving,
                            fillWidth = true,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                SecretSaveAsKind.PROVIDER -> {
                    if (targets.providers.isEmpty()) SecretEmptyNote(stringResource(Res.string.secret_save_as_no_provider))
                    else SecretTargetDropdown(
                        title = stringResource(Res.string.secret_save_as_provider),
                        targets = targets.providers,
                        selected = providerId,
                        enabled = !saving,
                    ) { providerId = it }
                }
            }
            if (error != null) {
                Text(
                    stringResource(Res.string.secret_save_as_failed, error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            InfinityButton(
                text = stringResource(Res.string.secret_save_as_confirm),
                onClick = click@{
                    val target = destination ?: return@click
                    val label = when (kind) {
                        SecretSaveAsKind.GIT -> "$gitLabel · ${gitHost.trim()}" // wrap-check: allow 单个去向短语，作为回执标签整体显示
                        SecretSaveAsKind.SSH -> targets.sshHosts.firstOrNull { it.id == sshHostId }?.label.orEmpty()
                        SecretSaveAsKind.PROVIDER -> targets.providers.firstOrNull { it.id == providerId }?.label.orEmpty()
                    }
                    onConfirm(target, gitUsername.takeIf { kind == SecretSaveAsKind.GIT }, label)
                },
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                enabled = ready && !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .testTag(UiTags.CHAT_SECRET_SAVE_AS_CONFIRM),
            )
        }
    }
}

/** 单行目标选择器：行尾紧贴可滚动下拉选单，避免不可滚动 Content 弹层内平铺长列表溢出。 */
@Composable
private fun SecretTargetDropdown(
    title: String,
    targets: List<SecretSaveTargets.Target>,
    selected: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    var menuOpen by remember(targets) { mutableStateOf(false) }
    val activeMenu = menuOpen && enabled
    val selectedTarget = targets.firstOrNull { it.id == selected } ?: targets.firstOrNull()
    val selectedLabel = selectedTarget?.label.orEmpty()
    InfinitySettingsGroup(modifier = Modifier.padding(top = 12.dp)) {
        InfinitySettingsItem(
            title = title,
            onClick = { menuOpen = true },
            enabled = enabled && targets.isNotEmpty(),
            modifier = Modifier
                .infinityMenuHost(active = activeMenu)
                .semantics { stateDescription = selectedLabel }
                .testTag("secret_save_as_target_picker"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        InfinityScrollingLine(Modifier.widthIn(max = 180.dp)) {
                            Text(
                                text = selectedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = activeMenu,
                        onDismissRequest = { menuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        targets.forEach { target ->
                            InfinityMenuItem(
                                text = {
                                    Text(
                                        text = target.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                selected = target.id == selected,
                                enabled = enabled,
                                onClick = {
                                    menuOpen = false
                                    onSelect(target.id)
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SecretEmptyNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** 保密输出卡“更多”菜单项；截图预览以静态浮层渲染同一内容。 */
@Composable
internal fun ColumnScope.SecretOutputMoreMenuItems(onSaveAs: () -> Unit, onDestroy: () -> Unit) {
    InfinityMenuItem(
        text = { Text(stringResource(Res.string.secret_output_save_as)) },
        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
        onClick = onSaveAs,
        modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_SAVE_AS),
    )
    InfinityMenuItem(
        text = { Text(stringResource(Res.string.secret_output_destroy)) },
        leadingIcon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
        destructive = true,
        onClick = onDestroy,
        modifier = Modifier.testTag(UiTags.CHAT_SECRET_OUTPUT_DESTROY),
    )
}
