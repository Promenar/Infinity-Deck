package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.protocol.SyncScope
import com.promenar.infinity.data.sync.transport.SyncNetworkSummary

enum class SyncRole { SENDER, RECEIVER }
enum class SyncChannelMode { LAN, HOTSPOT }
enum class SyncTransferPhase { TRANSFERRING, RECONNECTING, VERIFYING, STAGING }

data class SyncProgress(
    val confirmedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val etaSeconds: Long?,
    val currentChunk: Int,
    val totalChunks: Int,
    val phase: SyncTransferPhase,
)

class SyncConfirmation(
    val securityCode: String,
    val senderName: String,
    val scope: SyncScope,
    val retainedLayers: Set<BackupLayer>,
    val totalBytes: Long,
    val availableBytes: Long?,
    val requiredBytes: Long,
) {
    override fun toString() = "同步配对确认"
}

sealed interface SyncSessionState {
    data object Idle : SyncSessionState
    data object Preparing : SyncSessionState
    data object Connecting : SyncSessionState
    class QrReady(val uri: String, val secondsRemaining: Int) : SyncSessionState {
        override fun toString() = "同步二维码已就绪"
    }
    class Pairing(val confirmation: SyncConfirmation) : SyncSessionState
    data class Transfer(val progress: SyncProgress) : SyncSessionState
    data class Validating(val progress: SyncProgress) : SyncSessionState
    data object ReadyToRestart : SyncSessionState
    data object Completed : SyncSessionState
    data object Cancelled : SyncSessionState
    data class Failed(val code: SyncError) : SyncSessionState {
        val message: String get() = code.messageZh
    }
}

data class SyncUiSnapshot(
    val operationId: String? = null,
    val role: SyncRole? = null,
    val channel: SyncChannelMode = SyncChannelMode.LAN,
    val localNetwork: SyncNetworkSummary = SyncNetworkSummary(),
    val layers: Set<BackupLayer> = SyncDefaults.DEFAULT_LAYERS,
    val estimates: Map<BackupLayer, BackupLayerStats> = emptyMap(),
    val isEstimating: Boolean = false,
    val estimateError: SyncError? = null,
    val session: SyncSessionState = SyncSessionState.Idle,
) {
    val canCancel: Boolean get() = when (session) {
        SyncSessionState.Preparing, SyncSessionState.Connecting, is SyncSessionState.QrReady,
        is SyncSessionState.Pairing, is SyncSessionState.Transfer, is SyncSessionState.Validating -> true
        else -> false
    }
}
