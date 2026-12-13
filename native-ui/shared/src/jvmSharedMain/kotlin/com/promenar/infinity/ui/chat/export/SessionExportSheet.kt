package com.promenar.infinity.ui.chat.export

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.session_export_attachments
import com.promenar.infinity.resources.session_export_attachments_desc_html
import com.promenar.infinity.resources.session_export_attachments_desc_snapshot
import com.promenar.infinity.resources.session_export_attachments_desc_text
import com.promenar.infinity.resources.session_export_cancel
import com.promenar.infinity.resources.session_export_estimate_files
import com.promenar.infinity.resources.session_export_estimate_images
import com.promenar.infinity.resources.session_export_estimate_loading
import com.promenar.infinity.resources.session_export_estimate_pages
import com.promenar.infinity.resources.session_export_estimate_pdf_layout
import com.promenar.infinity.resources.session_export_estimate_size
import com.promenar.infinity.resources.session_export_estimate_title
import com.promenar.infinity.resources.session_export_estimate_unavailable
import com.promenar.infinity.resources.session_export_estimate_zip_segment
import com.promenar.infinity.resources.session_export_footer_txt
import com.promenar.infinity.resources.session_export_format_html
import com.promenar.infinity.resources.session_export_format_markdown
import com.promenar.infinity.resources.session_export_format_pdf
import com.promenar.infinity.resources.session_export_format_png
import com.promenar.infinity.resources.session_export_format_txt
import com.promenar.infinity.resources.session_export_message_count
import com.promenar.infinity.resources.session_export_running
import com.promenar.infinity.resources.session_export_save
import com.promenar.infinity.resources.session_export_section_format
import com.promenar.infinity.resources.session_export_section_include
import com.promenar.infinity.resources.session_export_share
import com.promenar.infinity.resources.session_export_subtitle
import com.promenar.infinity.resources.session_export_thinking
import com.promenar.infinity.resources.session_export_title
import com.promenar.infinity.resources.session_export_tools
import com.promenar.infinity.resources.session_export_tools_desc
import com.promenar.infinity.platform.formatPlatformShortFileSize
import org.jetbrains.compose.resources.StringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.export.SessionExportOptions
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/** 导出面板正在执行的操作。 */
enum class SessionExportAction { SAVE, SHARE }

/** 预计输出的加载状态。 */
sealed interface SessionExportEstimateState {
    data object Loading : SessionExportEstimateState
    data class Ready(val estimate: SessionExportEstimate) : SessionExportEstimateState
    data object Unavailable : SessionExportEstimateState
}

@Immutable
data class SessionExportSheetState(
    val format: SessionExportFormat = SessionExportFormat.MARKDOWN,
    val options: SessionExportOptions = SessionExportOptions(),
    val estimate: SessionExportEstimateState = SessionExportEstimateState.Loading,
    val running: SessionExportAction? = null,
)

object SessionExportTags {
    const val MENU = "session_export_menu"
    const val SHEET = "session_export_sheet"
    const val THINKING = "session_export_thinking"
    const val TOOLS = "session_export_tools"
    const val ATTACHMENTS = "session_export_attachments"
    const val ESTIMATE = "session_export_estimate"
    const val SAVE = "session_export_save"
    const val SHARE = "session_export_share"
    const val CANCEL = "session_export_cancel"
    fun format(format: SessionExportFormat) = "session_export_format_${format.extension}"
}

internal fun SessionExportFormat.labelRes(): StringResource = when (this) {
    SessionExportFormat.MARKDOWN -> Res.string.session_export_format_markdown
    SessionExportFormat.TXT -> Res.string.session_export_format_txt
    SessionExportFormat.HTML -> Res.string.session_export_format_html
    SessionExportFormat.PDF -> Res.string.session_export_format_pdf
    SessionExportFormat.PNG -> Res.string.session_export_format_png
}

private fun SessionExportFormat.footerRes(): StringResource? = when (this) {
    SessionExportFormat.MARKDOWN -> null
    SessionExportFormat.TXT -> Res.string.session_export_footer_txt
    SessionExportFormat.HTML -> null
    SessionExportFormat.PDF -> null
    SessionExportFormat.PNG -> null
}

/** 导出面板操作回调。 */
class SessionExportSheetActions(
    val onFormat: (SessionExportFormat) -> Unit,
    val onOptions: (SessionExportOptions) -> Unit,
    val onSave: () -> Unit,
    val onShare: () -> Unit,
    val onCancel: () -> Unit,
)

/** 会话菜单“导出会话”与不带参数的 `/export` 打开的面板；生成中关闭面板即取消。 */
@Composable
fun SessionExportSheet(
    show: Boolean,
    sessionTitle: String,
    messageCount: Int,
    state: SessionExportSheetState,
    actions: SessionExportSheetActions,
    onDismiss: () -> Unit,
) {
    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = stringResource(Res.string.session_export_title),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
        modifier = Modifier.testTag(SessionExportTags.SHEET),
    ) {
        SessionExportSheetContent(sessionTitle, messageCount, state, actions)
    }
}

@Composable
fun SessionExportSheetContent(
    sessionTitle: String,
    messageCount: Int,
    state: SessionExportSheetState,
    actions: SessionExportSheetActions,
) {
    val busy = state.running != null
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                Res.string.session_export_subtitle,
                sessionTitle,
                pluralStringResource(Res.plurals.session_export_message_count, messageCount, messageCount),
            ),
            style = InfinityTypography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = InfinitySpacing.Small),
        )
        SettingsSectionHeader(title = stringResource(Res.string.session_export_section_format))
        Spacer(Modifier.height(InfinitySpacing.XSmall))
        InfinitySegmentedControl(
            segments = SessionExportFormat.entries.map { format ->
                InfinitySegment(format, stringResource(format.labelRes()), tag = SessionExportTags.format(format))
            },
            selected = state.format,
            onSelect = { if (it != state.format) actions.onFormat(it) },
            enabled = !busy,
        )
        Spacer(Modifier.height(InfinitySpacing.Large))
        SettingsSectionHeader(title = stringResource(Res.string.session_export_section_include))
        ProvideUniformRowHeight(twoLine = true) {
            IncludeToggle(
                title = stringResource(Res.string.session_export_thinking),
                description = null,
                icon = Icons.Rounded.Psychology,
                checked = state.options.includeThinking,
                enabled = !busy,
                tag = SessionExportTags.THINKING,
                onChange = { actions.onOptions(state.options.copy(includeThinking = it)) },
            )
            IncludeToggle(
                title = stringResource(Res.string.session_export_tools),
                description = stringResource(Res.string.session_export_tools_desc),
                icon = Icons.Rounded.Build,
                checked = state.options.includeToolCalls,
                enabled = !busy,
                tag = SessionExportTags.TOOLS,
                onChange = { actions.onOptions(state.options.copy(includeToolCalls = it)) },
            )
            // PDF 与图片固定把图片画进页面，开关只读但保留这一行，切换格式时面板高度不跳。
            val attachmentsConfigurable = state.format.supportsAttachments
            IncludeToggle(
                title = stringResource(Res.string.session_export_attachments),
                description = stringResource(
                    when (state.format) {
                        SessionExportFormat.HTML -> Res.string.session_export_attachments_desc_html
                        SessionExportFormat.PDF, SessionExportFormat.PNG -> Res.string.session_export_attachments_desc_snapshot
                        else -> Res.string.session_export_attachments_desc_text
                    },
                ),
                icon = Icons.Rounded.AttachFile,
                checked = if (attachmentsConfigurable) state.options.includeAttachments else true,
                enabled = !busy && attachmentsConfigurable,
                tag = SessionExportTags.ATTACHMENTS,
                onChange = { actions.onOptions(state.options.copy(includeAttachments = it)) },
            )
        }
        Spacer(Modifier.height(InfinitySpacing.Small))
        EstimateBox(state, onCancel = actions.onCancel)
        Spacer(Modifier.height(InfinitySpacing.Large))
        Row(horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
            InfinityButton(
                text = stringResource(Res.string.session_export_save),
                onClick = actions.onSave,
                variant = InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Standard,
                enabled = !busy,
                modifier = Modifier.weight(1f).heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(SessionExportTags.SAVE),
            )
            InfinityButton(
                text = stringResource(Res.string.session_export_share),
                onClick = actions.onShare,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                enabled = !busy,
                modifier = Modifier.weight(1f).heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(SessionExportTags.SHARE),
            )
        }
        state.format.footerRes()?.let { footer ->
            Text(
                text = stringResource(footer).keepCjkTailTogether(),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = InfinitySpacing.Small),
            )
        }
    }
}

@Composable
private fun IncludeToggle(
    title: String,
    description: String?,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    val typography = MaterialTheme.typography
    // 无副标行与单行副标行统一对齐到双行标准高（≥64dp，大字号下随行高同步）。
    val rowMinHeight = with(LocalDensity.current) {
        maxOf(
            InfinitySpacing.RowTwoLineHeight,
            InfinitySpacing.RowTwoLineVertical * 2 +
                typography.bodyLarge.lineHeight.toDp() +
                InfinitySpacing.RowTwoLineGap +
                typography.bodySmall.lineHeight.toDp(),
        )
    }
    InfinitySettingsRowLayout(
        title = title,
        subtitle = description,
        icon = icon,
        enabled = enabled,
        horizontalPadding = 0.dp,
        subtitleMaxLines = 1,
        modifier = Modifier
            .heightIn(min = rowMinHeight)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch) {
                haptics.toggle(it)
                onChange(it)
            }
            .testTag(tag),
    ) {
        // 格式锁定为“始终包含”时，默认禁用色在纯黑底上只剩一个黑点；改用淡化的主色轨道保持“已开启”可辨。
        val colors = MaterialTheme.colorScheme
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                disabledCheckedTrackColor = colors.primary.copy(alpha = 0.32f),
                disabledCheckedThumbColor = colors.onSurface.copy(alpha = 0.6f),
                disabledCheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun EstimateBox(state: SessionExportSheetState, onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small)
            .testTag(SessionExportTags.ESTIMATE),
    ) {
        if (state.running != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfinityCircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(InfinitySpacing.Small))
                Text(
                    text = stringResource(Res.string.session_export_running, stringResource(state.format.labelRes())),
                    style = InfinityTypography.bodyMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                InfinityIconButton(
                    onClick = onCancel,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.session_export_cancel),
                    modifier = Modifier.testTag(SessionExportTags.CANCEL),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.onSurfaceVariant)
                }
            }
        } else {
            Text(
                text = stringResource(Res.string.session_export_estimate_title),
                style = InfinityTypography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.padding(top = InfinitySpacing.XSmall),
            )
            InfinityMetaLine(
                segments = estimateSegments(state.format, state.estimate),
                style = InfinityTypography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = InfinitySpacing.XSmall),
            )
        }
    }
}

/** 原子分段：“1 个 .md 文件 · 约 38 KB”“3 张长图 · 约 4.2 MB”“1 个 .pdf 文件 · A4 竖版 · 约 14 页 · 约 1.1 MB”。 */
@Composable
private fun estimateSegments(format: SessionExportFormat, state: SessionExportEstimateState): List<String> {
    val estimate = when (state) {
        SessionExportEstimateState.Loading -> return listOf(stringResource(Res.string.session_export_estimate_loading))
        SessionExportEstimateState.Unavailable -> return listOf(stringResource(Res.string.session_export_estimate_unavailable))
        is SessionExportEstimateState.Ready -> state.estimate
    }
    return buildList {
        add(
            if (format == SessionExportFormat.PNG) {
                pluralStringResource(Res.plurals.session_export_estimate_images, estimate.primaryFileCount, estimate.primaryFileCount)
            } else {
                pluralStringResource(Res.plurals.session_export_estimate_files, estimate.primaryFileCount, estimate.primaryFileCount, format.extension)
            },
        )
        if (estimate.attachmentArchive) add(stringResource(Res.string.session_export_estimate_zip_segment))
        val pages = estimate.approxPages?.takeIf { format == SessionExportFormat.PDF }
        if (pages != null) {
            add(stringResource(Res.string.session_export_estimate_pdf_layout))
            add(pluralStringResource(Res.plurals.session_export_estimate_pages, pages, pages))
        }
        add(stringResource(Res.string.session_export_estimate_size, formatPlatformShortFileSize(estimate.approxBytes)))
    }.map(String::keepCjkTailTogether)
}
