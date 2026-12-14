package com.promenar.infinity.data.backup

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.security.SecretStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 启动期安全恢复闸门；只有 recovery 成功后才允许业务 writer 启动。 */
class BackupRuntime internal constructor(
    private val dataSource: BackupDataSource,
    private val pendingStore: PendingRestoreStore? = null,
    private val codec: BackupPackageCodec? = null,
    private val cacheDirectory: java.nio.file.Path? = null,
    private val syncTempDirectory: java.nio.file.Path? = null,
    private val beforeOpeningWriters: suspend () -> Unit = {},
) {
    private val _state = MutableStateFlow<BackupStartupState>(BackupStartupState.Recovering)
    val state: StateFlow<BackupStartupState> = _state.asStateFlow()
    private val _failureSummary = MutableStateFlow<String?>(null)
    val failureSummary: StateFlow<String?> = _failureSummary.asStateFlow()
    private val _restoreResult = MutableStateFlow<BackupRestoreResult?>(null)
    val restoreResult: StateFlow<BackupRestoreResult?> = _restoreResult.asStateFlow()
    private val _restoreNotApplied = MutableStateFlow(false)
    val restoreNotApplied: StateFlow<Boolean> = _restoreNotApplied.asStateFlow()

    private val attemptMutex = Mutex()
    private var activeAttempt: CompletableDeferred<BackupStartupState>? = null

    val isWriterGateOpen: Boolean
        get() = state.value == BackupStartupState.Ready

    suspend fun recoverBeforeWriters(): BackupStartupState {
        var ownsAttempt = false
        val attempt = attemptMutex.withLock {
            if (_state.value == BackupStartupState.Ready) return BackupStartupState.Ready
            activeAttempt ?: CompletableDeferred<BackupStartupState>().also {
                activeAttempt = it
                _state.value = BackupStartupState.Recovering
                ownsAttempt = true
            }
        }
        if (!ownsAttempt) return attempt.await()

        return withContext(NonCancellable) {
            val result = try {
                withContext(Dispatchers.IO) {
                    recoverAll()
                    beforeOpeningWriters()
                }
                _failureSummary.value = null
                BackupStartupState.Ready
            } catch (error: Exception) {
                _failureSummary.value = com.promenar.infinity.startup.diagnostics.DiagnosticRedactor.summary(error)
                com.promenar.infinity.utils.InfinityLogger.logError("BackupRuntimeRecovery", error)
                BackupStartupState.Blocked
            }
            attemptMutex.withLock {
                _state.value = result
                activeAttempt = null
                attempt.complete(result)
            }
            result
        }
    }

    fun requireWriterGate() {
        if (!isWriterGateOpen) throw BackupStartupException()
    }

    /** 查询持久化的恢复完成回执；与本次启动是否刚提交无关。 */
    suspend fun hasCompletedRestore(txId: String): Boolean = dataSource.hasCompletedRestore(txId)

    /** 桌面宿主复用启动恢复协议。重载完成后再开放写入。 */
    internal suspend fun applyPendingInProcess(reload: suspend () -> Unit) {
        withContext(NonCancellable + Dispatchers.IO) {
            attemptMutex.withLock {
                check(activeAttempt == null) { "启动恢复正在执行" }
                _state.value = BackupStartupState.Recovering
                _restoreResult.value = null
                _restoreNotApplied.value = false
                try {
                    // 活跃同步或导出可能仍持有临时文件，此处只恢复持久事务。
                    val rollbackCause = recoverAll(cleanStartupFiles = false)
                    if (_restoreNotApplied.value) {
                        _state.value = BackupStartupState.Ready
                        throw BackupValidationException("备份恢复已回滚", rollbackCause)
                    }
                    reload()
                    _failureSummary.value = null
                    _state.value = BackupStartupState.Ready
                } catch (error: Exception) {
                    if (_state.value != BackupStartupState.Ready) {
                        _failureSummary.value = com.promenar.infinity.startup.diagnostics.DiagnosticRedactor.summary(error)
                        _state.value = BackupStartupState.Blocked
                    }
                    throw error
                }
            }
        }
    }

    private suspend fun recoverAll(cleanStartupFiles: Boolean = true): Exception? {
        if (cleanStartupFiles) cacheDirectory?.let(BackupStreams::cleanCache)
        if (cleanStartupFiles) syncTempDirectory?.let { root ->
            runCatching { com.promenar.infinity.data.sync.engine.SyncTransferFiles.cleanOrphans(root) }
        }
        // journal 始终优先；它可能是 pending 对应 restore 在上次崩溃后留下的事务。
        dataSource.recoverInterruptedRestore()
        val store = pendingStore ?: return null
        val packageCodec = codec ?: throw BackupValidationException("恢复编解码器不可用")
        val pending = store.readForStartup() ?: return null
        pending.use { payload ->
            val txId = payload.metadata.txId
            if (payload.metadata.phase != PendingRestorePhase.STAGED) {
                store.clear(txId)
                return null
            }
            if (dataSource.hasCompletedRestore(txId)) {
                val summary = dataSource.completedRestoreSummary(txId)
                if (summary != null) {
                    _restoreResult.value = BackupRestoreResult(summary.skills, summary)
                    store.clear(txId)
                    return null
                }
                decodePayload(packageCodec, payload).use {
                    _restoreResult.value = BackupRestoreResult(it.manifest.skills?.summary, it.restoreSummary)
                }
                store.clear(txId)
                return null
            }
            val result = try {
                val validated = decodePayload(packageCodec, payload)
                dataSource.restoreWithResult(validated, txId)
            } catch (error: Exception) {
                // 同一 txId 重放只会被偏好账本拒绝；只有数据源证明已完整回滚时才放弃本次恢复并解除锁定。
                if (!dataSource.isRestoreSettledWithoutApplying(txId)) throw error
                com.promenar.infinity.utils.InfinityLogger.logError("BackupRuntimeRestoreNotApplied", error)
                store.clear(txId)
                _restoreNotApplied.value = true
                return error
            }
            if (!dataSource.hasCompletedRestore(txId)) {
                throw BackupValidationException("恢复完成回执缺失，待恢复记录已保留")
            }
            _restoreResult.value = result
            store.clear(txId)
            return null
        }
    }

    private fun decodePayload(codec: BackupPackageCodec, payload: PendingRestorePayload): ValidatedBackup =
        if (payload.packageFile == null) codec.decode(payload.packageBytes, payload.password)
        else codec.decodeFile(payload.packageFile, payload.password, payload.packageFile.parent)

    companion object {
        fun createAndroid(
            context: LegacyContext,
            database: InfinityDatabase,
            liveSecretStore: SecretStore,
            userSkillsRoot: java.nio.file.Path? = null,
        ): BackupRuntime = createLegacyBackupRuntime(context, database, liveSecretStore, userSkillsRoot)
    }
}

class BackupStartupException internal constructor() :
    IllegalStateException("安全恢复未完成，应用写入已禁用")

/**
 * 备份读取与恢复共用的受信文件根父目录。顺序即旧 journal 记录的 base 序号，只能在末尾追加。
 * session_workspaces 是会话专用空间与知识库系统会话的根目录所在位置。
 */
internal fun appBackupSourceBases(filesDir: java.io.File): LinkedHashSet<java.nio.file.Path> = linkedSetOf(
    filesDir.toPath(),
    filesDir.resolve("WorkSpace").also { it.mkdirs() }.toPath(),
    filesDir.resolve("workspaces").also { it.mkdirs() }.toPath(),
    filesDir.resolve("session_workspaces").also { it.mkdirs() }.toPath(),
)

internal expect fun createLegacyBackupRuntime(
    context: LegacyContext,
    database: InfinityDatabase,
    liveSecretStore: SecretStore,
    userSkillsRoot: java.nio.file.Path?,
): BackupRuntime
