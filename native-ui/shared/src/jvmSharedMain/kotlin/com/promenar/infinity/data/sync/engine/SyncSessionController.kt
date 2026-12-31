package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.data.backup.BackupFailureDetail
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.*
import com.promenar.infinity.data.sync.transport.*
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SyncSessionController internal constructor(
    private val scope: CoroutineScope,
    private val root: Path,
    private val packages: SyncPackageStore,
    private val lan: SyncLanProvider,
    private val hotspots: SyncHotspotFactory,
    private val deviceName: String,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    private val availableSpace: (Path) -> Long = { it.toFile().usableSpace },
    private val canStart: () -> Boolean = { true },
    private val foreground: (String) -> Unit = {},
    private val restart: suspend () -> Unit = {},
    private val hotspotPermission: () -> String = { "" },
    private val supportsHotspot: Boolean = true,
) {
    private val lock = Any()
    private val mutable = MutableStateFlow(SyncUiSnapshot())
    val state: StateFlow<SyncUiSnapshot> = mutable.asStateFlow()
    private var active: Operation? = null
    private var restarting = false
    private var estimation: Job? = null
    private var lastEstimateAt: Long? = null
    private var estimateRevision = 0L
    private var selectedLayers = SyncDefaults.DEFAULT_LAYERS
    private var selectedChannel = SyncChannelMode.LAN

    fun setLayers(layers: Set<BackupLayer>): Boolean = synchronized(lock) {
        if (active != null) return false
        selectedLayers = layers.toSet() + BackupLayer.CORE
        mutable.update { it.copy(layers = selectedLayers) }
        true
    }

    fun setChannel(channel: SyncChannelMode): Boolean = synchronized(lock) {
        if (active != null || channel == SyncChannelMode.HOTSPOT && !supportsHotspot) return false
        selectedChannel = channel
        mutable.update { it.copy(channel = selectedChannel) }
        true
    }

    fun refreshEstimate() = refreshEstimate(force = false)

    fun refreshEstimate(force: Boolean) = synchronized(lock) {
        if (active != null || restarting) return@synchronized
        if (!force && estimation?.isActive == true) return@synchronized
        estimation?.cancel()
        val token = ++estimateRevision
        val previous = lastEstimateAt
        val cached = !force && previous != null && now() - previous in 0L until 15_000L
        if (!cached) lastEstimateAt = null
        mutable.update { it.copy(isEstimating = true, estimateError = null) }
        estimation = scope.launch(Dispatchers.IO) {
            try {
                val network = lan.snapshot().summary
                synchronized(lock) {
                    if (token != estimateRevision) return@launch
                    mutable.update { it.copy(localNetwork = network) }
                }
                if (!canStart()) throw SyncException(SyncError.STARTUP)
                val estimate = if (cached) mutable.value.estimates else packages.estimate().toMap()
                ensureActive()
                synchronized(lock) {
                    if (token != estimateRevision) return@launch
                    if (!cached) lastEstimateAt = now()
                    estimation = null
                    mutable.update { it.copy(estimates = estimate, isEstimating = false) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val code = error.syncError(SyncError.BACKUP)
                logSyncFailure("estimate", code, error)
                synchronized(lock) {
                    if (token == estimateRevision) {
                        estimation = null
                        lastEstimateAt = null
                        mutable.update { it.copy(estimateError = code, isEstimating = false) }
                    }
                }
            }
        }
    }

    fun startSender(): Boolean = begin(SyncRole.SENDER) { operation, directory -> send(operation, directory) }

    fun startReceiver(uri: String): Boolean = begin(SyncRole.RECEIVER) { operation, directory ->
        SyncQrPayload.decode(uri).use { qr -> receive(operation, directory, qr) }
    }

    fun confirmReceive(): Boolean = synchronized(lock) {
        val operation = active ?: return false
        val snapshot = mutable.value
        if (snapshot.role != SyncRole.RECEIVER || snapshot.session !is SyncSessionState.Pairing ||
            operation.failure != null
        ) return false
        operation.confirmation.complete(Unit)
    }

    fun cancel() { stop(null, SyncError.CANCELLED) }

    internal fun close() {
        synchronized(lock) {
            estimateRevision++
            estimation?.cancel()
            estimation = null
            active?.let { operation ->
                operation.resources.close()
                operation.job.cancel()
            }
        }
    }

    fun dismissResult(): Boolean = synchronized(lock) {
        if (active != null) return false
        val current = mutable.value.session
        if (current == SyncSessionState.Idle) return false
        mutable.update { it.copy(operationId = null, role = null, session = SyncSessionState.Idle) }
        true
    }

    fun hotspotRuntimePermission(): String = hotspotPermission()

    fun requestPendingRestart(): Boolean = synchronized(lock) {
        val snapshot = mutable.value
        if (active != null || restarting || snapshot.role != SyncRole.RECEIVER ||
            snapshot.session != SyncSessionState.ReadyToRestart && snapshot.session != SyncSessionState.Completed
        ) return false
        restarting = true
        estimateRevision++
        estimation?.cancel()
        estimation = null
        lastEstimateAt = null
        mutable.update { it.copy(isEstimating = false) }
        scope.launch {
            try {
                restart()
                mutable.update { if (it.operationId == snapshot.operationId) it.copy(session = SyncSessionState.Completed) else it }
            } catch (error: Exception) {
                logSyncFailure("restart_apply", error.syncError(SyncError.RESTORE), error)
                // 保留已授权的恢复，等待下次进入应用或再次发起重启。
            } finally {
                synchronized(lock) {
                    restarting = false
                    lastEstimateAt = null
                }
            }
        }
        true
    }

    internal fun stop(operationId: String?, error: SyncError) {
        val stopped = synchronized(lock) {
            val operation = active ?: return
            if (operationId != null && operation.id != operationId || operation.authorizing || operation.durable || operation.failure != null) return
            operation.failure = error
            operation.job.cancel()
            operation
        }
        scope.launch(Dispatchers.IO) { stopped.resources.close() }
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun begin(role: SyncRole, block: suspend (Operation, Path) -> Unit): Boolean = synchronized(lock) {
        if (active != null) return false
        if (!canStart()) {
            mutable.update { it.copy(role = role, session = SyncSessionState.Failed(SyncError.STARTUP)) }
            return false
        }
        estimateRevision++
        estimation?.cancel()
        estimation = null
        lastEstimateAt = null
        val operation = Operation(UUID.randomUUID().toString(), selectedChannel, selectedLayers)
        active = operation
        mutable.update {
            it.copy(
                operationId = operation.id, role = role, channel = selectedChannel, layers = selectedLayers,
                isEstimating = false,
                session = if (role == SyncRole.SENDER) SyncSessionState.Preparing else SyncSessionState.Connecting,
            )
        }
        try {
            foreground(operation.id)
        } catch (_: Exception) {
            active = null
            publish(operation, SyncSessionState.Failed(SyncError.SERVICE))
            return false
        }
        operation.job = scope.launch(Dispatchers.IO, start = CoroutineStart.ATOMIC) { runOperation(operation, role, block) }
        true
    }

    private suspend fun runOperation(operation: Operation, role: SyncRole, block: suspend (Operation, Path) -> Unit) {
        var directory: Path? = null
        var error: SyncError? = null
        try {
            currentCoroutineContext().ensureActive()
            directory = syncFileOperation {
                SyncTransferFiles.cleanOrphans(root)
                SyncTransferFiles.createDirectory(root)
            }
            val network = lan.snapshot()
            update(operation) { it.copy(localNetwork = network.summary) }
            block(operation, directory)
        } catch (_: CancellationException) {
            error = operation.failure ?: SyncError.CANCELLED
        } catch (failure: Exception) {
            val code = operation.failure ?: failure.syncError(SyncError.NETWORK)
            logSyncFailure("operation_${role.name.lowercase()}", code, failure)
            error = code
        } finally {
            withContext(NonCancellable) {
                operation.resources.close()
                if (!operation.durable && operation.pending) {
                    if (runCatching { packages.discard(operation.id) }.isFailure) error = SyncError.RESTORE
                }
                directory?.let { if (runCatching { BackupStreams.deleteTree(it) }.isFailure) error = SyncError.RESTORE }
                if (role == SyncRole.RECEIVER && operation.durable) {
                    publish(operation, SyncSessionState.ReadyToRestart)
                    val result = try {
                        restart()
                        SyncSessionState.Completed
                    } catch (restartError: Exception) {
                        logSyncFailure("restart_apply", restartError.syncError(SyncError.RESTORE), restartError)
                        SyncSessionState.ReadyToRestart
                    }
                    finish(operation, result)
                } else {
                    val failure = error ?: operation.failure
                    finish(operation, when (failure) {
                        null -> SyncSessionState.Completed
                        SyncError.CANCELLED -> SyncSessionState.Cancelled
                        else -> SyncSessionState.Failed(failure)
                    })
                }
            }
        }
    }

    private suspend fun send(operation: Operation, directory: Path) = coroutineScope {
        val key = syncRandomBytes(32)
        val password = syncPassword(key)
        try {
            val file = directory.resolve("send.iwb")
            val summary = try {
                packages.export(file, operation.layers, password)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                val code = error.syncError(SyncError.BACKUP)
                logSyncFailure("send_export", code, error)
                throw SyncException(code, error)
            }
            summary.timing?.let { timing ->
                runCatching {
                    com.promenar.infinity.utils.InfinityLogger.log(
                        "[CrossDeviceSync] stage=send_export_timing" +
                            " totalMs=${timing.totalMs} snapshotMs=${timing.snapshotMs} dbMs=${timing.dbMs}" +
                            " portraitMs=${timing.portraitMs} filesMs=${timing.filesMs} avatarMs=${timing.avatarMs}" +
                            " skillsMs=${timing.skillsMs} encodeMs=${timing.encodeMs} kdfMs=${timing.kdfMs}" +
                            " entries=${timing.entries} skillEntries=${timing.skillEntries} totalBytes=${timing.totalBytes}" +
                            " prefsMs=${timing.prefsMs} secretsMs=${timing.secretsMs}",
                    )
                }
            }
            val total = syncFileOperation { Files.size(file) }
            val required = SyncDefaults.requiredSpace(total)
            val offer = SyncOffer(
                protocolVersion = 1, packageFormatVersion = 3, mode = SyncOffer.SNAPSHOT_REPLACE,
                requiredCapabilities = if (BackupLayer.SECRETS in operation.layers) SyncOffer.CAPABILITIES else setOf("chunk_resume_v1"),
                scope = SyncScope(summary.layers.keys.toSet(), summary.layers.toMap(), summary.includesBuiltInProxy == true),
                manifestDigest = summary.manifestDigest ?: throw SyncException(SyncError.BACKUP),
                packageDigest = summary.packageSha256 ?: throw SyncException(SyncError.BACKUP),
                totalBytes = total, senderName = cleanSyncDeviceName(deviceName),
            ).also(SyncOffer::validate)
            if (offer.scope.layers != operation.layers) throw SyncException(SyncError.BACKUP)
            val tls = operation.resources.track(SyncEphemeralTls.create())
            val hotspot = if (operation.channel == SyncChannelMode.HOTSPOT) operation.resources.track(hotspots.create()).host() else null
            val addresses = hotspot?.addresses ?: lan.snapshot().addresses
            val type = if (hotspot == null) SyncEndpointType.LAN else SyncEndpointType.HOTSPOT
            val listener = SyncPeerListener(tls, addresses, type, operation.resources, now)
            if (listener.endpoints.isEmpty()) throw SyncException(SyncError.NETWORK)
            val token = syncRandomBytes(16)
            val qr = try { SyncQrPayload.create(tls.fingerprint, token, listener.endpoints, hotspot?.credentials) }
            finally { token.fill(0) }
            qr.use {
                val until = now() + qr.ttlSeconds * 1_000L
                val uri = qr.encode()
                publish(operation, SyncSessionState.QrReady(uri, qr.ttlSeconds))
                val ticker = launch {
                    while (isActive) {
                        delay(250)
                        val seconds = ((until - now() + 999) / 1_000).coerceAtLeast(0).toInt()
                        update(operation) { value ->
                            val phase = value.session
                            if (phase is SyncSessionState.QrReady && phase.secondsRemaining != seconds) {
                                value.copy(session = SyncSessionState.QrReady(uri, seconds))
                            } else value
                        }
                    }
                }
                try {
                    SyncTransferEngine(now).send(qr, listener, until, offer, file, key, paired = { code ->
                        ticker.cancel()
                        publish(operation, SyncSessionState.Pairing(confirmation(offer, code, null, required)))
                    }) { progress -> publish(operation, SyncSessionState.Transfer(progress)) }
                } finally { ticker.cancel() }
            }
        } finally {
            password.fill('\u0000')
            key.fill(0)
        }
    }

    private suspend fun receive(operation: Operation, directory: Path, qr: SyncQrPayload) {
        val joinUntil = now() + qr.ttlSeconds * 1_000L
        val hotspot = qr.hotspot
        if (hotspot != null && !supportsHotspot) throw SyncException(SyncError.HOTSPOT)
        val dialer = if (hotspot == null) lan.dialer else {
            update(operation) { it.copy(channel = SyncChannelMode.HOTSPOT) }
            operation.resources.track(hotspots.create()).join(hotspot)
        }
        if (hotspot == null) update(operation) { it.copy(channel = SyncChannelMode.LAN) }
        SyncTransferEngine(now).receive(
            qr, dialer, operation.resources, joinUntil, directory,
            confirm = { offer, code, deadline ->
                val required = SyncDefaults.requiredSpace(offer.totalBytes)
                val available = availableSpace(directory)
                if (available < required) throw SyncException(SyncError.SPACE)
                update(operation) {
                    it.copy(layers = offer.scope.layers, session = SyncSessionState.Pairing(confirmation(offer, code, available, required)))
                }
                val accepted = withTimeoutOrNull((deadline - now()).coerceAtLeast(1)) { operation.confirmation.await() }
                if (accepted == null) throw SyncException(SyncError.EXPIRED)
                if (availableSpace(directory) < required) throw SyncException(SyncError.SPACE)
            },
            progress = { value ->
                val phase = when (value.phase) {
                    SyncTransferPhase.VERIFYING, SyncTransferPhase.STAGING -> SyncSessionState.Validating(value)
                    else -> SyncSessionState.Transfer(value)
                }
                publish(operation, phase)
            },
            stage = { file, password, offer ->
                try {
                    operation.pending = true
                    packages.stage(operation.id, file, password, offer)
                    val context = currentCoroutineContext()
                    synchronized(lock) {
                        context.ensureActive()
                        if (operation.failure != null) throw CancellationException("同步已取消")
                        // 决定授权后由启动期恢复接管，取消只在决定前有效。
                        operation.authorizing = true
                    }
                    withContext(NonCancellable) {
                        packages.authorize(operation.id)
                        operation.durable = true
                    }
                } catch (error: CancellationException) { throw error }
                catch (error: Exception) {
                    val code = error.syncError(SyncError.RESTORE)
                    logSyncFailure("receive_restore", code, error)
                    throw SyncException(code, error)
                }
            },
        )
    }

    private fun confirmation(offer: SyncOffer, code: String, available: Long?, required: Long) = SyncConfirmation(
        code, offer.senderName, offer.scope, SyncDefaults.DEFAULT_LAYERS - offer.scope.layers,
        offer.totalBytes, available, required,
    )

    private fun update(operation: Operation, transform: (SyncUiSnapshot) -> SyncUiSnapshot) {
        mutable.update { if (it.operationId == operation.id) transform(it) else it }
    }

    private fun finish(operation: Operation, state: SyncSessionState) = synchronized(lock) {
        lastEstimateAt = null
        if (active === operation) {
            active = null
            publish(operation, state)
        }
    }

    private fun publish(operation: Operation, state: SyncSessionState) = update(operation) { it.copy(session = state) }

    private class Operation(val id: String, val channel: SyncChannelMode, val layers: Set<BackupLayer>) {
        val confirmation = CompletableDeferred<Unit>()
        val resources = SyncResources()
        lateinit var job: Job
        @Volatile var failure: SyncError? = null
        @Volatile var pending = false
        @Volatile var authorizing = false
        @Volatile var durable = false
    }

    internal companion object {
        const val DIRECTORY = "cross-device-sync-v1"

        fun android(app: LegacyApplication, scope: CoroutineScope): SyncSessionController =
            createLegacySyncController(app, scope)
    }
}

private fun Exception.syncError(fallback: SyncError): SyncError = when {
    this is SyncException -> error
    this is BackupValidationException && detail == BackupFailureDetail.INSUFFICIENT_STORAGE -> SyncError.SPACE
    this is BackupValidationException && reason == BackupFailureReason.CAPACITY_EXCEEDED -> SyncError.PACKAGE_SIZE
    this is java.net.SocketTimeoutException -> SyncError.TIMEOUT
    else -> fallback
}

internal fun syncFailureFields(stage: String, code: SyncError, failure: Exception): Map<String, String> {
    val backup = generateSequence<Throwable>(failure) { it.cause }.take(16)
        .filterIsInstance<BackupValidationException>().firstOrNull()
    return linkedMapOf(
        "stage" to stage,
        "code" to code.name,
        "backupReason" to (backup?.reason?.name ?: "-"),
        "backupDetail" to (backup?.detail?.name ?: "-"),
        "exception" to syncExceptionLabel(failure.javaClass.simpleName),
        "rule" to syncBackupRule(backup?.message),
        "cause" to syncExceptionLabel(failure.cause?.javaClass?.simpleName),
    )
}

private fun logSyncFailure(stage: String, code: SyncError, failure: Exception) {
    val fields = syncFailureFields(stage, code, failure)
    runCatching {
        com.promenar.infinity.utils.InfinityLogger.log(
            fields.entries.joinToString(" ", prefix = "[CrossDeviceSync] ") { "${it.key}=${it.value}" },
        )
    }
    runCatching { com.promenar.infinity.utils.InfinityLogger.diagnostic(SYNC_FAILURE_EVENT, fields) }
}

internal expect fun createLegacySyncController(application: LegacyApplication, scope: CoroutineScope): SyncSessionController
