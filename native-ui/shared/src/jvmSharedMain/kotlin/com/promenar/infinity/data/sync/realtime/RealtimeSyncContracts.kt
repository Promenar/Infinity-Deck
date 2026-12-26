package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.recording.RecordingSyncMode

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.security.PrivateKey
import java.security.cert.X509Certificate

@JvmInline
value class DeviceId(val value: String) : Comparable<DeviceId> {
    init {
        require(value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }) {
            "设备标识须为 64 位小写十六进制"
        }
    }

    override fun compareTo(other: DeviceId): Int = value.compareTo(other.value)
}

@JvmInline
value class PairingId(val value: String)

enum class SyncLane(val code: Int) { DATA(1), SECRET(2) }

enum class SyncDomain(val code: Int) {
    SETTINGS(1), CREDENTIALS(2), CONFIGURATION(3), SESSION(4), MESSAGE(5),
    TOOL_LEDGER(6), STORY_CATALOG(7), STORY_TURN(8), WORKSPACE(9), CAS_MANIFEST(10),
    RECORDING(11),
}

enum class PeerTrustState(val code: Int) {
    DISCOVERED(0), SAS_PENDING(1), LOCAL_CONFIRMED(2), PREPARED(3), ACTIVE(4), PAUSED(5), REVOKED(6),
}

enum class LinkPurpose { PAIRING, REPLICATION }

data class LanPath(
    val interfaceIndex: Int,
    val interfaceName: String,
    val localAddress: InetAddress,
    val prefixLength: Int,
    val networkGeneration: Long,
    val isWifi: Boolean,
    val isIpv6LinkLocal: Boolean,
)

class NumericEndpoint(addressBytes: ByteArray, val port: Int, val scopeInterfaceName: String? = null) {
    private val bytes = addressBytes.copyOf()
    val addressBytes: ByteArray get() = bytes.copyOf()

    init {
        require(bytes.size == 4 || bytes.size == 16) { "数值地址长度无效" }
        require(port in 1..65_535) { "端口无效" }
        require(scopeInterfaceName == null || bytes.size == 16 && scopeInterfaceName.isNotEmpty()) {
            "地址作用域无效"
        }
    }

    fun toInetAddress(): InetAddress {
        if (bytes.size == 4) return InetAddress.getByAddress(bytes)
        val scope = scopeInterfaceName?.let { name ->
            requireNotNull(NetworkInterface.getByName(name)) { "地址作用域网卡不存在" }
        }
        // 保留 IPv6 地址族，避免 JVM 将 IPv4 映射地址转换为 IPv4。
        return Inet6Address.getByAddress(null, bytes, scope)
    }

    fun toInetSocketAddress(): InetSocketAddress = InetSocketAddress(toInetAddress(), port)

    override fun equals(other: Any?): Boolean = other is NumericEndpoint && port == other.port &&
        scopeInterfaceName == other.scopeInterfaceName && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * (31 * bytes.contentHashCode() + port) + scopeInterfaceName.hashCode()
}

data class LocalEndpoint(val address: InetAddress, val port: Int, val protocolVersion: Int = 1)

fun interface PeerTrustVerifier {
    /** 在握手线程同步读取当前信任快照，复制事务仍须自行复核代次。 */
    fun isActiveTrusted(deviceId: DeviceId, spkiSha256: ByteArray): Boolean
}

data class ListenerTls(
    val identity: DeviceIdentityHandle,
    val purpose: LinkPurpose,
    val verifier: PeerTrustVerifier,
    val acceptedPurposes: Set<LinkPurpose> = setOf(purpose),
) {
    init { require(acceptedPurposes.isNotEmpty()) { "监听端须声明至少一种链路用途" } }
}

class DialTrust(
    val identity: DeviceIdentityHandle,
    val purpose: LinkPurpose,
    expectedSpkiSha256: ByteArray? = null,
    val verifier: PeerTrustVerifier? = null,
) {
    private val expected = expectedSpkiSha256?.copyOf()
    val expectedSpkiSha256: ByteArray? get() = expected?.copyOf()

    init {
        require(expected == null || expected.size == 32) { "预期公钥指纹长度无效" }
        require(purpose != LinkPurpose.REPLICATION || verifier != null) { "复制链路必须校验活跃信任" }
    }
}

interface SyncLink : AutoCloseable {
    val purpose: LinkPurpose
    val peerDeviceId: DeviceId
    val peerSpkiSha256: ByteArray
    val localPath: LanPath
    val remoteEndpoint: NumericEndpoint
    val connectionGeneration: Long
    val inputStream: InputStream
    val outputStream: OutputStream
    val tlsProtocol: String
}

interface LanListener : AutoCloseable {
    val path: LanPath
    val boundPort: Int
    suspend fun accept(): SyncLink
}

sealed interface DiscoveryEvent {
    data class Discovered(
        val serviceInstance: String,
        val endpoints: List<NumericEndpoint>,
        val protocolVersion: Int,
        val path: LanPath,
    ) : DiscoveryEvent

    data class Lost(val serviceInstance: String, val path: LanPath) : DiscoveryEvent
}

interface DiscoveryLease : AutoCloseable {
    val serviceInstance: String
    val path: LanPath
}

class DeviceIdentityHandle(
    val deviceId: DeviceId,
    spkiSha256: ByteArray,
    val certificate: X509Certificate,
    val privateKey: PrivateKey,
    val notAfterMillis: Long,
) {
    private val fingerprint = spkiSha256.copyOf()
    val spkiSha256: ByteArray get() = fingerprint.copyOf()

    override fun toString(): String = "DeviceIdentityHandle(deviceId=$deviceId, notAfterMillis=$notAfterMillis)"
}

data class PeerTrust(
    val deviceId: DeviceId,
    val spkiSha256: ByteArray,
    val state: PeerTrustState,
    val trustGeneration: Long,
    val pairId: PairingId?,
    val transcriptHash: ByteArray?,
    val pairExpiresAtMs: Long?,
    val displayName: String?,
    val platform: String?,
    val syncSecretsEnabled: Boolean = true,
    val updatedAtMs: Long,
)

sealed interface TrustEvent {
    data class StartSas(
        val pairId: PairingId,
        val peerSpki: ByteArray,
        val transcriptHash: ByteArray,
        val expiresAtMs: Long,
        val displayName: String,
        val platform: String,
    ) : TrustEvent

    data class ConfirmLocal(
        val pairId: PairingId,
        val peerSpki: ByteArray,
        val transcriptHash: ByteArray,
        val expiresAtMs: Long,
        val displayName: String,
        val platform: String,
    ) : TrustEvent

    data class MarkPrepared(val pairId: PairingId, val transcriptHash: ByteArray) : TrustEvent
    data class Activate(val pairId: PairingId) : TrustEvent
    data object Pause : TrustEvent
    data object Resume : TrustEvent
    data object Revoke : TrustEvent
    data class UpdateMetadata(val displayName: String?, val platform: String?) : TrustEvent
    data class SetPeerSecretsEnabled(val enabled: Boolean) : TrustEvent

    /** 按配对标识和代次清理候选；已激活的信任仅清理重放元数据。 */
    data class ClearExpiredPending(val pairId: PairingId) : TrustEvent
}

data class PeerFence(val deviceId: DeviceId, val trustGeneration: Long, val connectionGeneration: Long)

data class LamportVersion(val lamport: Long, val writerId: DeviceId, val writerSeq: Long) :
    Comparable<LamportVersion> {
    override fun compareTo(other: LamportVersion): Int =
        compareValuesBy(this, other, { it.lamport }, { it.writerId }, { it.writerSeq })
}

data class Mutation(
    val lane: SyncLane,
    val domain: SyncDomain,
    val entityId: String,
    val recordKey: String,
    val version: LamportVersion,
    val payload: ByteArray?,
    val deletedAtMs: Long? = null,
    val dependencyKey: String? = null,
)

data class LocalMutationBatch(
    val lane: SyncLane,
    val domain: SyncDomain,
    val mutations: List<Mutation>,
)

data class CommitReceipt(val replicaEpoch: String, val lane: SyncLane, val seq: Long, val version: LamportVersion)

data class ReplicationState(
    val lane: SyncLane,
    val localEpoch: String,
    val lastLocalSeq: Long,
    val prunedThrough: Long,
    val remoteEpoch: String?,
    val appliedSeq: Long,
    val ackedSeq: Long,
    val policyEpoch: Long,
    val enabled: Boolean,
)

data class DeltaEntry(val seq: Long, val mutations: List<Mutation>)

data class DeltaBatch(val replicaEpoch: String, val lane: SyncLane, val entries: List<DeltaEntry>)

interface BaselineSource : AutoCloseable {
    val replicaEpoch: String
    val lane: SyncLane
    val baseSeq: Long
    val inputStream: InputStream
}

/** 输入流已校验摘要，所有权由调用方管理。 */
data class VerifiedBaseline(
    val replicaEpoch: String,
    val lane: SyncLane,
    val baseSeq: Long,
    val sha256: ByteArray,
    val inputStream: InputStream,
)

data class DurableAck(val replicaEpoch: String, val lane: SyncLane, val appliedSeq: Long)

/** 由持久层提供、生命周期限定为单次写入事务的上下文。 */
interface SyncWriteTx

enum class MergeResult { MERGED, IDEMPOTENT_NOOP, DEFERRED_PENDING_DEPENDENCY }

sealed interface PairingTarget {
    data class DiscoveredPeer(val serviceInstance: String, val path: LanPath) : PairingTarget

    class QrUri(val uri: String) : PairingTarget {
        override fun toString(): String = "QrUri"
    }
}

data class PairingChallenge(
    val pairId: PairingId,
    val peerDeviceId: DeviceId,
    val displayName: String,
    val platform: String,
    val securityCode: String,
    val expiresAtMs: Long,
)

data class GeneratedPairingQr(
    val qrUri: String,
    val displayEndpoint: String,
    val expiresAtMs: Long,
) {
    override fun toString(): String = "GeneratedPairingQr(expiresAtMs=$expiresAtMs)"
}

data class RealtimeSyncStatus(
    val enabled: Boolean,
    val localDeviceName: String,
    val localPlatform: String,
    val activeLanSummary: String?,
    val pairedPeers: List<PeerTrust>,
    val nearbyPeers: List<DiscoveryEvent.Discovered>,
    val activePairing: PairingChallenge?,
    val syncingPeerIds: Set<DeviceId>,
    val globalSecretsEnabled: Boolean = true,
    val connectedPeerIds: Set<DeviceId> = emptySet(),
    val lastSyncedAtByPeer: Map<DeviceId, Long> = emptyMap(),
    val lastErrorByPeer: Map<DeviceId, String> = emptyMap(),
    val lastGlobalError: String? = null,
    val recordingSyncMode: RecordingSyncMode = RecordingSyncMode.TEXT_AND_M4A,
    /** 本机复制链路最近有载荷读写的对端。探活、请求与确认均不计入。 */
    val sendingPeerIds: Set<DeviceId> = emptySet(),
    val receivingPeerIds: Set<DeviceId> = emptySet(),
)

interface TransportProvider {
    val paths: StateFlow<List<LanPath>>
    suspend fun listen(path: LanPath, tls: ListenerTls): LanListener
    suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink
}

interface PeerDiscovery {
    fun browse(path: LanPath): Flow<DiscoveryEvent>
    suspend fun publish(path: LanPath, endpoint: LocalEndpoint): DiscoveryLease
}

interface PeerTrustStore {
    val peers: Flow<List<PeerTrust>>
    suspend fun identity(): DeviceIdentityHandle
    suspend fun find(deviceId: DeviceId): PeerTrust?

    /** 代次比较和状态转移须在同一事务内完成；首次候选的预期代次为 0。 */
    suspend fun transition(deviceId: DeviceId, expectedGeneration: Long, event: TrustEvent): PeerTrust
}

interface SyncOpLogStore {
    suspend fun commitLocal(batch: LocalMutationBatch): CommitReceipt
    suspend fun state(peer: PeerFence, lane: SyncLane): ReplicationState
    suspend fun readDelta(peer: PeerFence, lane: SyncLane, afterSeq: Long, maxBytes: Int): DeltaBatch
    suspend fun openBaseline(peer: PeerFence, lane: SyncLane): BaselineSource
    suspend fun applyDelta(peer: PeerFence, batch: DeltaBatch): DurableAck
    suspend fun applyBaseline(peer: PeerFence, baseline: VerifiedBaseline): DurableAck
    suspend fun recordAck(peer: PeerFence, ack: DurableAck)
}

interface DomainApplier {
    val domain: SyncDomain
    fun validate(mutation: Mutation)
    suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult
}

sealed interface SyncPeerNowResult {
    data object AlignedUpToDate : SyncPeerNowResult
    data object SyncedChanges : SyncPeerNowResult
    data object Reconnecting : SyncPeerNowResult
    data class Offline(val reason: String? = null) : SyncPeerNowResult
    data object Paused : SyncPeerNowResult
    data object Disabled : SyncPeerNowResult
    data class Failed(val message: String) : SyncPeerNowResult
}

interface RealtimeSyncCoordinator : AutoCloseable {
    val status: StateFlow<RealtimeSyncStatus>
    val remoteAppliedDomains: Flow<Set<SyncDomain>> get() = emptyFlow()
    suspend fun start()
    suspend fun stop()
    suspend fun beginPairing(target: PairingTarget): PairingId
    suspend fun confirmPairing(id: PairingId, accepted: Boolean, syncSecretsEnabled: Boolean? = null)
    suspend fun setPeerPaused(deviceId: DeviceId, paused: Boolean)
    suspend fun revokePeer(deviceId: DeviceId)
    suspend fun setSecretsEnabled(enabled: Boolean)
    suspend fun setEnabled(enabled: Boolean)
    suspend fun setPeerSecretsEnabled(deviceId: DeviceId, enabled: Boolean)
    suspend fun syncPeerNow(deviceId: DeviceId): SyncPeerNowResult
    suspend fun generatePairingQr(): GeneratedPairingQr
    suspend fun refreshNetworkPaths(force: Boolean = false)
    suspend fun setRecordingSyncMode(mode: RecordingSyncMode) = Unit
}
