package com.promenar.infinity.recording

import com.promenar.infinity.infra.util.Sha256Utils
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class RecordingSyncPolicyAndStoreTest {
    @TempDir
    lateinit var root: File

    @Test
    fun audioSyncStateUsesLocalAvailabilityAndExpectedArchive() {
        for (mode in RecordingSyncMode.entries) {
            for (expectsM4a in listOf(false, true)) {
                assertEquals(RecordingAudioSyncState.READY, resolveRecordingAudioSyncState(true, expectsM4a, mode))
            }
            assertEquals(RecordingAudioSyncState.TEXT_ONLY, resolveRecordingAudioSyncState(false, false, mode))
        }
        assertEquals(RecordingAudioSyncState.SYNCING, resolveRecordingAudioSyncState(false, true, RecordingSyncMode.TEXT_AND_M4A))
        assertEquals(RecordingAudioSyncState.TEXT_ONLY, resolveRecordingAudioSyncState(false, true, RecordingSyncMode.TEXT_ONLY))
        assertEquals(RecordingAudioSyncState.TEXT_ONLY, resolveRecordingAudioSyncState(false, true, RecordingSyncMode.OFF))
        assertEquals(128L * 1024 * 1024, RECORDING_MAX_OBJECT_BYTES)
    }

    @Test
    fun casOwnerIdsRequireCanonicalUuidAndExactPrefix() {
        val id = "abcdefab-1234-5678-9abc-defabcdefabc"
        assertEquals("recording:$id", recordingCasOwnerId(id))
        assertEquals(id, parseRecordingCasSessionId(recordingCasOwnerId(id)))
        for (invalid in listOf("", "1-1-1-1-1", id.uppercase(), "$id/extra", "../$id", " $id")) {
            assertThrows<IllegalArgumentException> { recordingCasOwnerId(invalid) }
            assertNull(parseRecordingCasSessionId("recording:$invalid"))
        }
        for (invalid in listOf(id, "Recording:$id", "other:$id", "recording:recording:$id")) {
            assertNull(parseRecordingCasSessionId(invalid))
        }
    }

    @Test
    fun syncModeDefaultsAndPersistsByEnumName() {
        val values = mutableMapOf<String, String>()
        val prefs = object : RecordingDefaults {
            override fun getString(key: String) = values[key]
            override fun putString(key: String, value: String) { values[key] = value }
            override fun getBoolean(key: String, fallback: Boolean) = fallback
            override fun putBoolean(key: String, value: Boolean) = Unit
            override fun language() = RecordingLanguage.Chinese
        }
        val store = RecordingStore(root, prefs = prefs)
        assertEquals(RecordingSyncMode.TEXT_AND_M4A, store.syncMode)
        for (mode in RecordingSyncMode.entries) {
            store.syncMode = mode
            assertEquals(mode.name, values["recording_sync_mode"])
            assertEquals(mode, RecordingStore(root, prefs = prefs).syncMode)
            assertEquals(mode, Json.decodeFromString<RecordingSyncMode>(Json.encodeToString(mode)))
        }
        values["recording_sync_mode"] = "obsolete"
        assertEquals(RecordingSyncMode.TEXT_AND_M4A, store.syncMode)
    }

    @Test
    fun snapshotsWithoutWavAreReadableAndOptionalEnvelopeCanBeUpdated() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val textOnly = store.newSession("文本录音").copy(createdAt = 1, phase = RecordingPhase.Finished, audioBytes = 3200)
        val archived = store.newSession("归档录音").copy(createdAt = 2, phase = RecordingPhase.Finished, audioBytes = 3200)
        val envelope = Json.encodeToString(RecordingEnvelopeCacheData(
            audioRevision = archived.audio.audioRevision,
            frameCount = archived.audioBytes / 2,
            barCount = 96,
            peakValues = List(96) { 0.5f },
        ))
        store.upsertSessionSnapshot(textOnly, null)
        store.upsertSessionSnapshot(archived, envelope)
        // 此测试仅验证元数据读取，不解码归档音频。
        store.archiveAudio(archived.id).writeText("m4a")

        assertFalse(store.audio(textOnly.id).exists())
        assertFalse(store.audio(archived.id).exists())
        assertEquals(textOnly, store.readSession(textOnly.id))
        assertEquals(archived, store.readSession(archived.id))
        assertFalse(store.envelopeFile(textOnly.id).exists())
        assertEquals(envelope, store.envelopeFile(archived.id).readText())
        assertEquals(listOf(archived, textOnly), store.listSessions())

        val revised = archived.copy(title = "更新后")
        store.upsertSessionSnapshot(revised, null)
        assertEquals(revised, store.readSession(archived.id))
        assertFalse(store.envelopeFile(archived.id).exists())
        assertEquals("m4a", store.archiveAudio(archived.id).readText())
        store.removeSessionIfIdle(textOnly.id)
        store.removeSessionIfIdle(textOnly.id)
        assertNull(store.readSession(textOnly.id))
        assertEquals(listOf(revised), store.listSessions())
    }

    @Test
    fun activeCaptureJournalProtectsSnapshotAndAudioUntilCleared() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val original = store.newSession("原录音").copy(phase = RecordingPhase.Finished)
        val active = original.copy(phase = RecordingPhase.Recording, audioBytes = 3200)
        val incoming = original.copy(title = "远端更新")
        store.upsertSessionSnapshot(original, "{}")
        store.beginCapture(original, active)
        store.audio(active.id).writeText("pcm")
        val journal = root.resolve("${active.id}/capture.json")
        assertTrue(journal.renameTo(File(journal.path + ".bak")))

        store.upsertSessionSnapshot(incoming, null)
        store.removeSessionIfIdle(active.id)
        assertEquals(active, store.readSession(active.id))
        assertEquals(listOf(active), store.listSessions())
        assertEquals(original, store.originalCapture(active.id))
        assertEquals("{}", store.envelopeFile(active.id).readText())
        assertEquals("pcm", store.audio(active.id).readText())

        store.clearCapture(active.id)
        store.upsertSessionSnapshot(incoming, null)
        assertEquals(incoming, store.readSession(active.id))
        store.removeSessionIfIdle(active.id)
        assertNull(store.readSession(active.id))
    }

    @Test
    fun listSkipsUnreadableAndNoncanonicalSessionsWithoutRecovery() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val active = store.newSession("正在录制")
        store.beginCapture(null, active)
        root.resolve("not-a-uuid").mkdirs()
        root.resolve("not-a-uuid/transcript.json").writeText(Json.encodeToString(active))
        val broken = store.newSession("损坏的记录")
        root.resolve(broken.id).mkdirs()
        root.resolve("${broken.id}/transcript.json").writeText("{")
        val mismatch = store.newSession("错误 ID")
        root.resolve(mismatch.id).mkdirs()
        root.resolve("${mismatch.id}/transcript.json").writeText(Json.encodeToString(active))
        assertEquals(listOf(active), store.listSessions())
        assertTrue(root.resolve("${active.id}/capture.json").isFile)
        assertEquals(RecordingPhase.Recording, store.readSession(active.id)?.phase)
    }

    @Test
    fun snapshotMutationsRejectInvalidIdsAndPreservePriorCommitOnWriteFailure() {
        val store = RecordingStore(root)
        val invalid = store.newSession("非法 ID").copy(id = "../outside")
        assertThrows<IllegalArgumentException> { runBlocking { store.upsertSessionSnapshot(invalid, null) } }
        assertThrows<IllegalArgumentException> { runBlocking { store.removeSessionIfIdle(invalid.id) } }
        assertThrows<IllegalArgumentException> { store.readSession(invalid.id) }
        val original = store.newSession("原内容").copy(phase = RecordingPhase.Finished)
        runBlocking { store.upsertSessionSnapshot(original, "{}") }
        val failingStore = RecordingStore(root, beforeWrite = { throw IOException("模拟写入失败") })
        assertThrows<IOException> {
            runBlocking { failingStore.upsertSessionSnapshot(original.copy(title = "新内容"), null) }
        }
        assertEquals(original, store.readSession(original.id))
        assertEquals("{}", store.envelopeFile(original.id).readText())
    }

    @Test
    fun controllerReloadKeepsActiveCaptureAndNotifiesOnlyCommittedLocalSessions() = runBlocking<Unit> {
        val job = Job(coroutineContext[Job])
        val scope = CoroutineScope(coroutineContext + job)
        val store = RecordingStore(root.resolve("recordings"))
        val changes = Channel<Pair<String, Boolean>>(Channel.UNLIMITED)
        try {
            withTimeout(15_000) {
                val controller = createController(store, scope) { id, deleted -> changes.trySend(id to deleted) }
                controller.state.first { it.ready }
                controller.setSyncMode(RecordingSyncMode.TEXT_ONLY)
                assertEquals(RecordingSyncMode.TEXT_ONLY, store.syncMode)
                assertEquals(RecordingSyncMode.TEXT_ONLY, controller.state.value.syncMode)

                val idle = CompletableDeferred<Unit>()
                controller.capture(null) { idle.complete(Unit) }
                val capturing = controller.state.first { it.activeId != null && it.partial == "实时内容" }
                val active = capturing.sessions.single { it.id == capturing.activeId }
                val remote = store.newSession("同步录音").copy(phase = RecordingPhase.Interrupted)
                val removable = store.newSession("待移除录音").copy(phase = RecordingPhase.Interrupted)
                store.upsertSessionSnapshot(remote, null)
                store.upsertSessionSnapshot(removable, null)
                val audioStates = mapOf(
                    remote.id to RecordingAudioSyncState.TEXT_ONLY,
                    removable.id to RecordingAudioSyncState.TEXT_ONLY,
                )
                controller.updateAudioSyncStates(audioStates)
                controller.reloadFromDisk()
                val refreshed = controller.state.value
                assertEquals(capturing.activeId, refreshed.activeId)
                assertEquals(capturing.partial, refreshed.partial)
                assertEquals(capturing.durationMs, refreshed.durationMs)
                assertEquals(active, refreshed.sessions.single { it.id == active.id })
                assertEquals(remote, refreshed.sessions.single { it.id == remote.id })
                assertEquals(audioStates, refreshed.audioSyncStates)
                assertTrue(refreshed.sessions.any { it.id == removable.id })
                assertTrue(root.resolve("recordings/${active.id}/capture.json").isFile)

                val updated = remote.copy(title = "远端新标题")
                store.upsertSessionSnapshot(updated, null)
                store.removeSessionIfIdle(removable.id)
                controller.reloadFromDisk()
                assertEquals(updated, controller.state.value.sessions.single { it.id == remote.id })
                assertFalse(controller.state.value.sessions.any { it.id == removable.id })
                assertEquals(mapOf(remote.id to RecordingAudioSyncState.TEXT_ONLY), controller.state.value.audioSyncStates)
                assertTrue(changes.tryReceive().isFailure)

                controller.syncFromLibraryDocument(remote.id, "# 本地新标题\n\n## 整理稿\n\n新稿", "新文档版本")
                assertEquals(remote.id to false, changes.receive())
                assertEquals("本地新标题", store.readSession(remote.id)?.title)
                val deleted = controller.deleteBatch(listOf(remote.id)).await()
                assertEquals(setOf(remote.id), deleted.deleted)
                assertEquals(remote.id to true, changes.receive())
                controller.finish { idle.complete(Unit) }
                idle.await()
                assertEquals(active.id to false, changes.receive())
                assertEquals(RecordingPhase.Finished, store.readSession(active.id)?.phase)
                assertFalse(root.resolve("recordings/${active.id}/capture.json").exists())
            }
        } finally {
            job.cancelAndJoin()
        }
    }

    private fun createController(
        store: RecordingStore,
        scope: CoroutineScope,
        onChange: (String, Boolean) -> Unit,
    ): RecordingController = RecordingController(
        store = store,
        recommendedModel = mockk(),
        model = mockk(),
        asr = mockk {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            every { spec } returns RecordingAsrPackage.CURRENT
        },
        refine = mockk {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            every { spec } returns RecordingRefinePackage.CURRENT
            every { isInstalled() } returns false
        },
        speakerModels = mockk {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            every { installed() } returns null
        },
        hotwordStore = RecordingHotwordStore(root.resolve("hotwords.json")),
        voiceStore = RecordingVoiceStore(root.resolve("voiceprints.json")),
        io = scope,
        decoderFactory = RecordingDecoderFactory { error("不需要解码模型") },
        recordAudio = { repository, session, command, _, started, _, emit ->
            val bytes = 32_000L
            RandomAccessFile(repository.audio(session.id), "rw").use { wav ->
                wav.setLength(RecordingStore.WAV_HEADER_BYTES + bytes)
                RecordingStore.updateWavHeader(wav, bytes)
            }
            started()
            emit(CaptureFrame(bytes, "实时内容", null, null, quiet = false, checkpoint = true))
            while (command() == CaptureCommand.Continue) delay(1)
            command()
        },
        publishDocument = { session, _ ->
            RecordingDocument("doc-${session.id}", Sha256Utils.hash(recordingMarkdown(session).toByteArray()))
        },
        refinerFactory = RecordingRefinerFactory { _, _ -> error("不需要精修模型") },
        speakerEngine = mockk(),
        platform = RecordingControllerPlatform(
            defaultTitle = { "录音 $it" },
            enrollmentTitle = { "声纹录入" },
            assessHardware = {
                RecordingHardwareAdvisor.assess(DeviceHardwareMetrics(false, 0L, 0L, true, 1, 0, 0L, "测试设备"))
            },
        ),
        organizationEnabled = false,
        onLocalSessionChanged = onChange,
    )
}
