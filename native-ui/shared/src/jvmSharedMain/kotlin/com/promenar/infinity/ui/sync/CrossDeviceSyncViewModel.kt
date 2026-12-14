package com.promenar.infinity.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.engine.SyncChannelMode
import com.promenar.infinity.data.sync.engine.SyncSessionController
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.SyncTransferPhase
import com.promenar.infinity.data.sync.engine.SyncUiSnapshot
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import com.promenar.infinity.platform.LegacyApplication
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class SyncRoleTab { SEND, RECEIVE }

internal enum class SyncModeTab { REALTIME, MIGRATION }

internal class CrossDeviceSyncViewModel(
    private val controller: SyncSessionController,
) : ViewModel() {
    val syncState: StateFlow<SyncUiSnapshot> = controller.state

    private val _selectedMode = MutableStateFlow(SyncModeTab.REALTIME)
    val selectedMode: StateFlow<SyncModeTab> = _selectedMode.asStateFlow()

    private val _selectedTab = MutableStateFlow(SyncRoleTab.SEND)
    val selectedTab: StateFlow<SyncRoleTab> = _selectedTab.asStateFlow()

    private val _invalidScanHint = MutableStateFlow(false)
    val invalidScanHint: StateFlow<Boolean> = _invalidScanHint.asStateFlow()

    fun selectMode(mode: SyncModeTab) {
        _selectedMode.value = mode
        _invalidScanHint.value = false
    }

    fun selectTab(tab: SyncRoleTab) {
        _selectedTab.value = tab
        _invalidScanHint.value = false
    }

    fun refreshEstimate() {
        controller.refreshEstimate()
    }

    fun selectChannel(channel: SyncChannelMode) {
        controller.setChannel(channel)
    }

    fun toggleLayer(layer: BackupLayer, selected: Boolean) {
        if (layer == BackupLayer.CORE) return
        val current = syncState.value.layers
        val next = if (selected) current + layer else current - layer
        controller.setLayers(next)
    }

    fun hotspotPermission(): String = controller.hotspotRuntimePermission()

    fun startSender(): Boolean = controller.startSender()

    fun switchToHotspotAndSend(): Boolean {
        if (syncState.value.canCancel) controller.cancel()
        controller.dismissResult()
        controller.setChannel(SyncChannelMode.HOTSPOT)
        return controller.startSender()
    }

    fun restartSender(): Boolean {
        if (syncState.value.canCancel) controller.cancel()
        controller.dismissResult()
        return controller.startSender()
    }

    fun handleScannedQr(rawText: String): Boolean {
        val valid = runCatching { SyncQrPayload.decode(rawText).use { true } }.getOrDefault(false)
        if (!valid) {
            _invalidScanHint.value = true
            return false
        }
        _invalidScanHint.value = false
        return controller.startReceiver(rawText)
    }

    fun confirmReceive(): Boolean = controller.confirmReceive()

    fun cancel() {
        controller.cancel()
    }

    fun dismissTerminalState() {
        _invalidScanHint.value = false
        controller.dismissResult()
    }

    fun requestPendingRestart(): Boolean = controller.requestPendingRestart()

    companion object {
        fun factory(controller: SyncSessionController): ViewModelProvider.Factory = viewModelFactory {
            initializer { CrossDeviceSyncViewModel(controller) }
        }

        fun factory(application: LegacyApplication): ViewModelProvider.Factory =
            legacyCrossDeviceSyncViewModelFactory(application)
    }
}

internal expect fun legacyCrossDeviceSyncViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory

/** 已勾选分层（含凭据与内置代理估算值）的预计总字节数；尚无估算时返回 null。 */
internal fun estimatedSelectedSyncBytes(
    layers: Set<BackupLayer>,
    estimates: Map<BackupLayer, BackupLayerStats>,
): Long? {
    if (estimates.isEmpty()) return null
    return layers.sumOf { layer -> estimates[layer]?.sizeBytes ?: 0L }
}

internal fun isSyncEstimateOverLimit(estimatedBytes: Long?): Boolean =
    estimatedBytes != null && estimatedBytes > SyncDefaults.MAX_PACKAGE_BYTES

internal fun formatSyncCountdown(secondsRemaining: Int): String {
    val safe = secondsRemaining.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
}

internal fun formatCompactBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B"
        safe < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", safe / 1024.0)
        safe < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", safe / (1024.0 * 1024.0))
        else -> String.format(Locale.ROOT, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
    }
}

internal fun formatConfirmedPair(confirmedBytes: Long, totalBytes: Long): String {
    val safeConfirmed = confirmedBytes.coerceAtLeast(0L)
    val safeTotal = totalBytes.coerceAtLeast(1L)
    return when {
        safeTotal >= 1024L * 1024L -> {
            val c = safeConfirmed / (1024.0 * 1024.0)
            val t = safeTotal / (1024.0 * 1024.0)
            String.format(Locale.ROOT, "%.1f/%.1f MB", c, t)
        }
        safeTotal >= 1024L -> {
            val c = safeConfirmed / 1024.0
            val t = safeTotal / 1024.0
            String.format(Locale.ROOT, "%.0f/%.0f KB", c, t)
        }
        else -> "$safeConfirmed/$safeTotal B"
    }
}

internal fun formatTransferRate(bytesPerSecond: Long): String {
    val safe = bytesPerSecond.coerceAtLeast(0L)
    return when {
        safe >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB/s", safe / (1024.0 * 1024.0))
        safe >= 1024L -> String.format(Locale.ROOT, "%.0f KB/s", safe / 1024.0)
        else -> "$safe B/s"
    }
}

internal enum class SyncStepState { DONE, ACTIVE, PENDING }

/** 将实时会话状态映射为 4 阶段清单状态（与原型 `cross-device-sync-v1` 对齐）。 */
internal fun transferChecklistStates(session: SyncSessionState): List<SyncStepState> = when (session) {
    is SyncSessionState.Transfer -> listOf(
        SyncStepState.DONE,
        SyncStepState.ACTIVE,
        SyncStepState.PENDING,
        SyncStepState.PENDING,
    )
    is SyncSessionState.Validating -> when (session.progress.phase) {
        SyncTransferPhase.VERIFYING, SyncTransferPhase.STAGING -> listOf(
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.ACTIVE,
            SyncStepState.PENDING,
        )
        else -> listOf(
            SyncStepState.DONE,
            SyncStepState.ACTIVE,
            SyncStepState.PENDING,
            SyncStepState.PENDING,
        )
    }
    SyncSessionState.ReadyToRestart -> listOf(
        SyncStepState.DONE,
        SyncStepState.DONE,
        SyncStepState.DONE,
        SyncStepState.ACTIVE,
    )
    SyncSessionState.Completed -> List(4) { SyncStepState.DONE }
    else -> List(4) { SyncStepState.PENDING }
}
