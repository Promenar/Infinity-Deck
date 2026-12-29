package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.network.AgentNetworkAccess
import com.promenar.infinity.domain.network.AgentNetworkSnapshot
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.network_access_title
import com.promenar.infinity.resources.network_proxy_disabled
import com.promenar.infinity.resources.network_proxy_missing
import com.promenar.infinity.resources.network_proxy_running
import com.promenar.infinity.resources.network_proxy_stopped
import com.promenar.infinity.resources.network_proxy_title
import com.promenar.infinity.resources.network_section_controls
import com.promenar.infinity.resources.network_section_controls_footer
import com.promenar.infinity.resources.network_section_matrix
import com.promenar.infinity.resources.network_tailnet_disabled
import com.promenar.infinity.resources.network_tailnet_missing
import com.promenar.infinity.resources.network_tailnet_offline
import com.promenar.infinity.resources.network_tailnet_running
import com.promenar.infinity.resources.network_tailnet_title
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinitySettingsEmbedded
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/** 跨平台网络访问设置页：直连 [AgentNetworkAccess]，内置 Tailscale/代理入口受平台能力门控。 */
@Composable
fun NetworkAccessSettingsScreen(
    access: AgentNetworkAccess,
    onBack: () -> Unit,
    onOpenTailscale: () -> Unit = {},
    onOpenBuiltInProxy: (() -> Unit)? = null,
) {
    val snapshot by access.snapshot.collectAsState()
    NetworkAccessSettingsHost(
        snapshot = snapshot,
        onBack = onBack,
        onOpenTailscale = onOpenTailscale,
        onOpenBuiltInProxy = onOpenBuiltInProxy,
    )
}

@Composable
internal fun NetworkAccessSettingsHost(
    snapshot: AgentNetworkSnapshot,
    onBack: () -> Unit,
    onOpenTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)? = null,
) {
    val useSequence = LocalInfinitySettingsEmbedded.current == null
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.network_access_title),
        onBack = onBack,
        topContentPadding = 0.dp,
    ) { padding ->
        NetworkAccessSettingsContent(
            snapshot = snapshot,
            onOpenTailscale = onOpenTailscale,
            onOpenBuiltInProxy = onOpenBuiltInProxy,
            modifier = Modifier.padding(padding),
            useSequence = useSequence,
        )
    }
}

@Composable
internal fun tailnetSummarySegments(snapshot: AgentNetworkSnapshot): List<String> {
    val phase = stringResource(
        when {
            !snapshot.tailnetAvailable -> Res.string.network_tailnet_missing
            !snapshot.tailnetEnabled -> Res.string.network_tailnet_disabled
            !snapshot.tailnetRunning -> Res.string.network_tailnet_offline
            else -> Res.string.network_tailnet_running
        },
    )
    return listOf(phase)
}

@Composable
internal fun proxySummarySegments(snapshot: AgentNetworkSnapshot): List<String> {
    val phase = stringResource(
        when {
            !snapshot.builtInProxyAvailable -> Res.string.network_proxy_missing
            !snapshot.builtInProxyEnabled -> Res.string.network_proxy_disabled
            !snapshot.builtInProxyRunning -> Res.string.network_proxy_stopped
            else -> Res.string.network_proxy_running
        },
    )
    return listOf(phase)
}

/** 设置页正文：显示 Tailscale、内置代理状态（按平台能力门控）与按工具展开的网络路径总表。 */
@Composable
internal fun NetworkAccessSettingsContent(
    snapshot: AgentNetworkSnapshot,
    onOpenTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    useSequence: Boolean = true,
) {
    val capabilities = LocalPlatformCapabilities.current
    val showTailscale = capabilities.supportsBuiltInTailscale
    val showProxy = capabilities.supportsBuiltInProxy
    val showControls = showTailscale || showProxy
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = InfinitySpacing.Large),
    ) {
        if (showControls) {
            InfinitySettingsSection(
                ordinal = if (useSequence) 1 else null,
                title = stringResource(Res.string.network_section_controls),
                footer = stringResource(Res.string.network_section_controls_footer),
            ) {
                if (showTailscale) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Hub,
                        title = stringResource(Res.string.network_tailnet_title),
                        subtitleSegments = tailnetSummarySegments(snapshot),
                        onClick = onOpenTailscale,
                        showChevron = true,
                        subtitleMaxLines = 1,
                        modifier = Modifier.testTag("network_tailnet_entry"),
                    )
                }
                if (showProxy) {
                    if (onOpenBuiltInProxy != null) {
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Public,
                            title = stringResource(Res.string.network_proxy_title),
                            subtitleSegments = proxySummarySegments(snapshot),
                            onClick = onOpenBuiltInProxy,
                            showChevron = true,
                            subtitleMaxLines = 1,
                            modifier = Modifier.testTag("network_proxy_entry"),
                        )
                    } else {
                        InfinitySettingsRowLayout(
                            icon = Icons.Rounded.Public,
                            title = stringResource(Res.string.network_proxy_title),
                            subtitleSegments = proxySummarySegments(snapshot),
                            subtitleMaxLines = 1,
                            modifier = Modifier.testTag("network_proxy_entry"),
                        )
                    }
                }
            }
        }
        InfinitySettingsSection(
            ordinal = when {
                !useSequence -> null
                showControls -> 2
                else -> 1
            },
            title = stringResource(Res.string.network_section_matrix),
        ) {
            NetworkAccessRows(snapshot)
        }
    }
}
