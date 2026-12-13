package com.promenar.infinity.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.R
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.domain.linux.LinuxOptionalPackage
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.linux.LinuxStepStatus
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.linux.settings.LINUX_BUNDLED_ALPINE_VERSION
import com.promenar.infinity.ui.linux.settings.LinuxFailureCard
import com.promenar.infinity.ui.linux.settings.LinuxInstallStepRow
import com.promenar.infinity.ui.linux.settings.LinuxOutputBox
import com.promenar.infinity.ui.linux.settings.linuxBytes
import com.promenar.infinity.ui.linux.settings.linuxOptionalPackageSubtitle
import com.promenar.infinity.ui.linux.settings.linuxOptionalPackageTitle
import com.promenar.infinity.ui.linux.settings.linuxRequiredBytes
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LinuxOutputLines = 6

/** Android 引导页的 Linux 状态；渠道或 ABI 不支持时整体为 null，Linux 步骤与胶囊都不出现。 */
internal data class OnboardingLinuxStatus(
    val runtime: LinuxRuntimeState,
    val packages: Set<LinuxOptionalPackage> = LinuxOptionalPackage.entries.toSet(),
    /** 用户在面板里选择跳过后，胶囊收起，完成页按未安装显示。 */
    val hidden: Boolean = false,
)

/** 将 Android Linux 运行态转为跨端引导摘要模型，同时保留原始状态供 Android 插槽与截图兼容渲染。 */
internal fun OnboardingLinuxStatus.toSummary(): OnboardingLinuxSummary {
    val phase = when (runtime) {
        is LinuxRuntimeState.Ready -> OnboardingLinuxPhase.READY
        is LinuxRuntimeState.Installing -> OnboardingLinuxPhase.INSTALLING
        is LinuxRuntimeState.InstallInterrupted -> OnboardingLinuxPhase.INTERRUPTED
        else -> OnboardingLinuxPhase.NOT_INSTALLED
    }
    val fraction = (runtime as? LinuxRuntimeState.Installing)?.progress?.fraction
    return OnboardingLinuxSummary(
        phase = phase,
        progressFraction = fraction,
        hidden = hidden,
        platformDetail = this,
    )
}

/** Android 兼容工厂重载：允许现有 Android 路由与截图测试继续传入 [OnboardingLinuxStatus]。 */
internal fun OnboardingUiState(
    step: OnboardingStep,
    linux: OnboardingLinuxStatus,
    localInferenceAvailable: Boolean = false,
    builtInProxyRunning: Boolean = false,
    connect: OnboardingConnectStatus = OnboardingConnectStatus.Idle,
    models: List<ModelInfo> = emptyList(),
    hiddenModelCount: Int = 0,
    modelsLoading: Boolean = false,
    checkingModelId: String? = null,
    failedModelIds: Set<String> = emptySet(),
    providerName: String? = null,
    modelName: String? = null,
    agentName: String? = null,
    busy: Boolean = false,
    errorMessage: String? = null,
    restore: OnboardingRestoreSheetState? = null,
    restoreAvailable: Boolean = true,
): OnboardingUiState = OnboardingUiState(
    step = step,
    linux = linux.toSummary(),
    localInferenceAvailable = localInferenceAvailable,
    builtInProxyRunning = builtInProxyRunning,
    connect = connect,
    models = models,
    hiddenModelCount = hiddenModelCount,
    modelsLoading = modelsLoading,
    checkingModelId = checkingModelId,
    failedModelIds = failedModelIds,
    providerName = providerName,
    modelName = modelName,
    agentName = agentName,
    busy = busy,
    errorMessage = errorMessage,
    restore = restore,
    restoreAvailable = restoreAvailable,
)

@Composable
internal actual fun DefaultOnboardingLinuxStepSlot(
    linux: OnboardingLinuxSummary,
    actions: OnboardingActions,
) {
    val status = linux.platformDetail as? OnboardingLinuxStatus ?: return
    OnboardingLinuxStep(status, actions)
}

@Composable
internal actual fun DefaultOnboardingLinuxSheetSlot(
    linux: OnboardingLinuxSummary,
    actions: OnboardingActions,
    onDismiss: () -> Unit,
) {
    val status = linux.platformDetail as? OnboardingLinuxStatus ?: return
    OnboardingLinuxSheet(status, actions, onDismiss)
}

@Composable
internal fun OnboardingLinuxStep(status: OnboardingLinuxStatus, actions: OnboardingActions) {
    val runtime = status.runtime
    val freeBytes = (runtime as? LinuxRuntimeState.NotInstalled)?.freeBytes
    val required = linuxRequiredBytes(status.packages)
    val enoughSpace = freeBytes == null || freeBytes >= required
    OnboardingStepPage(
        footer = {
            RiseIn(6) {
                OnboardingPrimaryButton(
                    onClick = actions.onInstallLinux,
                    enabled = enoughSpace,
                    modifier = Modifier.testTag(OnboardingTags.LINUX_INSTALL),
                ) { Text(stringResource(R.string.onboarding_linux_install), style = OnboardingType.button()) }
            }
            RiseIn(7) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    InfinityPillButton(
                        text = stringResource(R.string.onboarding_linux_skip),
                        onClick = actions.onSkipLinux,
                        modifier = Modifier.testTag(OnboardingTags.LINUX_SKIP),
                    )
                }
            }
            RiseIn(8) {
                Text(
                    stringResource(R.string.onboarding_linux_background_note),
                    style = OnboardingType.caption(),
                    color = onboardingFaintText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        RiseIn(0) { LinuxTerminalPreview() }
        OnboardingHeading(
            stringResource(R.string.linux_install_hero_title),
            stringResource(R.string.linux_install_hero_body),
            index = 1,
        )
        RiseIn(3) { OnboardingRestoreEntry(onClick = actions.onOpenRestore) }
        RiseIn(3) {
            OnboardingCard {
                LinuxPackageRow(
                    title = stringResource(R.string.linux_install_base_title, LINUX_BUNDLED_ALPINE_VERSION),
                    subtitle = stringResource(R.string.linux_install_base_subtitle),
                    checked = true,
                    onCheckedChange = null,
                )
                LinuxOptionalPackage.entries.forEach { item ->
                    HorizontalDivider(color = onboardingLineColor)
                    LinuxPackageRow(
                        title = stringResource(linuxOptionalPackageTitle(item)),
                        subtitle = linuxOptionalPackageSubtitle(item),
                        checked = item in status.packages,
                        onCheckedChange = { actions.onPlatformLinuxPackageToggle?.invoke(item, it) },
                    )
                }
            }
        }
        if (freeBytes != null) {
            RiseIn(4) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                    Icon(
                        if (enoughSpace) Icons.Rounded.SdStorage else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (enoughSpace) MaterialTheme.infinityDomainColors.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        if (enoughSpace) stringResource(R.string.onboarding_linux_space, linuxBytes(freeBytes), linuxBytes(required))
                        else stringResource(R.string.linux_install_space_low, linuxBytes(freeBytes), linuxBytes(required)),
                        style = OnboardingType.caption(),
                        color = if (enoughSpace) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinuxPackageRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
) {
    val toggle = if (onCheckedChange != null) {
        Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
    } else {
        Modifier
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(toggle)
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    title,
                    style = OnboardingType.rowTitle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    subtitle,
                    style = OnboardingType.rowSubtitle(),
                    color = onboardingFaintText,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Checkbox(checked = checked, onCheckedChange = null, enabled = onCheckedChange != null)
    }
}

private val TerminalLines = listOf("~ $ uname -sm", "Linux aarch64", "~ $ apk add git python3", "OK")

/** 终端预览：逐字打出几行命令，光标用主色；关闭动画时直接显示全文。纯装饰。 */
@Composable
private fun LinuxTerminalPreview() {
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val full = remember { TerminalLines.joinToString("\n") }
    var shown by remember { mutableIntStateOf(if (animate) 0 else full.length) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        delay(300)
        while (shown < full.length) {
            delay(if (full[shown] == '\n') 260 else 38)
            shown++
        }
    }
    val cursor = MaterialTheme.colorScheme.primary
    OnboardingCard(Modifier.clearAndSetSemantics {}) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { Box(Modifier.size(9.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                // 预留全文高度，逐字出现时卡片不跳动。
                text = buildAnnotatedString {
                    append(full.substring(0, shown))
                    withStyle(SpanStyle(color = cursor)) { append("▍") }
                    append("\n".repeat(full.count { it == '\n' } - full.substring(0, shown).count { it == '\n' }))
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp, lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Linux 面板：分步进度、实时输出尾部与取消、重试、跳过。安装在应用级作用域进行，关闭面板不影响。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingLinuxSheet(status: OnboardingLinuxStatus, actions: OnboardingActions, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Content, sheetState = sheetState) {
        OnboardingLinuxSheetContent(
            runtime = status.runtime,
            onCancel = actions.onCancelLinux,
            onRetry = actions.onRetryLinux,
            onSkip = {
                actions.onHideLinux()
                close()
            },
            onClose = close,
        )
    }
}

@Composable
internal fun OnboardingLinuxSheetContent(
    runtime: LinuxRuntimeState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    onClose: () -> Unit,
) {
    val progress = when (runtime) {
        is LinuxRuntimeState.Installing -> runtime.progress
        is LinuxRuntimeState.InstallInterrupted -> runtime.progress
        else -> null
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = InfinitySpacing.XLarge)
            .padding(bottom = InfinitySpacing.XLarge),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Text(
            stringResource(R.string.onboarding_linux_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        when (runtime) {
            is LinuxRuntimeState.Installing -> {
                val steps = runtime.progress.steps
                val index = steps.indexOfFirst { it.status == LinuxStepStatus.RUNNING }.coerceAtLeast(0)
                val head = stringResource(R.string.linux_status_installing, index + 1, steps.size)
                val fraction = runtime.progress.fraction
                Text(
                    if (fraction != null) stringResource(R.string.onboarding_linux_sheet_progress, head, (fraction * 100).toInt()) else head,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val label = stringResource(R.string.linux_progress_label)
                val bar = Modifier.fillMaxWidth().semantics { contentDescription = label }
                if (fraction != null) InfinityLinearProgressIndicator(progress = { fraction }, modifier = bar) else InfinityLinearProgressIndicator(modifier = bar)
            }
            is LinuxRuntimeState.InstallInterrupted -> {
                Text(
                    stringResource(if (runtime.failure != null) R.string.linux_status_failed else R.string.linux_status_interrupted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                runtime.failure?.let { LinuxFailureCard(it) }
            }
            is LinuxRuntimeState.Ready -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.infinityDomainColors.success)
                Text(
                    stringResource(R.string.linux_status_ready, runtime.info.version),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> Unit
        }
        if (progress != null) {
            Surface(shape = InfinityShapeTokens.ListGroup, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) { progress.steps.forEach { LinuxInstallStepRow(it) } }
            }
            if (progress.outputTail.isNotBlank()) {
                LinuxOutputBox(progress.outputTail.trimEnd().lines().takeLast(LinuxOutputLines).joinToString("\n"))
            }
            Text(
                stringResource(
                    if (runtime is LinuxRuntimeState.Installing) R.string.onboarding_linux_sheet_note_running
                    else R.string.onboarding_linux_sheet_note_stopped,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfinityPillRow(Modifier.fillMaxWidth(), spacing = InfinitySpacing.Medium) {
            when (runtime) {
                is LinuxRuntimeState.Installing -> {
                    InfinityPillButton(
                        text = stringResource(R.string.linux_install_cancel),
                        onClick = onCancel,
                        tone = InfinityPillTone.DANGER,
                    )
                    InfinityPillButton(
                        text = stringResource(R.string.onboarding_linux_hide),
                        onClick = onClose,
                        tone = InfinityPillTone.PRIMARY,
                    )
                }
                is LinuxRuntimeState.InstallInterrupted -> {
                    InfinityPillButton(
                        text = stringResource(R.string.onboarding_linux_skip_install),
                        onClick = onSkip,
                    )
                    InfinityPillButton(
                        text = stringResource(R.string.onboarding_linux_retry),
                        onClick = onRetry,
                        tone = InfinityPillTone.PRIMARY,
                    )
                }
                else -> InfinityPillButton(
                    text = stringResource(R.string.onboarding_linux_done),
                    onClick = onClose,
                    tone = InfinityPillTone.PRIMARY,
                )
            }
        }
    }
}
