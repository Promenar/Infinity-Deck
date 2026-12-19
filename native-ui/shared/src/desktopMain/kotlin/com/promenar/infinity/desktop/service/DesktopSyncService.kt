package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.backup.*
import com.promenar.infinity.data.local.db.*
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.engine.*
import com.promenar.infinity.data.sync.protocol.*
import com.promenar.infinity.data.sync.transport.*
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.utils.AtomicFileOps
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

enum class DesktopSyncLayer { CORE_SETTINGS, LIBRARY_AND_KG, SESSIONS_AND_THEATER, KEYCHAIN_SECRETS, RECORDINGS }
enum class DesktopSyncMode { SEND, RECEIVE, OFFLINE_IDBK }
enum class DesktopSyncImportMode { IMPORT_AS_NEW, OVERWRITE_CONFIRMED }
data class DesktopSyncTransferProgress(val transferredBytes: Long, val totalBytes: Long, val bytesPerSecond: Long, val phase: String)
data class DesktopSyncState(val mode: DesktopSyncMode = DesktopSyncMode.SEND,
    val selectedLayers: Set<DesktopSyncLayer> = DesktopSyncLayer.entries.toSet(), val estimatedBytes: Map<DesktopSyncLayer, Long> = emptyMap(),
    val lanAddress: String? = null, val port: Int? = null, val securityCode6Digit: String? = null,
    val spkiFingerprintShort: String? = null, val qrMatrix: Array<BooleanArray>? = null, val qrPayloadUri: String? = null,
    val expiresAtEpochMs: Long? = null, val transferProgress: DesktopSyncTransferProgress? = null,
    val statusMessage: String = "就绪", val errorMessage: String? = null, val isActive: Boolean = false,
    val awaitingSecurityCodeConfirmation: Boolean = false) {
    override fun toString(): String = "DesktopSyncState(mode=$mode, isActive=$isActive)"
}
@Serializable
internal data class DesktopArchiveFile(val entry: String, val category: String, val relativePath: String)

class DesktopSyncService internal constructor(
    private val paths: DesktopAppPaths, private val db: InfinityDatabase, private val secrets: SecretStore,
    private val settings: DesktopSettingsStore, private val providers: DesktopProviderStore,
    private val lan: DesktopSyncLanProvider = DesktopSyncLanProvider(),
    private val addresses: (() -> List<InetAddress>)? = null,
    private val dialer: SyncNetworkDialer? = null,
    private val beforeRestore: suspend () -> Unit = {},
    private val afterRestore: suspend () -> Unit = {},
    private val onRestoreSettled: suspend () -> Unit = {},
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow(DesktopSyncState())
    val state: StateFlow<DesktopSyncState> = mutable.asStateFlow()
    private val operations = Mutex()
    private val lifecycle = Mutex()
    private var activeJob: Job? = null
    @Volatile private var resources: SyncResources? = null
    private var confirmation: CompletableDeferred<String>? = null
    private val confirmationLock = Any()

    fun toggleLayer(layer: DesktopSyncLayer) {
        check(!mutable.value.isActive) { "同步进行中不能更改层选择" }
        require(layer != DesktopSyncLayer.CORE_SETTINGS) { "核心设置层为 v3 归档必选层" }
        mutable.update { it.copy(selectedLayers = if (layer in it.selectedLayers) it.selectedLayers - layer else it.selectedLayers + layer) }
    }
    suspend fun refreshEstimates() = withContext(Dispatchers.IO) {
        val rows = readTables()
        val index = BackupLayerPolicy.Index(rows)
        val estimates = DesktopSyncLayer.entries.associateWith { 0L }.toMutableMap()
        rows.forEach { (table, records) -> records.forEach { row ->
            val layer = desktopLayer(index.layer(table, row)); estimates[layer] = estimates.getValue(layer) + row.toString().encodeToByteArray().size
        } }
        estimates[DesktopSyncLayer.CORE_SETTINGS] = estimates.getValue(DesktopSyncLayer.CORE_SETTINGS) + listOf("desktop-settings.json", "providers.json", "usage-records.json").sumOf { paths.dataDir.resolve(it).length() }
        estimates[DesktopSyncLayer.RECORDINGS] = safeFiles(paths.recordingsDir).sumOf { it.length() }
        // 只估算凭据长度，不将凭据加入 UI 快照。
        estimates[DesktopSyncLayer.KEYCHAIN_SECRETS] = eligibleSecrets().sumOf { id -> val value = secrets.get(id); try { value?.size?.toLong() ?: 0L } finally { value?.fill(0) } }
        mutable.update { it.copy(estimatedBytes = estimates) }
    }

    suspend fun startLanSendSession() = lifecycle.withLock {
        require(activeJob?.isActive != true) { "已有同步会话" }
        mutable.update { it.copy(mode = DesktopSyncMode.SEND, isActive = true, statusMessage = "正在准备加密归档", errorMessage = null) }
        activeJob = scope.launch {
            operations.withLock { sessionOperation {
                val directory = Files.createTempDirectory(paths.syncStagingDir.toPath(), "desktop-send-")
                val key = syncRandomBytes(32)
                val password = syncPassword(key)
                try {
                    val archive = directory.resolve("transfer.idbk")
                    val summary = exportArchive(archive, password)
                    SyncEphemeralTls.create().use { tls ->
                        SyncResources().use { owned ->
                            resources = owned
                            val listener = SyncPeerListener(tls, addresses?.invoke() ?: lan.snapshot().addresses, SyncEndpointType.LAN, owned, System::currentTimeMillis)
                            require(listener.endpoints.isNotEmpty()) { "没有可用的局域网 IPv4 地址" }
                            val token = syncRandomBytes(16)
                            try { SyncQrPayload.create(tls.fingerprint, token, listener.endpoints).use { qr ->
                                val deadline = System.currentTimeMillis() + 300_000
                                val offer = SyncOffer(1, 3, SyncOffer.SNAPSHOT_REPLACE, setOf("chunk_resume_v1"),
                                    SyncScope(summary.layers.keys, summary.layers, false), checkNotNull(summary.manifestDigest), hash(archive), Files.size(archive), "Infinity Deck macOS")
                                mutable.update { it.copy(lanAddress = listener.endpoints.first().host, port = listener.endpoints.first().port,
                                    qrPayloadUri = qr.encode(), qrMatrix = DesktopSyncQrCodec.encodeQrMatrix(qr, 512), expiresAtEpochMs = deadline,
                                    spkiFingerprintShort = hex(tls.fingerprint).take(16), statusMessage = "等待另一台设备扫码；配对后核对六位码") }
                                SyncTransferEngine(System::currentTimeMillis).send(qr, listener, deadline, offer, archive, key,
                                    { code -> mutable.update { it.copy(securityCode6Digit = code.filter(Char::isDigit), statusMessage = "请在接收端核对六位码") } }, ::progress)
                            } } finally { token.fill(0) }
                        }
                    }
                } finally { key.fill(0); password.fill('\u0000'); BackupStreams.deleteTree(directory) }
            } }
        }
    }

    suspend fun connectAndReceiveFromPeer(qrPayloadOrUri: String, targetMode: DesktopSyncImportMode) = lifecycle.withLock {
        require(activeJob?.isActive != true) { "已有同步会话" }
        mutable.update { it.copy(mode = DesktopSyncMode.RECEIVE, isActive = true, statusMessage = "正在连接发送端", errorMessage = null) }
        activeJob = scope.launch { operations.withLock { sessionOperation {
            DesktopSyncQrCodec.parse(qrPayloadOrUri.trim()).use { qr ->
                SyncResources().use { owned ->
                    resources = owned
                    val directory = Files.createTempDirectory(paths.syncStagingDir.toPath(), "desktop-receive-")
                    try {
                        SyncTransferEngine(System::currentTimeMillis).receive(qr, dialer ?: lan.dialer, owned,
                            System.currentTimeMillis() + minOf(qr.ttlSeconds * 1000L, 300_000L), directory,
                            confirm = { _, code, until ->
                                val pending = CompletableDeferred<String>()
                                synchronized(confirmationLock) { confirmation = pending }
                                mutable.update { it.copy(securityCode6Digit = code.filter(Char::isDigit), awaitingSecurityCodeConfirmation = true,
                                    expiresAtEpochMs = until, statusMessage = "请核对发送端六位码后确认") }
                                try {
                                    val entered = withTimeout((until - System.currentTimeMillis()).coerceAtLeast(1)) { pending.await() }
                                    require(MessageDigest.isEqual(entered.encodeToByteArray(), code.filter(Char::isDigit).encodeToByteArray())) { "六位核对码不匹配，已中止传输" }
                                } finally { synchronized(confirmationLock) { confirmation = null }; mutable.update { it.copy(awaitingSecurityCodeConfirmation = false) } }
                            }, progress = ::progress,
                            stage = { file, password, offer ->
                                DesktopEncryptedBackupReader.read(file, password, paths.syncStagingDir.toPath()).use { backup ->
                                    require(backup.manifestDigest == offer.manifestDigest && backup.manifest.layers == offer.scope.statistics && !offer.scope.includesBuiltInProxy) { "同步清单与发送范围不一致" }
                                    restoreArchive(backup, targetMode)
                                }
                            })
                    } finally { BackupStreams.deleteTree(directory) }
                }
            }
        } } }
    }

    fun confirmSecurityCode(code: String) {
        require(Regex("[0-9]{6}").matches(code)) { "请输入六位数字核对码" }
        synchronized(confirmationLock) { checkNotNull(confirmation) { "当前没有待确认的配对" }.complete(code) }
    }
    suspend fun stopActiveSession() = lifecycle.withLock {
        resources?.close()
        synchronized(confirmationLock) { confirmation?.cancel(); confirmation = null }
        activeJob?.cancelAndJoin(); activeJob = null; resources = null
        mutable.update { it.copy(isActive = false, qrPayloadUri = null, qrMatrix = null, securityCode6Digit = null,
            awaitingSecurityCodeConfirmation = false, statusMessage = "同步已停止") }
    }
    suspend fun exportOfflineIdbk(destinationFile: String, passphrase: CharArray) = operations.withLock {
        withContext(Dispatchers.IO) {
            require(passphrase.isNotEmpty()) { "加密归档需要非空口令" }
            val password = passphrase.copyOf()
            try {
                mutable.update { it.copy(mode = DesktopSyncMode.OFFLINE_IDBK, errorMessage = null, statusMessage = "正在导出加密归档") }
                exportArchive(File(destinationFile).toPath(), password)
                mutable.update { it.copy(statusMessage = "加密归档已导出") }
            } finally { password.fill('\u0000') }
        }
    }
    suspend fun importOfflineIdbk(sourceFile: String, passphrase: CharArray, targetMode: DesktopSyncImportMode) = operations.withLock {
        withContext(Dispatchers.IO) {
            val password = passphrase.copyOf()
            try {
                mutable.update { it.copy(mode = DesktopSyncMode.OFFLINE_IDBK, errorMessage = null, statusMessage = "正在校验归档") }
                DesktopEncryptedBackupReader.read(File(sourceFile).toPath(), password, paths.syncStagingDir.toPath()).use { restoreArchive(it, targetMode) }
                mutable.update { it.copy(statusMessage = "归档已恢复") }
            } finally { password.fill('\u0000') }
        }
    }

    private suspend fun exportArchive(target: Path, password: CharArray): BackupResultSummary {
        val selected = mutable.value.selectedLayers
        val directory = Files.createTempDirectory(paths.syncStagingDir.toPath(), "desktop-snapshot-")
        val sensitive = mutableListOf<ByteArray>()
        val secretCopies = linkedMapOf<SecretId, ByteArray>()
        try {
            val entries = mutableListOf<BackupSourceEntry>()
            val rows = readTables()
            val index = BackupLayerPolicy.Index(rows)
            rows.forEach { (table, tableRows) ->
                val partitions = BackupLayer.entries.filter { layer -> layer != BackupLayer.SECRETS && BackupLayerPolicy.tableLayer(table, layer) == layer && desktopLayer(layer) in selected }
                if (partitions.isNotEmpty()) entries += BackupDatabaseRows.writePartitioned(tableRows.asSequence(), directory, table, partitions) { index.layer(table, it) }
            }
            val files = mutableListOf<DesktopArchiveFile>()
            fun file(source: File, category: String, relative: String) {
                val id = UUID.randomUUID().toString()
                val layer = if (category == "recording") BackupLayer.KNOWLEDGE else BackupLayer.CORE
                val entry = "files/$id"
                val copy = directory.resolve(id)
                Files.copy(source.toPath(), copy)
                entries += BackupSourceEntry(entry, layer, BackupBlob.File(copy))
                files += DesktopArchiveFile(entry, category, relative)
            }
            if (DesktopSyncLayer.RECORDINGS in selected) safeFiles(paths.recordingsDir).forEach { file(it, "recording", paths.recordingsDir.toPath().relativize(it.toPath()).toString()) }
            val preferenceEntries = mutableListOf(
                BackupPreferenceEntry("desktop", "settings", desktopJson.encodeToString(settings.state.value)),
                BackupPreferenceEntry("desktop", "providers", desktopJson.encodeToString(providers.state.value)),
                BackupPreferenceEntry("desktop", "files", desktopJson.encodeToString(files)),
                BackupPreferenceEntry("settings", "theme_mode", if (settings.state.value.followSystemTheme) "SYSTEM" else if (settings.state.value.darkMode) "DARK" else "LIGHT"),
            )
            val preferences = BackupPreferenceSnapshot(preferenceEntries, providers.state.value.providers.map { it.id }.toSet())
            val preferenceBytes = desktopJson.encodeToString(preferences).encodeToByteArray()
            entries += BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes(preferenceBytes))
            if (DesktopSyncLayer.KEYCHAIN_SECRETS in selected) {
                eligibleSecrets().forEach { id -> secrets.get(id)?.let { secretCopies[id] = it } }
                // 向 Android 使用同一密钥目录名称；桌面恢复时转换回本机固定命名键。
                val mapped = secretCopies.map { (id, bytes) ->
                    val providerId = id.value.removePrefix("desktop_provider_key_").takeIf { id.value.startsWith("desktop_provider_key_") }
                    SecretBackupEntry((providerId?.let(SecretCatalog::providerApiKey) ?: id).value, Base64.getEncoder().encodeToString(bytes))
                }
                val bytes = desktopJson.encodeToString(mapped).encodeToByteArray().also(sensitive::add)
                entries += BackupSourceEntry("secrets.json", BackupLayer.SECRETS, BackupBlob.Bytes(bytes))
            }
            val layers = entries.mapNotNull { it.layer }.toSet() + BackupLayer.CORE +
                if (DesktopSyncLayer.KEYCHAIN_SECRETS in selected) setOf(BackupLayer.SECRETS) else emptySet()
            val snapshot = BackupSnapshot(databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION, appVersion = "macOS-M4",
                layers = layers, streamEntries = entries, includesBuiltInProxy = false)
            var summary: BackupResultSummary? = null
            AtomicFileOps.writeAtomically(target.toFile()) { output -> summary = DefaultBackupPackageCodec().encodeTo(snapshot,
                BackupOptions(setOf(BackupContent.DATABASE, BackupContent.PREFERENCES, BackupContent.FILES, BackupContent.SECRETS),
                    includeSecrets = BackupLayer.SECRETS in layers, password = password, encryptPackage = true), output) }
            return checkNotNull(summary)
        } finally { sensitive.forEach { it.fill(0) }; secretCopies.values.forEach { it.fill(0) }; BackupStreams.deleteTree(directory) }
    }

    private suspend fun restoreArchive(backup: ValidatedBackup, mode: DesktopSyncImportMode) {
        beforeRestore()
        var failure: Throwable? = null
        try {
            val preferences = desktopJson.decodeFromString<BackupPreferenceSnapshot>(backup.blobs.getValue("preferences.json").open().use { it.readBytes().decodeToString() })
            fun preference(key: String) = preferences.entries.lastOrNull { it.namespace == "desktop" && it.key == key }?.value
            val incomingProviders = preference("providers")?.let { desktopJson.decodeFromString<DesktopProvidersSnapshot>(it) }
            val incomingSettings = preference("settings")?.let { desktopJson.decodeFromString<DesktopSettingsState>(it) }
            val archiveFiles = preference("files")?.let { desktopJson.decodeFromString<List<DesktopArchiveFile>>(it) }.orEmpty()
            val tableNames = readTables().keys
            val tables = backup.blobs.filterKeys { it.startsWith("database/") }.entries.groupBy { it.key.split('/')[1] }
                .mapValues { (_, parts) -> BackupDatabaseRows.read(parts.sortedBy { it.key }.map { it.value }) }
            require(tables.keys.all { it in tableNames }) { "归档包含当前桌面数据库不支持的表" }
            val mappings = linkedMapOf<String, String>()
            if (mode == DesktopSyncImportMode.IMPORT_AS_NEW) {
                tables.forEach { (table, rows) -> val key = primaryKey(table); rows.forEach { row ->
                    (row[key] as? JsonPrimitive)?.takeIf { it.isString && !it.content.startsWith("__") }?.content?.let { mappings.putIfAbsent(it, UUID.randomUUID().toString()) }
                } }
                incomingProviders?.providers?.forEach { provider -> mappings.putIfAbsent(provider.id, UUID.randomUUID().toString()); provider.models.forEach { mappings.putIfAbsent(it.id, UUID.randomUUID().toString()) } }
            }
            fun remap(element: JsonElement): JsonElement = when (element) {
                is JsonObject -> JsonObject(element.map { (key, value) -> (mappings[key] ?: key) to remap(value) }.toMap())
                is JsonArray -> JsonArray(element.map(::remap))
                is JsonPrimitive -> if (!element.isString) element else JsonPrimitive(mappings[element.content] ?: element.content)
                else -> element
            }
            fun remapRow(row: JsonObject): JsonObject = JsonObject(row.mapValues { (_, value) ->
                if (value is JsonPrimitive && value.isString && (value.content.startsWith("{") || value.content.startsWith("["))) {
                    runCatching { JsonPrimitive(remap(desktopJson.parseToJsonElement(value.content)).toString()) }.getOrDefault(value)
                } else remap(value)
            })
            val restoredProviders = incomingProviders?.let { incoming ->
                incoming.copy(providers = incoming.providers.map { p -> p.copy(id = mappings[p.id] ?: p.id, models = p.models.map { m -> m.copy(id = mappings[m.id] ?: m.id) }) },
                    defaultModelId = incoming.defaultModelId?.let { mappings[it] ?: it })
            }
            val filesBefore = linkedMapOf<File, ByteArray?>()
            val secretsBefore = linkedMapOf<SecretId, ByteArray?>()
            fun writeFile(file: File, bytes: ByteArray) { filesBefore.putIfAbsent(file, if (file.isFile) file.readBytes() else null); AtomicFileOps.writeBytesAtomically(file, bytes) }
            try {
                db.runInDatabaseTransaction {
                    db.executeBoundSql("PRAGMA defer_foreign_keys = ON")
                    if (mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED) {
                        val old = readTables()
                        val index = BackupLayerPolicy.Index(old)
                        insertOrder(tableNames).asReversed().forEach { table ->
                            if (table in tables) old.getValue(table).filter { index.layer(table, it) in backup.manifest.layers.orEmpty() }.forEach { row ->
                                val key = primaryKey(table)
                                db.executeBoundSql("DELETE FROM `$table` WHERE `$key` = ?", arrayOf(sqlValue(row.getValue(key))))
                            }
                        }
                    }
                    insertOrder(tableNames).filter { it in tables }.forEach { table ->
                        val columns = columns(table)
                        tables.getValue(table).forEach { source ->
                            var row = remapRow(source)
                            if (table == "story_runs") row = JsonObject(row + mapOf("status" to JsonPrimitive("CANCELLED"), "active_slot" to JsonNull, "owner_token" to JsonNull))
                            if (table == "sessions") row = JsonObject(row + mapOf("loop_status" to JsonPrimitive("idle"), "approval_request" to JsonNull,
                                "pending_intervention" to JsonNull, "workspace_path" to JsonNull, "workspace_id" to JsonNull))
                            if (table == "player_personas" && mode == DesktopSyncImportMode.IMPORT_AS_NEW) row = JsonObject(row + ("default_slot" to JsonNull))
                            val keys = row.keys.filter { it in columns }
                            require(keys.isNotEmpty()) { "数据库行缺少可恢复字段" }
                            val marks = keys.joinToString { "?" }
                            db.executeBoundSql("INSERT ${if (mode == DesktopSyncImportMode.IMPORT_AS_NEW) "OR IGNORE " else ""}INTO `$table` (${keys.joinToString { "`$it`" }}) VALUES ($marks)", keys.map { sqlValue(row.getValue(it)) }.toTypedArray())
                        }
                    }
                    require(!db.withReadSql("PRAGMA foreign_key_check") { it.step() }) { "恢复后数据库引用不完整，已回滚" }
                    if (incomingSettings != null && mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED) writeFile(paths.dataDir.resolve("desktop-settings.json"), desktopJson.encodeToString(incomingSettings.copy(workspaceRootPath = settings.state.value.workspaceRootPath, defaultShell = settings.state.value.defaultShell)).encodeToByteArray())
                    if (restoredProviders != null) {
                        val merged = if (mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED) restoredProviders else providers.state.value.copy(providers = providers.state.value.providers + restoredProviders.providers)
                        writeFile(paths.dataDir.resolve("providers.json"), desktopJson.encodeToString(merged).encodeToByteArray())
                    }
                    archiveFiles.forEach { item ->
                        require(item.category == "recording" && item.entry.startsWith("files/")) { "不支持的桌面文件类别" }
                        val relative = item.relativePath.split('/')
                        require(relative.isNotEmpty() && relative.none { it.isBlank() || it == "." || it == ".." || '\\' in it }) { "归档文件路径无效" }
                        val root = paths.recordingsDir.canonicalFile
                        val file = root.resolve(item.relativePath).canonicalFile
                        require(file.toPath().startsWith(root.toPath())) { "归档文件超出录音目录" }
                        require(mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED || !file.exists()) { "录音标识冲突，请选择确认覆盖后恢复" }
                        writeFile(file, backup.blobs.getValue(item.entry).open().use { it.readBytes() })
                    }
                    backup.secrets.forEach { (sourceId, value) ->
                        val provider = incomingProviders?.providers?.firstOrNull { SecretCatalog.providerApiKey(it.id) == sourceId }
                        val id = if (provider != null) providers.keyId(mappings[provider.id] ?: provider.id) else sourceId
                        require(provider != null || SecretCatalog.isBackupEligible(id, preferences.providerIds)) { "归档包含不允许恢复的密钥类型" }
                        require(mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED || !secrets.contains(id)) { "密钥标识冲突，已保留现有密钥" }
                        secretsBefore[id] = secrets.get(id); secrets.put(id, value)
                    }
                }
            } catch (failure: Throwable) {
                withContext(NonCancellable + Dispatchers.IO) {
                    filesBefore.entries.toList().asReversed().forEach { (file, original) -> runCatching { if (original == null) Files.deleteIfExists(file.toPath()) else AtomicFileOps.writeBytesAtomically(file, original) }.onFailure(failure::addSuppressed) }
                    secretsBefore.forEach { (id, value) -> runCatching { if (value == null) secrets.remove(id) else secrets.put(id, value) }.onFailure(failure::addSuppressed) }
                }
                throw failure
            } finally { filesBefore.values.forEach { it?.fill(0) }; secretsBefore.values.forEach { it?.fill(0) } }
            providers.reload()
            if (incomingSettings != null && mode == DesktopSyncImportMode.OVERWRITE_CONFIRMED) settings.update { incomingSettings.copy(workspaceRootPath = it.workspaceRootPath, defaultShell = it.defaultShell) }
            afterRestore()
        } catch (error: Throwable) {
            failure = error
            throw error
        } finally {
            try {
                withContext(NonCancellable + Dispatchers.IO) { onRestoreSettled() }
            } catch (error: Throwable) {
                val original = failure
                if (original == null) throw error
                if (original !== error) original.addSuppressed(error)
            }
        }
    }

    private suspend fun readTables(): Map<String, List<JsonObject>> = db.runInDatabaseTransaction {
        val tables = db.withReadSql("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name") { rows -> buildList { while (rows.step()) add(rows.getString(0)) } }
            // 旧桌面归档会重置会话运行态，交互账本随正式的 Room 分层归档传输。
            .filterNot { it == BackupLayerPolicy.TOOL_LEDGER_TABLE }
            .filter { name -> name.matches(Regex("[a-z_]+")) && BackupLayer.entries.any { BackupLayerPolicy.tableLayer(name, it) != null } }
        insertOrder(tables.toSet()).associateWith { table ->
            val columns = columns(table)
            val projection = columns.joinToString { "CASE WHEN typeof(`$it`) = 'blob' THEN hex(`$it`) ELSE `$it` END, typeof(`$it`)" }
            db.withReadSql("SELECT $projection FROM `$table`") { rows -> buildList {
                while (rows.step()) add(JsonObject(columns.mapIndexed { index, name ->
                    val cell = index * 2
                    name to when (rows.getString(cell + 1)) {
                        "null" -> JsonNull; "integer" -> JsonPrimitive(rows.getLong(cell)); "real" -> JsonPrimitive(rows.getDouble(cell))
                        "blob" -> JsonPrimitive(Base64.getEncoder().encodeToString(rows.getString(cell).chunked(2).map { it.toInt(16).toByte() }.toByteArray()))
                        else -> JsonPrimitive(rows.getString(cell))
                    }
                }.toMap()))
            } }
        }
    }
    private suspend fun columns(table: String): List<String> = db.withReadSql("PRAGMA table_info(`$table`)") { rows -> buildList { while (rows.step()) add(rows.getString(1)) } }
    private suspend fun primaryKey(table: String): String = db.withReadSql("PRAGMA table_info(`$table`)") { rows -> var key: String? = null; while (rows.step()) if (rows.getInt(5) == 1) key = rows.getString(1); checkNotNull(key) { "备份表缺少主键" } }
    private fun sqlValue(value: JsonElement): Any? = when { value == JsonNull -> null; value !is JsonPrimitive -> value.toString(); value.isString -> value.content; value.booleanOrNull != null -> value.boolean; value.longOrNull != null -> value.long; else -> value.double }
    private fun eligibleSecrets(): Set<SecretId> = secrets.ids().filterTo(linkedSetOf()) { id ->
        id.value.startsWith("desktop_provider_key_") || SecretCatalog.isBackupEligible(id, providers.state.value.providers.map { it.id }) && id != SecretCatalog.builtInProxyBackupSnapshot && !id.value.startsWith("tailnet_")
    }
    private fun desktopLayer(layer: BackupLayer): DesktopSyncLayer = when (layer) {
        BackupLayer.CORE -> DesktopSyncLayer.CORE_SETTINGS
        BackupLayer.SESSIONS -> DesktopSyncLayer.SESSIONS_AND_THEATER
        BackupLayer.SECRETS -> DesktopSyncLayer.KEYCHAIN_SECRETS
        BackupLayer.RECORDINGS -> DesktopSyncLayer.RECORDINGS
        else -> DesktopSyncLayer.LIBRARY_AND_KG
    }
    private fun safeFiles(root: File): List<File> = if (!root.isDirectory) emptyList() else root.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && it.canonicalFile.toPath().startsWith(root.canonicalFile.toPath()) }.toList()
    private fun progress(value: SyncProgress) { mutable.update { it.copy(transferProgress = DesktopSyncTransferProgress(value.confirmedBytes, value.totalBytes, value.bytesPerSecond, value.phase.name), statusMessage = "正在传输") } }
    private suspend fun sessionOperation(action: suspend () -> Unit) {
        try { action(); mutable.update { it.copy(statusMessage = "同步完成") } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { mutable.update { it.copy(errorMessage = "同步失败，请检查配对码、局域网、归档完整性及恢复冲突", statusMessage = "同步未完成") } }
        finally { resources?.close(); resources = null; mutable.update { it.copy(isActive = false, qrPayloadUri = null, qrMatrix = null, awaitingSecurityCodeConfirmation = false) } }
    }
    private fun hash(file: Path): String { val digest = MessageDigest.getInstance("SHA-256"); Files.newInputStream(file).use { input -> val buffer = ByteArray(65_536); while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }; return hex(digest.digest()) }
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun insertOrder(tables: Set<String>): List<String> = (ORDER.filter { it in tables } + (tables - ORDER.toSet()).sorted())
    internal suspend fun shutdown() { stopActiveSession(); scope.coroutineContext[Job]?.cancelAndJoin() }
    override fun close() { resources?.close(); scope.cancel() }
    private companion object {
        val ORDER = listOf("workspaces", "agents", "character_cards", "player_personas", "lorebooks", "lorebook_entries", "sessions", "session_participants", "messages", "story_rooms", "session_lorebooks", "story_lore_embeddings", "story_runs", "story_turn_commits", "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources", "attachments", "artifacts", "context_summaries", "tags", "document_tags", "task_nodes", "state_board_versions", "productions", "session_productions", "media_generation_tasks", "media_generation_usage", "long_term_memories", "parameter_schemes", "mcp_servers", "custom_skills", "ssh_hosts", "keychain_entries", "keychain_usage", "workspace_files", "kg_folder_settings", "kg_collections", "kg_nodes", "kg_edges", "kg_evidence", "kg_collection_members", "kg_edge_mentions", "kg_edge_validity", "kg_entity_links", "vectors", "workspace_seq", "knowledge_citations")
    }
}
