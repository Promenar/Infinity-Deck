package com.promenar.infinity.ui.chat.runmode

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.run_mode_builtin
import com.promenar.infinity.resources.run_mode_builtin_desc
import com.promenar.infinity.resources.run_mode_chip_cd
import com.promenar.infinity.resources.run_mode_chip_unavailable_cd
import com.promenar.infinity.resources.run_mode_linux
import com.promenar.infinity.resources.run_mode_linux_desc
import com.promenar.infinity.resources.run_mode_switch_note
import com.promenar.infinity.resources.run_mode_unset
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

object RunModeTags {
    const val CHIP = "run_mode_chip"
    const val PICKER = "run_mode_picker"
    const val CHECKPOINT = "run_mode_checkpoint"
    const val PRIMARY = "run_mode_checkpoint_primary"
    const val BUILTIN = "run_mode_checkpoint_builtin"
    const val RESET = "run_mode_checkpoint_reset"
    const val EXPORT = "run_mode_checkpoint_export"
    fun option(mode: SessionRunMode) = "run_mode_option_${mode.name.lowercase()}"
}

/** 顶栏模式标识的数据；Play 版与桌面端无本地 Linux 运行时，不显示。 */
data class RunModeBadge(val mode: SessionRunMode?, val unavailable: Boolean)

fun SessionRunMode?.labelResource(): StringResource = when (this) {
    SessionRunMode.LINUX -> Res.string.run_mode_linux
    SessionRunMode.BUILTIN -> Res.string.run_mode_builtin
    null -> Res.string.run_mode_unset
}

/**
 * 顶栏状态行开头的模式标识：图标加文字（状态行放不下时只留图标），不画边框，与其后的工作区、Git 信息同一行同一字号。
 * Linux 用主色；内置用次要文字色；Linux 不可用时换成警示图标与警示色（读屏说明不可用），点按回到检查点。
 */
@Composable
fun RunModeChip(
    mode: SessionRunMode?,
    unavailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val label = stringResource(mode.labelResource())
    val description = if (unavailable) stringResource(Res.string.run_mode_chip_unavailable_cd, label)
    else stringResource(Res.string.run_mode_chip_cd, label)
    val colors = MaterialTheme.colorScheme
    val tint = when {
        unavailable -> colors.tertiary
        mode == SessionRunMode.LINUX -> colors.primary
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .heightIn(min = 24.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
            }
            .testTag(RunModeTags.CHIP)
            .padding(top = 2.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when {
                    unavailable -> Icons.Rounded.WarningAmber
                    mode == SessionRunMode.LINUX -> Icons.Rounded.Terminal
                    else -> Icons.Rounded.Inventory2
                },
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            if (showLabel) Text(
                text = label,
                style = InfinityTypography.labelMedium,
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** 会话菜单与首次选择共用的两项模式列表；Play 版与桌面端无本地 Linux，该项保留并灰显、写明原因。 */
@Composable
fun RunModeOptions(selected: SessionRunMode?, linuxSupported: Boolean, onSelect: (SessionRunMode) -> Unit) {
    SessionRunMode.entries.forEach { mode ->
        val unavailableReason = if (mode == SessionRunMode.LINUX) UnavailableReasons.linuxRunModeResource(linuxSupported) else null
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            title = stringResource(mode.labelResource()),
            subtitle = stringResource(
                unavailableReason ?: if (mode == SessionRunMode.LINUX) Res.string.run_mode_linux_desc else Res.string.run_mode_builtin_desc,
            ),
            enabled = unavailableReason == null,
            role = Role.RadioButton,
            selected = mode == selected,
            modifier = Modifier.testTag(RunModeTags.option(mode)),
            onClick = { onSelect(mode) },
            trailingContent = {
                if (mode == selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
            },
        )
    }
    Text(
        stringResource(Res.string.run_mode_switch_note),
        style = InfinityTypography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = InfinitySpacing.Small),
    )
}

/** 顶栏运行模式标识的紧贴下拉选单：两项闭合单选（Linux / 内置），点选即切换并关闭。 */
@Composable
fun RunModeDropdownMenu(
    expanded: Boolean,
    selected: SessionRunMode?,
    linuxSupported: Boolean,
    onDismissRequest: () -> Unit,
    onSelect: (SessionRunMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.testTag(RunModeTags.PICKER),
    ) {
        SessionRunMode.entries.forEach { mode ->
            val unavailableReason = if (mode == SessionRunMode.LINUX) {
                UnavailableReasons.linuxRunModeResource(linuxSupported)
            } else {
                null
            }
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = if (mode == SessionRunMode.LINUX) Icons.Rounded.Terminal else Icons.Rounded.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(mode.labelResource()),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                enabled = unavailableReason == null,
                selected = mode == selected,
                modifier = Modifier.testTag(RunModeTags.option(mode)),
                onClick = {
                    onDismissRequest()
                    if (mode != selected) onSelect(mode)
                },
            )
        }
    }
}

enum class RunModeUnavailableReason { NOT_INSTALLED, INTERRUPTED, BROKEN, BUSY, UNSUPPORTED }

internal fun unavailableReason(state: LinuxRuntimeState): RunModeUnavailableReason = when (state) {
    is LinuxRuntimeState.NotInstalled -> RunModeUnavailableReason.NOT_INSTALLED
    is LinuxRuntimeState.InstallInterrupted -> RunModeUnavailableReason.INTERRUPTED
    is LinuxRuntimeState.Broken -> RunModeUnavailableReason.BROKEN
    is LinuxRuntimeState.Installing, is LinuxRuntimeState.Maintaining -> RunModeUnavailableReason.BUSY
    is LinuxRuntimeState.Unavailable -> RunModeUnavailableReason.UNSUPPORTED
    // Ready 不会进入检查点；保持完整分支以免新增状态时静默归类。
    is LinuxRuntimeState.Ready -> RunModeUnavailableReason.BUSY
}
