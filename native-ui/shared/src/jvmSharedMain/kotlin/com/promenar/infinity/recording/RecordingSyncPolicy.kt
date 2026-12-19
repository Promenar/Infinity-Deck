package com.promenar.infinity.recording

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class RecordingSyncMode { TEXT_AND_M4A, TEXT_ONLY, OFF }

enum class RecordingAudioSyncState { READY, SYNCING, TEXT_ONLY }

internal fun resolveRecordingAudioSyncState(
    hasLocalAudio: Boolean,
    expectsM4a: Boolean,
    syncMode: RecordingSyncMode,
): RecordingAudioSyncState = when {
    hasLocalAudio -> RecordingAudioSyncState.READY
    expectsM4a && syncMode == RecordingSyncMode.TEXT_AND_M4A -> RecordingAudioSyncState.SYNCING
    else -> RecordingAudioSyncState.TEXT_ONLY
}

internal const val RECORDING_CAS_OWNER_PREFIX = "recording:"
internal const val RECORDING_MAX_OBJECT_BYTES = 128L * 1024L * 1024L

internal fun validSessionId(value: String): Boolean =
    runCatching { UUID.fromString(value).toString() == value }.getOrDefault(false)

internal fun recordingCasOwnerId(sessionId: String): String {
    require(validSessionId(sessionId))
    return RECORDING_CAS_OWNER_PREFIX + sessionId
}

internal fun parseRecordingCasSessionId(ownerId: String): String? {
    if (!ownerId.startsWith(RECORDING_CAS_OWNER_PREFIX)) return null
    return ownerId.removePrefix(RECORDING_CAS_OWNER_PREFIX).takeIf(::validSessionId)
}
