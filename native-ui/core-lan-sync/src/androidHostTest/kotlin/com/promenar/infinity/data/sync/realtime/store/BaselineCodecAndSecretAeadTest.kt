package com.promenar.infinity.data.sync.realtime.store

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.MemoryRealtimeSecrets
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import com.promenar.infinity.data.sync.realtime.expectSyncFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class BaselineCodecAndSecretAeadTest {
    private val writer = DeviceId("a".repeat(64))

    @Test
    fun `BaselineCodec 往返恢复全部分段且在摘要或头部被篡改时拒绝`(): Unit = runBlocking {
        val record = Mutation(
            lane = SyncLane.DATA,
            domain = SyncDomain.RECORDING,
            entityId = "018f7e44-1234-7000-8000-000000000001",
            recordKey = "__snapshot__",
            version = LamportVersion(7, writer, 3),
            payload = """{"title":"双端录音同步"}""".encodeToByteArray(),
        )
        val tombstone = Mutation(
            lane = SyncLane.DATA,
            domain = SyncDomain.RECORDING,
            entityId = "018f7e44-1234-7000-8000-000000000002",
            recordKey = "__snapshot__",
            version = LamportVersion(8, writer, 4),
            payload = null,
            deletedAtMs = 1_750_000_000_000L,
        )
        val pending = Mutation(
            lane = SyncLane.DATA,
            domain = SyncDomain.MESSAGE,
            entityId = "session-1",
            recordKey = "msg-1",
            version = LamportVersion(9, writer, 5),
            payload = """{"text":"待依赖"}""".encodeToByteArray(),
            dependencyKey = RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, "session-1", "__meta__"),
        )
        val casRef = SyncCasRefEntity(
            domain = SyncDomain.CAS_MANIFEST.code,
            ownerId = "recording:018f7e44-1234-7000-8000-000000000001",
            relativePath = "audio.m4a",
            sha256 = "b".repeat(64),
            byteSize = 4096L,
        )

        val buffer = ByteArrayOutputStream()
        val header = BaselineCodec.Header(SyncLane.DATA, "epoch-v1", 12L)
        val sizes = mapOf(
            BaselineCodec.Section.RECORDS to 1,
            BaselineCodec.Section.TOMBSTONES to 1,
            BaselineCodec.Section.PENDING to 1,
            BaselineCodec.Section.CAS_REFS to 1,
        )
        val digest = BaselineCodec.write(buffer, header, sizes) { section, wire ->
            when (section) {
                BaselineCodec.Section.RECORDS -> BaselineCodec.writeMutation(wire, section, record)
                BaselineCodec.Section.TOMBSTONES -> BaselineCodec.writeMutation(wire, section, tombstone)
                BaselineCodec.Section.PENDING -> BaselineCodec.writeMutation(wire, section, pending)
                BaselineCodec.Section.CAS_REFS -> BaselineCodec.writeCasRef(wire, casRef)
            }
        }
        val encoded = buffer.toByteArray()

        val decodedMutations = mutableListOf<Mutation>()
        val decodedCasRefs = mutableListOf<SyncCasRefEntity>()
        BaselineCodec.read(
            baseline = VerifiedBaseline("epoch-v1", SyncLane.DATA, 12L, digest, ByteArrayInputStream(encoded)),
            onMutation = { decodedMutations += it },
            onCasRef = { decodedCasRefs += it },
        )
        assertThat(decodedMutations).hasSize(3)
        assertThat(decodedMutations[0].payload!!.decodeToString()).isEqualTo("""{"title":"双端录音同步"}""")
        assertThat(decodedMutations[1].deletedAtMs).isEqualTo(1_750_000_000_000L)
        assertThat(decodedMutations[2].dependencyKey).isEqualTo(pending.dependencyKey)
        assertThat(decodedCasRefs).containsExactly(casRef)

        val tampered = encoded.copyOf().apply { this[this.lastIndex - 5] = (this[this.lastIndex - 5].toInt() xor 1).toByte() }
        expectSyncFailure<IOException> {
            BaselineCodec.read(
                baseline = VerifiedBaseline("epoch-v1", SyncLane.DATA, 12L, digest, ByteArrayInputStream(tampered)),
                onMutation = {},
                onCasRef = {},
            )
        }
        expectSyncFailure<IOException> {
            BaselineCodec.read(
                baseline = VerifiedBaseline("wrong-epoch", SyncLane.DATA, 12L, digest, ByteArrayInputStream(encoded)),
                onMutation = {},
                onCasRef = {},
            )
        }
    }

    @Test
    fun `SecretPayloadAead 严格绑定变更元数据且在 AAD 不匹配或无密钥时拒绝解密`() {
        val secrets = MemoryRealtimeSecrets()
        val aead = SecretPayloadAead(secrets)
        val mutation = Mutation(
            lane = SyncLane.SECRET,
            domain = SyncDomain.CREDENTIALS,
            entityId = "provider:openai",
            recordKey = "api_key",
            version = LamportVersion(3, writer, 1),
            payload = null,
        )
        val plaintext = "sk-test-secret-value".encodeToByteArray()
        val encrypted = aead.encrypt(mutation, plaintext)
        assertThat(aead.decrypt(mutation, encrypted).decodeToString()).isEqualTo("sk-test-secret-value")

        // 任何元数据（实体、记录键、Lamport 版本）变化都会因 GCM AAD 失败被拒。
        assertThrows(GeneralSecurityException::class.java) {
            aead.decrypt(mutation.copy(recordKey = "other_key"), encrypted)
        }
        assertThrows(GeneralSecurityException::class.java) {
            aead.decrypt(mutation.copy(version = LamportVersion(4, writer, 1)), encrypted)
        }
        // 新空存储缺少包装密钥时拒绝解密。
        assertThrows(GeneralSecurityException::class.java) {
            SecretPayloadAead(MemoryRealtimeSecrets()).decrypt(mutation, encrypted)
        }
    }
}
