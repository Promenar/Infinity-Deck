package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.sync.realtime.cas.CasObjectState
import com.promenar.infinity.data.sync.realtime.cas.CasObjectTooLargeException
import com.promenar.infinity.data.sync.realtime.cas.RECORDING_AUDIO_RELATIVE_PATH
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.domain.RECORDING_SNAPSHOT_KEY
import com.promenar.infinity.data.sync.realtime.domain.RecordingDomainApplier
import com.promenar.infinity.data.sync.realtime.domain.RecordingSyncSnapshotPayload
import com.promenar.infinity.data.sync.realtime.domain.newRecordingSnapshotMutation
import com.promenar.infinity.recording.RecordingAudioSyncState
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.recordingCasOwnerId
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RecordingRealtimeSyncTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `录音领域校验拒绝非法标识、录制中状态及越界音频摘要`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val validId = UUID.randomUUID().toString()
            val finishedSession = RecordingSession(
                id = validId,
                createdAt = 1_000L,
                title = "会议纪要",
                phase = RecordingPhase.Finished,
                segments = listOf(RecordingSegment(0L, 2_000L, "确认下周发布计划")),
            )
            val recordingSession = finishedSession.copy(phase = RecordingPhase.Recording)
            val applier = RecordingDomainApplier()

            expectSyncFailure<IllegalArgumentException> {
                applier.validate(
                    f.mutation(
                        SyncDomain.RECORDING,
                        "not-a-uuid",
                        RECORDING_SNAPSHOT_KEY,
                        RecordingSyncSnapshotPayload(
                            transcriptJson = json.encodeToString(finishedSession),
                            envelopeJson = null,
                            audioSha256 = null,
                            audioByteSize = null,
                            updatedAtMs = 1_000L,
                        ).encode().toString().encodeToByteArray(),
                    ),
                )
            }
            expectSyncFailure<IllegalArgumentException> {
                applier.validate(
                    newRecordingSnapshotMutation(
                        f.device(),
                        validId,
                        RecordingSyncSnapshotPayload(
                            transcriptJson = json.encodeToString(recordingSession),
                            envelopeJson = null,
                            audioSha256 = null,
                            audioByteSize = null,
                            updatedAtMs = 1_000L,
                        ),
                    ),
                )
            }
            expectSyncFailure<IllegalArgumentException> {
                applier.validate(
                    newRecordingSnapshotMutation(
                        f.device(),
                        validId,
                        RecordingSyncSnapshotPayload(
                            transcriptJson = json.encodeToString(finishedSession),
                            envelopeJson = null,
                            audioSha256 = "not-hex",
                            audioByteSize = 128L,
                            updatedAtMs = 1_000L,
                        ),
                    ),
                )
            }
        }
    }

    @Test
    fun `录音音频小对象按所有者放宽上限且仅允许 audio_m4a`(): Unit = runBlocking {
        DomainFixture().use { sender ->
            DomainFixture().use { receiver ->
                sender.ready(receiver.device())
                receiver.ready(sender.device())
                val sessionId = UUID.randomUUID().toString()
                val ownerId = recordingCasOwnerId(sessionId)
                val senderDir = temp.newFolder("sender-rec").toPath().resolve(sessionId).also { Files.createDirectories(it) }
                val receiverDir = temp.newFolder("receiver-rec").toPath().resolve(sessionId).also { Files.createDirectories(it) }
                val workspaceDir = temp.newFolder("sender-ws").toPath()

                // 普通小对象上限故意压小到 64B，录音上限保持 1024B，验证按所有者区分限额。
                val sourceCas = SmallObjectStore(
                    database = sender.database,
                    casRoot = temp.newFolder("sender-cas").toPath(),
                    ownerRootResolver = { if (it == ownerId) senderDir else workspaceDir },
                    maxObjectBytes = 64L,
                    recordingMaxObjectBytes = 1024L,
                )
                var pullRecordingAudio = false
                var materializedSession: String? = null
                val targetCas = SmallObjectStore(
                    database = receiver.database,
                    casRoot = temp.newFolder("receiver-cas").toPath(),
                    ownerRootResolver = { if (it == ownerId) receiverDir else null },
                    maxObjectBytes = 64L,
                    recordingMaxObjectBytes = 1024L,
                    allowRecordingAudioPull = { pullRecordingAudio },
                    onRecordingMaterialized = { materializedSession = it },
                )

                val bigBytes = ByteArray(256) { (it % 127).toByte() }
                val wsFile = workspaceDir.resolve("doc.bin").also { Files.write(it, bigBytes) }
                expectSyncFailure<CasObjectTooLargeException> {
                    sourceCas.ingestLocalFile("workspace-1", "doc.bin", wsFile)
                }

                val otherRecFile = senderDir.resolve("audio.wav").also { Files.write(it, bigBytes) }
                expectSyncFailure<IllegalArgumentException> {
                    sourceCas.ingestLocalFile(ownerId, "audio.wav", otherRecFile)
                }

                val m4aFile = senderDir.resolve(RECORDING_AUDIO_RELATIVE_PATH).also { Files.write(it, bigBytes) }
                val manifest = sourceCas.ingestLocalFile(ownerId, RECORDING_AUDIO_RELATIVE_PATH, m4aFile, "audio/mp4")
                sender.store.commitLocal(LocalMutationBatch(SyncLane.DATA, SyncDomain.CAS_MANIFEST, listOf(manifest)))
                sender.transferTo(receiver, SyncLane.DATA)

                // TEXT_ONLY 模式下禁止自动拉取录音 M4A。
                assertThat(targetCas.listMissingObjects()).isEmpty()

                // 切换允许拉取后自动纳入缺失队列并成功落盘回调。
                pullRecordingAudio = true
                val missing = targetCas.listMissingObjects()
                assertThat(missing).hasSize(1)
                assertThat(missing.single().sha256).isEqualTo(sha256(bigBytes))
                targetCas.installIncomingObject(missing.single().sha256, bigBytes.size.toLong(), ByteArrayInputStream(bigBytes))

                assertThat(materializedSession).isEqualTo(sessionId)
                assertThat(Files.readAllBytes(receiverDir.resolve(RECORDING_AUDIO_RELATIVE_PATH))).isEqualTo(bigBytes)
                assertThat(targetCas.queryRefStatus(ownerId, RECORDING_AUDIO_RELATIVE_PATH)).isEqualTo(CasObjectState.INSTALLED)
            }
        }
    }

    @Test
    fun `远端录音快照投影、音频同步状态流转、墓碑删除与关闭模式均生效`(): Unit = runBlocking {
        DomainFixture().use { sender ->
            DomainFixture().use { receiver ->
                sender.ready(receiver.device())
                receiver.ready(sender.device())

                val receiverRoot = temp.newFolder("receiver-store")
                val receiverStore = RecordingStore(receiverRoot)
                val receiverCas = SmallObjectStore(
                    database = receiver.database,
                    casRoot = temp.newFolder("receiver-cas-2").toPath(),
                    ownerRootResolver = { owner ->
                        com.promenar.infinity.recording.parseRecordingCasSessionId(owner)?.let {
                            receiverStore.sessionDirectoryForSync(it)
                        }
                    },
                )
                val observedStates = mutableListOf<Map<String, RecordingAudioSyncState>>()
                val bridge = RecordingRemoteSyncBridge(
                    database = receiver.database,
                    store = receiverStore,
                    smallObjectStore = receiverCas,
                    onProjected = { states -> observedStates += states },
                )
                receiver.registry.attachRecordingRemoteSyncBridge(bridge)

                val sessionId = UUID.randomUUID().toString()
                val session = RecordingSession(
                    id = sessionId,
                    createdAt = 2_000L,
                    title = "跨端同步录音",
                    phase = RecordingPhase.Finished,
                    audioBytes = 32_000L,
                    segments = listOf(RecordingSegment(0L, 1_000L, "测试跨端录音同步")),
                    organized = "## 综述\n测试跨端录音同步。",
                    organizedThrough = 1,
                )
                val m4aBytes = "fake-m4a-content-for-sync".encodeToByteArray()
                val payload = RecordingSyncSnapshotPayload(
                    transcriptJson = json.encodeToString(session),
                    envelopeJson = """{"version":1,"samples":[0.1,0.5,0.2]}""",
                    audioSha256 = sha256(m4aBytes),
                    audioByteSize = m4aBytes.size.toLong(),
                    updatedAtMs = 3_000L,
                )
                // 关闭模式不投影远端快照。
                receiverStore.syncMode = RecordingSyncMode.OFF
                sender.store.commitLocal(
                    LocalMutationBatch(
                        SyncLane.DATA,
                        SyncDomain.RECORDING,
                        listOf(newRecordingSnapshotMutation(sender.device(), sessionId, payload)),
                    ),
                )
                sender.transferTo(receiver, SyncLane.DATA)
                assertThat(receiverStore.listSessions()).isEmpty()

                // 重新开启 TEXT_AND_M4A 后重放待投影记录，立即可见文本与波形且音频状态为 SYNCING。
                receiverStore.syncMode = RecordingSyncMode.TEXT_AND_M4A
                receiver.registry.projectAllPending()
                val loaded = receiverStore.listSessions()
                assertThat(loaded).hasSize(1)
                assertThat(loaded.single().title).isEqualTo("跨端同步录音")
                assertThat(receiverStore.envelopeFile(sessionId).isFile).isTrue()
                assertThat(observedStates.last()[sessionId]).isEqualTo(RecordingAudioSyncState.SYNCING)

                // 音频 M4A 到齐后状态转为 READY。
                Files.write(receiverStore.archiveAudio(sessionId).toPath(), m4aBytes)
                bridge.notifyAudioMaterialized()
                assertThat(observedStates.last()[sessionId]).isEqualTo(RecordingAudioSyncState.READY)

                // 远端墓碑删除空闲录音。
                sender.store.commitLocal(
                    LocalMutationBatch(
                        SyncLane.DATA,
                        SyncDomain.RECORDING,
                        listOf(
                            Mutation(
                                SyncLane.DATA,
                                SyncDomain.RECORDING,
                                sessionId,
                                RECORDING_SNAPSHOT_KEY,
                                LamportVersion(0, sender.device(), 0),
                                null,
                                4_000L,
                            ),
                        ),
                    ),
                )
                sender.transferTo(receiver, SyncLane.DATA)
                assertThat(receiverStore.listSessions()).isEmpty()
            }
        }
    }
}
