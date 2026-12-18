package com.promenar.infinity.recording

import kotlinx.coroutines.flow.Flow

internal data class RecordingActivitySnapshot(
    val activeId: String? = null,
    val opening: Boolean = false,
    val recognizingId: String? = null,
    val organizingId: String? = null,
    val refiningId: String? = null,
    val speakerAnalysisId: String? = null,
) {
    val isCapturing get() = activeId != null || opening
    val isProcessing get() = recognizingId != null || organizingId != null || refiningId != null || speakerAnalysisId != null
    val hasActiveMutation get() = isCapturing || isProcessing
}

internal fun RecordingScreenState.toActivitySnapshot(): RecordingActivitySnapshot = RecordingActivitySnapshot(
    activeId = activeId,
    opening = opening,
    recognizingId = recognizingId,
    organizingId = organizingId,
    refiningId = refiningId,
    speakerAnalysisId = speakerAnalysisId,
)

internal interface RecordingActivityMonitor {
    val activity: Flow<RecordingActivitySnapshot>
    fun currentActivity(): RecordingActivitySnapshot
}

internal interface RecordingMaintenanceLease : AutoCloseable {
    val reason: String
    suspend fun release()
    override fun close()
}

internal interface RecordingMaintenanceGate {
    suspend fun acquireMaintenanceLease(reason: String = "restore"): RecordingMaintenanceLease
}
