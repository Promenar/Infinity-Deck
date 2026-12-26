package com.promenar.infinity.ui.sync

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.PeerTrust
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.sync_title
import org.jetbrains.compose.resources.stringResource

private fun fixture(count: Int, phone: Boolean, phase: Int): RealtimeSyncStatus {
    val devices = List(count) { i ->
        val computer = if (phone) i == 0 else i == 1
        PeerTrust(
            deviceId = DeviceId((i + 1).toString(16).padStart(64, '0')),
            spkiSha256 = ByteArray(32), state = if (phase == 3 && i == 0) PeerTrustState.PAUSED else PeerTrustState.ACTIVE,
            trustGeneration = 1L, pairId = null, transcriptHash = null, pairExpiresAtMs = null,
            displayName = if (computer) { if (phone) "MacBook Pro" else "MacBook Air" }
            else if (i == 0) "Find N5" else if (i == 1) "Pixel 7" else "Android " + (i + 1),
            platform = if (computer) "macOS" else "Android",
            updatedAtMs = 0L,
        )
    }
    val connected = devices.filter { it.state == PeerTrustState.ACTIVE && phase != 4 }.map { it.deviceId }.toSet()
    return RealtimeSyncStatus(
        enabled = true, localDeviceName = if (phone) "Find N5" else "MacBook Pro",
        localPlatform = if (phone) "Android" else "macOS", activeLanSummary = "Wi-Fi · 192.168.0.16",
        pairedPeers = devices, nearbyPeers = emptyList(), activePairing = null,
        connectedPeerIds = connected,
        syncingPeerIds = if (phase == 1 || phase == 2) connected else emptySet(),
        sendingPeerIds = if (phase == 1) connected else emptySet(),
        receivingPeerIds = if (phase == 2) connected else emptySet(),
    )
}

@Composable
private fun StarPreview(count: Int, phase: Int, dark: Boolean = true) {
    val mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT
    InfinityTheme(preferences = InfinityThemePreferences(mode = mode, colorSource = InfinityColorSource.INFINITY)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(Res.string.sync_title), style = MaterialTheme.typography.headlineSmall)
                RealtimeStatusBannerCard(fixture(count, true, phase), {}, {}, {})
            }
        }
    }
}

@PreviewTest
@Preview(name = "单台直连", widthDp = 390, heightDp = 760, locale = "zh-rCN")
@Composable
fun starlanePair() = StarPreview(1, 0)

@PreviewTest
@Preview(name = "并行发送", widthDp = 360, heightDp = 760, locale = "zh-rCN")
@Composable
fun starlaneFan() = StarPreview(2, 1)

@PreviewTest
@Preview(name = "多端接收", widthDp = 840, heightDp = 800, locale = "zh-rCN")
@Composable
fun starlaneWide() = StarPreview(3, 2)

@PreviewTest
@Preview(name = "暂停与翻页", widthDp = 320, heightDp = 790, locale = "en", fontScale = 1.3f)
@Composable
fun starlaneNarrow() = StarPreview(5, 3, false)

@PreviewTest
@Preview(name = "未配对", widthDp = 360, heightDp = 760, locale = "zh-rCN")
@Composable
fun starlaneAlone() = StarPreview(0, 4, false)
