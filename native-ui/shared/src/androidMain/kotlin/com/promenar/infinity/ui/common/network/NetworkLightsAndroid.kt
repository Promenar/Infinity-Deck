package com.promenar.infinity.ui.common.network

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.network.PublicNetworkStatus
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.tailnet.TailnetEndpoints
import com.promenar.infinity.data.tailnet.TailnetState
import com.promenar.infinity.ui.common.ModelSelectionUiModel

internal fun PublicNetworkStatus.toLightStatus(): PublicNetworkLightStatus = when (this) {
    PublicNetworkStatus.CONNECTED -> PublicNetworkLightStatus.CONNECTED
    PublicNetworkStatus.LIMITED -> PublicNetworkLightStatus.LIMITED
    PublicNetworkStatus.OFFLINE -> PublicNetworkLightStatus.OFFLINE
}

/** 模型选择器所需的网络状态（Android 宿主类型）：两盏灯、接口在 tailnet 内的提供商与本机推理提供商。 */
data class NetworkLightsState(
    val public: PublicNetworkStatus,
    val tailscale: TailscaleLightStatus?,
    val tailnetProviderIds: Set<String>,
    val localProviderIds: Set<String> = emptySet(),
)

internal fun NetworkLightsState.toUiState(): NetworkLightsUiState = NetworkLightsUiState(
    public = public.toLightStatus(),
    tailscale = tailscale,
    tailnetProviderIds = tailnetProviderIds,
    localProviderIds = localProviderIds,
)

fun networkLightsState(
    public: PublicNetworkStatus,
    tailnet: TailnetState,
    providers: List<ProviderListItem>,
): NetworkLightsState {
    // 未配置凭据的提供商不可用，其模型不会出现在选择器里，不计入内网模型。
    val tailnetProviderIds = providers
        .filter { (it.hasApiKey || it.hasVertexCredentials) && TailnetEndpoints.isTailnetEndpoint(it.baseUrl, tailnet) }
        .mapTo(mutableSetOf()) { it.id }
    val localProviderIds = providers
        .filter { it.protocolType is ProtocolType.Local }
        .mapTo(mutableSetOf()) { it.id } +
        LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID
    return NetworkLightsState(
        public = public,
        tailscale = tailscaleLightStatus(tailnet.phase, tailnetProviderIds.isNotEmpty()),
        tailnetProviderIds = tailnetProviderIds,
        localProviderIds = localProviderIds,
    )
}

/** 模型行品牌图标右下角的小灯（Android 宿主类型）：显示该模型所走网络的状态。 */
sealed interface ModelNetworkBadge {
    data class Public(val status: PublicNetworkStatus) : ModelNetworkBadge
    data class Tailnet(val status: TailscaleLightStatus) : ModelNetworkBadge
}

internal fun ModelNetworkBadge.toLight(): ModelNetworkLight = when (this) {
    is ModelNetworkBadge.Public -> ModelNetworkLight.Public(status.toLightStatus())
    is ModelNetworkBadge.Tailnet -> ModelNetworkLight.Tailnet(status)
}

/** 经 Tailscale 内网访问的模型显示 Tailscale 灯，其它经网络访问的模型显示公网灯；本机推理模型不显示。 */
fun NetworkLightsState.badgeFor(model: ModelSelectionUiModel): ModelNetworkBadge? {
    if (model.providerId in localProviderIds) return null
    val tailnet = tailscale?.takeIf { model.providerId in tailnetProviderIds }
    return if (tailnet != null) ModelNetworkBadge.Tailnet(tailnet) else ModelNetworkBadge.Public(public)
}

fun PublicNetworkStatus.tone(): SignalTone = toLightStatus().tone()

/** Android 宿主状态兼容重载，委托跨端 [NetworkLightsRow]。 */
@Composable
fun NetworkLightsRow(
    state: NetworkLightsState,
    onOpenTailscaleSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onRetryTailscale: () -> Unit = rememberTailscaleRetry(),
) {
    NetworkLightsRow(
        state = state.toUiState(),
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        modifier = modifier,
        onRetryTailscale = onRetryTailscale,
    )
}

/** Android 宿主徽章兼容重载，委托跨端 [ModelNetworkLightBadge]。 */
@Composable
fun ModelNetworkLightBadge(badge: ModelNetworkBadge, ringColor: Color, modifier: Modifier = Modifier) {
    ModelNetworkLightBadge(
        light = badge.toLight(),
        ringColor = ringColor,
        modifier = modifier,
    )
}

/** 收集公网、内置 Tailscale 与提供商列表，得到模型选择器的网络状态。 */
@Composable
fun rememberNetworkLightsState(): NetworkLightsState {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val public by app.publicNetworkMonitor.status.collectAsStateWithLifecycle()
    val tailnet by app.tailnetManager.state.collectAsStateWithLifecycle()
    val providers by ProviderManager.getInstance().providers.collectAsStateWithLifecycle()
    return remember(public, tailnet, providers) {
        networkLightsState(public, tailnet, providers.filter { it.enabled })
    }
}

/** 立即重新拉起内置 Tailscale（忽略失败退避）。 */
@Composable
fun rememberTailscaleRetry(): () -> Unit {
    val app = LocalContext.current.applicationContext as InfinityApplication
    return remember(app) { { app.tailnetManager.retry() } }
}

@Composable
actual fun rememberPlatformNetworkLightsUiState(): NetworkLightsUiState =
    rememberNetworkLightsState().toUiState()

@Composable
actual fun rememberPlatformTailscaleRetry(): () -> Unit =
    rememberTailscaleRetry()
