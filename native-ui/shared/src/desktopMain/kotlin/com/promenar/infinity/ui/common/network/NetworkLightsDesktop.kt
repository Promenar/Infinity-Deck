package com.promenar.infinity.ui.common.network

import androidx.compose.runtime.Composable

@Composable
actual fun rememberPlatformNetworkLightsUiState(): NetworkLightsUiState = NetworkLightsUiState(
    public = PublicNetworkLightStatus.CONNECTED,
    tailscale = null,
    tailnetProviderIds = emptySet(),
    localProviderIds = emptySet(),
)

@Composable
actual fun rememberPlatformTailscaleRetry(): () -> Unit = {}
