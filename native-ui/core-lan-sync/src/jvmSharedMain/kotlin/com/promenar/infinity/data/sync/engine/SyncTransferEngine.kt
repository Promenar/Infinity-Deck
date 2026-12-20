package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.ChunkAck
import com.promenar.infinity.data.sync.protocol.PairRequest
import com.promenar.infinity.data.sync.protocol.RestoreStaged
import com.promenar.infinity.data.sync.protocol.ResumeAck
import com.promenar.infinity.data.sync.protocol.ResumeRequest
import com.promenar.infinity.data.sync.protocol.SyncEphemeralTls
import com.promenar.infinity.data.sync.protocol.SyncFrame
import com.promenar.infinity.data.sync.protocol.SyncOffer
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import com.promenar.infinity.data.sync.protocol.SyncWireProtocol
import com.promenar.infinity.data.sync.protocol.syncRandomBytes
import com.promenar.infinity.data.sync.transport.SyncNetworkDialer
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

class SyncTransferEngine(private val now: () -> Long) {
    suspend fun send(
        qr: SyncQrPayload,
        listener: SyncPeerListener,
        issuedUntil: Long,
        offer: SyncOffer,
        file: Path,
        key: ByteArray,
        paired: (String) -> Unit,
        progress: (SyncProgress) -> Unit,
    ) {
        var code: String? = null
        val serverNonce = syncRandomBytes(32)
        val resumeToken = syncRandomBytes(32)
        val initial = try {
            listener.accept(issuedUntil) { wire ->
                if (wire.next() != SyncFrame.PAIR) return@accept reject(wire, SyncError.AUTHENTICATION)
                val request = wire.read<PairRequest>(SyncFrame.PAIR)
                val proof = wire.receive(SyncFrame.PAIR_PROOF, 48)
                val token = proof.copyOfRange(0, 16)
                val nonce = proof.copyOfRange(16, 48)
                try {
                    if (request.sessionId != qr.sessionId || !MessageDigest.isEqual(token, qr.pairingToken)) {
                        return@accept reject(wire, SyncError.AUTHENTICATION)
                    }
                    if (now() >= issuedUntil) return@accept reject(wire, SyncError.EXPIRED)
                    code = SyncEphemeralTls.securityCode(qr.fingerprint, token, nonce, serverNonce, qr.sessionId)
                    qr.pairingToken.fill(0)
                    true
                } finally {
                    proof.fill(0); token.fill(0); nonce.fill(0)
                }
            }
        } catch (error: Throwable) {
            resumeToken.fill(0)
            serverNonce.fill(0)
            throw error
        }

        var confirmed = 0L
        var nextPossible = 0L
        var connection = initial
        var confirmedByReceiver = false
        var transferDeadline = Long.MAX_VALUE
        val confirmDeadline = now() + CONFIRM_MS
        val meter = SyncProgressMeter(offer.totalBytes, now)
        try {
            // 从此只接收本会话的独立续传凭证。
            paired(checkNotNull(code))
            initial.wire.send(SyncFrame.PAIR_NONCE, serverNonce)
            initial.wire.write(SyncFrame.OFFER, offer)
            initial.wire.send(SyncFrame.RESUME_TOKEN, resumeToken)
            serverNonce.fill(0)
            while (true) {
                currentCoroutineContext().ensureActive()
                try {
                    connection.use { peer ->
                        val wire = peer.wire
                        wire.readUntil(if (confirmedByReceiver) minOf(now() + CHUNK_MS, transferDeadline) else confirmDeadline)
                        wire.receive(SyncFrame.CONFIRM, 0)
                        if (!confirmedByReceiver) {
                            confirmedByReceiver = true
                            transferDeadline = now() + TRANSFER_MS
                        }
                        wire.send(SyncFrame.PASSWORD, key)
                        progress(meter.at(confirmed))
                        syncFileOperation { RandomAccessFile(file.toFile(), "r") }.use { source ->
                            val buffer = ByteArray(SyncDefaults.CHUNK_BYTES)
                            try {
                                syncFileOperation { source.seek(confirmed) }
                                while (confirmed < offer.totalBytes) {
                                    currentCoroutineContext().ensureActive()
                                    val count = chunkLength(confirmed, offer.totalBytes)
                                    val index = (confirmed / SyncDefaults.CHUNK_BYTES).toInt()
                                    syncFileOperation { source.readFully(buffer, 0, count) }
                                    nextPossible = confirmed + count
                                    wire.readUntil(minOf(now() + CHUNK_MS, transferDeadline))
                                    wire.sendChunk(index, confirmed, buffer, count)
                                    val ack = wire.read<ChunkAck>(SyncFrame.CHUNK_ACK)
                                    if (ack.chunkIndex != index || ack.confirmedBytes != nextPossible) {
                                        throw SyncException(SyncError.INTEGRITY)
                                    }
                                    confirmed = ack.confirmedBytes
                                    progress(meter.at(confirmed))
                                }
                            } finally { buffer.fill(0) }
                        }
                        wire.readUntil(minOf(now() + VERIFY_MS, transferDeadline))
                        if (wire.next() == SyncFrame.VERIFYING) {
                            wire.receive(SyncFrame.VERIFYING, 0)
                            progress(meter.at(confirmed, SyncTransferPhase.VERIFYING))
                        }
                        val staged = wire.read<RestoreStaged>(SyncFrame.RESTORE_STAGED)
                        if (staged.manifestDigest != offer.manifestDigest) throw SyncException(SyncError.INTEGRITY)
                        runCatching { wire.send(SyncFrame.COMPLETE) }
                    }
                    return
                } catch (error: SyncException) {
                    throw error
                } catch (_: IOException) {
                    currentCoroutineContext().ensureActive()
                    val timeout = if (confirmedByReceiver) transferDeadline else confirmDeadline
                    if (now() >= timeout) throw SyncException(if (nextPossible == offer.totalBytes) SyncError.RESULT_UNCONFIRMED else SyncError.TIMEOUT)
                    progress(meter.at(confirmed, SyncTransferPhase.RECONNECTING))
                }
                val until = minOf(if (confirmedByReceiver) transferDeadline else confirmDeadline, now() + SyncDefaults.RESUME_WINDOW_MILLIS)
                try {
                    connection = listener.accept(until) { wire ->
                        if (wire.next() != SyncFrame.RESUME) return@accept reject(wire, SyncError.BUSY)
                        val request = wire.read<ResumeRequest>(SyncFrame.RESUME)
                        val proof = wire.receive(SyncFrame.RESUME_PROOF, 32)
                        val authenticated = try {
                            MessageDigest.isEqual(resumeToken, proof) && request.sessionId == qr.sessionId &&
                                request.manifestDigest == offer.manifestDigest
                        } finally { proof.fill(0) }
                        if (!authenticated) return@accept reject(wire, SyncError.AUTHENTICATION)
                        if (now() >= until) return@accept reject(wire, SyncError.EXPIRED)
                        if (!isChunkBoundary(request.confirmedBytes, offer.totalBytes) ||
                            request.confirmedBytes !in confirmed..maxOf(nextPossible, confirmed)
                        ) return@accept reject(wire, SyncError.INVALID_FRAME)
                        wire.write(SyncFrame.RESUME_ACK, ResumeAck(request.confirmedBytes))
                        confirmed = request.confirmedBytes
                        true
                    }
                } catch (error: SyncException) {
                    if (nextPossible == offer.totalBytes && error.error == SyncError.EXPIRED) {
                        throw SyncException(SyncError.RESULT_UNCONFIRMED)
                    }
                    throw error
                }
            }
        } finally {
            connection.close()
            serverNonce.fill(0)
            resumeToken.fill(0)
        }
    }

    suspend fun receive(
        qr: SyncQrPayload,
        dialer: SyncNetworkDialer,
        resources: SyncResources,
        connectUntil: Long,
        directory: Path,
        confirm: suspend (SyncOffer, String, Long) -> Unit,
        progress: (SyncProgress) -> Unit,
        stage: suspend (Path, CharArray, SyncOffer) -> Unit,
    ) {
        var connection = connectSyncPeer(qr, dialer, resources, connectUntil, now)
        var resumeToken: ByteArray? = null
        var transferStarted = false
        var staged = false
        var stageStarted = false
        try {
            val wire = connection.wire
            wire.readUntil(connectUntil)
            val nonce = syncRandomBytes(32)
            val proof = ByteArray(48)
            val code = try {
                qr.pairingToken.copyInto(proof)
                nonce.copyInto(proof, 16)
                wire.write(SyncFrame.PAIR, PairRequest(qr.sessionId))
                wire.send(SyncFrame.PAIR_PROOF, proof)
                val serverNonce = wire.receive(SyncFrame.PAIR_NONCE, 32)
                try { SyncEphemeralTls.securityCode(qr.fingerprint, qr.pairingToken, nonce, serverNonce, qr.sessionId) }
                finally { serverNonce.fill(0) }
            } finally {
                nonce.fill(0); proof.fill(0); qr.pairingToken.fill(0)
            }
            val received = wire.read<SyncOffer>(SyncFrame.OFFER).also(SyncOffer::validate)
            val token = wire.receive(SyncFrame.RESUME_TOKEN, 32)
            resumeToken = token
            watchPeer(wire) { confirm(received, code, now() + CONFIRM_MS) }
            val checkpoint = SyncTransferFiles(directory, received.totalBytes)
            val transferMeter = SyncProgressMeter(received.totalBytes, now)
            transferStarted = true
            val transferDeadline = now() + TRANSFER_MS
            var resume = false
            var resumeDeadline = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val offset = if (staged) received.totalBytes else syncFileOperation { checkpoint.confirmed() }
                try {
                    if (resume) {
                        connection = connectSyncPeer(qr, dialer, resources, resumeDeadline, now)
                    }
                    connection.use { peer ->
                        val link = peer.wire
                        val attemptDeadline = if (resume) minOf(transferDeadline, resumeDeadline) else transferDeadline
                        link.readUntil(minOf(now() + CHUNK_MS, attemptDeadline))
                        if (resume) {
                            link.write(SyncFrame.RESUME, ResumeRequest(qr.sessionId, received.manifestDigest, offset))
                            link.send(SyncFrame.RESUME_PROOF, token)
                            if (link.read<ResumeAck>(SyncFrame.RESUME_ACK).confirmedBytes != offset) {
                                throw SyncException(SyncError.INTEGRITY)
                            }
                        }
                        link.send(SyncFrame.CONFIRM)
                        val raw = link.receive(SyncFrame.PASSWORD, 32)
                        val password = try { encodeSyncTransferPassword(raw) } finally { raw.fill(0) }
                        try {
                            if (!staged) resumeDeadline = 0L
                            if (!staged) {
                                receiveChunks(link, checkpoint, received.totalBytes, offset, transferDeadline, transferMeter, progress)
                                link.send(SyncFrame.VERIFYING)
                                watchPeer(link) {
                                    progress(transferMeter.at(received.totalBytes, SyncTransferPhase.VERIFYING))
                                    val context = currentCoroutineContext()
                                    if (syncFileOperation { SyncTransferFiles.digest(checkpoint.file, received.totalBytes, context) } != received.packageDigest) {
                                        throw SyncException(SyncError.INTEGRITY)
                                    }
                                    progress(transferMeter.at(received.totalBytes, SyncTransferPhase.STAGING))
                                    stageStarted = true
                                    stage(checkpoint.file, password, received)
                                    staged = true
                                }
                            }
                            link.readUntil(now() + RECEIPT_MS)
                            link.write(SyncFrame.RESTORE_STAGED, RestoreStaged(received.manifestDigest))
                            link.receive(SyncFrame.COMPLETE, 0)
                        } catch (error: SyncException) {
                            link.fail(error.error)
                            throw error
                        } finally { password.fill('\u0000') }
                    }
                    return
                } catch (error: SyncException) {
                    if (staged) return
                    throw error
                } catch (_: IOException) {
                    currentCoroutineContext().ensureActive()
                    if (stageStarted && !staged) throw SyncException(SyncError.NETWORK)
                    if (resumeDeadline == 0L) {
                        val interval = if (staged) RECEIPT_MS else SyncDefaults.RESUME_WINDOW_MILLIS
                        resumeDeadline = minOf(transferDeadline, now() + interval)
                    }
                    if (now() >= resumeDeadline) {
                        if (staged) return
                        throw SyncException(SyncError.NETWORK)
                    }
                    if (!staged) progress(transferMeter.at(syncFileOperation { checkpoint.confirmed() }, SyncTransferPhase.RECONNECTING))
                    resume = true
                    delay(200)
                }
            }
        } catch (error: SyncException) {
            if (!transferStarted) connection.wire.fail(error.error)
            throw error
        } finally {
            resumeToken?.fill(0)
            connection.close()
        }
    }

    private suspend fun receiveChunks(
        wire: SyncWireProtocol,
        files: SyncTransferFiles,
        total: Long,
        offset: Long,
        deadline: Long,
        meter: SyncProgressMeter,
        progress: (SyncProgress) -> Unit,
    ) {
        var confirmed = offset
        progress(meter.at(confirmed))
        while (confirmed < total) {
            currentCoroutineContext().ensureActive()
            wire.readUntil(minOf(now() + CHUNK_MS, deadline))
            wire.receiveChunk().use { chunk ->
                confirmed = syncFileOperation { files.accept(chunk, confirmed) }
                wire.write(SyncFrame.CHUNK_ACK, ChunkAck(chunk.index, confirmed))
                progress(meter.at(confirmed))
            }
        }
    }

    private suspend fun watchPeer(wire: SyncWireProtocol, action: suspend () -> Unit) = coroutineScope {
        val watching = AtomicBoolean(true)
        val monitor = launch(Dispatchers.IO) { wire.watchSilence(watching::get) }
        try {
            action()
        } finally {
            watching.set(false)
            monitor.join()
        }
    }

    private fun reject(wire: SyncWireProtocol, error: SyncError): Boolean {
        wire.fail(error)
        return false
    }

    private companion object {
        const val CONFIRM_MS = 300_000L
        const val TRANSFER_MS = 30L * 60 * 1000
        const val CHUNK_MS = 25_000L
        const val RECEIPT_MS = 4_000L
        const val VERIFY_MS = 4L * 60 * 1000
    }
}

private fun encodeSyncTransferPassword(key: ByteArray): CharArray = CharArray(key.size * 2) { index ->
    val value = key[index / 2].toInt() and 255
    "0123456789abcdef"[if (index % 2 == 0) value ushr 4 else value and 15]
}

private class SyncProgressMeter(private val total: Long, private val now: () -> Long) {
    private val start = now()

    fun at(confirmed: Long, phase: SyncTransferPhase = SyncTransferPhase.TRANSFERRING): SyncProgress {
        val rate = confirmed * 1_000 / (now() - start).coerceAtLeast(1)
        return SyncProgress(
            confirmed, total, rate, if (rate == 0L) null else (total - confirmed + rate - 1) / rate,
            ((confirmed + SyncDefaults.CHUNK_BYTES - 1) / SyncDefaults.CHUNK_BYTES).toInt(),
            ((total + SyncDefaults.CHUNK_BYTES - 1) / SyncDefaults.CHUNK_BYTES).toInt(), phase,
        )
    }
}
