package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.cas.CasObjectState
import com.promenar.infinity.data.sync.realtime.cas.RECORDING_AUDIO_RELATIVE_PATH
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.domain.RECORDING_SNAPSHOT_KEY
import com.promenar.infinity.data.sync.realtime.domain.RecordingSyncSnapshotPayload
import com.promenar.infinity.data.sync.realtime.domain.parseSyncJson
import com.promenar.infinity.recording.RECORDING_MAX_OBJECT_BYTES
import com.promenar.infinity.recording.RecordingAudioSyncState
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.recordingCasOwnerId
import com.promenar.infinity.recording.resolveRecordingAudioSyncState
import com.promenar.infinity.recording.validSessionId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.nio.file.Path
import java.security.MessageDigest

/** 桥接实时同步与本机录音目录，负责投影远端快照、构建本地发布载荷并计算音频传输状态。 */
internal class RecordingRemoteSyncBridge(
    private val database: InfinityDatabase,
    private val store: RecordingStore,
    private val smallObjectStore: SmallObjectStore,
    private val onProjected: suspend (Map<String, RecordingAudioSyncState>) -> Unit,
    private val ensureM4aForSync: (suspend (RecordingSession) -> File?)? = null,
) {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    fun isProjectionEnabled(): Boolean = store.syncMode != RecordingSyncMode.OFF

    fun allowAudioPull(): Boolean = store.syncMode == RecordingSyncMode.TEXT_AND_M4A

    fun currentSyncMode(): RecordingSyncMode = store.syncMode

    fun setSyncMode(mode: RecordingSyncMode) {
        store.syncMode = mode
    }

    fun sessionDirectory(sessionId: String): Path? {
        if (!validSessionId(sessionId)) return null
        return store.sessionDirectoryForSync(sessionId)
    }

    suspend fun applyRemoteSnapshot(session: RecordingSession, envelopeJson: String?) {
        store.upsertSessionSnapshot(session, envelopeJson)
    }

    suspend fun applyRemoteDeletion(sessionId: String) {
        store.removeSessionIfIdle(sessionId)
    }

    suspend fun notifyProjected() {
        onProjected(computeAudioSyncStates())
    }

    suspend fun notifyAudioMaterialized() {
        onProjected(computeAudioSyncStates())
    }

    internal data class PreparedRecordingPublish(
        val payload: RecordingSyncSnapshotPayload,
        val m4aFile: File?,
    )

    suspend fun prepareLocalPublish(sessionId: String): PreparedRecordingPublish? = withContext(Dispatchers.IO) {
        if (store.syncMode == RecordingSyncMode.OFF || !validSessionId(sessionId) || store.isCapturing(sessionId)) {
            return@withContext null
        }
        val session = store.readSession(sessionId) ?: return@withContext null
        if (session.phase == RecordingPhase.Recording) return@withContext null
        val envelopeFile = store.envelopeFile(sessionId)
        val envelopeJson = if (envelopeFile.isFile) runCatching { envelopeFile.readText() }.getOrNull() else null
        var m4a: File? = null
        var audioSha256: String? = null
        var audioSize: Long? = null
        if (store.syncMode == RecordingSyncMode.TEXT_AND_M4A) {
            val candidate = store.archiveAudio(sessionId).takeIf { it.isFile && it.length() > 0L }
                ?: ensureM4aForSync?.invoke(session)?.takeIf { it.isFile && it.length() > 0L }
            if (candidate != null && candidate.length() in 1L..RECORDING_MAX_OBJECT_BYTES) {
                m4a = candidate
                audioSize = candidate.length()
                audioSha256 = sha256Hex(candidate)
            }
        }
        val updatedAtMs = maxOf(
            session.createdAt,
            session.organizedSource?.completedAt ?: 0L,
            store.archiveAudio(sessionId).takeIf { it.isFile }?.lastModified() ?: 0L,
            System.currentTimeMillis(),
        )
        PreparedRecordingPublish(
            payload = RecordingSyncSnapshotPayload(
                transcriptJson = json.encodeToString(session),
                envelopeJson = envelopeJson,
                audioSha256 = audioSha256,
                audioByteSize = audioSize,
                updatedAtMs = updatedAtMs,
            ),
            m4aFile = m4a,
        )
    }

    suspend fun listSeedableSessionIds(): List<String> = withContext(Dispatchers.IO) {
        if (store.syncMode == RecordingSyncMode.OFF) return@withContext emptyList()
        store.listSessions()
            .asSequence()
            .filter { it.phase != RecordingPhase.Recording && !store.isCapturing(it.id) }
            .map { it.id }
            .toList()
    }

    suspend fun computeAudioSyncStates(): Map<String, RecordingAudioSyncState> = withContext(Dispatchers.IO) {
        val syncMode = store.syncMode
        val sessions = store.listSessions()
        if (sessions.isEmpty()) return@withContext emptyMap()
        val expectedAudioBySession = loadExpectedAudioFlags()
        buildMap {
            for (session in sessions) {
                val hasLocalAudio = store.hasPlayableAudio(session.id)
                val casStatus = if (!hasLocalAudio) {
                    runCatching {
                        smallObjectStore.queryRefStatus(recordingCasOwnerId(session.id), RECORDING_AUDIO_RELATIVE_PATH)
                    }.getOrNull()
                } else null
                val expectsM4a = expectedAudioBySession[session.id] == true ||
                    (casStatus != null && casStatus != CasObjectState.OVERSIZED)
                put(session.id, resolveRecordingAudioSyncState(hasLocalAudio, expectsM4a, syncMode))
            }
        }
    }

    private suspend fun loadExpectedAudioFlags(): Map<String, Boolean> = database.withReadSql(
        "SELECT entity_id, payload FROM sync_records WHERE lane = ? AND domain = ? AND record_key = ?",
        arrayOf(SyncLane.DATA.code, SyncDomain.RECORDING.code, RECORDING_SNAPSHOT_KEY),
    ) { rows ->
        buildMap {
            while (rows.step()) {
                val sessionId = rows.getString(0)
                val payload = rows.getBlob(1)
                val hasSha = runCatching {
                    val obj = parseSyncJson(payload) as? JsonObject
                    (obj?.get("audioSha256") as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.isNotBlank() == true
                }.getOrDefault(false)
                put(sessionId, hasSha)
            }
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
