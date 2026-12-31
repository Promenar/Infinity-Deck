package com.promenar.infinity.ui.linux.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.linux.LinuxUnavailableReason
import com.promenar.infinity.ui.common.HomeNavigationRow
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/**
 * 设置首页“执行环境与连接”中的 Linux 环境入口；渠道不提供时灰显并说明原因，状态未知时不显示。
 * [defaultModeLinux] 为新会话默认模式是否为 Linux（侧载版与 `LinuxRuntime.agentEnabled` 一致）。
 */
@Composable
internal fun LinuxEntryRow(state: LinuxRuntimeState?, defaultModeLinux: Boolean, selected: Boolean = false, onClick: () -> Unit) {
    if (state == null) return
    if (state == LinuxRuntimeState.Unavailable(LinuxUnavailableReason.DISTRIBUTION)) {
        HomeNavigationRow(
            icon = Icons.Rounded.Terminal,
            title = stringResource(R.string.linux_entry_title),
            subtitle = stringResource(R.string.ux2_unavailable_linux_environment_channel),
            onClick = {},
            enabled = false,
            modifier = Modifier.testTag(UiTags.LINUX_ENTRY),
        )
        return
    }
    val subtitle = when (state) {
        is LinuxRuntimeState.Unavailable -> stringResource(R.string.linux_entry_unsupported_abi)
        is LinuxRuntimeState.NotInstalled -> stringResource(R.string.linux_entry_not_installed)
        is LinuxRuntimeState.Installing -> stringResource(R.string.linux_entry_installing)
        is LinuxRuntimeState.InstallInterrupted -> stringResource(R.string.linux_entry_interrupted)
        is LinuxRuntimeState.Ready ->
            if (defaultModeLinux) stringResource(R.string.linux_run_mode_entry_ready_linux)
            else stringResource(R.string.linux_run_mode_entry_ready_builtin)
        is LinuxRuntimeState.Maintaining -> stringResource(R.string.linux_entry_maintaining)
        is LinuxRuntimeState.Broken -> stringResource(R.string.linux_entry_broken)
    }
    HomeNavigationRow(
        icon = Icons.Rounded.Terminal,
        title = stringResource(R.string.linux_entry_title),
        subtitle = subtitle,
        onClick = onClick,
        selected = selected,
        showChevron = state !is LinuxRuntimeState.NotInstalled,
        trailingContent = if (state is LinuxRuntimeState.NotInstalled) ({ LinuxNewBadge() }) else null,
        modifier = Modifier.testTag(UiTags.LINUX_ENTRY),
    )
}

@Composable
private fun LinuxNewBadge() {
    Row {
        Surface(shape = InfinityShapeTokens.Chip, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                stringResource(R.string.linux_entry_badge_new),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}
