package com.promenar.infinity.data.sync.realtime.trust

import com.promenar.infinity.data.sync.protocol.syncSha256
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LinkPurpose
import com.promenar.infinity.data.sync.realtime.PairingChallenge
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PeerTrust
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.PeerTrustStore
import com.promenar.infinity.data.sync.realtime.SyncLink
import com.promenar.infinity.data.sync.realtime.TrustEvent
import com.promenar.infinity.data.sync.realtime.transport.PAIRING_WINDOW_MS
import com.promenar.infinity.data.sync.realtime.transport.closeQuietly
import com.promenar.infinity.data.sync.realtime.transport.compareUnsignedBytes
import com.promenar.infinity.data.sync.realtime.transport.hexLower
import com.promenar.infinity.data.sync.realtime.transport.socketIo
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private const val PAIR_VERSION = 1
private const val MAX_PAIR_FRAME_BYTES = 64 * 1024
private const val DIGEST_BYTES = 32
private const val PAIRING_PURPOSE_WIRE_CODE = 1
private const val PAIR_HELLO = 1
private const val PAIR_REVEAL = 2
private const val USER_CONFIRMED = 3
private const val PREPARED_PROOF = 4
private const val READY = 5
private const val RESUME = 6
private const val REJECT = 7
private const val NO_QR = 0
private const val CLAIM_QR = 1
private const val RESUME_QR_ADMISSION = 2
private val pairIdPattern = Regex("[A-Za-z0-9_-]{1,128}")

class PairingRejectedException(message: String) : IOException(message)

class PairingProtocol(
    private val store: PeerTrustStore,
    private val tokenRegistry: PairingQrTokenRegistry? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val random: SecureRandom = SecureRandom(),
) {
    private val limiter = PairingLimiter()

    suspend fun runInitiator(
        link: SyncLink,
        pairId: PairingId,
        displayName: String,
        platform: String,
        qrPayload: RealtimePairingQrPayload? = null,
        resume: Boolean = false,
        retryQrAdmission: Boolean = false,
        onSasReady: suspend (PairingChallenge) -> Boolean,
    ): PeerTrust = runPairing(link) { session ->
        validatePairId(pairId)
        if (retryQrAdmission && (resume || qrPayload == null)) {
            rejectPairing("二维码认领恢复与已持久化配对恢复须分别发起")
        }
        if (qrPayload != null && !MessageDigest.isEqual(qrPayload.spkiSha256, session.peerSpki)) {
            rejectPairing("二维码公钥指纹与当前链路不匹配")
        }
        if (resume) {
            val record = resumeRecord(session, pairId, locallyInitiated = true)
            val hash = record.transcriptHash ?: rejectPairing("配对恢复摘要缺失")
            session.withinWindow {
                session.wire.writeProof(RESUME, pairId, hash)
                session.wire.expectProof(RESUME, pairId, hash)
            }
        } else {
            val generation = requireFresh(session)
            val token = qrPayload?.copyToken()
            try {
                if (qrPayload != null) session.limitWindow(clockMillis() + qrPayload.ttlSeconds * 1_000L)
                session.withinWindow {
                    establishTranscript(session, pairId, generation, displayName, platform, token, retryQrAdmission)
                }
            } finally {
                token?.fill(0)
            }
        }
        finish(session, onSasReady)
    }

    suspend fun runResponder(
        link: SyncLink,
        displayName: String,
        platform: String,
        requireQrToken: Boolean = false,
        onSasReady: suspend (PairingChallenge) -> Boolean,
    ): PeerTrust = runPairing(link) { session ->
        val first = session.wire.read()
        first.use {
            when (first.type) {
                RESUME -> {
                    val (id, hash) = first.proof(hasHash = true)
                    val record = resumeRecord(session, id, claimedHash = hash)
                    if (hash == null || !MessageDigest.isEqual(hash, record.transcriptHash)) {
                        rejectPairing("配对恢复摘要不匹配")
                    }
                    session.withinWindow { session.wire.writeProof(RESUME, id, hash) }
                }
                PAIR_HELLO -> {
                    val generation = requireFresh(session)
                    first.hello().use { hello ->
                        if (hello.token != null) {
                            val expiry = if (hello.retryAdmission) {
                                tokenRegistry?.resumeAdmission(hello.token, hello.pairId, link.peerDeviceId)
                            } else {
                                tokenRegistry?.claimForPair(hello.token, hello.pairId, link.peerDeviceId)
                            }
                            session.limitWindow(expiry ?: rejectPairing("配对二维码令牌无效、已使用或已过期"))
                        } else if (requireQrToken) {
                            rejectPairing("此配对入口要求一次性二维码令牌")
                        }
                        first.close()
                        hello.token?.fill(0)
                        session.withinWindow {
                            establishTranscript(session, hello.pairId, generation, displayName, platform, receivedHello = hello)
                        }
                    }
                }
                else -> rejectPairing("配对首帧无效")
            }
        }
        finish(session, onSasReady)
    }

    private suspend fun runPairing(link: SyncLink, block: suspend (Session) -> PeerTrust): PeerTrust {
        val peerId = link.peerDeviceId
        if (!limiter.acquire(peerId, clockMillis())) {
            link.closeQuietly()
            rejectPairing("配对过于频繁或已有配对正在进行")
        }
        var session: Session? = null
        var succeeded = false
        try {
            val peerSpki = link.peerSpkiSha256
            if (link.purpose != LinkPurpose.PAIRING || link.tlsProtocol != "TLSv1.3" ||
                peerSpki.size != DIGEST_BYTES || DeviceId(peerSpki.hexLower()) != peerId
            ) rejectPairing("配对必须使用有效的双向 TLS 1.3 配对链路")
            val expiresAt = clockMillis() + PAIRING_WINDOW_MS
            val result = withTimeoutOrNull(PAIRING_WINDOW_MS) {
                val local = store.identity()
                if (local.deviceId == peerId || MessageDigest.isEqual(local.spkiSha256, peerSpki)) {
                    rejectPairing("不允许与本机身份配对")
                }
                val current = Session(link, local.spkiSha256, peerSpki, expiresAt)
                session = current
                block(current)
            } ?: rejectPairing("配对已超时")
            succeeded = true
            return result
        } catch (error: PairingRejectedException) {
            val current = session
            if (current != null) {
                withContext(NonCancellable) {
                    // 拒绝只清理仍属于本次尝试的记录，代次已变化时由新状态接管。
                    runCatching { clearCandidate(current) }
                    withTimeoutOrNull(250) { runCatching { current.wire.write(REJECT) {} } }
                }
            }
            throw error
        } finally {
            if (!succeeded) link.closeQuietly()
            limiter.release(peerId, clockMillis(), succeeded)
        }
    }

    private suspend fun requireFresh(session: Session): Long {
        val existing = store.find(session.link.peerDeviceId) ?: return 0L
        return when (existing.state) {
            PeerTrustState.DISCOVERED, PeerTrustState.REVOKED -> existing.trustGeneration
            PeerTrustState.SAS_PENDING, PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED -> {
                if ((existing.pairExpiresAtMs ?: Long.MIN_VALUE) <= clockMillis()) session.record = existing
                rejectPairing("已有待恢复的配对，或原配对已过期")
            }
            PeerTrustState.ACTIVE, PeerTrustState.PAUSED -> rejectPairing("对端已有本机信任记录")
        }
    }

    private suspend fun resumeRecord(
        session: Session,
        pairId: PairingId,
        locallyInitiated: Boolean = false,
        claimedHash: ByteArray? = null,
    ): PeerTrust {
        val existing = store.find(session.link.peerDeviceId)
        if (existing == null || locallyInitiated && existing.pairId != pairId) {
            // 本机可取消它主动恢复的候选。入站换证书时还须证明知道该候选的摘要。
            session.record = store.peers.first().singleOrNull { candidate ->
                candidate.pairId == pairId && candidate.state in pendingStates &&
                    (locallyInitiated || claimedHash != null && MessageDigest.isEqual(candidate.transcriptHash, claimedHash))
            }
            if (existing == null || session.record != null) rejectPairing("配对恢复身份与原候选不匹配")
        }
        checkNotNull(existing) { "配对恢复候选缺失" }
        if (existing.state !in replayableStates) rejectPairing("当前信任状态禁止恢复配对")
        // 已激活记录只允许清理同一配对的重放元数据。
        if (existing.state != PeerTrustState.ACTIVE || existing.pairId == pairId) session.record = existing
        val expiry = existing.pairExpiresAtMs
        if (existing.pairId != pairId || existing.transcriptHash?.size != DIGEST_BYTES ||
            expiry == null || expiry <= clockMillis() || !MessageDigest.isEqual(existing.spkiSha256, session.peerSpki)
        ) rejectPairing("配对恢复标识、指纹或期限不匹配")
        session.limitWindow(expiry)
        return existing
    }

    private suspend fun establishTranscript(
        session: Session,
        pairId: PairingId,
        expectedGeneration: Long,
        displayName: String,
        platform: String,
        token: ByteArray? = null,
        retryQrAdmission: Boolean = false,
        receivedHello: Hello? = null,
    ) {
        val nonce = ByteArray(DIGEST_BYTES).also(random::nextBytes)
        try {
            val commitment = syncSha256(nonce)
            session.wire.write(PAIR_HELLO) { output ->
                output.writeByte(PAIR_VERSION)
                output.writeText(pairId.value, 128)
                output.writeText(displayName, 256)
                output.writeText(platform, 64)
                output.write(commitment)
                output.writeByte(when {
                    token == null -> NO_QR
                    retryQrAdmission -> RESUME_QR_ADMISSION
                    else -> CLAIM_QR
                })
                token?.let(output::write)
            }
            token?.fill(0)
            val peerHello = receivedHello ?: session.wire.read().use { frame ->
                frame.expect(PAIR_HELLO)
                frame.hello()
            }
            peerHello.use {
                if (peerHello.pairId != pairId || receivedHello == null && peerHello.token != null) {
                    rejectPairing("对端配对承诺与当前会话不一致")
                }
                session.wire.write(PAIR_REVEAL) { output ->
                    output.writeText(pairId.value, 128)
                    output.write(nonce)
                }
                val peerNonce = session.wire.read().use { frame ->
                    frame.expect(PAIR_REVEAL)
                    frame.body {
                        if (readPairId() != pairId) rejectPairing("对端揭示帧的配对标识不匹配")
                        readExact(DIGEST_BYTES)
                    }
                }
                val hash = try {
                    if (!MessageDigest.isEqual(syncSha256(peerNonce), peerHello.commitment)) {
                        rejectPairing("对端随机数与先前承诺不匹配")
                    }
                    derivePairingTranscript(session.localSpki, session.peerSpki, nonce, peerNonce, pairId)
                } finally {
                    peerNonce.fill(0)
                }
                session.ensureWindow()
                val persisted = store.transition(
                    session.link.peerDeviceId, expectedGeneration,
                    TrustEvent.StartSas(pairId, session.peerSpki, hash, session.expiresAtMs, peerHello.displayName, peerHello.platform),
                )
                session.record = persisted
            }
        } finally {
            nonce.fill(0)
        }
    }

    private suspend fun finish(session: Session, onSasReady: suspend (PairingChallenge) -> Boolean): PeerTrust {
        val record = session.requireRecord()
        val pairId = record.pairId ?: rejectPairing("配对标识缺失")
        val hash = record.transcriptHash ?: rejectPairing("配对摘要缺失")
        return session.withinWindow {
            coroutineScope {
                val peerConfirmation = async { session.wire.expectProof(USER_CONFIRMED, pairId, hash) }
                if (record.state == PeerTrustState.SAS_PENDING) {
                    val displayName = record.displayName ?: rejectPairing("配对设备名缺失")
                    val platform = record.platform ?: rejectPairing("配对设备平台缺失")
                    val challenge = PairingChallenge(pairId, record.deviceId, displayName, platform, pairingCode(hash), session.expiresAtMs)
                    if (!onSasReady(challenge)) {
                        session.wire.write(REJECT) {}
                        rejectPairing("本机用户拒绝了配对")
                    }
                    session.ensureWindow()
                    session.transition(TrustEvent.ConfirmLocal(pairId, session.peerSpki, hash, session.expiresAtMs, displayName, platform))
                }
                session.checkCurrent()
                session.wire.writeProof(USER_CONFIRMED, pairId, hash)
                peerConfirmation.await()
                session.ensureWindow()
                if (session.record?.state == PeerTrustState.LOCAL_CONFIRMED) {
                    session.transition(TrustEvent.MarkPrepared(pairId, hash))
                }
                session.checkCurrent()
                session.wire.writeProof(PREPARED_PROOF, pairId, hash)
                session.wire.expectProof(PREPARED_PROOF, pairId, hash)
                session.ensureWindow()
                if (session.record?.state == PeerTrustState.PREPARED) session.transition(TrustEvent.Activate(pairId))
                session.checkCurrent()
                session.wire.writeProof(READY, pairId)
                session.wire.expectProof(READY, pairId)
                val active = session.checkCurrent()
                if (active.state != PeerTrustState.ACTIVE) rejectPairing("配对信任尚未激活")
                active
            }
        }
    }

    private suspend fun clearCandidate(session: Session) {
        val record = session.record ?: return
        val pairId = record.pairId ?: return
        store.transition(record.deviceId, record.trustGeneration, TrustEvent.ClearExpiredPending(pairId))
    }

    private inner class Session(
        val link: SyncLink,
        val localSpki: ByteArray,
        val peerSpki: ByteArray,
        var expiresAtMs: Long,
    ) {
        val wire = PairWire(link)
        var record: PeerTrust? = null

        fun limitWindow(expiry: Long) {
            expiresAtMs = minOf(expiresAtMs, expiry)
            ensureWindow()
        }

        fun ensureWindow() {
            if (clockMillis() >= expiresAtMs) rejectPairing("配对已超时")
        }

        suspend fun <T : Any> withinWindow(block: suspend () -> T): T {
            val remaining = expiresAtMs - clockMillis()
            if (remaining <= 0) rejectPairing("配对已超时")
            return withTimeoutOrNull(remaining) { block() } ?: rejectPairing("配对已超时")
        }

        suspend fun checkCurrent(): PeerTrust {
            ensureWindow()
            val saved = requireRecord()
            val current = store.find(saved.deviceId) ?: rejectPairing("配对信任记录已失效")
            if (current.trustGeneration != saved.trustGeneration || current.state != saved.state ||
                current.pairId != saved.pairId || !MessageDigest.isEqual(current.spkiSha256, peerSpki) ||
                !MessageDigest.isEqual(current.transcriptHash, saved.transcriptHash)
            ) rejectPairing("配对信任代次或摘要已变化")
            return current
        }

        suspend fun transition(event: TrustEvent) {
            val previous = requireRecord()
            record = store.transition(previous.deviceId, previous.trustGeneration, event)
        }

        fun requireRecord(): PeerTrust = record ?: rejectPairing("配对候选记录缺失")
    }

    private companion object {
        val pendingStates = setOf(PeerTrustState.SAS_PENDING, PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED)
        val replayableStates = pendingStates + PeerTrustState.ACTIVE
    }
}

fun derivePairingTranscript(
    localSpki: ByteArray,
    peerSpki: ByteArray,
    localNonce: ByteArray,
    peerNonce: ByteArray,
    pairId: PairingId,
): ByteArray {
    require(listOf(localSpki, peerSpki, localNonce, peerNonce).all { it.size == DIGEST_BYTES }) {
        "配对指纹与随机数必须为 32 字节"
    }
    validatePairId(pairId)
    val localFirst = compareUnsignedBytes(localSpki, peerSpki) < 0
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update("infinity-realtime-pair-v1".encodeToByteArray())
    digest.update(PAIR_VERSION.toByte())
    digest.update(PAIRING_PURPOSE_WIRE_CODE.toByte())
    if (localFirst) {
        listOf(localSpki, peerSpki, localNonce, peerNonce).forEach(digest::update)
    } else {
        listOf(peerSpki, localSpki, peerNonce, localNonce).forEach(digest::update)
    }
    // 配对标识是最后一个 ASCII 字段，帧内校验长度，摘要内无需分隔符。
    return digest.digest(pairId.value.encodeToByteArray())
}

fun pairingCode(hash: ByteArray): String {
    require(hash.size == DIGEST_BYTES) { "配对摘要长度无效" }
    var number = 0L
    for (index in 0..3) number = (number shl 8) or (hash[index].toLong() and 0xff)
    val code = String.format(Locale.ROOT, "%06d", number % 1_000_000)
    return code.substring(0, 3) + " " + code.substring(3)
}

private class PairingLimiter {
    private val active = mutableSetOf<DeviceId>()
    private val failures = linkedMapOf<DeviceId, Failure>()

    private data class Failure(val count: Int, val retryAtMs: Long, val forgetAtMs: Long)

    @Synchronized
    fun acquire(peerId: DeviceId, now: Long): Boolean {
        failures.entries.removeAll { it.value.forgetAtMs <= now }
        if (active.size >= 8 || active.contains(peerId) || (failures[peerId]?.retryAtMs ?: Long.MIN_VALUE) > now) {
            return false
        }
        // 失败记录满时拒绝新身份，避免通过轮换证书驱逐仍在冷却中的记录。
        if (peerId !in failures && failures.size + active.count { it !in failures } >= 256) return false
        return active.add(peerId)
    }

    @Synchronized
    fun release(peerId: DeviceId, now: Long, success: Boolean) {
        active.remove(peerId)
        if (success) {
            failures.remove(peerId)
        } else {
            val count = ((failures[peerId]?.count ?: 0) + 1).coerceAtMost(7)
            val delay = (1_000L shl (count - 1)).coerceAtMost(60_000)
            failures[peerId] = Failure(count, now + delay, now + 120_000)
        }
    }
}

private class PairWire(private val link: SyncLink) {
    private val input = DataInputStream(link.inputStream)
    private val output = DataOutputStream(link.outputStream)

    suspend fun write(type: Int, body: (DataOutputStream) -> Unit) = socketIo({ link.closeQuietly() }) {
        WipingBuffer().use { buffer ->
            val fields = DataOutputStream(buffer)
            fields.writeByte(type)
            body(fields)
            if (buffer.size() > MAX_PAIR_FRAME_BYTES) rejectPairing("配对帧超过长度上限")
            output.writeInt(buffer.size())
            buffer.writeTo(output)
            output.flush()
        }
    }

    suspend fun read(): PairFrame {
        var bytes: ByteArray? = null
        try {
            return socketIo({ link.closeQuietly() }) {
                val length = input.readInt()
                if (length !in 1..MAX_PAIR_FRAME_BYTES) rejectPairing("收到超长或空的配对帧")
                val payload = ByteArray(length)
                bytes = payload
                input.readFully(payload)
                PairFrame(payload)
            }
        } catch (error: Throwable) {
            bytes?.fill(0)
            throw error
        }
    }

    suspend fun writeProof(type: Int, id: PairingId, hash: ByteArray? = null) = write(type) { fields ->
        fields.writeText(id.value, 128)
        hash?.let(fields::write)
    }

    suspend fun expectProof(type: Int, id: PairingId, hash: ByteArray? = null) {
        read().use { frame ->
            frame.expect(type)
            val (actualId, actualHash) = frame.proof(hash != null)
            if (actualId != id || hash != null && !MessageDigest.isEqual(hash, actualHash)) {
                rejectPairing("配对确认帧的标识或摘要不匹配")
            }
        }
    }

    private class WipingBuffer : ByteArrayOutputStream(1024) {
        override fun close() {
            buf.fill(0)
            reset()
        }
    }
}

private class PairFrame(private val bytes: ByteArray) : AutoCloseable {
    val type = bytes[0].toInt() and 0xff

    fun expect(expected: Int) {
        if (type == REJECT) rejectPairing("对端拒绝了配对")
        if (type != expected) rejectPairing("配对帧顺序无效")
    }

    fun hello(): Hello = body {
        if (readUnsignedByte() != PAIR_VERSION) rejectPairing("对端配对协议版本不受支持")
        val id = readPairId()
        val name = readText(256)
        val platform = readText(64)
        val commitment = readExact(DIGEST_BYTES)
        val mode = readUnsignedByte()
        val tokenSize = when (mode) {
            NO_QR -> 0
            CLAIM_QR, RESUME_QR_ADMISSION -> PAIRING_TOKEN_BYTES
            else -> rejectPairing("配对令牌模式无效")
        }
        if (tokenSize != available()) {
            rejectPairing("配对令牌字段长度无效")
        }
        Hello(id, name, platform, commitment, if (tokenSize == 0) null else readExact(tokenSize),
            retryAdmission = mode == RESUME_QR_ADMISSION)
    }

    fun proof(hasHash: Boolean): Pair<PairingId, ByteArray?> = body {
        readPairId() to if (hasHash) readExact(DIGEST_BYTES) else null
    }

    fun <T> body(parse: DataInputStream.() -> T): T {
        val input = DataInputStream(ByteArrayInputStream(bytes, 1, bytes.size - 1))
        val result = try {
            input.parse()
        } catch (_: java.io.EOFException) {
            rejectPairing("配对帧字段被截断")
        }
        if (input.available() != 0) {
            (result as? AutoCloseable)?.close()
            rejectPairing("配对帧含多余字段")
        }
        return result
    }

    override fun close() = bytes.fill(0)
}

private class Hello(
    val pairId: PairingId,
    val displayName: String,
    val platform: String,
    val commitment: ByteArray,
    val token: ByteArray?,
    val retryAdmission: Boolean,
) : AutoCloseable {
    override fun close() {
        token?.fill(0)
    }
}

private fun DataInputStream.readExact(size: Int): ByteArray {
    if (available() < size) rejectPairing("配对帧字段长度无效")
    return ByteArray(size).also { readFully(it) }
}

private fun DataInputStream.readText(limit: Int): String {
    val size = readUnsignedShort()
    if (size !in 1..limit) rejectPairing("配对文本字段长度无效")
    val raw = readExact(size)
    val text = try {
        raw.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        rejectPairing("配对文本编码无效")
    }
    if (text.isBlank() || text.any { it.isISOControl() }) rejectPairing("配对文本字段无效")
    return text
}

private fun DataInputStream.readPairId() = PairingId(readText(128)).also(::validatePairId)

private fun DataOutputStream.writeText(text: String, limit: Int) {
    val bytes = text.encodeToByteArray()
    if (bytes.size !in 1..limit || text.isBlank() || text.any { it.isISOControl() }) {
        rejectPairing("配对文本字段无效")
    }
    writeShort(bytes.size)
    write(bytes)
}

private fun validatePairId(id: PairingId) {
    if (!pairIdPattern.matches(id.value)) rejectPairing("配对标识格式无效")
}

private fun rejectPairing(message: String): Nothing = throw PairingRejectedException(message)
