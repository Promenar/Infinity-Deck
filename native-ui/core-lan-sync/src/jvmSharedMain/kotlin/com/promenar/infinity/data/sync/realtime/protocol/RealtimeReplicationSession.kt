package com.promenar.infinity.data.sync.realtime.protocol

import com.promenar.infinity.data.sync.realtime.DurableAck
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncLink
import com.promenar.infinity.data.sync.realtime.SyncOpLogStore
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.store.BaselineCodec
import com.promenar.infinity.data.sync.realtime.store.BaselineRequiredException
import com.promenar.infinity.data.sync.realtime.store.DeltaGapException
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDatabase
import com.promenar.infinity.data.sync.realtime.store.checkSyncWire
import com.promenar.infinity.data.sync.realtime.transport.closeQuietly
import com.promenar.infinity.data.sync.realtime.transport.hexLower
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class RealtimeReplicationSession(
    val link: SyncLink,
    val outbound: Boolean,
    val nonceOrder: ByteArray,
    private val wire: RealtimeWireProtocol,
    initialFence: PeerFence,
    private val local: WireFrame.Hello,
    private val remote: WireFrame.Hello,
    private val database: RealtimeSyncDatabase,
    private val store: SyncOpLogStore,
    private val objects: SmallObjectStore,
    private val incomingDirectory: Path,
    private val gate: Mutex,
    private val isCurrent: (PeerFence) -> Boolean,
    private val onReceipt: (String, DurableAck) -> Unit,
    private val onSyncing: (Boolean) -> Unit,
    private val onRevoked: suspend () -> Unit,
    private val onPingReceived: () -> Unit = {},
    private val onRemoteApplied: (Set<SyncDomain>) -> Unit = {},
) {
    private data class Policies(val local: WirePolicy, val remote: WirePolicy) {
        fun route(outgoing: Boolean): WireLane? {
            if (!local.enabled || !remote.enabled) return null
            return if (outgoing) WireLane(SyncLane.SECRET, local.epoch, remote.epoch)
            else WireLane(SyncLane.SECRET, remote.epoch, local.epoch)
        }
    }

    private data class IncomingBaseline(val begin: WireFrame.BaselineBegin, val file: RealtimeIncomingTransfer)
    private data class Sent(val epoch: String, val seq: Long)
    private data class Control(val frame: WireFrame, val probe: Probe? = null)
    private class Probe {
        val written = CompletableDeferred<Boolean>()
        val pong = CompletableDeferred<Boolean>()
        var writing = false
    }
    private class Progress(initial: WireLane, epoch: String?, seq: Long) {
        var route = initial
        var epoch = epoch
        var seq = seq
        var request = 0L
        var waiting: Sent? = null
    }

    @Volatile var fence = initialFence
        private set
    @Volatile private var policies = Policies(local.policy, remote.policy)
    @Volatile private var announced = local.policy
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val casRequests = Channel<WireFrame.CasGet>(8)
    private val controls = Channel<Control>(32)
    private val pongWaiters = mutableSetOf<Probe>()
    private var probesClosed = false
    @Volatile private var lastPingReceivedNanos = 0L
    private val outboundFramesCount = AtomicLong()
    private val inboundAppliedCount = AtomicLong()
    @Volatile private var pushing = false
    @Volatile private var applying = false
    private val baselineRequests = SyncLane.entries.associateWith { AtomicLong() }
    private val receipts = ConcurrentHashMap<WireLane, DurableAck>()
    private val baselines = ConcurrentHashMap<SyncLane, IncomingBaseline>()
    private val declinedObjects = LinkedHashMap<String, Long>()
    private var requestedObject: WireFrame.CasGet? = null
    private var receivedObject: RealtimeIncomingTransfer? = null
    private var requestedAt = 0L
    private var materialize = false

    fun signal() { wake.trySend(Unit) }

    fun activitySnapshot(): Pair<Long, Long> = outboundFramesCount.get() to inboundAppliedCount.get()

    fun hasReplicationInFlight(): Boolean = pushing || applying || baselines.isNotEmpty()

    suspend fun probePeer(timeoutMs: Long = 4_000L): Boolean {
        val probe = Probe()
        synchronized(pongWaiters) {
            if (probesClosed) return false
            pongWaiters.add(probe)
        }
        return try {
            // 连续发送两帧 Ping 区分手动双向核对与 15 秒空闲心跳，保持 Protocol v1 线协议零变更。
            queueControl(WireFrame.Ping) &&
                queueControl(WireFrame.Ping, probe) &&
                withTimeoutOrNull(timeoutMs) { probe.written.await() && probe.pong.await() } == true
        } finally {
            synchronized(pongWaiters) { pongWaiters.remove(probe) }
        }
    }

    fun close() = link.closeQuietly()

    suspend fun notifyRevoked() {
        withTimeoutOrNull(250) { wire.write(WireFrame.Revoke) }
    }

    /** 调用方持有 gate，Room 的新代次与下一次复制事务使用的 Fence 同步切换。 */
    fun nextPolicyEpoch(): Long = Math.addExact(policies.local.epoch, 1L)

    fun updateLocalPolicy(trustGeneration: Long, policy: WirePolicy) {
        fence = fence.copy(trustGeneration = trustGeneration)
        changePolicies(policies.copy(local = policy))
    }

    private fun changePolicies(updated: Policies) {
        if (updated == policies) return
        policies = updated
        baselines.remove(SyncLane.SECRET)?.file?.close()
        receipts.keys.removeAll { it.lane == SyncLane.SECRET }
        signal()
    }

    private fun route(lane: SyncLane, outgoing: Boolean): WireLane? =
        if (lane == SyncLane.DATA) WireLane(lane) else policies.route(outgoing)

    private fun canSend(streamRoute: WireLane): Boolean =
        isCurrent(fence) && streamRoute == route(streamRoute.lane, outgoing = true) &&
            (streamRoute.lane == SyncLane.DATA || announced == policies.local)

    suspend fun run() = coroutineScope {
        val sender = launch {
            for (ignored in wake) {
                pushing = true
                try {
                    push()
                } finally {
                    pushing = false
                }
            }
        }
        val heartbeat = launch { wire.heartbeat() }
        val watchdog = launch { wire.watchdog() }
        val casSender = launch { for (request in casRequests) serveObject(request) }
        val controlSender = launch {
            for ((frame, probe) in controls) {
                val written = wire.write(frame) {
                    isCurrent(fence) &&
                        (frame !is WireFrame.LaneFrame || frame.route == route(frame.route.lane, outgoing = true)) &&
                        (probe == null || synchronized(pongWaiters) {
                            (probe in pongWaiters).also { probe.writing = it }
                        })
                }
                probe?.written?.complete(written)
            }
        }
        signal()
        try {
            while (isCurrent(fence)) {
                val frame = wire.read()
                try {
                    if (frame == WireFrame.Revoke) {
                        onRevoked()
                        break
                    }
                    receive(frame)
                } finally {
                    frame.wipe()
                }
            }
        } finally {
            val pendingProbes = synchronized(pongWaiters) {
                probesClosed = true
                pongWaiters.toList().also { pongWaiters.clear() }
            }
            for (probe in pendingProbes) {
                probe.written.complete(false)
                probe.pong.complete(false)
            }
            controls.cancel()
            close()
            sender.cancel()
            heartbeat.cancel()
            watchdog.cancel()
            casSender.cancel()
            controlSender.cancel()
            withContext(NonCancellable) { gate.withLock { discardIncoming() } }
        }
    }

    // 写游标只由推送协程维护。每条流等待上一批的持久化 ACK，避免无限积压。
    private val progress = mutableMapOf<SyncLane, Progress>()

    private suspend fun push() {
        if (!isCurrent(fence)) return
        val policy = policies.local
        if (policy != announced) {
            if (wire.write(WireFrame.PolicyUpdate(policy)) { isCurrent(fence) && policy == policies.local }) {
                announced = policy
            }
        }
        for (lane in SyncLane.entries) {
            val route = route(lane, outgoing = true) ?: continue
            if (canSend(route)) pushLane(route)
        }
        requestMissingObject()
    }

    private suspend fun pushLane(route: WireLane) {
        val lane = route.lane
        val state = progress.getOrPut(lane) {
            val matchingHello = route.lane == SyncLane.DATA ||
                route.senderPolicy == local.policy.epoch && route.receiverPolicy == remote.policy.epoch
            Progress(route, remote[lane].remoteEpoch.takeIf { matchingHello }, if (matchingHello) remote[lane].appliedSeq else 0)
        }
        val request = baselineRequests.getValue(lane).get()
        if (state.route != route || state.request != request) {
            state.route = route
            state.epoch = null
            state.seq = 0
            state.request = request
            state.waiting = null
        }
        val waiting = state.waiting
        if (waiting != null) {
            val ack = receipts[route]
            if (ack == null || ack.replicaEpoch != waiting.epoch || ack.appliedSeq != waiting.seq) return
            receipts.remove(route, ack)
            state.waiting = null
        }

        val current = gate.withLock {
            if (!canSend(route)) return
            store.state(fence, lane)
        }
        val currentCursor = WireCursor(current.localEpoch, current.lastLocalSeq, current.prunedThrough, null, 0)
        if (currentCursor.needsBaseline(state.epoch, state.seq)) {
            sendBaseline(route, state)
            return
        }
        val batch = try {
            gate.withLock {
                if (!canSend(route)) return
                store.readDelta(fence, lane, state.seq, DELTA_TARGET_BYTES)
            }
        } catch (_: BaselineRequiredException) {
            sendBaseline(route, state)
            return
        }
        try {
            if (batch.entries.isEmpty()) return
            val frameBatch = if (batch.entries.size <= MAX_DELTA_ENTRIES) batch else
                batch.copy(entries = batch.entries.take(MAX_DELTA_ENTRIES))
            val seq = frameBatch.entries.last().seq
            if (wire.write(WireFrame.Delta(route, frameBatch)) { canSend(route) }) {
                outboundFramesCount.incrementAndGet()
                state.seq = seq
                state.waiting = Sent(batch.replicaEpoch, seq)
                onSyncing(true)
            }
        } finally {
            batch.wipeSecrets()
        }
    }

    private suspend fun sendBaseline(route: WireLane, state: Progress) {
        val capturedFence = fence
        val source = try {
            store.openBaseline(capturedFence, route.lane)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            val stale = gate.withLock { capturedFence != fence || !canSend(route) }
            if (stale) {
                signal()
                return
            }
            throw failure
        }
        source.use {
            val begin = WireFrame.BaselineBegin(route, source.replicaEpoch, source.baseSeq)
            if (!wire.write(begin) { canSend(route) }) return
            onSyncing(true)
            val sent = stream(source.inputStream, { canSend(route) }) { WireFrame.BaselineChunk(route, it) } ?: return
            if (wire.write(WireFrame.BaselineEnd(route, sent)) { canSend(route) }) {
                outboundFramesCount.incrementAndGet()
                state.epoch = begin.epoch
                state.seq = begin.seq
                state.waiting = Sent(begin.epoch, begin.seq)
            }
        }
    }

    private suspend fun receive(frame: WireFrame) {
        when (frame) {
            is WireFrame.LaneFrame -> receiveLane(frame)
            is WireFrame.PolicyUpdate -> gate.withLock {
                if (isCurrent(fence)) {
                    checkSyncWire(frame.policy.epoch > policies.remote.epoch, "凭据同步策略代次未递增")
                    changePolicies(policies.copy(remote = frame.policy))
                }
            }
            is WireFrame.CasGet -> {
                checkSyncWire(frame.size <= objects.maxTransferObjectBytes, "小对象请求长度超限")
                checkSyncWire(casRequests.trySend(frame).isSuccess, "待处理小对象请求过多")
            }
            is WireFrame.CasDataBegin, is WireFrame.CasDataChunk, is WireFrame.CasDataEnd, is WireFrame.CasNotFound ->
                gate.withLock { if (isCurrent(fence)) receiveObject(frame) }
            WireFrame.Ping -> {
                if (isCurrent(fence)) {
                    queueControl(WireFrame.Pong)
                    signal()
                    val now = System.nanoTime()
                    val previous = lastPingReceivedNanos
                    if (previous != 0L && now - previous <= MANUAL_PROBE_WINDOW_NANOS) {
                        lastPingReceivedNanos = 0L
                        onPingReceived()
                    } else {
                        lastPingReceivedNanos = now
                    }
                }
            }
            WireFrame.Pong -> {
                val waiters = synchronized(pongWaiters) { pongWaiters.filter { it.writing } }
                waiters.forEach { it.pong.complete(true) }
            }
            WireFrame.Revoke -> Unit
            is WireFrame.Hello -> throw IOException("复制链路重复收到握手帧")
        }
    }

    private suspend fun receiveLane(frame: WireFrame.LaneFrame) {
        applying = frame is WireFrame.Delta || frame is WireFrame.BaselineEnd
        try {
            applyLaneFrame(frame)
        } finally {
            applying = false
        }
    }

    private suspend fun applyLaneFrame(frame: WireFrame.LaneFrame) {
        val lane = frame.route.lane
        var receipt: DurableAck? = null
        var appliedDomains: Set<SyncDomain> = emptySet()
        var baselineRequired = false
        gate.withLock {
            if (!isCurrent(fence) || frame.route != route(lane, outgoing = false)) return
            try {
                when (frame) {
                    is WireFrame.Delta -> {
                        checkSyncWire(frame.batch.replicaEpoch == remote[lane].localEpoch && !baselines.containsKey(lane), "增量纪元或传输顺序无效")
                        val cursor = database.realtimeSyncDao().cursor(fence.deviceId.value, lane.code)
                        val ack = store.applyDelta(fence, frame.batch)
                        receipt = ack
                        val after = ack.appliedSeq
                        val before = cursor?.appliedSeq ?: 0L
                        appliedDomains = frame.batch.entries.asSequence().filter { it.seq > before && it.seq <= after }
                            .flatMap { it.mutations.asSequence() }.map { it.domain }.toSet()
                        frame.batch.wipeSecrets()
                    }
                    is WireFrame.Ack -> {
                        store.recordAck(fence, frame.ack)
                        route(lane, outgoing = true)?.let { receipts[it] = frame.ack }
                        onReceipt("确认", frame.ack)
                        onSyncing(false)
                        signal()
                    }
                    is WireFrame.BaselineRequest -> {
                        baselineRequests.getValue(lane).incrementAndGet()
                        signal()
                    }
                    is WireFrame.BaselineBegin -> {
                        checkSyncWire(frame.epoch == remote[lane].localEpoch && !baselines.containsKey(lane), "基准纪元或传输顺序无效")
                        val file = RealtimeIncomingTransfer(incomingDirectory, MAX_INCOMING_BASELINE_BYTES, lane == SyncLane.SECRET)
                        baselines[lane] = IncomingBaseline(frame, file)
                        onSyncing(true)
                    }
                    is WireFrame.BaselineChunk -> currentBaseline(lane).file.append(frame.bytes)
                    is WireFrame.BaselineEnd -> {
                        val baseline = currentBaseline(lane)
                        baselines.remove(lane)
                        baseline.file.use { file ->
                            file.verifiedInput(frame.sha256).use {
                                resetImpossibleCursor(baseline.begin)
                                val cursor = database.realtimeSyncDao().cursor(fence.deviceId.value, lane.code)
                                receipt = store.applyBaseline(fence, VerifiedBaseline(
                                    baseline.begin.epoch, lane, baseline.begin.seq, frame.sha256, it,
                                ))
                                if ((cursor?.remoteEpoch != baseline.begin.epoch || baseline.begin.seq >= (cursor?.appliedSeq ?: 0L)) &&
                                    hasBaselineRecords(baseline.begin, frame.sha256)
                                ) {
                                    appliedDomains = if (lane == SyncLane.SECRET) setOf(SyncDomain.CREDENTIALS)
                                    else SyncDomain.entries.filterTo(mutableSetOf()) { domain -> domain != SyncDomain.CREDENTIALS }
                                }
                            }
                        }
                    }
                }
            } catch (_: BaselineRequiredException) {
                if (frame !is WireFrame.Delta) throw IOException("复制游标已失效")
                baselineRequired = true
            } catch (_: DeltaGapException) {
                baselineRequired = true
            }
            if (appliedDomains.isNotEmpty()) inboundAppliedCount.incrementAndGet()
            receipt?.let {
                onReceipt(if (frame is WireFrame.Delta) "增量" else "基准", it)
                onSyncing(false)
                if (frame is WireFrame.BaselineEnd && lane == SyncLane.DATA ||
                    frame is WireFrame.Delta && frame.batch.entries.any { entry ->
                        entry.mutations.any { it.domain == SyncDomain.CAS_MANIFEST }
                    }
                ) materialize = true
                signal()
            }
        }
        if (appliedDomains.isNotEmpty()) onRemoteApplied(appliedDomains)
        val replyRoute = WireLane(lane, frame.route.receiverPolicy, frame.route.senderPolicy)
        if (baselineRequired) queueControl(WireFrame.BaselineRequest(replyRoute))
        receipt?.let { queueControl(WireFrame.Ack(replyRoute, it)) }
    }

    private suspend fun hasBaselineRecords(begin: WireFrame.BaselineBegin, digest: ByteArray): Boolean {
        // 播种基准可以有记录但序号为零。用空基准的规范摘要判断，无需重读载荷。
        val emptyDigest = BaselineCodec.write(
            ByteArrayOutputStream(),
            BaselineCodec.Header(begin.route.lane, begin.epoch, begin.seq),
            BaselineCodec.Section.entries.associateWith { 0 },
        ) { _, _ -> }
        return !MessageDigest.isEqual(digest, emptyDigest)
    }

    private fun queueControl(frame: WireFrame, probe: Probe? = null): Boolean {
        val queued = controls.trySend(Control(frame, probe)).isSuccess
        if (probe == null) checkSyncWire(queued, "待发送复制控制帧过多")
        return queued
    }

    private fun currentBaseline(lane: SyncLane): IncomingBaseline =
        baselines[lane] ?: throw IOException("基准分片缺少起始帧")

    private suspend fun resetImpossibleCursor(begin: WireFrame.BaselineBegin) {
        val lane = begin.route.lane
        if (local[lane].remoteEpoch != begin.epoch || local[lane].appliedSeq <= remote[lane].lastLocalSeq) return
        database.runSyncTransaction {
            val dao = database.realtimeSyncDao()
            val cursor = dao.cursor(fence.deviceId.value, lane.code)
            if (cursor != null && cursor.remoteEpoch == begin.epoch && cursor.appliedSeq == local[lane].appliedSeq &&
                cursor.appliedSeq > begin.seq && isCurrent(fence)
            ) {
                // 清除不可能的接收位置。中断后仍会重拉基准，已有业务记录继续按版本合并。
                dao.putCursor(cursor.copy(remoteEpoch = null, appliedSeq = 0))
            }
        }
    }

    private suspend fun requestMissingObject() {
        val request = gate.withLock {
            if (!isCurrent(fence)) return
            if (materialize) {
                objects.materializeInstalledRefs()
                materialize = false
            }
            if (requestedObject != null) {
                checkSyncWire(System.nanoTime() - requestedAt < CAS_RESPONSE_TIMEOUT_NS, "小对象传输已超时")
                return
            }
            val now = System.nanoTime()
            declinedObjects.entries.removeAll { now - it.value >= CAS_RESPONSE_TIMEOUT_NS }
            val missing = objects.listMissingObjects().firstOrNull { it.sha256 !in declinedObjects } ?: return
            WireFrame.CasGet(missing.sha256, missing.byteSize).also {
                requestedObject = it
                requestedAt = now
            }
        }
        wire.write(request) { isCurrent(fence) }
    }

    private suspend fun serveObject(request: WireFrame.CasGet) {
        val source = gate.withLock {
            if (!isCurrent(fence)) return
            val dao = database.realtimeSyncDao()
            if (dao.casObject(request.hash)?.byteSize == request.size &&
                dao.casRefsForObject(request.hash).any { it.byteSize == request.size }
            ) objects.openObject(request.hash) else null
        }
        if (source == null) {
            wire.write(WireFrame.CasNotFound(request.hash)) { isCurrent(fence) }
            return
        }
        source.use {
            val permitted = { isCurrent(fence) }
            if (!wire.write(WireFrame.CasDataBegin(request.hash, request.size), permitted)) return
            val digest = stream(source, permitted) { WireFrame.CasDataChunk(it) } ?: return
            wire.write(WireFrame.CasDataEnd(digest), permitted)
        }
    }

    private suspend fun receiveObject(frame: WireFrame) {
        val request = requestedObject ?: throw IOException("小对象响应缺少本机请求")
        when (frame) {
            is WireFrame.CasDataBegin -> {
                checkSyncWire(frame.hash == request.hash && frame.size == request.size && receivedObject == null, "小对象响应与请求不匹配")
                receivedObject = RealtimeIncomingTransfer(incomingDirectory, request.size)
            }
            is WireFrame.CasDataChunk -> {
                val file = receivedObject ?: throw IOException("小对象分片缺少起始帧")
                file.append(frame.bytes)
            }
            is WireFrame.CasDataEnd -> {
                val file = receivedObject ?: throw IOException("小对象结束帧缺少起始帧")
                checkSyncWire(frame.sha256.hexLower() == request.hash, "小对象摘要与请求不匹配")
                file.use {
                    file.verifiedInput(frame.sha256, request.size).use { objects.installIncomingObject(request.hash, request.size, it) }
                }
                receivedObject = null
                requestedObject = null
                signal()
            }
            is WireFrame.CasNotFound -> {
                checkSyncWire(frame.hash == request.hash && receivedObject == null, "小对象缺失响应与请求不匹配")
                if (declinedObjects.size >= 1024) declinedObjects.remove(declinedObjects.keys.first())
                declinedObjects[request.hash] = System.nanoTime()
                requestedObject = null
                signal()
            }
            else -> error("小对象响应类型无效")
        }
    }

    private suspend fun stream(
        source: InputStream,
        permitted: () -> Boolean,
        frame: (ByteArray) -> WireFrame,
    ): ByteArray? {
        val buffer = ByteArray(SYNC_CHUNK_BYTES)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            while (permitted()) {
                val count = source.read(buffer)
                if (count < 0) return digest.digest()
                if (count == 0) continue
                val bytes = if (count == buffer.size) buffer else buffer.copyOf(count)
                try {
                    if (!wire.write(frame(bytes), permitted)) return null
                    digest.update(bytes)
                } finally {
                    bytes.fill(0)
                    buffer.fill(0)
                }
            }
            return null
        } finally {
            buffer.fill(0)
        }
    }

    private fun discardIncoming() {
        baselines.values.forEach { it.file.closeQuietly() }
        baselines.clear()
        receivedObject?.closeQuietly()
        receivedObject = null
    }

    private companion object {
        const val DELTA_TARGET_BYTES = 1024 * 1024
        const val CAS_RESPONSE_TIMEOUT_NS = 60_000_000_000L
        const val MANUAL_PROBE_WINDOW_NANOS = 1_500_000_000L
    }
}
