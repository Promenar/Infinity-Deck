package com.promenar.infinity.data.repository

import android.content.Context
import androidx.core.content.ContextCompat
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.backup.AndroidPendingRestoreStore
import com.promenar.infinity.data.backup.appBackupSourceBases
import com.promenar.infinity.data.backup.AndroidRestoreJournalAuthenticator
import com.promenar.infinity.data.backup.AndroidTransactionalBackupPreferenceStore
import com.promenar.infinity.data.backup.AndroidTransactionalBackupSecretStore
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.backup.BackupResultSummary
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.BackupContent
import com.promenar.infinity.data.backup.BackupDataSource
import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupExportResult
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.SkillBackupSummary
import com.promenar.infinity.data.backup.BackupOptions
import com.promenar.infinity.data.backup.BackupPackageCodec
import com.promenar.infinity.data.backup.BackupPackageLimits
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.backup.DefaultBackupPackageCodec
import com.promenar.infinity.data.backup.PendingRestoreMetadata
import com.promenar.infinity.data.backup.PendingRestoreStore
import com.promenar.infinity.data.backup.RoomBackupDataSource
import com.promenar.infinity.data.backup.wipe
import com.promenar.infinity.data.backup.WipeableByteArrayOutputStream
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.remote.webdav.RemoteBackup
import com.promenar.infinity.data.remote.webdav.UploadAndPruneResult
import com.promenar.infinity.data.remote.webdav.WebDavBackupClient
import com.promenar.infinity.data.remote.webdav.WebDavConfig
import com.promenar.infinity.data.remote.webdav.WebDavPruneWarning
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import com.promenar.infinity.data.backup.FileRestoreJournal
import com.promenar.infinity.data.backup.ValidatedBackup
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import java.util.UUID
import java.util.concurrent.TimeUnit.NANOSECONDS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupUploadReceipt(
    val fileName: String,
    val pruneWarning: WebDavPruneWarning?,
    val skills: SkillBackupSummary? = null,
    val summary: BackupResultSummary = BackupResultSummary(skills = skills),
)

/**
 * 备份用例边界。只接受 typed 参数，并委托 Task 5/6/7 的安全实现；不感知 UI 状态或 DAO。
 * 返回的包字节由调用方拥有，调用方使用完毕后负责擦除。
 */
class BackupRepository internal constructor(
    private val dataSource: BackupDataSource,
    private val codec: BackupPackageCodec,
    private val webDav: WebDavBackupClient,
    private val pendingStore: PendingRestoreStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cacheDirectory: java.nio.file.Path? = null,
) {
    constructor(context: Context) : this(
        dataSource = createDataSource(context),
        codec = DefaultBackupPackageCodec(),
        webDav = KtorWebDavBackupClient(
            engine = io.ktor.client.engine.okhttp.OkHttp.create {
                preconfigured = (context.applicationContext as? com.promenar.infinity.InfinityApplication)?.gitHttpsOutboundClient
                    ?: com.promenar.infinity.data.remote.webdav.createDefaultWebDavOkHttpClient()
            },
        ),
        pendingStore = AndroidPendingRestoreStore(context),
        cacheDirectory = context.applicationContext.cacheDir.resolve("backup-stream-v3").toPath(),
    )

    suspend fun estimate(): Map<BackupLayer, BackupLayerStats> = withContext(Dispatchers.IO) { dataSource.estimate() }

    suspend fun exportTo(output: java.io.OutputStream, options: BackupExportOptions = BackupExportOptions()): BackupResultSummary =
        withSpool { root ->
            val (file, summary) = createPackage(root, options)
            java.nio.file.Files.newInputStream(file).use { input ->
                BackupStreams.copy(input, output, BackupStreams.MAX_WIRE_BYTES)
            }
            output.flush()
            summary
        }

    internal suspend fun exportToFile(target: Path, options: BackupExportOptions): BackupResultSummary {
        val start = System.nanoTime()
        val summary = withSpool { root ->
            val path = target.toAbsolutePath().normalize()
            FileRestoreJournal.requireTrustedDirectory(path.parent)
            writePackage(root, path, options.copy(encryptPackage = true), MAX_SYNC_PACKAGE_BYTES, hashPackage = true)
        }
        return summary.copy(timing = summary.timing?.copy(totalMs = NANOSECONDS.toMillis(System.nanoTime() - start)))
    }

    private suspend fun createPackage(root: Path, options: BackupExportOptions): Pair<Path, BackupResultSummary> {
        val target = root.resolve("export.iwb")
        return target to writePackage(root, target, options, BackupStreams.MAX_WIRE_BYTES)
    }

    private suspend fun writePackage(
        root: Path, target: Path, options: BackupExportOptions, limit: Long, hashPackage: Boolean = false,
    ): BackupResultSummary {
        val start = System.nanoTime()
        val password = validatedPassword(options)
        val layers = options.layers + BackupLayer.CORE + if (options.includeSecrets) setOf(BackupLayer.SECRETS) else emptySet()
        var snapshot: com.promenar.infinity.data.backup.BackupSnapshot? = null
        var created = false
        val job = kotlin.coroutines.coroutineContext
        try {
            if (BackupLayer.SECRETS in layers && !options.includeSecrets) throw BackupValidationException("密钥层需要加密密码确认")
            val snapshotStart = System.nanoTime()
            snapshot = dataSource.snapshotTo(layers, root, encrypted = options.encryptPackage || options.includeSecrets)
            val snapshotMs = NANOSECONDS.toMillis(System.nanoTime() - snapshotStart)
            if (snapshot.streamEntries.isNotEmpty()) {
                val contentBytes = snapshot.streamEntries.sumOf { it.blob.size }
                val wireOverhead = BackupStreams.MAX_WIRE_BYTES - BackupPackageLimits.MAX_TOTAL_BYTES
                // v3 的 ZIP 直接进入加密流，目标卷只需要容纳最终信封。
                BackupStreams.requireSpace(target.parent, minOf(limit, contentBytes + wireOverhead) + 16L * 1024 * 1024)
            }
            val digest = if (hashPackage) MessageDigest.getInstance("SHA-256") else null
            val summary = Files.newOutputStream(target, CREATE_NEW, WRITE, NOFOLLOW_LINKS).buffered(BackupStreams.BUFFER_BYTES).use { fileOutput ->
                created = true
                val output = if (digest == null) fileOutput else DigestOutputStream(fileOutput, digest)
                val sink = object : OutputStream() {
                    private var written = 0L
                    override fun write(value: Int) {
                        reserve(1)
                        output.write(value)
                    }
                    override fun write(bytes: ByteArray, offset: Int, count: Int) {
                        reserve(count)
                        output.write(bytes, offset, count)
                    }
                    private fun reserve(count: Int) {
                        job.ensureActive()
                        if (count > limit - written) throw BackupValidationException(
                            "备份包超过传输上限", reason = BackupFailureReason.CAPACITY_EXCEEDED,
                        )
                        written += count
                    }
                }
                codec.encodeTo(snapshot, BackupOptions(
                    CANONICAL_CONTENT + if (options.includeSecrets) setOf(BackupContent.SECRETS) else emptySet(),
                    options.includeSecrets, password, options.encryptPackage || options.includeSecrets,
                ), sink)
            }
            val packageSha256 = digest?.let { BackupStreams.hex(it.digest()) } ?: summary.packageSha256
            return summary.copy(
                packageSha256 = packageSha256,
                timing = summary.timing?.copy(totalMs = NANOSECONDS.toMillis(System.nanoTime() - start), snapshotMs = snapshotMs),
            )
        } catch (error: Throwable) {
            if (created) Files.deleteIfExists(target)
            throw error
        } finally {
            snapshot?.wipe()
            password?.fill('\u0000')
        }
    }

    private suspend fun <T> withSpool(block: suspend (java.nio.file.Path) -> T): T = withContext(Dispatchers.IO) {
        spoolMutex.lock()
        var owned: java.nio.file.Path? = null
        try {
            val candidate = (cacheDirectory ?: java.nio.file.Files.createTempDirectory("infinity-backup-")).toAbsolutePath().normalize()
            com.promenar.infinity.data.backup.FileRestoreJournal.rejectSymlinkAncestors(candidate)
            java.nio.file.Files.createDirectories(candidate)
            val root = com.promenar.infinity.data.backup.FileRestoreJournal.requireTrustedDirectory(candidate)
            owned = root
            BackupStreams.cleanCache(root)
            block(root)
        } catch (error: java.io.IOException) {
            if (owned?.toFile()?.usableSpace?.let { it < 1024 * 1024 } == true) throw BackupValidationException(
                "可用存储空间不足", error, BackupFailureReason.CAPACITY_EXCEEDED, com.promenar.infinity.data.backup.BackupFailureDetail.INSUFFICIENT_STORAGE)
            throw error
        } finally {
            try {
                owned?.let { root ->
                    BackupStreams.cleanCache(root)
                    if (cacheDirectory == null) java.nio.file.Files.deleteIfExists(root)
                }
            } finally { spoolMutex.unlock() }
        }
    }

    suspend fun export(options: BackupExportOptions = BackupExportOptions()): ByteArray = exportWithSummary(options).packageBytes

    suspend fun exportWithSummary(output: java.io.OutputStream, options: BackupExportOptions = BackupExportOptions()): BackupResultSummary = exportTo(output, options)

    /** 小包调用点的兼容桥接；应用导出使用 OutputStream 接口。 */
    suspend fun exportWithSummary(options: BackupExportOptions = BackupExportOptions()): BackupExportResult = withSpool { root ->
        val (path, summary) = createPackage(root, options)
        val bytes = java.nio.file.Files.newInputStream(path).use(::readBounded)
        BackupExportResult(bytes, summary.skills, summary)
    }

    suspend fun upload(config: WebDavConfig, options: BackupExportOptions = BackupExportOptions()): BackupUploadReceipt = withSpool { root ->
        val (file, summary) = createPackage(root, options)
        val result = webDav.uploadAndPrune(config, backupFileName(clock()), file, keep = REMOTE_KEEP)
        when (result) {
            is UploadAndPruneResult.Committed -> BackupUploadReceipt(result.fileName, result.pruneWarning, summary.skills, summary)
        }
    }

    suspend fun testRemote(config: WebDavConfig): Result<Unit> = webDav.test(config)

    suspend fun listRemote(config: WebDavConfig): List<RemoteBackup> = webDav.list(config)

    suspend fun downloadRemote(config: WebDavConfig, selected: RemoteBackup): ByteArray {
        val current = webDav.list(config).singleOrNull { it == selected }
            ?: throw BackupValidationException("所选远程备份已变化，请刷新列表后重试")
        return webDav.download(config, current).also(::requireBoundedPackage)
    }

    suspend fun stageLocalRestore(input: InputStream, password: CharArray? = null): PendingRestoreMetadata =
        stageLocalRestore(UUID.randomUUID().toString(), input, password)

    suspend fun stageLocalRestore(
        operationId: String,
        input: InputStream,
        password: CharArray? = null,
    ): PendingRestoreMetadata =
        withSpool { root ->
            pendingStore.begin(operationId)
            val path = root.resolve("import.iwb")
            java.nio.file.Files.newOutputStream(path).use { output -> BackupStreams.copy(input, output, BackupStreams.MAX_WIRE_BYTES) }
            stageValidatedFile(operationId, path, password, root)
        }

    suspend fun stageRemoteRestore(
        config: WebDavConfig,
        selected: RemoteBackup,
        password: CharArray? = null,
    ): PendingRestoreMetadata = stageRemoteRestore(UUID.randomUUID().toString(), config, selected, password)

    suspend fun stageRemoteRestore(
        operationId: String,
        config: WebDavConfig,
        selected: RemoteBackup,
        password: CharArray? = null,
    ): PendingRestoreMetadata = withSpool { root ->
        pendingStore.begin(operationId)
        val current = webDav.list(config).singleOrNull { it == selected }
            ?: throw BackupValidationException("所选备份已变化，请刷新列表")
        val path = root.resolve("download.iwb")
        webDav.downloadTo(config, current, path)
        stageValidatedFile(operationId, path, password, root)
    }

    internal suspend fun stageSyncPackageFile(
        operationId: String,
        packageFile: Path,
        password: CharArray?,
        verify: (ValidatedBackup) -> Unit = {},
    ): PendingRestoreMetadata = withSpool { root ->
        val path = packageFile.toAbsolutePath().normalize()
        FileRestoreJournal.rejectSymlinkAncestors(path)
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.size(path) !in 1..MAX_SYNC_PACKAGE_BYTES) {
            throw BackupValidationException("同步包文件或大小无效")
        }
        pendingStore.begin(operationId)
        try {
            stageValidatedFile(operationId, path, password, root) { validated ->
                if (validated.manifest.formatVersion != 3 || !validated.manifest.encrypted || validated.manifest.layers == null) {
                    throw BackupValidationException("同步需要加密的第 3 版分层备份包")
                }
                verify(validated)
            }.also { Files.delete(path) }
        } catch (error: Throwable) {
            runCatching { pendingStore.cancel(operationId) }
            throw error
        }
    }

    private suspend fun stageValidatedFile(
        operationId: String,
        path: Path,
        password: CharArray?,
        root: Path,
        verify: (ValidatedBackup) -> Unit = {},
    ): PendingRestoreMetadata {
        val owned = password?.copyOf()
        var opened: ValidatedBackup? = null
        try {
            val summary = try {
                runInterruptible { opened = codec.decodeFile(path, owned, root) }
                val validated = checkNotNull(opened)
                verify(validated)
                dataSource.validateStaged(validated)
                BackupResultSummary(validated.manifest.layers.orEmpty(), validated.manifest.skipped, skills = validated.manifest.skills?.summary)
            } finally { opened?.close() }
            return runInterruptible { pendingStore.stageFile(operationId, path, owned) }.copy(summary = summary)
        } finally { owned?.fill('\u0000') }
    }

    fun stageValidated(packageBytes: ByteArray, password: CharArray? = null): PendingRestoreMetadata {
        return stageValidated(UUID.randomUUID().toString(), packageBytes, password)
    }

    fun stageValidated(operationId: String, packageBytes: ByteArray, password: CharArray? = null): PendingRestoreMetadata {
        requireBoundedPackage(packageBytes)
        return kotlinx.coroutines.runBlocking(Dispatchers.IO) {
            stageLocalRestore(operationId, packageBytes.inputStream(), password)
        }
    }

    suspend fun discardPendingRestore(operationId: String) = withContext(Dispatchers.IO) {
        pendingStore.cancel(operationId)
    }

    suspend fun authorizePendingRestore(operationId: String) = withContext(Dispatchers.IO) {
        pendingStore.authorize(operationId)
    }

    private fun validatedPassword(options: BackupExportOptions): CharArray? {
        val encryptionRequired = options.encryptPackage || options.includeSecrets
        if (!encryptionRequired) return null
        val password = options.password ?: throw BackupValidationException("加密备份必须设置备份密码")
        val confirmation = options.passwordConfirmation ?: throw BackupValidationException("加密备份必须确认备份密码")
        if (password.isEmpty() || confirmation.isEmpty()) throw BackupValidationException("备份密码不能为空")
        var difference = password.size xor confirmation.size
        val length = maxOf(password.size, confirmation.size)
        for (index in 0 until length) {
            difference = difference or ((password.getOrNull(index)?.code ?: 0) xor
                (confirmation.getOrNull(index)?.code ?: 0))
        }
        if (difference != 0) throw BackupValidationException("两次输入的备份密码不一致")
        return password.copyOf()
    }

    private fun readBounded(input: InputStream): ByteArray {
        val output = WipeableByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                if (output.size().toLong() + count > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
                    throw BackupValidationException("本地备份包超过 16 MiB 安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
                }
                output.write(buffer, 0, count)
            }
            val result = output.toByteArray()
            try {
                requireBoundedPackage(result)
                return result
            } catch (error: Throwable) {
                result.fill(0)
                throw error
            }
        } finally {
            buffer.fill(0)
            output.wipe()
        }
    }

    private fun requireBoundedPackage(bytes: ByteArray) {
        if (bytes.isEmpty()) throw BackupValidationException("备份包大小无效")
        if (bytes.size.toLong() > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
            throw BackupValidationException("备份包大小无效", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
    }

    private fun backupFileName(timestamp: Long): String =
        "infinity_backup_${timestamp.toString().padStart(13, '0')}.iwb"

    companion object {
        val CANONICAL_CONTENT = setOf(BackupContent.DATABASE, BackupContent.PREFERENCES, BackupContent.FILES)
        internal const val MAX_SYNC_PACKAGE_BYTES = 512L * 1024 * 1024
        const val REMOTE_KEEP = 5
        private val spoolMutex = kotlinx.coroutines.sync.Mutex()

        private fun createDataSource(context: Context): BackupDataSource {
            val app = context.applicationContext as InfinityApplication
            val restoreBase = requireNotNull(ContextCompat.getNoBackupFilesDir(app))
                .resolve("backup-restore-runtime-v1").also { it.mkdirs() }.toPath()
            return RoomBackupDataSource(
                database = app.database,
                preferences = AndroidTransactionalBackupPreferenceStore(app),
                secrets = AndroidTransactionalBackupSecretStore(app, app.secretStore),
                trustedSourceBases = appBackupSourceBases(app.filesDir),
                trustedRestoreBase = restoreBase,
                appVersion = BuildConfig.VERSION_NAME,
                configurationRevision = ProviderConfigurationRevision::current,
                journalAuthenticator = AndroidRestoreJournalAuthenticator(),
                userSkillsRoot = app.filesDir.resolve("agent_skills").toPath(),
                avatarRoot = app.filesDir.resolve("avatars").toPath(),
                portraitRoot = StoryPortraitStore.directoryIn(app.filesDir).toPath(),
                embeddingSpaceKey = { app.embeddingClient.vectorSpaceKey() },
            )
        }
    }
}
