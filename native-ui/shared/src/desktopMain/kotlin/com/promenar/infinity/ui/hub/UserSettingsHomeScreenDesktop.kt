package com.promenar.infinity.ui.hub

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_sandbox_subtitle
import com.promenar.infinity.resources.desktop_sandbox_title
import com.promenar.infinity.resources.settings_background_title
import com.promenar.infinity.resources.settings_ssh_hosts_count
import com.promenar.infinity.resources.settings_status_loading
import com.promenar.infinity.resources.ssh_settings_entry
import org.jetbrains.compose.resources.stringResource

/** 桌面端“执行环境与连接”默认条目：自动隐藏 Android 专属 Linux、Termux、Tailscale 与内置代理。 */
@Composable
internal actual fun ColumnScope.DefaultUserSettingsEnvironmentRows(
    sshHostCount: Int?,
    onOpen: (String) -> Unit,
    selectedRoute: String?,
) {
    val loading = stringResource(Res.string.settings_status_loading)
    UserSettingsNavigationItem(
        icon = Icons.Rounded.Terminal,
        title = stringResource(Res.string.ssh_settings_entry),
        subtitle = sshHostCount?.let { stringResource(Res.string.settings_ssh_hosts_count, it) } ?: loading,
        onClick = { onOpen(NavDestinations.SSH_CONFIG) },
        selected = selectedRoute == NavDestinations.SSH_CONFIG,
        compactTrailing = sshHostCount?.takeIf { it > 0 }?.toString(),
    )
    UserSettingsNavigationItem(
        icon = Icons.Rounded.Shield,
        title = stringResource(Res.string.desktop_sandbox_title),
        subtitle = stringResource(Res.string.desktop_sandbox_subtitle),
        onClick = { onOpen(NavDestinations.DESKTOP_SANDBOX) },
        selected = selectedRoute == NavDestinations.DESKTOP_SANDBOX,
        modifier = Modifier.testTag("desktop_sandbox_entry"),
    )
    UserSettingsNavigationItem(
        icon = Icons.Rounded.WorkHistory,
        title = stringResource(Res.string.settings_background_title),
        subtitle = null,
        onClick = { onOpen(NavDestinations.BACKGROUND_ACTIVITY) },
        selected = selectedRoute == NavDestinations.BACKGROUND_ACTIVITY,
        modifier = Modifier.testTag("background_activity_entry"),
    )
}
