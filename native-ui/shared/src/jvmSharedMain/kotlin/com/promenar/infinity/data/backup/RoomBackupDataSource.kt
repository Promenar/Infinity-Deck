package com.promenar.infinity.data.backup

import com.promenar.infinity.data.backup.BackupLayerPolicy.TOOL_LEDGER_TABLE
import com.promenar.infinity.data.local.db.DatabaseReadRows
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.files.ResourceRegistryBackfill
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V44_IDENTITY_HASH
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.resetSessionSamplingJson
import com.promenar.infinity.data.local.db.legacyPrivateAgent
import com.promenar.infinity.data.local.db.migrateLegacyRetrievalConfig
import com.promenar.infinity.data.local.db.migrateLegacyRagOptions
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryValidation
import com.promenar.infinity.data.production.Production
import com.promenar.infinity.data.production.ProductionManifestCodec
import com.promenar.infinity.data.production.normalizeStages
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.InteractiveInputReconciler
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretMutationRevision
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.data.sync.realtime.store.rotateRealtimeReplicaAfterRestoreInTx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit.NANOSECONDS

internal const val ROOM_SCHEMA_V1_IDENTITY_HASH = "1cec46d28d19744e8cb885fe6abdfcf1"
internal const val ROOM_SCHEMA_V2_IDENTITY_HASH = "7777303c63145d5bbb9b161b38f94495"
internal const val ROOM_SCHEMA_V4_IDENTITY_HASH = "a48dd118f5212b60e657cbb257b75d92"
internal const val ROOM_SCHEMA_V19_IDENTITY_HASH = "694f9ee43b8b6fbca993a11d4a789f64"
internal const val ROOM_SCHEMA_V20_IDENTITY_HASH = "4cbc9d57e418ec09a3469f1fcdc6bac6"
internal const val ROOM_SCHEMA_V21_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V21_IDENTITY_HASH
internal const val ROOM_SCHEMA_V26_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V26_IDENTITY_HASH
internal const val ROOM_SCHEMA_V27_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V27_IDENTITY_HASH
internal const val ROOM_SCHEMA_V28_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V28_IDENTITY_HASH
internal const val ROOM_SCHEMA_V29_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V29_IDENTITY_HASH
internal const val ROOM_SCHEMA_V32_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V32_IDENTITY_HASH
internal const val ROOM_SCHEMA_V33_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V33_IDENTITY_HASH
internal const val ROOM_SCHEMA_V34_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V34_IDENTITY_HASH
internal const val ROOM_SCHEMA_V35_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V35_IDENTITY_HASH
internal const val ROOM_SCHEMA_V36_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V36_IDENTITY_HASH
internal const val ROOM_SCHEMA_V31_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V31_IDENTITY_HASH
internal const val ROOM_SCHEMA_V30_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V30_IDENTITY_HASH
internal const val ROOM_SCHEMA_V25_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V25_IDENTITY_HASH
internal const val ROOM_SCHEMA_V24_IDENTITY_HASH = com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V24_IDENTITY_HASH
internal const val ROOM_SCHEMA_V18_IDENTITY_HASH = "c32f59706ea482fd5697681569c6fdb5"

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class RoomBackupDataSource(
    private val database: InfinityDatabase,
    private val preferences: TransactionalBackupPreferenceStore,
    private val secrets: TransactionalBackupSecretStore,
    trustedSourceBases: Set<Path>,
    trustedRestoreBase: Path,
    private val appVersion: String,
    private val crashHook: RestoreCrashHook = RestoreCrashHook {},
    private val snapshotReadHook: (Path) -> Unit = {},
    private val configurationRevision: () -> Long = { 0L },
    journalAuthenticator: RestoreJournalAuthenticator,
    private val restoreFileOperations: RestoreFileOperations = SecureBackupFileOps,
    userSkillsRoot: Path? = null,
    private val avatarRoot: Path? = null,
    private val embeddingSpaceKey: () -> String? = { null },
    private val portraitRoot: Path? = null,
    private val validateProxySnapshot: ((ByteArray) -> Unit)? = platformProxyBackupValidator(),
    private val recordingsRoot: Path? = null,
) : BackupDataSource {
    private val trustedSourceBases = trustedSourceBases.map(FileRestoreJournal::requireTrustedDirectory)
    private val restoreParent = FileRestoreJournal.requireTrustedDirectory(trustedRestoreBase)
    private val journal: RestoreJournal = FileRestoreJournal(restoreParent, journalAuthenticator)
    private val json = Json {
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = false
    }
    private val productionSnapshotJson = Json { ignoreUnknownKeys = true }
    private val restoreMutex = Mutex()
    private val userSkillsDirectory = userSkillsRoot
    private val skillSnapshotter = userSkillsRoot?.let(::SkillBackupSnapshotter)
    private val skillRestore = userSkillsRoot?.let { SkillRestoreTransaction(it, restoreFileOperations, crashHook) }
    private val avatarRestore = avatarRoot?.let { SkillRestoreTransaction(it, restoreFileOperations, crashHook, "avatars") }

    private val portraitRestore = portraitRoot?.let {
        SkillRestoreTransaction(it, restoreFileOperations, crashHook, "portraits")
    }

    private fun embeddingMetadata(payload: DatabaseBackupPayload, preferences: BackupPreferenceSnapshot): BackupEmbeddingMetadata? =
        com.promenar.infinity.data.backup.embeddingMetadata(payload, preferences, runCatching(embeddingSpaceKey).getOrNull())

    private suspend fun roomBackupTables(): List<String> = INSERT_ORDER + if (database.withReadSql(
        "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'agent_rule_revisions'",
    ) { it.step() }) listOf("agent_rule_revisions") else emptyList()

    private suspend fun backupTables(): List<String> = roomBackupTables() + SftpMountBackupPolicy.TABLE

    private fun snapshotTable(table: String): String =
        if (table == SftpMountBackupPolicy.TABLE) SftpMountBackupPolicy.SOURCE_TABLE else table

    private fun snapshotProjection(table: String): String =
        if (table == SftpMountBackupPolicy.TABLE) SftpMountBackupPolicy.projection else "*"

    private suspend fun externalWorkspaceIds(): Set<String> = database.withReadSql(
        "SELECT id FROM workspaces WHERE kind IN ('shared', 'linux_home')",
    ) { rows -> buildSet { while (rows.step()) add(rows.getString(0)) } }

    private fun workspaceReferenceColumn(table: String): String? = when (table) {
        "sessions" -> "workspace_id"
        "agents" -> "default_workspace_id"
        else -> null
    }

    private fun clearExternalWorkspaceReference(table: String, row: JsonObject, externalIds: Set<String>): JsonObject {
        val column = workspaceReferenceColumn(table) ?: return row
        if (row.optionalString(column) !in externalIds) return row
        if (table != "sessions") return BackupLayerPolicy.clear(row, column)
        // 有私有根时仍保留受管根，恢复阶段会把其物理路径重写到接收端。
        val hostFields = listOf("worktree_directory") +
            if (row.optionalString("workspace_root_uuid") == null) listOf("workspace_path") else emptyList()
        return BackupLayerPolicy.clear(row, column, *hostFields.filter(row::containsKey).toTypedArray())
    }

    private fun portableSnapshotRow(table: String, row: JsonObject, externalIds: Set<String>): JsonObject? {
        if (table == WORKSPACE_TABLE && row.requiredString("id") in externalIds) return null
        return MediaQueueBackupPolicy.snapshotRow(table, clearExternalWorkspaceReference(table, row, externalIds))
    }

    private fun stripImportedExternalWorkspaces(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val rows = payload.rows(WORKSPACE_TABLE)
        val externalRows = rows.filter {
            it.requiredString("kind") in setOf(WorkspaceEntity.KIND_SHARED, WorkspaceEntity.KIND_LINUX_HOME)
        }
        if (externalRows.isEmpty()) return payload
        // 重复标识或非法路径仍属于损坏备份，避免剥离后掩盖篡改或自身矛盾的引用。
        validateUnique(payload, WORKSPACE_TABLE, "id")
        validateCompositeUnique(payload, WORKSPACE_TABLE, listOf("kind", "location"))
        externalRows.forEach { row ->
            if (!WorkspaceEntity.isValidLocation(row.requiredString("kind"), row.requiredString("location"))) {
                throw BackupValidationException("工作区记录的类型或位置无效")
            }
        }
        val externalIds = externalRows.mapTo(hashSetOf()) { it.requiredString("id") }
        return payload.copy(tables = payload.tables.mapValues { (table, entries) ->
            when {
                table == WORKSPACE_TABLE -> BackupDatabaseRows.select(entries) { it.requiredString("id") !in externalIds }
                workspaceReferenceColumn(table) != null -> BackupDatabaseRows.map(entries) {
                    clearExternalWorkspaceReference(table, it, externalIds)
                }
                else -> entries
            }
        })
    }

    override suspend fun estimate(): Map<BackupLayer, BackupLayerStats> = withContext(Dispatchers.IO) {
        val counts = BackupLayer.entries.associateWith { 0 }.toMutableMap()
        val bytes = BackupLayer.entries.associateWith { 0L }.toMutableMap()
        val avatars = mutableSetOf<String>()
        val portraits = mutableSetOf<Path>()
        val snapshotRoots = mutableMapOf<String, SnapshotRoot>()
        val managedPortraits = portraitRoot?.let { com.promenar.infinity.data.story.catalog.StoryPortraitPaths(it.toFile()) }
        val job = kotlin.coroutines.coroutineContext
        database.runInDatabaseTransaction {
            backupTables().forEach { table ->
                job.ensureActive()
                val source = snapshotTable(table)
                val columns = database.withReadSql("PRAGMA table_info(`$source`)") { cursor ->
                    buildList { while (cursor.step()) add(cursor.getString(1)) }
                }.filter { table != SftpMountBackupPolicy.TABLE || it in snapshotProjection(table).split(", ") }
                val rowBytes = estimateRowBytes(columns)
                val layer = estimateLayerSql(table)
                val selection = mediaSnapshotRowsSql(table, null).substringBefore(" ORDER BY")
                val predicates = listOfNotNull(
                    selection.removePrefix(" WHERE ").takeIf(String::isNotBlank),
                    "kind NOT IN ('shared', 'linux_home')".takeIf { table == WORKSPACE_TABLE },
                )
                val where = predicates.joinToString(" AND ") { "($it)" }.let { if (it.isEmpty()) "" else " WHERE $it" }
                database.withReadSql(
                    "SELECT ($layer) AS estimate_layer, COUNT(*), COALESCE(SUM($rowBytes), 0) FROM `$source`$where GROUP BY estimate_layer",
                ) { cursor ->
                    while (cursor.step()) {
                        val tier = BackupLayer.valueOf(cursor.getString(0))
                        counts[tier] = counts.getValue(tier) + cursor.getInt(1)
                        bytes[tier] = bytes.getValue(tier) + cursor.getLong(2)
                    }
                }
                if (table == FILE_TABLE) {
                    // 文件登记可能已经失效，仅读取定位字段，并沿用原先的可信根及大小核验。
                    val filter = if (where.isEmpty()) " WHERE is_directory = 0" else "$where AND is_directory = 0"
                    database.withReadSql(
                        "SELECT physical_root_path, materialized_path, size_bytes, ($layer), ($rowBytes) FROM `$source`$filter",
                    ) { cursor ->
                        while (cursor.step()) {
                            job.ensureActive()
                            val row = JsonObject(mapOf(
                                "physical_root_path" to JsonPrimitive(cursor.getString(0)),
                                "materialized_path" to JsonPrimitive(cursor.getString(1)),
                                "size_bytes" to JsonPrimitive(cursor.getLong(2)),
                            ))
                            val tier = BackupLayer.valueOf(cursor.getString(3))
                            val fileBytes = estimateWorkspaceFileBytes(row, snapshotRoots)
                            if (fileBytes == null) {
                                counts[tier] = counts.getValue(tier) - 1
                                bytes[tier] = bytes.getValue(tier) - cursor.getLong(4)
                            } else bytes[tier] = bytes.getValue(tier) + fileBytes
                        }
                    }
                }
                val referenceColumns = when (table) {
                    "agents", "player_personas" -> listOf("avatar_path")
                    "story_rooms" -> listOf("player_avatar_path")
                    "character_cards" -> listOf("avatar_path", "raw_extensions_json")
                    "session_participants" -> listOf("avatar_path", "character_snapshot_json")
                    "story_scene_assets", "session_scene_assets" -> listOf("manifest_json")
                    else -> emptyList()
                }
                val selectedReferences = if (managedPortraits == null) referenceColumns.filter { it.endsWith("avatar_path") }
                    else referenceColumns
                if (selectedReferences.isNotEmpty()) {
                    database.withReadSql("SELECT ${selectedReferences.joinToString()} FROM `$source`$where") { cursor ->
                        while (cursor.step()) {
                            job.ensureActive()
                            val row = cursorRow(cursor, table, selectedReferences)
                            AvatarBackupFiles.reference(table, row)?.let(avatars::add)
                            if (managedPortraits != null) PortraitBackupFiles.collectReferencedFiles(table, row, managedPortraits, portraits)
                        }
                    }
                }
            }
        }
        val pref = sanitizePreferences(preferences.snapshot(BackupPackageLimits.MAX_ENTRY_BYTES))
        bytes[BackupLayer.CORE] = bytes.getValue(BackupLayer.CORE) + utf8Size(json.encodeToString(pref))
        avatars += AvatarBackupFiles.preferenceReferences(pref)
        avatars.filterNot { AvatarBackupFiles.isDangling(avatarRoot, it) }.forEach { raw ->
            try {
                val path = Paths.get(raw).toAbsolutePath().normalize()
                val trusted = avatarRoot?.toAbsolutePath()?.normalize() ?: throw BackupValidationException("头像目录未配置")
                FileRestoreJournal.rejectSymlinkAncestors(path)
                if (!path.startsWith(trusted) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw BackupValidationException("头像源文件不可读取")
                bytes[BackupLayer.CORE] = bytes.getValue(BackupLayer.CORE) + Files.size(path)
                counts[BackupLayer.CORE] = counts.getValue(BackupLayer.CORE) + 1
            } catch (error: Exception) { throw BackupValidationException("核心层头像无法估算", error, BackupFailureReason.WORKSPACE_FILE_MISMATCH, BackupFailureDetail.CORE_CONTENT_UNREADABLE) }
        }
        portraits.forEach { path ->
            bytes[BackupLayer.CORE] = bytes.getValue(BackupLayer.CORE) + Files.size(path)
            counts[BackupLayer.CORE] = counts.getValue(BackupLayer.CORE) + 1
        }
        if (recordingsRoot != null) {
            val stats = RecordingBackupFiles.estimate(recordingsRoot.toFile())
            counts[BackupLayer.RECORDINGS] = stats.entryCount
            bytes[BackupLayer.RECORDINGS] = stats.sizeBytes
        }
        // 只读取已登记的可备份标识，估算阶段不解密任何密钥。
        val eligible = SecretCatalog.backupEligible(pref.providerIds)
        val secretIds = secrets.ids().filter { it != SecretCatalog.automaticBackupPassword &&
            (it in eligible || SecretCatalog.addedInBackupV19(it)) }
        counts[BackupLayer.SECRETS] = secretIds.size
        bytes[BackupLayer.SECRETS] = secretIds.sumOf { utf8Size(it.value) + 256L }
        listOfNotNull(userSkillsDirectory).forEach { root ->
            if (Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) Files.walkFileTree(root, object : java.nio.file.SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: java.nio.file.attribute.BasicFileAttributes): java.nio.file.FileVisitResult =
                    if (dir != root && (dir.fileName.toString() == ".git" || SkillBackupPaths.isTemporaryDirectory(dir.fileName.toString()) ||
                        com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.hasInternalPrefix(dir.fileName.toString()))) java.nio.file.FileVisitResult.SKIP_SUBTREE
                    else java.nio.file.FileVisitResult.CONTINUE
                override fun visitFile(file: Path, attrs: java.nio.file.attribute.BasicFileAttributes): java.nio.file.FileVisitResult {
                    if (attrs.isRegularFile && !SkillBackupPaths.isCredential(file.fileName.toString())) {
                        counts[BackupLayer.CORE] = counts.getValue(BackupLayer.CORE) + 1
                        bytes[BackupLayer.CORE] = bytes.getValue(BackupLayer.CORE) + attrs.size()
                    }
                    return java.nio.file.FileVisitResult.CONTINUE
                }
            })
        }
        BackupLayer.entries.associateWith { BackupLayerStats(counts.getValue(it), bytes.getValue(it)) }
    }

    /** SQLite BLOB 长度是字节数；JSON 键、标点和字符串转义按列估算。 */
    private fun estimateRowBytes(columns: List<String>): String {
        require(columns.isNotEmpty()) { "备份表列为空" }
        val keyBytes = columns.sumOf { utf8Size(it) + 4L } + 2L
        return columns.joinToString(" + ", prefix = "$keyBytes + ") { name ->
            val column = "`" + name.replace("`", "``") + "`"
            "CASE typeof($column) WHEN 'null' THEN 4 " +
                "WHEN 'blob' THEN ((LENGTH($column) + 2) / 3) * 4 + 2 " +
                "WHEN 'text' THEN LENGTH(CAST($column AS BLOB)) + 2 " +
                "ELSE LENGTH(CAST($column AS BLOB)) END"
        }
    }

    /** 与 BackupLayerPolicy.Index 的归属规则一致，避免在 JVM 构建全库拥有者索引。 */
    private fun estimateLayerSql(table: String): String {
        val owners = "SELECT id FROM sessions WHERE agent_id = '__system__'"
        val roots = "SELECT workspace_root_uuid FROM sessions WHERE agent_id = '__system__' AND workspace_root_uuid IS NOT NULL"
        fun session(id: String) = "CASE WHEN $id IN ($owners) THEN 'KNOWLEDGE' ELSE 'SESSIONS' END"
        fun file(id: String) = "CASE WHEN EXISTS (SELECT 1 FROM workspace_files f WHERE f.uuid=$id AND f.workspace_root_uuid IN ($roots)) THEN 'KNOWLEDGE' ELSE 'WORKSPACE_FILES' END"
        return when {
            table == LONG_TERM_MEMORY_TABLE -> "CASE WHEN owner_session_id IS NULL THEN 'CORE' ELSE (${session("owner_session_id")}) END"
            table in BackupLayerPolicy.CORE_TABLES -> "'CORE'"
            table in setOf("tags", "document_tags") -> "'KNOWLEDGE'"
            table == FILE_TABLE -> "CASE WHEN workspace_root_uuid IN ($roots) THEN 'KNOWLEDGE' ELSE 'WORKSPACE_FILES' END"
            table == "kg_folder_settings" -> file("kg_folder_settings.folder_id")
            table in GRAPH_VECTOR_TABLES -> {
                val knowledge = layerRowsSql(table, setOf(BackupLayer.KNOWLEDGE)).removePrefix(" WHERE ")
                val sessions = layerRowsSql(table, setOf(BackupLayer.SESSIONS)).removePrefix(" WHERE ")
                "CASE WHEN $knowledge THEN 'KNOWLEDGE' WHEN $sessions THEN 'SESSIONS' ELSE 'WORKSPACE_FILES' END"
            }
            table == "knowledge_citations" -> "CASE WHEN source_kind = 'CHAT' THEN (${session("knowledge_citations.session_id")}) ELSE (${file("knowledge_citations.document_id")}) END"
            table == "sessions" -> session("sessions.id")
            table == "attachments" -> "CASE WHEN message_id IN (SELECT id FROM messages WHERE session_id IN ($owners)) THEN 'KNOWLEDGE' ELSE 'SESSIONS' END"
            table == "story_lore_embeddings" -> "CASE WHEN binding_id IN (SELECT id FROM session_lorebooks WHERE session_id IN ($owners)) THEN 'KNOWLEDGE' ELSE 'SESSIONS' END"
            else -> session("$table.session_id")
        }
    }

    override suspend fun snapshotTo(layers: Set<BackupLayer>, directory: Path): BackupSnapshot =
        snapshotTo(layers, directory, encrypted = false)

    override suspend fun snapshotTo(layers: Set<BackupLayer>, directory: Path, encrypted: Boolean): BackupSnapshot = withContext(Dispatchers.IO) {
        if (BackupLayer.CORE !in layers) throw BackupValidationException("核心层必须包含")
        // 先保留写入余量。分片和文件写入前逐步检查空间，编码前按实际分区大小预留整包空间。
        BackupStreams.requireSpace(directory, SNAPSHOT_SPACE_RESERVE)
        repeat(MAX_CONFIGURATION_SNAPSHOT_ATTEMPTS) {
            val before = configurationRevision()
            val secretBefore = SecretMutationRevision.current()
            if (before and 1L != 0L || secretBefore and 1L != 0L) return@repeat
            val captured = streamSnapshotOnce(layers, directory, encrypted)
            if (before == configurationRevision() && secretBefore == SecretMutationRevision.current()) return@withContext captured
            captured.wipe()
        }
        throw BackupValidationException("配置或密钥在备份期间变化，请重试")
    }

    private fun cursorRow(cursor: DatabaseReadRows, table: String, columns: List<String>): JsonObject = JsonObject(columns.mapIndexed { index, name ->
        name to when (cursor.columnType(index)) {
            BackupSqlType.NULL -> JsonNull
            BackupSqlType.INTEGER -> JsonPrimitive(cursor.getLong(index))
            BackupSqlType.FLOAT -> JsonPrimitive(cursor.getDouble(index))
            BackupSqlType.STRING -> JsonPrimitive(cursor.getString(index))
            BackupSqlType.BLOB -> if (isPortableBlob(table, name))
                JsonPrimitive(java.util.Base64.getEncoder().encodeToString(cursor.getBlob(index)))
            else throw BackupValidationException("备份表包含不支持的 BLOB 字段")
            else -> throw BackupValidationException("备份表包含不支持的字段")
        }
    }.toMap())

    private fun mediaSnapshotRowsSql(table: String, layers: Set<BackupLayer>?): String =
        if (table == "media_generation_tasks" && (layers == null || BackupLayer.CORE in layers)) MediaQueueBackupPolicy.selection(table)
        else selectedRowsSql(table, layers)

    private fun selectedRowsSql(table: String, layers: Set<BackupLayer>?): String {
        val layerSelection = layerRowsSql(table, layers)
        if (table != TOOL_LEDGER_TABLE) return layerSelection
        val statuses = PORTABLE_LEDGER_STATUSES.joinToString(",") { "'$it'" }
        val condition = "status IN ($statuses)"
        return if (layerSelection.isEmpty()) " WHERE $condition" else "$layerSelection AND $condition"
    }

    private fun layerRowsSql(table: String, layers: Set<BackupLayer>?): String {
        if (table == SftpMountBackupPolicy.TABLE) return SftpMountBackupPolicy.selection(layers)
        if (table == "kg_folder_settings") {
            val roots = "SELECT workspace_root_uuid FROM sessions WHERE agent_id = '__system__' AND workspace_root_uuid IS NOT NULL"
            val knowledge = layers == null || BackupLayer.KNOWLEDGE in layers
            val workspaces = layers == null || BackupLayer.WORKSPACE_FILES in layers
            val filter = when {
                knowledge && workspaces -> "1"
                knowledge -> "workspace_root_uuid IN ($roots)"
                workspaces -> "workspace_root_uuid NOT IN ($roots)"
                else -> "0"
            }
            return " WHERE folder_id IN (SELECT uuid FROM workspace_files WHERE ($filter) AND ((is_directory=1 AND kg_folder_settings.mode IN ('AUTO','WORK','SHARED','MERGE_PARENT')) OR (is_directory=0 AND (kg_folder_settings.mode IN ('DOC_STANDALONE','DOC_SHARED') OR kg_folder_settings.mode LIKE 'DOC_COLLECTION:work:%'))))"
        }
        if (layers == null) return ""
        // 同一游标先观察知识库归属，再按所选层写入会话分片。
        if (table == "sessions") {
            return if (BackupLayer.SESSIONS in layers) "" else " WHERE agent_id = '${BackupLayerPolicy.KNOWLEDGE_AGENT}'"
        }
        if (table in GRAPH_VECTOR_TABLES) {
            val allowed = layers.filter { it in GRAPH_LAYERS }
            if (allowed.isEmpty()) return " WHERE 0"
            if (allowed.size == GRAPH_LAYERS.size) return ""
            val roots = "SELECT workspace_root_uuid FROM sessions WHERE agent_id='__system__' AND workspace_root_uuid IS NOT NULL"
            fun fileLayer(id: String) = "CASE WHEN EXISTS (SELECT 1 FROM workspace_files f WHERE f.uuid=$id AND f.workspace_root_uuid IN ($roots)) THEN 'KNOWLEDGE' ELSE 'WORKSPACE_FILES' END"
            fun sessionLayer(id: String) = "CASE WHEN EXISTS (SELECT 1 FROM sessions s WHERE s.id=$id AND s.agent_id='__system__') THEN 'KNOWLEDGE' ELSE 'SESSIONS' END"
            fun collectionLayer(alias: String): String {
                val id = "$alias.id"
                val owner = "CASE WHEN substr($id,1,8)='session:' THEN substr($id,9) ELSE $id END"
                return "CASE WHEN $alias.kind='shared' THEN 'KNOWLEDGE' " +
                    "WHEN $alias.kind='session' THEN (${sessionLayer(owner)}) ELSE (${fileLayer("$alias.root_ref")}) END"
            }
            val expression = when (table) {
                "kg_collections" -> collectionLayer("kg_collections")
                "kg_nodes", "kg_edges", "kg_collection_members", "kg_edge_validity", "kg_entity_links" -> "COALESCE((SELECT ${collectionLayer("c")} FROM kg_collections c WHERE c.id=$table.collection_id),'WORKSPACE_FILES')"
                "kg_edge_mentions" -> "COALESCE((SELECT ${collectionLayer("c")} FROM kg_edges e JOIN kg_collections c ON c.id=e.collection_id WHERE e.id=kg_edge_mentions.edge_id),'WORKSPACE_FILES')"
                "kg_evidence" -> "CASE WHEN source_type IN ('session','jit') AND session_id IS NOT NULL THEN (${sessionLayer("kg_evidence.session_id")}) WHEN doc_id IS NOT NULL THEN (${fileLayer("kg_evidence.doc_id")}) WHEN session_id IS NOT NULL THEN (${sessionLayer("kg_evidence.session_id")}) ELSE 'KNOWLEDGE' END"
                else -> "CASE WHEN COALESCE(file_uuid,doc_id) IS NOT NULL THEN (${fileLayer("COALESCE(vectors.file_uuid,vectors.doc_id)")}) ELSE (${sessionLayer("vectors.session_id")}) END"
            }
            return " WHERE ($expression) IN (${allowed.joinToString(",") { "'${it.name}'" }})"
        }
        if (table == LONG_TERM_MEMORY_TABLE) {
            val terms = mutableListOf<String>()
            if (BackupLayer.CORE in layers) terms += "owner_session_id IS NULL"
            if (BackupLayer.KNOWLEDGE in layers) terms += "owner_session_id IN (SELECT id FROM sessions WHERE agent_id='__system__')"
            if (BackupLayer.SESSIONS in layers) terms += "owner_session_id IS NOT NULL AND owner_session_id NOT IN (SELECT id FROM sessions WHERE agent_id='__system__')"
            return if (terms.isEmpty()) " WHERE 0" else " WHERE " + terms.joinToString(" OR ") { "($it)" }
        }
        if (table in BackupLayerPolicy.CORE_TABLES) return if (BackupLayer.CORE in layers) "" else " WHERE 0"
        if (table == "tags" || table == "document_tags") return if (BackupLayer.KNOWLEDGE in layers) "" else " WHERE 0"
        val knowledge = BackupLayer.KNOWLEDGE in layers
        if (table == "knowledge_citations") {
            val workspaces = BackupLayer.WORKSPACE_FILES in layers
            val roots = "SELECT workspace_root_uuid FROM sessions WHERE agent_id = '__system__' AND workspace_root_uuid IS NOT NULL"
            val fileFilter = when {
                knowledge && workspaces -> "1"
                knowledge -> "workspace_root_uuid IN ($roots)"
                workspaces -> "workspace_root_uuid NOT IN ($roots)"
                else -> "0"
            }
            val sessions = BackupLayer.SESSIONS in layers
            val sessionFilter = when {
                knowledge && sessions -> "1"
                knowledge -> "agent_id = '__system__'"
                sessions -> "agent_id != '__system__'"
                else -> "0"
            }
            return " WHERE (source_kind = 'CHAT' AND session_id IN (SELECT id FROM sessions WHERE $sessionFilter))" +
                " OR (source_kind = 'ASK' AND document_id IN (SELECT uuid FROM workspace_files WHERE $fileFilter))"
        }
        val other = (if (table == FILE_TABLE) BackupLayer.WORKSPACE_FILES else BackupLayer.SESSIONS) in layers
        if (knowledge && other) return ""
        if (!knowledge && !other) return " WHERE 0"
        val owner = "SELECT id FROM sessions WHERE agent_id = '__system__'"
        val relation = if (knowledge) "IN" else "NOT IN"
        return when (table) {
            FILE_TABLE -> " WHERE workspace_root_uuid $relation (SELECT workspace_root_uuid FROM sessions WHERE agent_id = '__system__' AND workspace_root_uuid IS NOT NULL)"
            "attachments" -> " WHERE message_id IN (SELECT id FROM messages WHERE session_id $relation ($owner))"
            "story_lore_embeddings" -> " WHERE binding_id IN (SELECT id FROM session_lorebooks WHERE session_id $relation ($owner))"
            else -> " WHERE session_id $relation ($owner)"
        }
    }

    private suspend fun readDiskPayload(
        directory: Path,
        layers: Set<BackupLayer>? = null,
        snapshotEntries: MutableMap<String, List<BackupSourceEntry>>? = null,
        knowledge: BackupLayerPolicy.KnowledgeScope = BackupLayerPolicy.KnowledgeScope(),
        partitionGraph: Boolean = false,
    ): DatabaseBackupPayload {
        val exporting = snapshotEntries != null
        // 本机挂载由恢复事务按当前物理表处理，无须为分层合并暂存。
        val tables = if (exporting) backupTables() else roomBackupTables()
        val externalIds = if (exporting) externalWorkspaceIds() else emptySet()
        val index = BackupLayerPolicy.Index(knowledge = knowledge)
        val job = kotlin.coroutines.coroutineContext
        return DatabaseBackupPayload(DATABASE_SCHEMA_VERSION, tables.associateWith { table ->
            val sql = "SELECT ${snapshotProjection(table)} FROM `${snapshotTable(table)}`" +
                (if (exporting) mediaSnapshotRowsSql(table, layers) else selectedRowsSql(table, layers))
            val entries = database.withReadSql(sql) { cursor ->
                val columns = cursor.columnNames
                val rows = sequence {
                    while (cursor.step()) {
                        job.ensureActive()
                        val row = cursorRow(cursor, table, columns)
                        if (partitionGraph && table == FILE_TABLE) index.observe(table, row)
                        val portable = if (exporting) portableSnapshotRow(table, row, externalIds) else row
                        if (portable != null) yield(portable)
                    }
                }
                if (layers != null && (table in DIRECT_SESSION_TABLES || partitionGraph && table in GRAPH_VECTOR_TABLES)) {
                    val partitions = layers.filter { BackupLayerPolicy.tableLayer(table, it) == it }
                    BackupDatabaseRows.writePartitioned(rows, directory, table, partitions) { row ->
                        index.observe(table, row)
                        index.layer(table, row)
                    }
                } else BackupDatabaseRows.write(
                    rows, directory, table, BackupLayerPolicy.tableLayer(table) ?: BackupLayer.CORE,
                )
            }
            snapshotEntries?.put(table, entries)
            BackupDatabaseRows.read(entries.map { it.blob })
        })
    }

    private fun addSnapshotBytes(total: Long, bytes: Long): Long {
        if (bytes < 0 || bytes > BackupPackageLimits.MAX_TOTAL_BYTES - total) throw BackupValidationException(
            "内容超过整包容量", reason = BackupFailureReason.CAPACITY_EXCEEDED,
        )
        return total + bytes
    }

    private suspend fun streamSnapshotOnce(layers: Set<BackupLayer>, directory: Path, encrypted: Boolean): BackupSnapshot {
        val root = Files.createTempDirectory(directory, "snapshot-")
        try {
            requireWorkspaceMutationJournalRecovered()
            val rawEntries = mutableMapOf<String, List<BackupSourceEntry>>()
            val knowledge = BackupLayerPolicy.KnowledgeScope()
            // 两类文件全部参与时，游标索引拥有与最终分片相同的文件归属。
            val partitionGraph = BackupLayer.KNOWLEDGE in layers && BackupLayer.WORKSPACE_FILES in layers
            val dbStart = System.nanoTime()
            val (rawPayload, portrait, portraitNanos) = database.runInDatabaseTransaction {
                val raw = StoryBackupPolicy.snapshotStudioReferences(readDiskPayload(root, layers, rawEntries, knowledge, partitionGraph))
                val portraitStart = System.nanoTime()
                val captured = PortraitBackupFiles.snapshotTo(raw, portraitRoot, root)
                Triple(raw, captured, System.nanoTime() - portraitStart)
            }
            val dbReadNanos = System.nanoTime() - dbStart - portraitNanos
            var payload = portrait.payload
            SftpMountBackupPolicy.validate(payload)
            val prefsCaptureStart = System.nanoTime()
            var prefs = sanitizePreferences(preferences.snapshot(BackupPackageLimits.MAX_ENTRY_BYTES, includeVoiceprints = encrypted))
            val voiceprints = prefs.entries.firstOrNull { it.namespace == BackupPreferencePolicy.VOICE_NAMESPACE }
            prefs = prefs.withoutVoiceprints()
            val prefsCaptureNanos = System.nanoTime() - prefsCaptureStart
            val skipped = portrait.skipped.toMutableList()
            val entries = portrait.files.mapTo(mutableListOf()) { (name, copied) ->
                BackupSourceEntry("${PortraitBackupFiles.PREFIX}$name", BackupLayer.CORE, copied.blob, copied.sha256)
            }
            val filesStart = System.nanoTime()
            val fileRows = mutableListOf<JsonObject>()
            val skippedIds = mutableSetOf<String>()
            val snapshotRoots = mutableMapOf<String, SnapshotRoot>()
            var totalBytes = entries.sumOf { it.blob.size }
            val job = kotlin.coroutines.coroutineContext
            payload.rows(FILE_TABLE).forEach { row ->
                job.ensureActive()
                val layer = knowledge.workspaceFileLayer(row.requiredString("workspace_root_uuid"))
                if (layer !in layers) return@forEach
                val id = row.requiredString("uuid")
                if (row.requiredBoolean("is_directory")) { fileRows += row; return@forEach }
                try {
                    val size = row.requiredLong("size_bytes")
                    val path = resolveStreamedWorkspaceFile(row, size, snapshotRoots)
                    val newTotal = addSnapshotBytes(totalBytes, size)
                    val target = Files.createTempFile(root, "file-", ".bin")
                    val (blob, sha256) = BackupStreams.stableCopyWithDigest(path, target, size, snapshotReadHook)
                    val registeredHash = row.requiredString("hash")
                    if (registeredHash.isNotBlank() && !registeredHash.equals(sha256, ignoreCase = true)) {
                        Files.delete(target)
                        throw BackupValidationException("文件摘要与登记不一致", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
                    }
                    entries += BackupSourceEntry("files/$id", layer, blob, expectedSha256 = sha256)
                    totalBytes = newTotal
                    fileRows += JsonObject(row + ("hash" to JsonPrimitive(sha256)))
                } catch (error: java.util.concurrent.CancellationException) { throw error }
                catch (error: Exception) {
                    if ((error as? BackupValidationException)?.reason in setOf(BackupFailureReason.CAPACITY_EXCEEDED)) throw error
                    skippedIds += id
                    skipped += BackupSkippedItem(layer, row.requiredString("name"), BackupSkippedItem.REASON_FILE_UNAVAILABLE)
                }
            }
            payload = payload.copy(tables = payload.tables + (FILE_TABLE to fileRows))
            if (BackupLayer.RECORDINGS in layers && recordingsRoot != null) {
                RecordingBackupFiles.scanForExport(recordingsRoot.toFile()).forEach { entry ->
                    job.ensureActive()
                    val newTotal = addSnapshotBytes(totalBytes, entry.sizeBytes)
                    val target = Files.createTempFile(root, "recording-", ".bin")
                    try {
                        val (blob, sha256) = BackupStreams.stableCopyWithDigest(
                            entry.file.toPath(), target, entry.sizeBytes, snapshotReadHook,
                        )
                        entries += BackupSourceEntry(
                            "${RecordingBackupFiles.PREFIX}${entry.relativePath}", BackupLayer.RECORDINGS,
                            blob, expectedSha256 = sha256,
                        )
                        totalBytes = newTotal
                    } catch (error: java.util.concurrent.CancellationException) { throw error }
                    catch (error: Exception) {
                        if (error.backupFailureReason() == BackupFailureReason.CAPACITY_EXCEEDED) throw error
                        Files.deleteIfExists(target)
                        skipped += BackupSkippedItem(BackupLayer.RECORDINGS, entry.relativePath, BackupSkippedItem.REASON_FILE_UNAVAILABLE)
                    }
                }
            }
            val filesMs = NANOSECONDS.toMillis(System.nanoTime() - filesStart)
            val avatarStart = System.nanoTime()
            val avatar = AvatarBackupFiles.snapshotTo(
                payload, prefs, avatarRoot, root, BackupPackageLimits.MAX_TOTAL_BYTES - totalBytes,
            )
            payload = avatar.payload
            prefs = avatar.preferences
            skipped += avatar.skipped
            avatar.blobs.forEach { (id, blob) ->
                entries += BackupSourceEntry("avatars/$id", BackupLayer.CORE, blob, avatar.expectedSha256.getValue(id))
                totalBytes = addSnapshotBytes(totalBytes, blob.size)
            }
            val avatarMs = NANOSECONDS.toMillis(System.nanoTime() - avatarStart)
            val dbRewriteStart = System.nanoTime()
            val fileIndex = fileRows.associateBy { it.requiredString("uuid") }
            val messageOwners = if (payload.rows("knowledge_citations").isEmpty()) emptyMap() else payload.rows("messages")
                .associate { it.requiredString("id") to it.requiredString("session_id") }
            payload = withoutSkippedGraphSources(payload, skippedIds)
            val reuseGraph = partitionGraph && skippedIds.isEmpty() &&
                GRAPH_VECTOR_TABLES.all { table -> payload.rows(table) === rawPayload.rows(table) }
            // 使用原始会话归属及实际入包的文件和图谱关系判层。
            val ownershipTables = payload.tables - "messages" - "sessions"
            val policy = BackupLayerPolicy.Index(
                if (reuseGraph) ownershipTables - GRAPH_VECTOR_TABLES else ownershipTables,
                knowledge,
            )
            payload.tables.forEach { (table, rows) ->
                val tableLayers = layers.filter { BackupLayerPolicy.tableLayer(table, it) == it }
                val fixedLayer = BackupLayerPolicy.tableLayer(table)
                val alreadyPartitioned = table in DIRECT_SESSION_TABLES || reuseGraph && table in GRAPH_VECTOR_TABLES ||
                    fixedLayer in tableLayers && table != "document_tags"
                if (alreadyPartitioned && rows === rawPayload.rows(table)) {
                    rawEntries.getValue(table).forEach { entry ->
                        totalBytes = addSnapshotBytes(totalBytes, entry.blob.size)
                        entries += entry
                    }
                    return@forEach
                }
                val selected = rows.asSequence().filter { row ->
                    when (table) {
                        "kg_folder_settings" -> validKgSetting(row, fileIndex)
                        "document_tags" -> row.requiredString("doc_id") in fileIndex
                        "knowledge_citations" -> when (row.requiredString("source_kind")) {
                            "CHAT" -> row.optionalString("session_id")?.let { session ->
                                messageOwners[row.optionalString("message_id")] == session
                            } == true
                            "ASK" -> row.requiredString("document_id") in fileIndex &&
                                row.optionalString("session_id") == null && row.optionalString("message_id") == null
                            else -> false
                        }
                        else -> true
                    }
                }.map { row ->
                    job.ensureActive()
                    if (table == FILE_TABLE && BackupLayer.SESSIONS !in layers) {
                        BackupLayerPolicy.clear(row, "last_write_session_id", "locked_by_session_id", "lock_expires_at")
                    } else row
                }
                entries += BackupDatabaseRows.writePartitioned(selected, root, table, tableLayers, {
                    totalBytes = addSnapshotBytes(totalBytes, it)
                }) { policy.layer(table, it) }
            }
            val embedding = embeddingMetadata(payload, prefs)
            val keptSpools = entries.mapTo(hashSetOf()) { it.blob }
            rawEntries.values.flatten().forEach { entry ->
                if (entry.blob !in keptSpools) Files.delete((entry.blob as BackupBlob.File).path)
            }
            val dbMs = NANOSECONDS.toMillis(dbReadNanos + (System.nanoTime() - dbRewriteStart))
            val prefsWriteStart = System.nanoTime()
            val preferenceBytes = json.encodeToString(prefs).toByteArray()
            try {
                totalBytes = addSnapshotBytes(totalBytes, preferenceBytes.size.toLong())
                BackupStreams.requireSpace(root, preferenceBytes.size.toLong())
                val path = root.resolve("preferences.json"); Files.write(path, preferenceBytes)
                entries += BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.File(path))
            } finally { preferenceBytes.fill(0) }
            if (encrypted && voiceprints != null) {
                val bytes = voiceprints.value.encodeToByteArray()
                try {
                    require(bytes.size <= com.promenar.infinity.recording.RecordingVoiceStore.MAX_BYTES)
                    totalBytes = addSnapshotBytes(totalBytes, bytes.size.toLong())
                    BackupStreams.requireSpace(root, bytes.size.toLong())
                    val path = root.resolve(BackupPreferencePolicy.VOICE_ENTRY)
                    Files.write(path, bytes)
                    entries += BackupSourceEntry(BackupPreferencePolicy.VOICE_ENTRY, BackupLayer.CORE, BackupBlob.File(path))
                } finally { bytes.fill(0) }
            }
            val prefsMs = NANOSECONDS.toMillis(prefsCaptureNanos + (System.nanoTime() - prefsWriteStart))
            var includesBuiltInProxy: Boolean? = null
            val secretsMs = if (BackupLayer.SECRETS in layers) {
                val secretsStart = System.nanoTime()
                val values = snapshotSecrets(prefs.providerIds, BackupPackageLimits.MAX_ENTRY_BYTES)
                try {
                    if (validateProxySnapshot != null) includesBuiltInProxy = SecretCatalog.builtInProxyBackupSnapshot in values
                    val bytes = json.encodeToString(values.map { (id, value) -> SecretBackupEntry(id.value, java.util.Base64.getEncoder().encodeToString(value)) }).toByteArray()
                    try {
                        totalBytes = addSnapshotBytes(totalBytes, bytes.size.toLong())
                        BackupStreams.requireSpace(root, bytes.size.toLong())
                        val path = root.resolve("secrets.json"); Files.write(path, bytes)
                        entries += BackupSourceEntry("secrets.json", BackupLayer.SECRETS, BackupBlob.File(path))
                    } finally { bytes.fill(0) }
                } finally { values.values.forEach { it.fill(0) } }
                NANOSECONDS.toMillis(System.nanoTime() - secretsStart)
            } else 0L
            val skillsStart = System.nanoTime()
            val skills = try { skillSnapshotter?.snapshot(BackupPackageLimits.MAX_TOTAL_BYTES - totalBytes, BackupPackageLimits.MAX_ENTRIES - entries.size, root) }
            catch (error: java.util.concurrent.CancellationException) { throw error }
            catch (error: Exception) { throw BackupValidationException("核心层用户技能无法读取", error, error.backupFailureReason() ?: BackupFailureReason.SKILL_CONTENT_UNSUPPORTED,
                if (error.backupFailureReason() == BackupFailureReason.CAPACITY_EXCEEDED) (error as? BackupValidationException)?.detail else BackupFailureDetail.CORE_CONTENT_UNREADABLE) }
            skills?.blobs?.forEach { (path, blob) ->
                entries += BackupSourceEntry("skills/$path", BackupLayer.CORE, blob, skills.expectedSha256.getValue(path))
            }
            val skillsMs = NANOSECONDS.toMillis(System.nanoTime() - skillsStart)
            addSnapshotBytes(0, entries.sumOf { it.blob.size })
            return BackupSnapshot(databaseSchemaVersion = DATABASE_SCHEMA_VERSION, appVersion = appVersion, layers = layers,
                streamEntries = entries, skills = skills, skipped = skipped, ownedDirectory = root, embedding = embedding,
                includesBuiltInProxy = includesBuiltInProxy,
                portraitReferences = true.takeIf { portrait.files.isNotEmpty() || portrait.skipped.isNotEmpty() },
                timing = BackupExportTiming(
                    dbMs = dbMs, portraitMs = NANOSECONDS.toMillis(portraitNanos),
                    filesMs = filesMs, avatarMs = avatarMs, skillsMs = skillsMs,
                    prefsMs = prefsMs, secretsMs = secretsMs,
                ),
            )
        } catch (error: Throwable) { BackupStreams.deleteTree(root); throw error }
    }

    private fun withoutSkippedGraphSources(payload: DatabaseBackupPayload, skippedFiles: Set<String>): DatabaseBackupPayload {
        if (skippedFiles.isEmpty()) return payload
        fun JsonObject.refersTo(column: String, ids: Set<String>) = BackupLayerPolicy.string(this, column) in ids
        val collections = payload.rows("kg_collections").asSequence().filter { it.refersTo("root_ref", skippedFiles) }
            .map { it.requiredString("id") }.toSet()
        val nodes = payload.rows("kg_nodes").asSequence().filter { it.refersTo("collection_id", collections) }
            .map { it.requiredString("id") }.toSet()
        val edges = payload.rows("kg_edges").asSequence().filter {
            it.refersTo("collection_id", collections) || it.refersTo("source_id", nodes) || it.refersTo("target_id", nodes)
        }.map { it.requiredString("id") }.toSet()
        val tables = payload.tables.mapValues { (table, rows) ->
            if (table !in GRAPH_VECTOR_TABLES) rows else BackupDatabaseRows.select(rows) { row ->
                !row.refersTo("doc_id", skippedFiles) &&
                    !row.refersTo("file_uuid", skippedFiles) &&
                    !row.refersTo("root_ref", skippedFiles) &&
                    !row.refersTo("collection_id", collections) &&
                    !row.refersTo("edge_id", edges) &&
                    !row.refersTo("node_id", nodes) &&
                    !row.refersTo("source_id", nodes) &&
                    !row.refersTo("target_id", nodes) &&
                    !row.refersTo("from_doc_id", skippedFiles) &&
                    !row.refersTo("to_doc_id", skippedFiles)
            }
        }
        return payload.copy(tables = tables)
    }

    override suspend fun snapshot(content: Set<BackupContent>): BackupSnapshot = withContext(Dispatchers.IO) {
        repeat(MAX_CONFIGURATION_SNAPSHOT_ATTEMPTS) {
            val before = configurationRevision()
            val secretBefore = SecretMutationRevision.current()
            if (before and 1L != 0L || secretBefore and 1L != 0L) return@repeat
            val captured = snapshotOnce(content)
            val after = configurationRevision()
            if (before == after && secretBefore == SecretMutationRevision.current()) return@withContext captured
            captured.wipe()
        }
        throw BackupValidationException("配置或密钥在备份期间持续变化，请稍后重试")
    }

    private suspend fun snapshotOnce(content: Set<BackupContent>): BackupSnapshot {
        requireCanonicalSnapshotContent(content)
        requireWorkspaceMutationJournalRecovered()
        val safePreferences = sanitizePreferences(preferences.snapshot(BackupPackageLimits.MAX_ENTRY_BYTES)).withoutVoiceprints()
        var preferenceBytes = json.encodeToString(safePreferences).toByteArray(Charsets.UTF_8)
        if (preferenceBytes.size.toLong() > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
            throw BackupValidationException("偏好数据超过内存安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
        var files: Map<String, ByteArray> = emptyMap()
        var avatars: Map<String, ByteArray> = emptyMap()
        var portraits: Map<String, ByteArray> = emptyMap()
        var secretSnapshot: Map<SecretId, ByteArray> = emptyMap()
        var skillSnapshot: SkillBackupPartition? = null
        var databaseBytes = ByteArray(0)
        return try {
            secretSnapshot = if (BackupContent.SECRETS in content) {
                snapshotSecrets(
                    safePreferences.providerIds,
                    BackupPackageLimits.MAX_IN_MEMORY_BYTES - preferenceBytes.size,
                )
            } else emptyMap()
            val secretBytes = secretSnapshot.values.sumOf { it.size.toLong() }
            val portraitSnapshot = database.runInDatabaseTransaction {
                requireWorkspaceMutationJournalRecovered()
                val payload = readDatabasePayload()
                val preliminaryDatabase = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
                val nonDirectoryCount = payload.rows(FILE_TABLE).count { !it.requiredBoolean("is_directory") }
                val remaining = BackupPackageLimits.MAX_IN_MEMORY_BYTES - preferenceBytes.size - secretBytes -
                    preliminaryDatabase.size - nonDirectoryCount * 64L
                preliminaryDatabase.fill(0)
                if (remaining < 0) throw BackupValidationException("数据库与偏好已超过内存安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
                val result = snapshotFiles(payload, remaining)
                files = result.files
                PortraitBackupFiles.snapshot(
                    result.payload, portraitRoot, remaining - files.values.sumOf { it.size.toLong() },
                    BackupPackageLimits.MAX_ENTRIES - files.size - 2 - (if (secretSnapshot.isEmpty()) 0 else 1),
                    ::readStableFile,
                ).also { portraits = it.files }
            }
            databaseBytes = json.encodeToString(portraitSnapshot.payload).toByteArray(Charsets.UTF_8)
            val coreTotal = databaseBytes.size.toLong() + preferenceBytes.size + secretBytes +
                files.values.sumOf { it.size.toLong() } + portraits.values.sumOf { it.size.toLong() }
            skillSnapshot = skillSnapshotter?.snapshot(
                BackupPackageLimits.MAX_IN_MEMORY_BYTES - coreTotal,
                BackupPackageLimits.MAX_ENTRIES - files.size - portraits.size - 2 - (if (BackupContent.SECRETS in content) 1 else 0),
            )
            // 工作区与技能先占预算，照片仅使用余量，避免可选照片挤占既有备份内容。
            val skillBytes = skillSnapshot?.files.orEmpty().values.sumOf { it.size.toLong() }
            val skillEntries = skillSnapshot?.let { it.files.size + it.metadata.directories.size } ?: 0
            val avatarReferenceBudget = AvatarBackupFiles.references(portraitSnapshot.payload, safePreferences).count() * 512L
            val avatarSnapshot = AvatarBackupFiles.snapshot(
                portraitSnapshot.payload, safePreferences, avatarRoot,
                BackupPackageLimits.MAX_IN_MEMORY_BYTES - coreTotal - skillBytes - avatarReferenceBudget,
                BackupPackageLimits.MAX_ENTRIES - files.size - portraits.size - skillEntries - 2 - (if (BackupContent.SECRETS in content) 1 else 0),
                ::readStableFile,
            )
            avatars = avatarSnapshot.files
            databaseBytes.fill(0)
            databaseBytes = json.encodeToString(avatarSnapshot.payload).toByteArray(Charsets.UTF_8)
            preferenceBytes.fill(0)
            preferenceBytes = json.encodeToString(avatarSnapshot.preferences).toByteArray(Charsets.UTF_8)
            validateSnapshotLimits(databaseBytes, preferenceBytes, files, secretSnapshot, skillSnapshot, avatars, portraits)
            BackupSnapshot(
                database = databaseBytes,
                preferences = preferenceBytes,
                files = files,
                secrets = secretSnapshot,
                databaseSchemaVersion = DATABASE_SCHEMA_VERSION,
                appVersion = appVersion,
                skills = skillSnapshot,
                avatars = avatars,
                portraits = portraits,
                portraitReferences = true.takeIf { portraits.isNotEmpty() || portraitSnapshot.skipped.isNotEmpty() },
                skipped = portraitSnapshot.skipped,
                embedding = embeddingMetadata(avatarSnapshot.payload, avatarSnapshot.preferences),
            )
        } catch (error: Throwable) {
            files.values.forEach { it.fill(0) }
            avatars.values.forEach { it.fill(0) }
            portraits.values.forEach { it.fill(0) }
            secretSnapshot.values.forEach { it.fill(0) }
            skillSnapshot?.wipe()
            preferenceBytes.fill(0)
            databaseBytes.fill(0)
            throw error
        }
    }

    override suspend fun restore(validated: ValidatedBackup) =
        restore(validated, UUID.randomUUID().toString())

    override suspend fun restore(validated: ValidatedBackup, operationId: String) {
        requireOperationId(operationId)
        validated.beginConsumption()
        val secretMutation = SecretMutationRevision.start()
        var lockAcquired = false
        try {
            restoreMutex.lock()
            lockAcquired = true
            withContext(Dispatchers.IO) {
        if (hasCompletedRestoreLocked(operationId)) return@withContext
        requireWorkspaceMutationJournalRecovered()
        requireCanonicalRestoreContent(validated)
        if (journal.read() != null) throw BackupValidationException("存在未恢复的 restore journal，请先执行 recoverInterruptedRestore")
        validateAvatarPartition(validated)
        validatePortraitPartition(validated)
        validateRecordingPartition(validated)
        val recordingBlobs = validated.recordingBlobs()
        if (recordingBlobs.isNotEmpty() && recordingsRoot == null) {
            throw BackupValidationException("录音恢复根目录未配置")
        }
        val imported = parseValidatedDatabase(validated)
        if (imported.tables.keys != backupTables().toSet()) throw BackupValidationException("数据库 payload 表清单不完整或包含未知表")
        validateRowsAgainstRoomSchema(imported)
        StoryBackupPolicy.validate(imported)
        val avatarPlan = AvatarBackupFiles.planRestoreBlobs(
            imported, parseValidatedPreferences(validated), validated.avatarBlobs(),
            avatarRoot, validated.manifest.formatVersion >= 3,
        )
        val layerSet = validated.manifest.layers?.keys
        val portraitPlan = PortraitBackupFiles.planRestore(
            avatarPlan.payload, validated.portraitBlobs(), portraitRoot, validated.manifest.portraitReferences == true,
        )
        val importedPayload = StoryBackupPolicy.interruptImportedRuns(portraitPlan.payload)
        val restoredSessionIds = layerSet?.let { importedPayload.ids("sessions", "id") }
        val localRoot = if (layerSet != null) Files.createTempDirectory(restoreParent, ".merge-") else null
        try {
        val local = localRoot?.let { database.runInDatabaseTransaction { readDiskPayload(it) } }
        val mergedPayload = if (local == null) importedPayload else mergeLayers(importedPayload, local, layerSet!!, validated)
        val fileBlobs = if (local == null) validated.fileBlobs() else {
            val policy = BackupLayerPolicy.Index(local.tables)
            local.rows(FILE_TABLE).asSequence().filter { policy.layer(FILE_TABLE, it) !in layerSet!! && !it.requiredBoolean("is_directory") }
                .associate { row -> row.requiredString("uuid") to BackupBlob.File(Paths.get(row.requiredString("physical_root_path")).resolve(normalizeMaterializedPath(row.requiredString("materialized_path")).joinToString("/"))) } + validated.fileBlobs()
        }
        val importedFileIds = importedPayload.rows(FILE_TABLE).map { it.requiredString("uuid") }.toSet()
        val preferenceSnapshot = avatarPlan.preferences
        val importsVoiceprints = preferenceSnapshot.entries.any { it.namespace == BackupPreferencePolicy.VOICE_NAMESPACE }
        val localPreferences = preferences.snapshot(BackupPackageLimits.MAX_ENTRY_BYTES, includeVoiceprints = importsVoiceprints)
        val beforePreferences = when {
            !importsVoiceprints -> localPreferences.withoutVoiceprints()
            localPreferences.entries.any { it.namespace == BackupPreferencePolicy.VOICE_NAMESPACE } -> localPreferences
            else -> localPreferences.copy(entries = localPreferences.entries + BackupPreferenceEntry(
                BackupPreferencePolicy.VOICE_NAMESPACE, "library", "[]",
            ))
        }
        val unchangedEmbeddingSettings = sameEmbeddingSettings(beforePreferences, preferenceSnapshot)
        val currentEmbeddingSpace = if (unchangedEmbeddingSettings) runCatching(embeddingSpaceKey).getOrNull() else null
        val parsedPayload = prepareRestoredGraphAndVectors(
            mergedPayload, importedPayload, layerSet, validated.manifest.databaseSchemaVersion,
            validated.manifest.embedding, embeddingModelId(preferenceSnapshot), currentEmbeddingSpace,
            embeddingConfiguredDimension(preferenceSnapshot), unchangedEmbeddingSettings,
        )
        if (layerSet == null) validatePayload(parsedPayload, fileBlobs)
        validateSecrets(validated.secrets, preferenceSnapshot.providerIds)
        val payload = if (layerSet == null) normalizeBranchSessions(parsedPayload) else parsedPayload

        val restoreId = operationId
        val stagingRoot = restoreParent.resolve(".restore-$restoreId.tmp")
        val finalRoot = restoreParent.resolve("restore-$restoreId")
        var transformed = transformPaths(payload, finalRoot, if (layerSet == null) null else importedFileIds)
        validatePayload(transformed, fileBlobs, layerSet != null, if (layerSet == null) null else importedFileIds)
        var expectedFingerprint = fingerprint(transformed)
        val plannedSkills = validated.skills?.let {
            (skillRestore ?: throw BackupValidationException("技能恢复根目录未配置")).plan(restoreId)
        }
        val avatarPartition = when {
            avatarRoot != null && localRoot != null ->
                AvatarBackupFiles.withRetainedFiles(payload, avatarPlan.blobs, avatarRoot, localRoot)
            avatarPlan.blobs.isNotEmpty() -> SkillBackupPartition(emptyMap(), SkillBackupMetadata(), avatarPlan.blobs)
            else -> null
        }
        val plannedAvatars = avatarPartition?.let { requireAvatarRestore().plan(restoreId) }
        val portraitPartition = portraitRoot?.let { root ->
            val files = if (localRoot == null) portraitPlan.files
            else PortraitBackupFiles.retainedFiles(payload, portraitPlan.files, root, localRoot)
            if (files.isEmpty() && !Files.exists(root, LinkOption.NOFOLLOW_LINKS)) null
            else SkillBackupPartition(emptyMap(), SkillBackupMetadata(), files)
        }
        val plannedPortraits = portraitPartition?.let { requirePortraitRestore().plan(restoreId) }
        preferences.preflightRestore(restoreId, beforePreferences, preferenceSnapshot)
        val eligibleIds = eligibleSecretIds(preferenceSnapshot.providerIds + beforePreferences.providerIds) + validated.secrets.keys
        val includeSecretLayer = validated.manifest.containsSecrets
        val proxyKey = SecretCatalog.builtInProxyBackupSnapshot
        val preserveProxy = validateProxySnapshot == null ||
            (proxyKey !in validated.secrets && validated.manifest.includesBuiltInProxy == null)
        val restoreIds = if (preserveProxy) eligibleIds - proxyKey else eligibleIds
        val beforeSecrets = if (includeSecretLayer) secrets.snapshotForRestore(restoreIds, BackupPackageLimits.MAX_ENTRY_BYTES) else emptyMap()
        val afterSecrets = if (includeSecretLayer) {
            validated.secrets.filterKeys { !preserveProxy || it != proxyKey }.mapValuesTo(linkedMapOf()) { it.value.copyOf() }.apply {
                if (layerSet != null && validated.manifest.databaseSchemaVersion < 19) {
                    beforeSecrets.filterKeys { it != proxyKey && SecretCatalog.addedInBackupV19(it) }.forEach { (id, value) ->
                        if (id !in this) put(id, value.copyOf())
                    }
                }
            }
        } else emptyMap()
        var record = RestoreJournalRecord(
            txId = restoreId,
            expectedDatabaseFingerprint = expectedFingerprint,
            oldRootIdentity = currentOldRootIdentity(layerSet),
            newRootIdentity = finalRoot.fileName.toString(),
            newRootFileKey = null,
            phase = RestoreJournalPhase.PREPARED,
            skills = plannedSkills,
            avatars = plannedAvatars,
            portraits = plannedPortraits,
            summary = if (layerSet == null) null else validated.restoreSummary,
            secretsIncluded = includeSecretLayer,
        )

        try {
            journal.write(record)
            preferences.prepare(restoreId, beforePreferences, preferenceSnapshot)
            if (record.secretsIncluded) secrets.prepare(restoreId, beforeSecrets, afterSecrets)
            crashHook.hit(RestoreCrashPoint.JOURNAL_PREPARED)
            val staged = stageFiles(stagingRoot, transformed, fileBlobs.filterKeys { layerSet == null || it in importedFileIds }, if (layerSet == null) null else importedFileIds)
            transformed = staged.payload
            validatePayload(transformed, fileBlobs, layerSet != null, if (layerSet == null) null else importedFileIds)
            expectedFingerprint = fingerprint(transformed)
            record = record.copy(expectedDatabaseFingerprint = expectedFingerprint)
            journal.write(record)
            val expectedTree = staged.expectedTree
            moveAtomically(stagingRoot, finalRoot)
            restoreFileOperations.verifyAndSync(finalRoot, expectedTree)
            record = record.copy(newRootFileKey = PersistentFileIdentity.read(finalRoot))
            journal.write(record)
            crashHook.hit(RestoreCrashPoint.FILES_MOVED)
            validated.skills?.let { partition ->
                record = record.copy(skills = skillRestore!!.stage(restoreId, partition, record.skills!!, finalRoot))
                journal.write(record)
                crashHook.hit(RestoreCrashPoint.SKILLS_STAGED)
            }

            record.avatars?.let { planned ->
                record = record.copy(avatars = requireAvatarRestore().stage(
                    restoreId, checkNotNull(avatarPartition), planned, finalRoot,
                ))
                journal.write(record)
                crashHook.hit(RestoreCrashPoint.AVATARS_STAGED)
            }

            record.portraits?.let { planned ->
                record = record.copy(portraits = requirePortraitRestore().stage(
                    restoreId, checkNotNull(portraitPartition), planned, finalRoot,
                ))
                journal.write(record)
                crashHook.hit(RestoreCrashPoint.PORTRAITS_STAGED)
            }

            // Task 8 仍须在应用层冻结其它 DB/文件 writer；本地 mutex 只串行化 restore/recovery。
            restoreFileOperations.verifyAndSync(finalRoot, expectedTree)
            if (currentOldRootIdentity(layerSet) != record.oldRootIdentity) {
                throw BackupValidationException("恢复期间旧 managed root 身份发生变化")
            }
            database.runInDatabaseTransaction {
                if (layerSet == null) {
                    clearAllRestorableTables()
                    insertPayload(transformed)
                    database.rotateRealtimeReplicaAfterRestoreInTx()
                } else replaceLayers(transformed, local!!, layerSet, validated.manifest.databaseSchemaVersion < 17)
                if (restoredSessionIds == null || restoredSessionIds.isNotEmpty()) {
                    InteractiveInputReconciler(database).reconcileInTransaction(restoredSessionIds)
                }
                SftpMountBackupPolicy.replace(database.externalMountDao(), transformed.rows(SftpMountBackupPolicy.TABLE))

                ResourceRegistryBackfill.run(database, projectsRoot = null)
                database.executeBoundSql("INSERT OR IGNORE INTO kg_collections(id,kind,title,root_ref,created_at) VALUES('shared','shared','通用知识',NULL,0)")
                database.executeBoundSql("INSERT INTO vectors_fts(vectors_fts) VALUES('rebuild')")
                com.promenar.infinity.data.rag.KgCollectionRepository(database).reconcileDocuments()
                val graphIds = database.withReadSql("SELECT id FROM kg_collections") { cursor ->
                    buildList { while (cursor.step()) add(cursor.getString(0)) }
                }
                graphIds.forEach { com.promenar.infinity.data.rag.KgCollectionRepository(database).refreshNaturalOrder(it) }
                database.withReadSql("PRAGMA foreign_key_check") { cursor ->
                    if (cursor.step()) throw BackupValidationException("恢复后外键校验失败: ${cursor.getString(0)}")
                }
                record.skills?.let { skillRestore!!.commit(restoreId, it) }
                record.avatars?.let { requireAvatarRestore().commit(restoreId, it) }
                record.portraits?.let { requirePortraitRestore().commit(restoreId, it) }
                if (recordingBlobs.isNotEmpty()) {
                    RecordingBackupFiles.restore(checkNotNull(recordingsRoot).toFile(), recordingBlobs)
                }
                preferences.commitPrepared(restoreId)
                if (record.secretsIncluded) secrets.commitPrepared(restoreId)
                crashHook.hit(RestoreCrashPoint.EXTERNAL_COMMITTED)
                writeDatabaseCommitMarker(record)
            }
            crashHook.hit(RestoreCrashPoint.ROOM_COMMITTED)
            record = record.copy(phase = RestoreJournalPhase.COMMITTED)
            journal.write(record)
            crashHook.hit(RestoreCrashPoint.JOURNAL_COMMITTED)
            finishCommitted(record)
        } catch (error: Throwable) {
            if (error is SimulatedRestoreProcessDeath) throw error
            val recoveryFailure = runCatching {
                withContext(NonCancellable) { recoverInterruptedRestoreLocked() }
            }.exceptionOrNull()
            recoveryFailure?.let { error.addSuppressed(it) }
            throw error
        } finally {
            beforeSecrets.values.forEach { it.fill(0) }
            afterSecrets.values.forEach { it.fill(0) }
        }
        } finally { localRoot?.let(BackupStreams::deleteTree) }
            }
        } finally {
            if (lockAcquired) restoreMutex.unlock()
            secretMutation.close()
            validated.close()
        }
    }

    override suspend fun recoverInterruptedRestore() = restoreMutex.withLock { recoverInterruptedRestoreLocked() }

    override suspend fun hasCompletedRestore(operationId: String): Boolean = withContext(Dispatchers.IO) {
        requireOperationId(operationId)
        hasCompletedRestoreLocked(operationId)
    }

    // journal 只在补偿全部成功（或提交收尾完成并写回执）后删除；无 journal 且无回执即证明现有数据未被改动。
    override suspend fun isRestoreSettledWithoutApplying(operationId: String): Boolean = restoreMutex.withLock {
        withContext(Dispatchers.IO) {
            requireOperationId(operationId)
            journal.read() == null && !hasCompletedRestoreLocked(operationId)
        }
    }

    private suspend fun recoverInterruptedRestoreLocked() = withContext(Dispatchers.IO + NonCancellable) {
        var record = journal.read() ?: return@withContext
        record.skills?.let { skills ->
            val recovered = requireSkillRestore().recoverRecord(record.txId, skills)
            if (recovered != skills) {
                record = record.copy(skills = recovered)
                journal.write(record)
            }
        }
        record.avatars?.let { avatars ->
            val recovered = requireAvatarRestore().recoverRecord(record.txId, avatars)
            if (recovered != avatars) {
                record = record.copy(avatars = recovered)
                journal.write(record)
            }
        }
        record.portraits?.let { portraits ->
            val recovered = requirePortraitRestore().recoverRecord(record.txId, portraits)
            if (recovered != portraits) {
                record = record.copy(portraits = recovered)
                journal.write(record)
            }
        }
        val failures = mutableListOf<Throwable>()
        val databaseCommitted = when (record.phase) {
            RestoreJournalPhase.COMMITTED -> true
            RestoreJournalPhase.PREPARED -> {
                if (record.newRootFileKey == null) false else hasDatabaseCommitMarker(record)
            }
        }

        if (databaseCommitted) {
            runCatching { preferences.commitPrepared(record.txId) }.onFailure(failures::add)
            if (record.secretsIncluded) runCatching { secrets.commitPrepared(record.txId) }.onFailure(failures::add)
            if (failures.isEmpty()) {
                runCatching { finishCommitted(record.copy(phase = RestoreJournalPhase.COMMITTED)) }
                    .onFailure(failures::add)
            }
        } else {
            runCatching { preferences.rollbackPrepared(record.txId) }.onFailure(failures::add)
            if (record.secretsIncluded) runCatching { secrets.rollbackPrepared(record.txId) }.onFailure(failures::add)
            record.skills?.let { skills ->
                runCatching { requireSkillRestore().rollback(record.txId, skills) }.onFailure(failures::add)
            }
            record.avatars?.let { avatars ->
                runCatching { requireAvatarRestore().rollback(record.txId, avatars) }.onFailure(failures::add)
            }
            record.portraits?.let { portraits ->
                runCatching { requirePortraitRestore().rollback(record.txId, portraits) }.onFailure(failures::add)
            }
            runCatching { deleteOwnedRestoreRoots(record) }.onFailure(failures::add)
            if (failures.isEmpty()) {
                runCatching { preferences.finalizePrepared(record.txId) }.onFailure(failures::add)
                if (record.secretsIncluded) runCatching { secrets.finalizePrepared(record.txId) }.onFailure(failures::add)
            }
            if (failures.isEmpty()) runCatching { journal.delete() }.onFailure(failures::add)
        }
        if (failures.isNotEmpty()) {
            val composite = BackupValidationException("中断恢复补偿失败，journal 已保留")
            failures.forEach(composite::addSuppressed)
            throw composite
        }
    }

    private suspend fun readDatabasePayload(): DatabaseBackupPayload {

        val budget = MaterializationBudget(BackupPackageLimits.MAX_IN_MEMORY_BYTES)
        val externalIds = externalWorkspaceIds()
        val tables = backupTables().associateWith { table ->
            val sql = "SELECT ${snapshotProjection(table)} FROM `${snapshotTable(table)}`" + mediaSnapshotRowsSql(table, null)
            database.withReadSql(sql) { cursor -> cursorRows(cursor, budget, table).mapNotNull { portableSnapshotRow(table, it, externalIds) } }
        }
        return StoryBackupPolicy.snapshotStudioReferences(DatabaseBackupPayload(DATABASE_SCHEMA_VERSION, tables))
            .also(::validateLongTermMemories)
            .also(SftpMountBackupPolicy::validate)
    }

    private fun cursorRows(cursor: DatabaseReadRows, budget: MaterializationBudget, table: String): List<JsonObject> = buildList {
        while (cursor.step()) {
            add(JsonObject(buildMap {
                cursor.columnNames.forEachIndexed { index, name ->
                    val value = when (cursor.columnType(index)) {
                        BackupSqlType.NULL -> JsonNull
                        BackupSqlType.INTEGER -> JsonPrimitive(cursor.getLong(index))
                        BackupSqlType.FLOAT -> JsonPrimitive(cursor.getDouble(index))
                        BackupSqlType.STRING -> JsonPrimitive(cursor.getString(index))
                        BackupSqlType.BLOB -> if (isPortableBlob(table, name)) JsonPrimitive(java.util.Base64.getEncoder().encodeToString(cursor.getBlob(index)))
                            else throw BackupValidationException("用户源表不允许未声明的 BLOB 字段: $name")
                    }
                    budget.consume(name.toByteArray().size.toLong() + value.toString().toByteArray().size + 32L)
                    put(name, value)
                }
            }))
        }
    }

    private fun snapshotFiles(payload: DatabaseBackupPayload, memoryBudget: Long): SnapshotFilesResult {
        val rows = payload.rows(FILE_TABLE)
        val fileRows = rows.filterNot { it.requiredBoolean("is_directory") }
        if (fileRows.size > BackupPackageLimits.MAX_ENTRIES - 2) throw BackupValidationException("备份文件项过多", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        var declaredTotal = 0L
        fileRows.forEach { row ->
            val size = row.requiredLong("size_bytes")
            if (size < 0 || size > BackupPackageLimits.MAX_ENTRY_BYTES) {
                throw BackupValidationException("文件声明大小超过备份限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
            }
            declaredTotal = Math.addExact(declaredTotal, size)
            if (declaredTotal > BackupPackageLimits.MAX_TOTAL_BYTES || declaredTotal > memoryBudget) {
                throw BackupValidationException("文件声明总大小超过备份或内存安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
            }
        }
        val result = linkedMapOf<String, ByteArray>()
        val hashes = linkedMapOf<String, String>()
        try {
            rows.forEach { row ->
                val id = row.requiredString("uuid")
                if (row.requiredBoolean("is_directory")) return@forEach
                if (result.containsKey(id)) throw BackupValidationException("文件 UUID 重复")
                val path = resolveSnapshotPath(row)
                val (bytes, actualHash) = readStableFile(path, row.requiredLong("size_bytes"), id)
                val declaredHash = row.requiredString("hash")
                if (declaredHash.isNotBlank() && !declaredHash.equals(actualHash, ignoreCase = true)) {
                    bytes.fill(0)
                    throw BackupValidationException("文件摘要不一致", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
                }
                result[id] = bytes
                hashes[id] = actualHash
            }
            val updatedRows = rows.map { row ->
                val hash = hashes[row.requiredString("uuid")]
                if (hash == null) row else JsonObject(row + ("hash" to JsonPrimitive(hash)))
            }
            return SnapshotFilesResult(
                payload.copy(tables = payload.tables + (FILE_TABLE to updatedRows)),
                result,
            )
        } catch (error: Throwable) {
            result.values.forEach { it.fill(0) }
            throw error
        }
    }

    private fun readStableFile(path: Path, declaredSize: Long, id: String): Pair<ByteArray, String> {
        val before = Files.readAttributes(
            path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS
        )
        if (!before.isRegularFile || before.isSymbolicLink || before.size() != declaredSize) {
            throw BackupValidationException("文件读取前属性与声明不一致: $id", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        val realBefore = path.toRealPath(LinkOption.NOFOLLOW_LINKS)
        val bytes = ByteArray(declaredSize.toInt())
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            openNoFollow(path).use { channel ->
                var offset = 0
                while (offset < bytes.size) {
                    val count = channel.read(java.nio.ByteBuffer.wrap(bytes, offset, bytes.size - offset))
                    if (count < 0) break
                    if (count == 0) continue
                    digest.update(bytes, offset, count)
                    offset += count
                }
                if (offset != bytes.size || channel.read(java.nio.ByteBuffer.allocate(1)) != -1) {
                    throw BackupValidationException("文件读取大小发生变化: $id", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
                }
            }
            snapshotReadHook(path)
            val after = Files.readAttributes(
                path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS
            )
            val realAfter = path.toRealPath(LinkOption.NOFOLLOW_LINKS)
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            val afterHash = hashFileWithoutAccumulating(path, declaredSize)
            val finalAttributes = Files.readAttributes(
                path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS
            )
            val finalReal = path.toRealPath(LinkOption.NOFOLLOW_LINKS)
            if (before.fileKey() != after.fileKey() || before.size() != after.size() ||
                before.lastModifiedTime() != after.lastModifiedTime() || realBefore != realAfter || hash != afterHash ||
                after.fileKey() != finalAttributes.fileKey() || after.size() != finalAttributes.size() ||
                after.lastModifiedTime() != finalAttributes.lastModifiedTime() || realAfter != finalReal
            ) throw BackupValidationException("文件在 snapshot 期间发生变化: $id", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
            return bytes to hash
        } catch (error: BackupValidationException) {
            bytes.fill(0)
            throw error
        } catch (error: Exception) {
            bytes.fill(0)
            throw BackupValidationException("无法稳定读取备份源文件: $id", error, reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
    }

    private fun hashFileWithoutAccumulating(path: Path, expectedSize: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        openNoFollow(path).use { channel ->
            val buffer = java.nio.ByteBuffer.allocate(64 * 1024)
            while (true) {
                buffer.clear()
                val count = channel.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                total += count
                if (total > expectedSize) throw BackupValidationException("文件复核读取超过声明大小", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
                digest.update(buffer.array(), 0, count)
            }
        }
        if (total != expectedSize) throw BackupValidationException("文件复核读取大小变化", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun openNoFollow(path: Path): java.nio.channels.SeekableByteChannel {
        val stream = Files.newDirectoryStream(path.parent)
        if (stream is java.nio.file.SecureDirectoryStream<Path>) {
            return try {
                val channel = stream.newByteChannel(
                    path.fileName,
                    setOf(java.nio.file.StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS),
                )
                ClosingSeekableByteChannel(channel, stream)
            } catch (error: Throwable) {
                stream.close()
                throw error
            }
        }
        stream.close()
        return java.nio.channels.FileChannel.open(
            path,
            java.nio.file.StandardOpenOption.READ,
            LinkOption.NOFOLLOW_LINKS,
        )
    }

    private data class TrustedSourceRoot(
        val supplied: Path,
        val path: Path,
        val fileKey: String,
        val restoreContainer: Path?,
    )

    private data class SnapshotRoot(val trusted: TrustedSourceRoot, val real: Path)

    private fun resolveSnapshotPath(row: JsonObject, snapshotRoots: MutableMap<String, SnapshotRoot>? = null): Path {
        val value = row.requiredString("physical_root_path")
        val cached = snapshotRoots?.get(value)
        val (root, rootReal) = if (cached != null) {
            val trusted = cached.trusted
            // 复用受信父目录匹配，逐文件复核可替换祖先、已绑定根身份及恢复容器标记。
            FileRestoreJournal.rejectSymlinkAncestors(trusted.path)
            if (trusted.supplied != trusted.path) FileRestoreJournal.rejectSymlinkAncestors(trusted.supplied)
            if (fileKey(trusted.path) != trusted.fileKey ||
                trusted.supplied != trusted.path && fileKey(trusted.supplied) != trusted.fileKey ||
                trusted.restoreContainer?.let { !isOwnedRestoreContainer(it) } == true
            ) throw BackupValidationException("备份文件根目录身份已变化", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
            trusted.path to cached.real
        } else {
            val trusted = requireTrustedSourceRoot(value)
            val real = trusted.path.toRealPath()
            snapshotRoots?.put(value, SnapshotRoot(trusted, real))
            trusted.path to real
        }
        val relative = normalizeMaterializedPath(row.requiredString("materialized_path"))
        var current = root
        relative.forEach { segment ->
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) throw BackupValidationException("备份文件路径包含符号链接", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        val candidate = current.normalize()
        val real = try {
            candidate.toRealPath()
        } catch (error: Exception) {
            throw BackupValidationException("备份源文件不存在", error, reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        if (!real.startsWith(rootReal) || !Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("备份文件越出根目录或不是普通文件", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        return real
    }

    private fun estimateWorkspaceFileBytes(row: JsonObject, snapshotRoots: MutableMap<String, SnapshotRoot>): Long? = try {
        // 快照会跳过不可用文件，预估也只计入仍可定位且大小符合登记的文件。
        row.requiredLong("size_bytes").also { size -> resolveStreamedWorkspaceFile(row, size, snapshotRoots) }
    } catch (error: java.util.concurrent.CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    private fun resolveStreamedWorkspaceFile(row: JsonObject, size: Long, snapshotRoots: MutableMap<String, SnapshotRoot>): Path {
        val path = resolveSnapshotPath(row, snapshotRoots)
        val attributes = Files.readAttributes(
            path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS,
        )
        if (!attributes.isRegularFile || attributes.size() != size) {
            throw BackupValidationException("源文件属性与登记不一致", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        return path
    }

    private suspend fun snapshotSecrets(providerIds: Set<String>, maxTotalBytes: Long): Map<SecretId, ByteArray> =
        secrets.snapshot(eligibleSecretIds(providerIds), maxTotalBytes)

    override suspend fun validateStaged(validated: ValidatedBackup) = withContext(Dispatchers.IO) {
        requireCanonicalRestoreContent(validated)
        val payload = parseValidatedDatabase(validated)
        validateAvatarPartition(validated)
        validatePortraitPartition(validated)
        validateRecordingPartition(validated)
        val layered = validated.manifest.layers != null
        // 分层合并会保留历史会话并报告不可用的助手或目录登记，其中也包括全选备份。
        validatePayload(
            payload, validated.fileBlobs(), allowUnavailableSessions = layered, allowMissingWorkspaceRoots = layered,
        )
        val prefs = parseValidatedPreferences(validated)
        validateSecrets(validated.secrets, prefs.providerIds)
        val avatarPlan = AvatarBackupFiles.planRestoreBlobs(
            payload, prefs, validated.avatarBlobs(), avatarRoot, validated.manifest.formatVersion >= 3,
        )
        preferences.validateRestoreSnapshot(avatarPlan.preferences)
        PortraitBackupFiles.planRestore(payload, validated.portraitBlobs(), portraitRoot, validated.manifest.portraitReferences == true)
        Unit
    }

    private fun BackupPreferenceSnapshot.withoutVoiceprints() =
        copy(entries = entries.filterNot { it.namespace == BackupPreferencePolicy.VOICE_NAMESPACE })

    private fun parseValidatedPreferences(validated: ValidatedBackup): BackupPreferenceSnapshot {
        val prefs = if (validated.manifest.layers == null) parsePreferences(validated.preferences)
        else validated.blobs["preferences.json"]?.open()?.use {
            sanitizePreferences(json.decodeFromStream<BackupPreferenceSnapshot>(it), rejectUnsafe = true)
        } ?: throw BackupValidationException("核心层缺少偏好")
        if (prefs.entries.any { it.namespace == BackupPreferencePolicy.VOICE_NAMESPACE }) {
            throw BackupValidationException("声纹需要独立的加密备份条目")
        }
        val source = validated.blobs[BackupPreferencePolicy.VOICE_ENTRY] ?: return prefs
        if (!validated.manifest.encrypted || source.size !in 2..com.promenar.infinity.recording.RecordingVoiceStore.MAX_BYTES.toLong()) {
            throw BackupValidationException("声纹备份必须加密且符合大小限制")
        }
        val bytes = ByteArray(source.size.toInt())
        val value = try {
            java.io.DataInputStream(source.open()).use { input ->
                input.readFully(bytes)
                if (input.read() != -1) throw BackupValidationException("声纹库备份内容大小无效")
            }
            val text = bytes.decodeToString(throwOnInvalidSequence = true)
            com.promenar.infinity.recording.RecordingVoiceStore.decode(text)
            text
        } catch (error: Exception) {
            throw BackupValidationException("声纹库备份内容无效", error)
        } finally { bytes.fill(0) }
        return prefs.copy(entries = prefs.entries + BackupPreferenceEntry(BackupPreferencePolicy.VOICE_NAMESPACE, "library", value))
    }

    private suspend fun parseValidatedDatabase(validated: ValidatedBackup): DatabaseBackupPayload =
        stripImportedExternalWorkspaces(upgradeMemoryPause(parseValidatedDatabaseContent(validated)))
            .also { MediaQueueBackupPolicy.validateRows(it.tables) }
            .also(SftpMountBackupPolicy::validate)

    /** 单文件与分层备份都可能来自尚无停用列的版本；仅补缺字段，保留严格类型校验。 */
    private fun upgradeMemoryPause(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val memories = payload.tables[LONG_TERM_MEMORY_TABLE] ?: return payload
        val upgraded = BackupDatabaseRows.map(memories) { row ->
            if ("paused" in row) row else JsonObject(row + ("paused" to JsonPrimitive(0)))
        }
        return payload.copy(tables = payload.tables + (LONG_TERM_MEMORY_TABLE to upgraded))
    }

    private suspend fun parseValidatedDatabaseContent(validated: ValidatedBackup): DatabaseBackupPayload {
        if (validated.manifest.layers == null) {
            val parsed = parseDatabase(validated.database)
            val optionalTables = setOf("agent_rule_revisions", SftpMountBackupPolicy.TABLE, TOOL_LEDGER_TABLE) +
                if (validated.manifest.databaseSchemaVersion < 19) KEYCHAIN_TABLES else emptySet()
            return parsed.copy(tables = parsed.tables + optionalTables.filter { it in backupTables() && it !in parsed.tables }.associateWith { emptyList() })
        }
        if (validated.manifest.databaseSchemaVersion !in 13..DATABASE_SCHEMA_VERSION) throw BackupValidationException("数据库备份版本不兼容")
        val allTableEntries = validated.manifest.entries.filter { it.path.startsWith("database/") }.groupBy { it.path.split('/')[1] }
        val supportedTables = backupTables()
        if (allTableEntries.keys.any { it !in supportedTables }) throw BackupValidationException("备份包含当前应用不支持的数据表")
        if (allTableEntries[SftpMountBackupPolicy.TABLE].orEmpty().any { it.layer != BackupLayer.CORE }) {
            throw BackupValidationException("SFTP 挂载备份必须属于核心层")
        }
        val tableEntries = if (validated.manifest.databaseSchemaVersion < 16) allTableEntries.filterKeys { it !in GRAPH_VECTOR_TABLES } else allTableEntries
        if (validated.manifest.databaseSchemaVersion == 13 && "knowledge_citations" in tableEntries) {
            throw BackupValidationException("v13 备份不应包含引用表")
        }
        val layers = validated.manifest.layers.keys
        supportedTables.forEach { table -> layers.forEach { layer ->
            if (BackupLayerPolicy.tableLayer(table, layer) == layer && tableEntries[table].orEmpty().none { it.layer == layer } &&
                table != SftpMountBackupPolicy.TABLE && table != TOOL_LEDGER_TABLE &&
                !(table == "agent_rule_revisions" && validated.manifest.databaseSchemaVersion == 13) &&
                !(table == "knowledge_citations" && validated.manifest.databaseSchemaVersion == 13) &&
                !(table == LONG_TERM_MEMORY_TABLE && layer != BackupLayer.CORE && validated.manifest.databaseSchemaVersion < 17) &&
                !(table in GRAPH_VECTOR_TABLES && validated.manifest.databaseSchemaVersion < 16) &&
                !(table in TIMELINE_TABLES && validated.manifest.databaseSchemaVersion < 18) &&
                !(table in KEYCHAIN_TABLES && validated.manifest.databaseSchemaVersion < 19) &&
                !(table in setOf("productions", "session_productions") && validated.manifest.databaseSchemaVersion < 20) &&
                !(table in MediaQueueBackupPolicy.tables && validated.manifest.databaseSchemaVersion < 21) &&
                !(table in StoryBackupPolicy.tables && validated.manifest.databaseSchemaVersion < StoryBackupPolicy.FIRST_PORTABLE_VERSION) &&
                table !in StoryBackupPolicy.studioTables &&
                !(table == "kg_folder_settings" && validated.manifest.databaseSchemaVersion < 15)) {
                throw BackupValidationException("备份层缺少数据表: $table")
            }
        } }
        val shards = tableEntries.mapValues { (_, entries) ->
            entries.sortedBy { it.path }.map { entry -> entry to BackupDatabaseRows.read(listOf(validated.blobs.getValue(entry.path))) }
        }
        val payload = DatabaseBackupPayload(DATABASE_SCHEMA_VERSION, supportedTables.associateWith { table ->
            BackupDatabaseRows.join(shards[table].orEmpty().map { it.second })
        })
        val index = BackupLayerPolicy.Index(payload.tables)
        val fileIndex = payload.rows(FILE_TABLE).associateBy { it.requiredString("uuid") }
        shards.forEach { (table, entries) -> entries.forEach { (entry, rows) ->
            val fixedLayer = BackupLayerPolicy.tableLayer(table)
            if (fixedLayer != null) {
                if (fixedLayer != entry.layer) throw BackupValidationException("数据库记录与层归属不一致")
            } else rows.forEach rowLoop@ { row ->
                if (table == "kg_folder_settings" && !validKgSetting(row, fileIndex)) return@rowLoop
                if (index.layer(table, row) != entry.layer) throw BackupValidationException("数据库记录与层归属不一致")
            }
        } }
        val upgraded = if (validated.manifest.databaseSchemaVersion < 17) upgradeRetrievalPermissions(payload) else payload
        return filterFolderSettings(
            StoryBackupPolicy.upgradeStudio(
                if (validated.manifest.databaseSchemaVersion < StoryBackupPolicy.FIRST_PORTABLE_VERSION) StoryBackupPolicy.upgradeLegacy(upgraded) else upgraded,
            ),
        )
    }

    private fun validKgSetting(row: JsonObject, files: Map<String, JsonObject>): Boolean {
        val file = files[row.requiredString("folder_id")] ?: return false
        val mode = row.requiredString("mode")
        return if (file.requiredBoolean("is_directory")) mode in setOf("AUTO", "WORK", "SHARED", "MERGE_PARENT")
        else mode in setOf("DOC_STANDALONE", "DOC_SHARED") || mode.startsWith("DOC_COLLECTION:work:") && mode.length > "DOC_COLLECTION:work:".length
    }

    private fun filterFolderSettings(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        if ("kg_folder_settings" !in payload.tables) return payload
        val files = payload.rows(FILE_TABLE).associateBy { it.requiredString("uuid") }
        return payload.copy(tables = payload.tables + ("kg_folder_settings" to payload.rows("kg_folder_settings").filter { validKgSetting(it, files) }))
    }

    private suspend fun mergeLayers(imported: DatabaseBackupPayload, local: DatabaseBackupPayload, layers: Set<BackupLayer>, validated: ValidatedBackup): DatabaseBackupPayload {
        val policy = BackupLayerPolicy.Index(local.tables)
        val replacedSessions = local.rows("sessions").filter { policy.layer("sessions", it) in layers }
            .map { it.requiredString("id") }.toSet() + imported.rows("sessions").map { it.requiredString("id") }
        val degraded = mutableMapOf<String, Int>()
        fun record(category: String) { degraded[category] = (degraded[category] ?: 0) + 1 }
        val legacyWithoutCitations = validated.manifest.databaseSchemaVersion == 13
        val unchangedLegacySessions = if (legacyWithoutCitations) {
            val relevant = local.rows("knowledge_citations").mapNotNull { it.optionalString("session_id") }
                .filter { it in replacedSessions }.toSet()
            val fields = listOf("id", "session_id", "role", "content", "parent_message_id", "rag_references",
                "execution_steps", "tool_calls", "tool_call_id", "name", "created_at")
            fun fingerprints(rows: List<JsonObject>) = rows.asSequence()
                .filter { it.requiredString("session_id") in relevant }
                .groupBy { it.requiredString("session_id") }
                .mapValues { (_, messages) -> messages.sortedBy { it.requiredString("id") }
                    .map { message -> fields.map { message[it] ?: JsonNull } } }
            val before = fingerprints(local.rows("messages"))
            val after = fingerprints(imported.rows("messages"))
            relevant.filterTo(hashSetOf()) { it in before && before[it] == after[it] }
        } else emptySet()
        if (legacyWithoutCitations) local.rows("knowledge_citations").forEach { row ->
            val session = row.optionalString("session_id")
            if (session != null && session in replacedSessions && session !in unchangedLegacySessions) {
                record("legacy_citation_source_changed")
            }
        }
        val tables = backupTables().associateWith { table ->
            if (table == SftpMountBackupPolicy.TABLE) {
                imported.rows(table)
            } else if (table in MediaQueueBackupPolicy.tables) {
                MediaQueueBackupPolicy.mergeRows(table, local.rows(table), imported.rows(table))
            } else if (table in KEYCHAIN_TABLES && validated.manifest.databaseSchemaVersion < 19) {
                local.rows(table)
            } else if (table in GRAPH_TABLES) {
                if (validated.manifest.databaseSchemaVersion >= 16) imported.rows(table) else local.rows(table)
            }
            else BackupDatabaseRows.concat(BackupDatabaseRows.select(local.rows(table)) { row ->
                if (table == LONG_TERM_MEMORY_TABLE && validated.manifest.databaseSchemaVersion < 17 && row.optionalString("owner_session_id") != null) {
                    true
                } else if (table == "knowledge_citations" && legacyWithoutCitations) {
                    val session = row.optionalString("session_id")
                    session == null || session !in replacedSessions || session in unchangedLegacySessions
                } else if (table == "knowledge_citations" && row.optionalString("session_id") != null) {
                    row.optionalString("session_id") !in replacedSessions
                } else policy.layer(table, row) !in layers
            }, imported.rows(table))
        }.toMutableMap()
        // 来源库被覆盖时，未选会话继续保有房间快照，只解除已不存在的来源链接。
        StoryBackupPolicy.sourceLinks.forEach { link ->
            val sources = tables.getValue(link.library).mapTo(hashSetOf()) { it.requiredString("id") }
            tables[link.table] = BackupDatabaseRows.map(tables.getValue(link.table)) { row ->
                if (row.optionalString(link.column)?.let { it !in sources } == true) {
                    BackupLayerPolicy.clear(row, link.column)
                } else row
            }
        }
        // 保留未替换会话仍引用的本地项目，避免只恢复核心层时产生悬空绑定。
        val projectIds = tables.getValue("productions").map { it.requiredString("id") }.toSet()
        val neededProjects = tables.getValue("session_productions").map { it.requiredString("production_id") }.toSet() - projectIds
        tables["productions"] = tables.getValue("productions") + local.rows("productions").filter { it.requiredString("id") in neededProjects }
        // 日期序号跨层共享，保留两端较大值以避免保留文件的名称被复用。
        val localSeq = local.rows("workspace_seq").associateBy { it.requiredString("date_key") }
        tables["workspace_seq"] = tables.getValue("workspace_seq").map { row ->
            val old = localSeq[row.requiredString("date_key")]
            if (old == null) row else JsonObject(row.mapValues { (key, value) ->
                if (key == "date_key") value else {
                    val previous = (old[key] as? JsonPrimitive)?.longOrNull
                    val next = (value as? JsonPrimitive)?.longOrNull
                    if (previous != null && next != null) JsonPrimitive(maxOf(previous, next)) else value
                }
            })
        } + localSeq.filterKeys { key -> tables.getValue("workspace_seq").none { it.requiredString("date_key") == key } }.values
        val fileIds = tables.getValue(FILE_TABLE).map { it.requiredString("uuid") }.toSet()
        val fileIndex = tables.getValue(FILE_TABLE).associateBy { it.requiredString("uuid") }
        tables["kg_folder_settings"] = tables.getValue("kg_folder_settings").filter { validKgSetting(it, fileIndex) }
        val agentIds = tables.getValue("agents").map { it.requiredString("id") }.toSet()
        val workspaceIds = tables.getValue(WORKSPACE_TABLE).map { it.requiredString("id") }.toSet()
        val mergedSessions = tables.getValue("sessions").map { it.requiredString("id") }.toSet()
        val mergedMessages = tables.getValue("messages").associate { it.requiredString("id") to it.requiredString("session_id") }
        fun validCitationSource(row: JsonObject): Boolean {
            val session = row.optionalString("session_id")
            val message = row.optionalString("message_id")
            return session == null && message == null || session in mergedSessions && message != null && mergedMessages[message] == session
        }
        imported.rows("knowledge_citations").forEach { if (!validCitationSource(it)) throw BackupValidationException("引用记录的来源不存在") }
        tables.getValue("knowledge_citations").forEach { row ->
            if (row.requiredString("document_id") !in fileIds) record("citation_document_unavailable")
        }
        tables["knowledge_citations"] = BackupDatabaseRows.select(tables.getValue("knowledge_citations")) {
            validCitationSource(it) && it.requiredString("document_id") in fileIds
        }
        tables.getValue("document_tags").forEach { if (it.requiredString("doc_id") !in fileIds) record("document_tag_file_unavailable") }
        val sessionsBefore = tables.getValue("sessions")
        sessionsBefore.forEach { row ->
            // 知识库系统会话归属虚拟智能体，agents 表中本就没有对应行。
            val agentId = row.requiredString("agent_id")
            if (!hasVirtualAgent(row) && agentId !in agentIds) record("session_agent_unavailable")
            if (row.optionalString("workspace_id")?.let { it !in workspaceIds } == true) record("directory_workspace_unavailable")
            if (row.optionalString("workspace_root_uuid")?.let { it !in fileIds } == true) record("session_workspace_unavailable")
        }
        tables["sessions"] = BackupDatabaseRows.map(sessionsBefore) { row ->
            if (row.optionalString("workspace_root_uuid")?.let { it !in fileIds } == true) BackupLayerPolicy.clear(row, "workspace_root_uuid", "workspace_path") else row
        }
        val sessionRoots = tables.getValue("sessions").associate { it.requiredString("id") to it.optionalString("workspace_root_uuid") }
        val artifacts = tables.getValue("artifacts")
        artifacts.forEach { row -> if (row.optionalString("workspace_path") != null && sessionRoots[row.requiredString("session_id")] == null) record("artifact_workspace_unavailable") }
        tables["artifacts"] = BackupDatabaseRows.map(artifacts) { row ->
            if (sessionRoots[row.requiredString("session_id")] == null) BackupLayerPolicy.clear(row, "workspace_path") else row
        }
        if (BackupLayer.KNOWLEDGE !in layers) imported.rows("messages").forEach { row ->
            val raw = BackupLayerPolicy.string(row, "rag_references") ?: return@forEach
            val references = runCatching { json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonArray }.getOrNull().orEmpty()
            references.forEach { reference ->
                val id = (reference as? JsonObject)?.let { BackupLayerPolicy.string(it, "documentId") }
                if (id != null && id !in fileIds) record("knowledge_document_unavailable")
            }
        }
        validated.restoreSummary = validated.restoreSummary.copy(degraded = degraded.map { BackupDegradedReference(it.key, it.value) })
        return imported.copy(tables = tables)
    }

    private suspend fun replaceLayers(payload: DatabaseBackupPayload, local: DatabaseBackupPayload, layers: Set<BackupLayer>, preserveLegacyMemory: Boolean) {

        val previous = BackupLayerPolicy.Index(local.tables)
        val next = BackupLayerPolicy.Index(payload.tables)
        val retainedMemoryIds = if (preserveLegacyMemory) local.rows(LONG_TERM_MEMORY_TABLE).filter {
            it.optionalString("owner_session_id") != null && previous.layer(LONG_TERM_MEMORY_TABLE, it) in layers
        }.mapTo(hashSetOf()) { it.requiredString("id") } else emptySet()
        data class Deletion(val columns: List<String>, val keys: List<List<String>>)
        // 删除消息父节点会级联删除子节点，主键清单必须先冻结。
        val deletions = roomBackupTables().associateWith { table ->
            val columns = database.withReadSql("PRAGMA table_info(`$table`)") { cursor -> buildList {
                val name = cursor.columnIndex("name"); val pk = cursor.columnIndex("pk")
                while (cursor.step()) if (cursor.getInt(pk) > 0) add(cursor.getString(name))
            } }
            if (columns.isEmpty()) throw BackupValidationException("备份表缺少主键")
            Deletion(columns, local.rows(table).asSequence().filter { previous.layer(table, it) in layers }
                .map { row -> columns.map { column ->
                    row.optionalString(column) ?: throw BackupValidationException("$table 缺少主键 $column")
                } }.toList())
        }
        val selected = payload.copy(tables = payload.tables.mapValues { (table, rows) ->
            // 本机引用可能依赖即将被替换的父行，必须在删除前完整读取。
            if (table == "knowledge_citations") rows.map { it }
            else if (table in GRAPH_VECTOR_TABLES) rows
            else BackupDatabaseRows.select(rows) { next.layer(table, it) in layers ||
                (table == LONG_TERM_MEMORY_TABLE && it.requiredString("id") in retainedMemoryIds) }
        })
        val retainedSessions = payload.rows("sessions").asSequence().filter { next.layer("sessions", it) !in layers }.map { row ->
            arrayOf<Any?>(row.optionalString("workspace_root_uuid"), row.optionalString("workspace_path"), row.requiredString("id"))
        }.toList()
        val retainedArtifacts = payload.rows("artifacts").asSequence().filter { next.layer("artifacts", it) !in layers }.map { row ->
            arrayOf<Any?>(row.optionalString("workspace_path"), row.requiredString("id"))
        }.toList()
        // 先冻结保留房间的来源链接，父层逐行替换会触发 SQLite 的 SET NULL。
        val retainedStoryLinks = StoryBackupPolicy.sourceLinks.associateWith { link ->
            payload.rows(link.table).asSequence().filter { next.layer(link.table, it) !in layers }.map { row ->
                arrayOf<Any?>(row.optionalString(link.column), row.requiredString(link.key))
            }.toList()
        }
        deletions.getValue("story_rooms").keys.forEach { key ->
            database.executeBoundSql("UPDATE story_rooms SET active_head_message_id = NULL WHERE session_id = ?", key.toTypedArray())
        }
        // 图谱按备份内容整体替换，向量保留未选层；先冻结并清除依赖，再插入合并结果。
        database.executeBoundSql("DELETE FROM kg_jit_cache_sources")
        database.executeBoundSql("DELETE FROM kg_jit_cache")
        listOf("kg_edge_mentions", "kg_edge_validity", "kg_entity_links", "kg_evidence", "kg_edges", "kg_nodes", "kg_collection_members", "kg_collections", "vectors_fts", "vectors").forEach { database.executeBoundSql("DELETE FROM `$it`") }
        val fileIds = deletions.getValue(FILE_TABLE).keys.map { it.single() }.toSet() + selected.rows(FILE_TABLE).map { it.requiredString("uuid") }
        fileIds.forEach { id ->
            database.executeBoundSql("DELETE FROM file_versions WHERE file_uuid = ?", arrayOf<Any?>(id))
        }
        database.executeBoundSql("DELETE FROM mcp_tool_snapshots")
        // 任一父表的分层替换都可能级联引用，先清空并在所有父表恢复后重建合并结果。
        database.executeBoundSql("DELETE FROM knowledge_citations")
        roomBackupTables().reversed().filterNot { it in GRAPH_VECTOR_TABLES || it in MediaQueueBackupPolicy.tables }.forEach { table ->
            val deletion = deletions.getValue(table)
            val statement = "DELETE FROM `$table` WHERE " + deletion.columns.joinToString(" AND ") { "`$it` = ?" }
            deletion.keys.forEach { database.executeBoundSql(statement, it.toTypedArray()) }
        }
        insertPayload(selected)
        retainedStoryLinks.forEach { (link, rows) ->
            rows.forEach { database.executeBoundSql("UPDATE `${link.table}` SET `${link.column}` = ? WHERE `${link.key}` = ?", it) }
        }
        payload.rows(FILE_TABLE).forEach { row ->
            database.executeBoundSql("UPDATE workspace_files SET vectorized_at=?,kg_extracted_at=? WHERE uuid=?", arrayOf<Any?>(
                (row["vectorized_at"] as? JsonPrimitive)?.longOrNull,
                (row["kg_extracted_at"] as? JsonPrimitive)?.longOrNull,
                row.requiredString("uuid"),
            ))
        }
        payload.rows("messages").forEach { row ->
            database.executeBoundSql("UPDATE messages SET vectorization_status=? WHERE id=?", arrayOf<Any?>(row.optionalString("vectorization_status"), row.requiredString("id")))
        }
        retainedSessions.forEach { database.executeBoundSql("UPDATE sessions SET workspace_root_uuid = ?, workspace_path = ? WHERE id = ?", it) }
        retainedArtifacts.forEach { database.executeBoundSql("UPDATE artifacts SET workspace_path = ? WHERE id = ?", it) }
    }

    override suspend fun restoreWithResult(validated: ValidatedBackup, operationId: String): BackupRestoreResult {
        restore(validated, operationId)
        return BackupRestoreResult(validated.manifest.skills?.summary, validated.restoreSummary)
    }

    private fun parseDatabase(bytes: ByteArray): DatabaseBackupPayload {
        if (bytes.isEmpty()) throw BackupValidationException("恢复包缺少 database.json")
        val originalPayload: DatabaseBackupPayload = try {
            json.decodeFromString(bytes.toString(Charsets.UTF_8))
        } catch (error: SerializationException) {
            throw BackupValidationException("数据库 payload 无效", error)
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("数据库 payload 无效", error)
        }
        if (originalPayload.schemaVersion !in 1..DATABASE_SCHEMA_VERSION) throw BackupValidationException("数据库备份版本不兼容")
        val portablePayload = StoryBackupPolicy.upgradeStudio(
            if (originalPayload.schemaVersion < StoryBackupPolicy.FIRST_PORTABLE_VERSION) {
                StoryBackupPolicy.upgradeLegacy(originalPayload)
            } else originalPayload,
        )
        val original = if (portablePayload.schemaVersion in 1..20) {
            if (MediaQueueBackupPolicy.tables.any { portablePayload.tables[it].orEmpty().isNotEmpty() })
                throw BackupValidationException("历史备份不应包含媒体任务数据")
            portablePayload.copy(tables = portablePayload.tables + MediaQueueBackupPolicy.tables.associateWith { emptyList() })
        } else portablePayload
        val decoded = if (original.schemaVersion in 1..19) {
            if (listOf("productions", "session_productions").any { original.tables[it].orEmpty().isNotEmpty() }) throw BackupValidationException("历史备份不应包含制作项目数据")
            original.copy(tables = original.tables + mapOf("productions" to emptyList(), "session_productions" to emptyList()))
        } else original
        val upgraded = when (decoded.schemaVersion) {
            DATABASE_SCHEMA_VERSION, 18, 19, 20, 21 -> return filterFolderSettings(decoded.copy(schemaVersion = DATABASE_SCHEMA_VERSION))
            17 -> return filterFolderSettings(withTimelineTables(decoded))
            16 -> return filterFolderSettings(withTimelineTables(upgradeRetrievalPermissions(decoded)))
            14, 15 -> decoded
            13 -> {
                if ("knowledge_citations" in decoded.tables) throw BackupValidationException("v13 备份不应包含引用表")
                decoded.copy(tables = decoded.tables + ("knowledge_citations" to emptyList()))
            }
            12 -> decoded
            11 -> decoded
            10 -> upgradeV10Payload(decoded)
            9 -> upgradeV10Payload(upgradeV9Payload(decoded))
            8 -> upgradeV10Payload(upgradeV9Payload(upgradeV8Payload(decoded)))
            7 -> upgradeV10Payload(upgradeV9Payload(upgradeV8Payload(upgradeV7Payload(decoded))))
            1 -> upgradeV5Payload(upgradeV4Payload(upgradeV3Payload(upgradeV1Payload(decoded))))
            2 -> upgradeV5Payload(upgradeV4Payload(upgradeV3Payload(upgradeV2Payload(decoded))))
            3 -> upgradeV5Payload(upgradeV4Payload(upgradeV3Payload(decoded)))
            4 -> upgradeV5Payload(upgradeV4Payload(decoded))
            5 -> upgradeV5Payload(decoded)
            6 -> decoded
            else -> return decoded
        }
        val current = if (decoded.schemaVersion in 1..6) {
            if ("state_board_versions" in upgraded.tables) throw BackupValidationException("历史备份不应包含状态面板表")
            upgradeV10Payload(upgradeV9Payload(upgradeV8Payload(upgradeV7Payload(
                upgraded.copy(tables = upgraded.tables + ("state_board_versions" to emptyList())),
            ))))
        } else upgraded
        val messages = current.tables["messages"] ?: throw BackupValidationException("数据库 payload 缺少表: messages")
        val legacyTables = current.tables - GRAPH_VECTOR_TABLES
        return filterFolderSettings(upgradeRetrievalPermissions(current.copy(schemaVersion = DATABASE_SCHEMA_VERSION, tables = legacyTables + GRAPH_VECTOR_TABLES.associateWith { emptyList() } +
            ("knowledge_citations" to current.tables["knowledge_citations"].orEmpty()) +
            ("kg_folder_settings" to current.tables["kg_folder_settings"].orEmpty()) +
            ("messages" to messages.map { row -> JsonObject(mapOf("quotes" to JsonNull, "turn_context" to JsonNull, "request_instruction" to JsonNull) + row) }))))
    }

    /** v18 之前的备份没有时间线三表：补空表，恢复后由篇序与证据重算。 */
    private fun withTimelineTables(payload: DatabaseBackupPayload): DatabaseBackupPayload =
        payload.copy(schemaVersion = DATABASE_SCHEMA_VERSION, tables = payload.tables + TIMELINE_TABLES.filter { it !in payload.tables }.associateWith { emptyList() })

    private fun upgradeRetrievalPermissions(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val agents = payload.tables["agents"].orEmpty()
        val privateAgents = agents.filter { legacyPrivateAgent(it.optionalString("retrieval_config")) }.map { it.requiredString("id") }.toSet()
        return payload.copy(schemaVersion = DATABASE_SCHEMA_VERSION, tables = payload.tables + mapOf(
            "agents" to agents.map { row -> JsonObject(row + ("retrieval_config" to JsonPrimitive(migrateLegacyRetrievalConfig(row.optionalString("retrieval_config"))))) },
            "sessions" to payload.tables["sessions"].orEmpty().map { row ->
                JsonObject(row + ("rag_options" to JsonPrimitive(migrateLegacyRagOptions(row.optionalString("rag_options"), row.requiredString("agent_id") in privateAgents))))
            },
            LONG_TERM_MEMORY_TABLE to payload.tables[LONG_TERM_MEMORY_TABLE].orEmpty().map { row -> JsonObject(row + ("owner_session_id" to JsonNull)) },
        ))
    }

    /** 历史包没有运行模式，恢复为未确定状态，首次进入会话时再检查。 */
    private fun upgradeV7Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val sessions = payload.tables["sessions"] ?: throw BackupValidationException("数据库 payload 缺少表: sessions")
        return payload.copy(schemaVersion = 8, tables = payload.tables +
            ("sessions" to sessions.map { row -> JsonObject(row + ("run_mode" to (row["run_mode"] ?: JsonNull))) }))
    }

    private fun upgradeV8Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        if (LONG_TERM_MEMORY_TABLE in payload.tables) throw BackupValidationException("历史备份不应包含长期记忆表")
        return payload.copy(schemaVersion = 9, tables = payload.tables + (LONG_TERM_MEMORY_TABLE to emptyList()))
    }

    private fun upgradeV9Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val sessions = payload.tables["sessions"] ?: throw BackupValidationException("数据库 payload 缺少表: sessions")
        val defaults = mapOf(
            "parent_session_id" to JsonNull,
            "branch_plan_json" to JsonNull,
            "worktree_directory" to JsonNull,
            "worktree_branch" to JsonNull,
            "worktree_base" to JsonNull,
            "parent_session_deleted" to JsonPrimitive(0),
            "session_auto_wake_count" to JsonPrimitive(0),
            "session_auto_processing_paused" to JsonPrimitive(0),
        )
        return payload.copy(schemaVersion = 10, tables = payload.tables +
            ("sessions" to sessions.map { row -> JsonObject(defaults + row) }))
    }

    /** 历史备份的智能体沿用新会话默认开启工具的行为，已有显式值保持原样。 */
    private fun upgradeV10Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val agents = payload.tables["agents"] ?: throw BackupValidationException("数据库 payload 缺少表: agents")
        return payload.copy(schemaVersion = DATABASE_SCHEMA_VERSION, tables = payload.tables +
            ("agents" to agents.map { row -> JsonObject(mapOf("tools_enabled_default" to JsonPrimitive(1)) + row) }))
    }

    /** 分支只关联同助手的普通主会话；无效关系保留为带删除标记的独立会话。 */
    private fun normalizeBranchSessions(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val sessions = payload.tables["sessions"] ?: return payload
        val byId = sessions.associateBy { it.requiredString("id") }
        return payload.copy(tables = payload.tables + ("sessions" to sessions.map { row ->
            val parentId = row.optionalString("parent_session_id")
            val parent = parentId?.let(byId::get)
            val valid = parent != null && parentId != row.requiredString("id") &&
                parent.requiredString("agent_id") == row.requiredString("agent_id") &&
                parent.optionalString("parent_session_id") == null && parent.optionalString("branch_plan_json") == null &&
                !parent.requiredBoolean("parent_session_deleted") && !row.requiredBoolean("parent_session_deleted")
            if (parentId != null && !valid) {
                JsonObject(row + mapOf("parent_session_id" to JsonNull, "parent_session_deleted" to JsonPrimitive(1)))
            } else row
        }))
    }

    private fun upgradeV1Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val agents = payload.tables["agents"]
            ?: throw BackupValidationException("数据库 payload 缺少表: agents")
        return payload.copy(
            schemaVersion = DATABASE_SCHEMA_VERSION,
            tables = payload.tables + (
                "agents" to agents.map { row ->
                    JsonObject(
                        row + mapOf(
                            "execution_mode" to (row["execution_mode"] ?: JsonPrimitive("semi")),
                            "skill_ids" to (row["skill_ids"] ?: JsonPrimitive("[]")),
                            "mcp_server_ids" to (row["mcp_server_ids"] ?: JsonPrimitive("[]")),
                        ),
                    )
                }
            ),
        )
    }

    private fun upgradeV2Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val agents = payload.tables["agents"]
            ?: throw BackupValidationException("数据库 payload 缺少表: agents")
        return payload.copy(
            schemaVersion = DATABASE_SCHEMA_VERSION,
            tables = payload.tables + (
                "agents" to agents.map { row ->
                    JsonObject(
                        row + mapOf(
                            "skill_ids" to (row["skill_ids"] ?: JsonPrimitive("[]")),
                            "mcp_server_ids" to (row["mcp_server_ids"] ?: JsonPrimitive("[]")),
                        ),
                    )
                }
            ),
        )
    }

    /** 历史备份没有建图意图列，补空值以保全源数据，不推断新的付费抽取授权。 */
    private fun upgradeV3Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val files = payload.tables["workspace_files"]
            ?: throw BackupValidationException("数据库 payload 缺少表: workspace_files")
        return payload.copy(
            schemaVersion = DATABASE_SCHEMA_VERSION,
            tables = payload.tables + ("workspace_files" to files.map { row ->
                JsonObject(row + ("kg_strategy" to (row["kg_strategy"] ?: JsonNull)))
            }),
        )
    }

    /**
     * v5 增加自选工作区登记与绑定、Agent 用户规则。历史备份没有这些数据：
     * 会话与 Agent 回到会话私有工作区，用户规则为空。
     */
    private fun upgradeV4Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        if (WORKSPACE_TABLE in payload.tables) throw BackupValidationException("v4 数据库 payload 不应包含工作区表")
        val agents = payload.tables["agents"]
            ?: throw BackupValidationException("数据库 payload 缺少表: agents")
        val sessions = payload.tables["sessions"]
            ?: throw BackupValidationException("数据库 payload 缺少表: sessions")
        return payload.copy(
            schemaVersion = DATABASE_SCHEMA_VERSION,
            tables = payload.tables + mapOf(
                WORKSPACE_TABLE to emptyList(),
                "agents" to agents.map { row ->
                    JsonObject(row + mapOf(
                        "default_workspace_id" to (row["default_workspace_id"] ?: JsonNull),
                        "user_rules" to (row["user_rules"] ?: JsonPrimitive("")),
                    ))
                },
                "sessions" to sessions.map { row ->
                    JsonObject(row + ("workspace_id" to (row["workspace_id"] ?: JsonNull)))
                },
            ),
        )
    }

    /**
     * v5 → v6：助手新增采样参数与推理强度列，新增参数方案表；
     * 与数据库迁移一致，旧备份里的助手与会话采样参数恢复为模型默认。
     */
    private fun upgradeV5Payload(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        if (PARAMETER_SCHEME_TABLE in payload.tables) throw BackupValidationException("v5 数据库 payload 不应包含参数方案表")
        val agents = payload.tables["agents"]
            ?: throw BackupValidationException("数据库 payload 缺少表: agents")
        val sessions = payload.tables["sessions"]
            ?: throw BackupValidationException("数据库 payload 缺少表: sessions")
        val clearedAgentColumns = listOf(
            "temperature", "top_p", "max_tokens",
            "top_k", "frequency_penalty", "presence_penalty", "repetition_penalty", "reasoning_effort",
        ).associateWith { JsonNull }
        return payload.copy(
            schemaVersion = DATABASE_SCHEMA_VERSION,
            tables = payload.tables + mapOf(
                PARAMETER_SCHEME_TABLE to emptyList(),
                "agents" to agents.map { row -> JsonObject(row + clearedAgentColumns) },
                "sessions" to sessions.map { row ->
                    val params = (row["inference_params"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    val reset = params?.let(::resetSessionSamplingJson) ?: return@map row
                    JsonObject(row + ("inference_params" to JsonPrimitive(reset)))
                },
            ),
        )
    }

    private fun parsePreferences(bytes: ByteArray): BackupPreferenceSnapshot {
        if (bytes.isEmpty()) return BackupPreferenceSnapshot(emptyList(), emptySet())
        val parsed = try {
            json.decodeFromString<BackupPreferenceSnapshot>(bytes.toString(Charsets.UTF_8))
        } catch (error: Exception) {
            throw BackupValidationException("偏好 payload 无效", error)
        }
        return sanitizePreferences(parsed, rejectUnsafe = true)
    }

    private fun sanitizePreferences(
        snapshot: BackupPreferenceSnapshot,
        rejectUnsafe: Boolean = false,
    ): BackupPreferenceSnapshot {
        if (snapshot.providerIds.any { it.isBlank() || it.length > 200 }) {
            throw BackupValidationException("Provider ID 无效")
        }
        val seen = mutableSetOf<Pair<String, String>>()
        val safe = snapshot.entries.map { it.copy(namespace = BackupPreferencePolicy.normalizeNamespace(it.namespace)) }.mapNotNull { entry ->
            val identity = entry.namespace to entry.key
            if (!seen.add(identity)) throw BackupValidationException("偏好键重复")
            if (BackupPreferencePolicy.isRetired(entry.namespace, entry.key)) return@mapNotNull null
            val allowed = BackupPreferencePolicy.isAllowed(entry.namespace, entry.key)
            if (!allowed && rejectUnsafe) throw BackupValidationException("偏好 payload 包含非白名单字段")
            entry.takeIf { allowed }
        }
        return BackupPreferenceSnapshot(safe, snapshot.providerIds.toSortedSet())
    }

    private suspend fun validatePayload(
        payload: DatabaseBackupPayload,
        files: Map<String, BackupBlob>,
        allowUnavailableSessions: Boolean = false,
        validateFileIds: Set<String>? = null,
        allowMissingWorkspaceRoots: Boolean = false,
    ) {
        if (payload.schemaVersion != DATABASE_SCHEMA_VERSION) {
            throw BackupValidationException("数据库 schema 版本不兼容")
        }
        if (payload.tables.keys != backupTables().toSet()) {
            throw BackupValidationException("数据库 payload 表清单不完整或包含派生表")
        }
        validateRowsAgainstRoomSchema(payload)
        StoryBackupPolicy.validate(payload)
        validateUnique(payload, "agents", "id")
        validateUnique(payload, "sessions", "id")
        validateUnique(payload, "messages", "id")
        validateUnique(payload, "knowledge_citations", "id")
        validateUnique(payload, "kg_folder_settings", "folder_id")
        val settingFiles = payload.rows(FILE_TABLE).associateBy { it.requiredString("uuid") }
        payload.rows("kg_folder_settings").forEach { row ->
            if (!validKgSetting(row, settingFiles)) throw BackupValidationException("文件夹图谱设置无效")
        }
        validateUnique(payload, "attachments", "id")
        validateUnique(payload, "artifacts", "id")
        validateUnique(payload, "context_summaries", "id")
        validateUnique(payload, "tags", "id")
        validateCompositeUnique(payload, "document_tags", listOf("doc_id", "tag_id"))
        validateUnique(payload, "task_nodes", "id")
        validateUnique(payload, "state_board_versions", "id")
        validateUnique(payload, "productions", "id")
        validateUnique(payload, "session_productions", "session_id")
        validateUnique(payload, LONG_TERM_MEMORY_TABLE, "id")
        validateLongTermMemories(payload)
        validateUnique(payload, "custom_skills", "id")
        validateUnique(payload, "mcp_servers", "id")
        validateUnique(payload, FILE_TABLE, "uuid")
        validateUnique(payload, "workspace_seq", "date_key")
        validateUnique(payload, WORKSPACE_TABLE, "id")
        validateCompositeUnique(payload, WORKSPACE_TABLE, listOf("kind", "location"))
        payload.rows(WORKSPACE_TABLE).forEach { row ->
            if (!WorkspaceEntity.isValidLocation(row.requiredString("kind"), row.requiredString("location"))) {
                throw BackupValidationException("工作区记录的类型或位置无效")
            }
        }
        val workspaces = payload.ids(WORKSPACE_TABLE, "id")
        payload.rows("agents").forEach { requireOptionalReference(it, "default_workspace_id", workspaces, "Agent 默认工作区") }
        if (!allowUnavailableSessions) payload.rows("sessions").forEach { requireOptionalReference(it, "workspace_id", workspaces, "Session 工作区") }

        val agents = payload.ids("agents", "id")
        val sessions = payload.ids("sessions", "id")
        val messages = payload.ids("messages", "id")
        val productions = payload.ids("productions", "id")
        payload.rows("productions").forEach { row ->
            val production = try {
                productionSnapshotJson.decodeFromString<Production>(row.requiredString("snapshot"))
                    .normalizeStages()
                    .also { ProductionManifestCodec.validate(it, row.requiredLong("revision")) }
            } catch (error: Exception) {
                throw BackupValidationException("制作项目快照无效", error)
            }
            if (production.id != row.requiredString("id") || production.title != row.requiredString("title") || production.rootPath != row.requiredString("root_path") || row.requiredLong("revision") < 0) throw BackupValidationException("制作项目快照与记录不一致")
        }
        val activeProductionIds = mutableSetOf<String>()
        payload.rows("session_productions").forEach { row ->
            requireReference(row, "session_id", sessions, "制作项目会话")
            requireReference(row, "production_id", productions, "制作项目")
            if (row.requiredBoolean("active") && !activeProductionIds.add(row.requiredString("production_id"))) throw BackupValidationException("制作项目存在多个活动会话绑定")
        }
        val tags = payload.ids("tags", "id")
        val fileIds = payload.ids(FILE_TABLE, "uuid")
        val taskIds = payload.ids("task_nodes", "id")
        // 知识库系统会话归属虚拟智能体 __system__，agents 表中没有对应行。
        if (!allowUnavailableSessions) payload.rows("sessions")
            .filterNot(::hasVirtualAgent)
            .forEach { requireReference(it, "agent_id", agents, "Agent") }
        val messageRows = payload.rows("messages")
        val messageById = messageRows.associate { it.requiredString("id") to it.requiredString("session_id") }
        payload.rows(TOOL_LEDGER_TABLE).forEach { row ->
            val sessionId = row.requiredString("session_id")
            val assistantId = row.requiredString("assistant_message_id")
            if (row.requiredString("status") !in PORTABLE_LEDGER_STATUSES ||
                sessionId !in sessions || messageById[assistantId] != sessionId) {
                throw BackupValidationException("交互账本状态或所属会话消息无效")
            }
        }
        payload.rows("knowledge_citations").forEach { row ->
            if (!allowMissingWorkspaceRoots || row.requiredString("source_kind") != "CHAT") {
                requireReference(row, "document_id", fileIds, "引用文档")
            }
            val session = row.optionalString("session_id")
            val message = row.optionalString("message_id")
            when (row.requiredString("source_kind")) {
                "CHAT" -> if (session == null || message == null || messageById[message] != session) {
                    throw BackupValidationException("对话引用的会话或消息无效")
                }
                "ASK" -> if (session != null || message != null) throw BackupValidationException("问资料引用的来源无效")
                else -> throw BackupValidationException("引用来源类型无效")
            }
        }
        messageRows.forEach { row ->
            requireReference(row, "session_id", sessions, "Session")
            row.optionalString("parent_message_id")?.let { parentId ->
                val parent = messageById[parentId]
                    ?: throw BackupValidationException("Message parent 不存在")
                if (parent != row.requiredString("session_id")) {
                    throw BackupValidationException("Message parent 跨 session")
                }
            }
        }
        payload.rows("state_board_versions").forEach { row ->
            requireReference(row, "session_id", sessions, "状态面板会话")
            val anchor = messageById[row.requiredString("anchor_message_id")]
                ?: throw BackupValidationException("状态面板所属消息不存在")
            if (anchor != row.requiredString("session_id")) throw BackupValidationException("状态面板所属消息跨会话")
            if (row.requiredString("source") !in setOf("assistant", "user")) throw BackupValidationException("状态面板来源无效")
            row.optionalString("snapshot")?.let { raw ->
                val board = try { json.decodeFromString<com.promenar.infinity.data.state.StateBoard>(raw) }
                    catch (_: IllegalArgumentException) { throw BackupValidationException("状态面板快照无效") }
                try {
                    com.promenar.infinity.data.state.StateBoardEngine.define(null, board.title, board.fields, 0)
                    board.fields.forEach { com.promenar.infinity.data.state.StateBoardEngine.validateValue(it.type, it.value) }
                } catch (_: IllegalArgumentException) { throw BackupValidationException("状态面板字段值无效") }
                if (board.manualKeys.distinct().size != board.manualKeys.size ||
                    board.manualKeys.any { key -> board.fields.none { it.key == key } } ||
                    board.manualRevisions.any { (key, revision) -> key !in board.manualKeys || revision <= 0 || revision > (row.requiredString("id").toLongOrNull() ?: 0) }
                ) throw BackupValidationException("状态面板用户修改标记无效")
            }
        }
        sortMessagesParentFirst(messageRows)
        payload.rows("attachments").forEach { requireReference(it, "message_id", messages, "Message") }
        payload.rows("artifacts").forEach {
            requireReference(it, "session_id", sessions, "Session")
            requireReference(it, "message_id", messages, "Message")
        }
        payload.rows("context_summaries").forEach {
            requireReference(it, "session_id", sessions, "Session")
            requireReference(it, "start_message_id", messages, "Message")
            requireReference(it, "end_message_id", messages, "Message")
        }
        payload.rows("document_tags").forEach {
            requireReference(it, "tag_id", tags, "Tag")
            if (validateFileIds == null || it.requiredString("doc_id") in fileIds) requireReference(it, "doc_id", fileIds, "FileEntry")
        }
        payload.rows("task_nodes").forEach {
            requireReference(it, "session_id", sessions, "Session")
            it.optionalString("parent_id")?.let { parent ->
                if (parent !in taskIds) throw BackupValidationException("Task parent 外键无效")
            }
        }
        payload.rows(FILE_TABLE).forEach { row ->
            row.optionalString("parent_uuid")?.let { parent ->
                if (parent !in fileIds) throw BackupValidationException("FileEntry parent 外键无效")
            }
            normalizeMaterializedPath(row.requiredString("materialized_path"))
            row.optionalString("original_materialized_path")?.let(::normalizeMaterializedPath)
        }
        validateWorkspaceIdentity(payload, allowMissingWorkspaceRoots)

        val nonDirectories = payload.rows(FILE_TABLE)
            .filterNot { it.requiredBoolean("is_directory") }
            .associateBy { it.requiredString("uuid") }
        if (files.keys != nonDirectories.keys) throw BackupValidationException("文件清单与数据库不一致")
        val packageFiles = if (validateFileIds == null) files else files.filterKeys { it in validateFileIds }
        if (packageFiles.size > BackupPackageLimits.MAX_ENTRIES - 2) throw BackupValidationException("恢复文件项过多")
        var total = 0L
        packageFiles.values.forEach { bytes ->
            if (bytes.size > BackupPackageLimits.MAX_ENTRY_BYTES) {
                throw BackupValidationException("恢复文件超过单项大小限制")
            }
            total = Math.addExact(total, bytes.size.toLong())
            if (total > BackupPackageLimits.MAX_TOTAL_BYTES) throw BackupValidationException("恢复文件超过总大小限制")
        }
        nonDirectories.forEach { (id, row) -> if (validateFileIds == null || id in validateFileIds) validateFileBytes(row, files.getValue(id)) }
    }

    private fun validateWorkspaceIdentity(payload: DatabaseBackupPayload, allowMissingRoots: Boolean = false) {
        val files = payload.rows(FILE_TABLE)
        val byId = files.associateBy { it.requiredString("uuid") }
        val roots = files.filter { row ->
            row.requiredString("uuid") == row.requiredString("workspace_root_uuid")
        }.associateBy { it.requiredString("uuid") }
        files.forEach { row ->
            val rootId = row.requiredString("workspace_root_uuid")
            val root = roots[rootId] ?: throw BackupValidationException("FileEntry workspace root 不存在")
            if (!root.requiredBoolean("is_directory") ||
                root.requiredString("physical_root_path") != row.requiredString("physical_root_path")
            ) throw BackupValidationException("FileEntry workspace 所属不一致")
            row.optionalString("parent_uuid")?.let { parentId ->
                val parent = byId.getValue(parentId)
                if (parent.requiredString("workspace_root_uuid") != rootId) {
                    throw BackupValidationException("FileEntry parent 跨 workspace")
                }
            }
        }
        payload.rows("sessions").forEach { session ->
            session.optionalString("workspace_root_uuid")?.let { rootId ->
                val root = roots[rootId] ?: if (allowMissingRoots) return@let else throw BackupValidationException("Session workspace root 不存在")
                session.optionalString("workspace_path")?.let { path ->
                    if (Paths.get(path).toAbsolutePath().normalize() !=
                        Paths.get(root.requiredString("physical_root_path")).toAbsolutePath().normalize()
                    ) throw BackupValidationException("Session workspace path 与 root 不一致")
                }
            }
        }
    }

    private fun validateLongTermMemories(payload: DatabaseBackupPayload) {
        val memories = payload.rows(LONG_TERM_MEMORY_TABLE)
        if (memories.size > MAX_LONG_TERM_MEMORIES) throw BackupValidationException("长期记忆数量超过上限")
        memories.forEach { row ->
            try {
                row.requiredBoolean("paused")
                LongTermMemoryValidation.validateId(row.requiredString("id"))
                LongTermMemoryKind.fromStorage(row.requiredString("kind"))
                val title = row.requiredString("title")
                val content = row.requiredString("content")
                val (cleanTitle, cleanContent) = LongTermMemoryValidation.validate(title, content)
                if (title != cleanTitle || content != cleanContent) throw BackupValidationException("长期记忆字段未规范化")
            } catch (_: IllegalArgumentException) {
                throw BackupValidationException("长期记忆记录无效")
            }
        }
    }

    private suspend fun validateRowsAgainstRoomSchema(payload: DatabaseBackupPayload) {

        val identityHash = database.withReadSql(
            "SELECT identity_hash FROM room_master_table WHERE id = 42"
        ) { cursor -> if (cursor.step()) cursor.getString(0) else null }
        val version = database.withReadSql("PRAGMA user_version") { if (it.step()) it.getInt(0) else 0 }
        if (version != 44 || identityHash != INFINITY_SCHEMA_V44_IDENTITY_HASH) {
            throw BackupValidationException("当前 Room schema 不是受支持的精确 schema v44")
        }
        roomBackupTables().forEach { table ->
            val columns = database.withReadSql("PRAGMA table_info(`$table`)") { cursor ->
                buildList {
                    val nameIndex = cursor.columnIndex("name")
                    val typeIndex = cursor.columnIndex("type")
                    val notNullIndex = cursor.columnIndex("notnull")
                    val pkIndex = cursor.columnIndex("pk")
                    while (cursor.step()) {
                        add(
                            RoomColumn(
                                name = cursor.getString(nameIndex),
                                affinity = cursor.getString(typeIndex).uppercase(),
                                notNull = cursor.getInt(notNullIndex) != 0,
                                primaryKeyOrder = cursor.getInt(pkIndex),
                            )
                        )
                    }
                }
            }
            if (columns.isEmpty()) throw BackupValidationException("当前 Room schema 缺少表: $table")
            val byName = columns.associateBy(RoomColumn::name)
            val pkColumns = columns.filter { it.primaryKeyOrder > 0 }.sortedBy { it.primaryKeyOrder }
            val keys = hashSetOf<List<String>>()
            payload.rows(table).forEach { row ->
                if (row.keys != byName.keys) throw BackupValidationException("数据库行列集合与当前 Room schema 不一致: $table")
                row.forEach { (name, value) -> validateSqlitePrimitive(table, byName.getValue(name), value) }
                if (pkColumns.isNotEmpty() && !keys.add(pkColumns.map { row.getValue(it.name).toString() })) {
                    throw BackupValidationException("数据库 Room 主键重复: $table")
                }
            }
        }
    }

    private fun hasVirtualAgent(row: JsonObject): Boolean =
        row.requiredString("agent_id") == BackupLayerPolicy.KNOWLEDGE_AGENT ||
            (row.requiredString("agent_id") == THEATER_SENTINEL_AGENT_ID && row.optionalString("session_mode") == THEATER_SESSION_MODE)

    private fun isPortableBlob(table: String, column: String): Boolean =
        column == "embedding" && table in EMBEDDING_BLOB_TABLES

    private fun sortSessionsParentFirst(rows: List<JsonObject>): List<JsonObject> {
        val ids = rows.mapTo(hashSetOf()) { it.requiredString("id") }
        val children = mutableMapOf<String, MutableList<Int>>()
        val available = ArrayDeque<Int>()
        rows.forEachIndexed { index, row ->
            val parent = row.optionalString("parent_session_id")
            if (parent != null && parent in ids) children.getOrPut(parent) { mutableListOf() } += index
            else available.add(index)
        }
        val order = ArrayList<Int>(rows.size)
        while (available.isNotEmpty()) {
            val index = available.removeFirst()
            order += index
            children[rows[index].requiredString("id")]?.let(available::addAll)
        }
        if (order.size != rows.size) throw BackupValidationException("会话分支的父会话存在环")
        return object : AbstractList<JsonObject>() {
            override val size get() = order.size
            override fun get(index: Int) = rows[order[index]]
        }
    }

    private fun sortMessagesParentFirst(rows: List<JsonObject>): List<JsonObject> {
        data class Node(val position: Int, val id: String, val session: String, val parent: String?, val created: Long)
        val nodes = rows.mapIndexed { index, row -> Node(index, row.requiredString("id"), row.requiredString("session_id"), row.optionalString("parent_message_id"), row.requiredLong("created_at")) }
        val byId = nodes.associateBy { it.id }
        if (byId.size != nodes.size) throw BackupValidationException("Message id 重复")
        val children = mutableMapOf<String, MutableList<Node>>()
        val roots = mutableListOf<Node>()
        nodes.forEach { node ->
            val parent = node.parent
            if (parent == null) roots += node else {
                val owner = byId[parent] ?: throw BackupValidationException("Message parent 不存在")
                if (parent == node.id || owner.session != node.session) throw BackupValidationException("Message parent 自引用或跨会话")
                children.getOrPut(parent) { mutableListOf() } += node
            }
        }
        val comparator = compareBy<Node> { it.created }.thenBy { it.id }
        var layer = roots.sortedWith(comparator)
        val order = ArrayList<Int>(rows.size)
        while (layer.isNotEmpty()) {
            val next = mutableListOf<Node>()
            layer.forEach { node -> order += node.position; next += children[node.id].orEmpty() }
            layer = next.sortedWith(comparator)
        }
        if (order.size != rows.size) throw BackupValidationException("Message parent 存在环")
        return object : AbstractList<JsonObject>() {
            override val size get() = order.size
            override fun get(index: Int) = rows[order[index]]
        }
    }

    private fun validateSqlitePrimitive(table: String, column: RoomColumn, value: kotlinx.serialization.json.JsonElement) {
        if (value is JsonNull) {
            if (column.notNull || column.primaryKeyOrder > 0) {
                throw BackupValidationException("数据库列不允许 NULL: $table.${column.name}")
            }
            return
        }
        val primitive = value as? JsonPrimitive
            ?: throw BackupValidationException("数据库列不是 SQLite 标量: $table.${column.name}")
        val valid = when {
            column.affinity.contains("INT") -> !primitive.isString && primitive.longOrNull != null
            column.affinity.contains("CHAR") || column.affinity.contains("CLOB") || column.affinity.contains("TEXT") ->
                primitive.isString
            column.affinity.contains("REAL") || column.affinity.contains("FLOA") || column.affinity.contains("DOUB") ->
                !primitive.isString && primitive.doubleOrNull != null
            column.affinity.contains("BLOB") && isPortableBlob(table, column.name) ->
                primitive.isString && runCatching { java.util.Base64.getDecoder().decode(primitive.content) }.isSuccess
            column.affinity.contains("BLOB") || column.affinity.isBlank() -> false
            else -> !primitive.isString && primitive.doubleOrNull != null
        }
        if (!valid) throw BackupValidationException("数据库列 SQLite 类型不匹配: $table.${column.name}")
    }

    private fun validateSecrets(secrets: Map<SecretId, ByteArray>, providerIds: Set<String>) {
        validateProxySnapshot?.let { validator -> secrets[SecretCatalog.builtInProxyBackupSnapshot]?.let(validator) }
        if (secrets.keys.any { !SecretCatalog.isBackupEligible(it, providerIds) }) {
            throw BackupValidationException("恢复包包含不可备份的密钥")
        }
    }

    private suspend fun eligibleSecretIds(providerIds: Collection<String>): Set<SecretId> =
        (SecretCatalog.backupEligible(providerIds) + secrets.ids().filter { SecretCatalog.isBackupEligible(it, providerIds) }) - SecretCatalog.automaticBackupPassword

    private fun validateFileBytes(row: JsonObject, bytes: BackupBlob) {
        val expectedSize = row.requiredLong("size_bytes")
        if (expectedSize != bytes.size.toLong()) throw BackupValidationException("文件大小不一致")
        val expectedHash = row.requiredString("hash")
        if (!Regex("[0-9a-fA-F]{64}").matches(expectedHash) ||
            !expectedHash.equals(BackupStreams.digest(bytes), ignoreCase = true)
        ) {
            throw BackupValidationException("文件摘要不一致", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
    }

    private fun transformPaths(payload: DatabaseBackupPayload, finalRoot: Path, importedIds: Set<String>? = null): DatabaseBackupPayload {
        val rootTokens = linkedMapOf<String, String>()
        val rootIdentities = linkedMapOf<String, String>()
        payload.rows(FILE_TABLE).filter { importedIds == null || it.requiredString("uuid") in importedIds }.forEach { row ->
            val logicalRoot = logicalRoot(row)
            rootTokens.getOrPut(logicalRoot) { safeRootToken(logicalRoot) }
            rootIdentities.getOrPut(logicalRoot) { UUID.randomUUID().toString() }
        }
        if (rootTokens.values.size != rootTokens.values.toSet().size) {
            throw BackupValidationException("workspace root token 冲突")
        }
        val transformedTables = payload.tables.toMutableMap()
        transformedTables[FILE_TABLE] = BackupDatabaseRows.map(payload.rows(FILE_TABLE)) { row ->
            val token = rootTokens[logicalRoot(row)] ?: return@map row
            val rewritten = row + mapOf(
                    "physical_root_path" to JsonPrimitive(finalRoot.resolve(token).toString()),
                )
            JsonObject(
                if (row.requiredString("uuid") == row.requiredString("workspace_root_uuid") &&
                    row.optionalString("parent_uuid") == null
                ) rewritten + ("hash" to JsonPrimitive(rootIdentities.getValue(logicalRoot(row))))
                else rewritten
            )
        }
        val targetRoots = transformedTables.getValue(FILE_TABLE).filter { it.requiredString("uuid") == it.requiredString("workspace_root_uuid") }
            .associate { it.requiredString("uuid") to Paths.get(it.requiredString("physical_root_path")) }
        transformedTables["sessions"] = BackupDatabaseRows.map(payload.rows("sessions")) { row ->
            val target = row.optionalString("workspace_root_uuid")?.let(targetRoots::get)
            if (target == null) row else JsonObject(row + ("workspace_path" to JsonPrimitive(target.toString())))
        }
        val sessionPathMapping = payload.rows("sessions").associate { row ->
            val sessionId = row.requiredString("id")
            val rootId = row.optionalString("workspace_root_uuid")
            val oldRoot = row.optionalString("workspace_path")?.let(Paths::get)?.toAbsolutePath()?.normalize()
            val newRoot = rootId?.let(targetRoots::get)
            sessionId to (oldRoot to newRoot)
        }
        transformedTables["artifacts"] = BackupDatabaseRows.map(payload.rows("artifacts")) { row ->
            val artifactPath = row.optionalString("workspace_path") ?: return@map row
            val (oldRoot, newRoot) = sessionPathMapping.getValue(row.requiredString("session_id"))
            if (oldRoot == null || newRoot == null) return@map row
            val oldArtifact = Paths.get(artifactPath).toAbsolutePath().normalize()
            if (!oldArtifact.startsWith(oldRoot)) throw BackupValidationException("Artifact workspace path 越界")
            JsonObject(row + ("workspace_path" to JsonPrimitive(newRoot.resolve(oldRoot.relativize(oldArtifact)).toString())))
        }
        return payload.copy(tables = transformedTables)
    }

    private data class StagedWorkspaceFiles(
        val expectedTree: Set<RestoreTreeEntry>,
        val payload: DatabaseBackupPayload,
    )

    private fun stageFiles(
        stagingRoot: Path,
        transformed: DatabaseBackupPayload,
        files: Map<String, BackupBlob>,
        importedIds: Set<String>? = null,
    ): StagedWorkspaceFiles {
        if (Files.exists(stagingRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("staging 目录已存在")
        }
        restoreFileOperations.createTransactionRoot(restoreParent, stagingRoot.fileName.toString())
        val txId = stagingRoot.fileName.toString().removePrefix(".restore-").removeSuffix(".tmp")
        restoreFileOperations.writeNew(stagingRoot, listOf(OWNER_MARKER), txId.toByteArray())
        val seen = mutableSetOf<String>()
        val directories = linkedSetOf<List<String>>()
        val pendingFiles = mutableListOf<Pair<List<String>, BackupBlob>>()
        transformed.rows(FILE_TABLE).filter { importedIds == null || it.requiredString("uuid") in importedIds }.forEach { row ->
            val finalPhysicalRoot = Paths.get(row.requiredString("physical_root_path"))
            val rootToken = finalPhysicalRoot.fileName.toString()
            val relative = normalizeMaterializedPath(row.requiredString("materialized_path"))
            val treePath = listOf(rootToken) + relative
            val identity = treePath.joinToString("/")
            if (!seen.add(identity)) {
                throw BackupValidationException("恢复文件路径重复或越界")
            }
            (1..treePath.size).forEach { depth ->
                if (depth < treePath.size || row.requiredBoolean("is_directory")) {
                    directories += treePath.take(depth)
                }
            }
            if (row.requiredBoolean("is_directory")) {
                // 目录统一在 descriptor-relative mkdir 阶段创建。
            } else {
                pendingFiles += treePath to files.getValue(row.requiredString("uuid"))
            }
        }
        directories.sortedBy { it.size }.forEach { restoreFileOperations.createDirectory(stagingRoot, it) }
        val restoredIdentities = linkedMapOf<String, String>()
        transformed.rows(FILE_TABLE)
            .filter { row ->
                row.requiredString("uuid") == row.requiredString("workspace_root_uuid") &&
                    row.optionalString("parent_uuid") == null && (importedIds == null || row.requiredString("uuid") in importedIds)
            }
            .forEach { rootRow ->
                val rootToken = Paths.get(rootRow.requiredString("physical_root_path")).fileName.toString()
                restoredIdentities[rootRow.requiredString("uuid")] = restoreFileOperations.initializeWorkspaceRootIdentity(
                    stagingRoot,
                    listOf(rootToken),
                    rootRow.requiredString("hash"),
                )
            }
        pendingFiles.forEach { (relative, blob) -> restoreFileOperations.writeStream(stagingRoot, relative, blob) }
        val expected = buildSet {
            add(RestoreTreeEntry(OWNER_MARKER, false))
            directories.forEach { add(RestoreTreeEntry(it.joinToString("/"), true)) }
            transformed.rows(FILE_TABLE)
                .filter { it.requiredString("uuid") == it.requiredString("workspace_root_uuid") && it.optionalString("parent_uuid") == null && (importedIds == null || it.requiredString("uuid") in importedIds) }
                .forEach { row ->
                    val token = Paths.get(row.requiredString("physical_root_path")).fileName.toString()
                    add(RestoreTreeEntry("$token/.infinity_root_identity", false))
                }
            pendingFiles.forEach { (path, _) -> add(RestoreTreeEntry(path.joinToString("/"), false)) }
        }
        restoreFileOperations.verifyAndSync(stagingRoot, expected)
        val rewrittenTables = transformed.tables.toMutableMap()
        rewrittenTables[FILE_TABLE] = transformed.rows(FILE_TABLE).map { row ->
            restoredIdentities[row.requiredString("uuid")]?.let { identity ->
                JsonObject(row + ("hash" to JsonPrimitive(identity)))
            } ?: row
        }
        return StagedWorkspaceFiles(expected, transformed.copy(tables = rewrittenTables))
    }

    private fun moveAtomically(source: Path, target: Path) {
        try {
            restoreFileOperations.moveTree(
                target.parent,
                source.fileName.toString(),
                target.fileName.toString(),
            )
        } catch (error: AtomicMoveNotSupportedException) {
            throw BackupValidationException("恢复目录所在文件系统不支持原子移动", error)
        }
        FileRestoreJournal.syncDirectory(target.parent)
    }

    private suspend fun clearAllRestorableTables() {

        database.executeBoundSql("UPDATE story_rooms SET active_head_message_id = NULL WHERE active_head_message_id IS NOT NULL")
        (DERIVED_DELETE_ORDER + roomBackupTables().reversed()).filterNot { it in MediaQueueBackupPolicy.tables }.forEach { database.executeBoundSql("DELETE FROM `$it`") }
    }

    private suspend fun insertPayload(payload: DatabaseBackupPayload) {

        roomBackupTables().forEach { table ->
            val source = payload.rows(table)
            val rows = when (table) {
                "sessions" -> sortSessionsParentFirst(source)
                "messages" -> sortMessagesParentFirst(source)
                else -> source
            }
            rows.forEach { row ->
                val values = row.mapValues { (column, value) ->
                    when (value) {
                        JsonNull -> null
                        is JsonPrimitive -> when {
                            value.isString && isPortableBlob(table, column) -> java.util.Base64.getDecoder().decode(value.content)
                            value.isString -> value.content
                            value.booleanOrNull != null -> if (value.booleanOrNull == true) 1L else 0L
                            value.content.contains('.') || value.content.contains('e', true) ->
                                value.doubleOrNull ?: throw BackupValidationException("数值字段无效")
                            else -> value.longOrNull ?: throw BackupValidationException("整数字段无效")
                        }
                        else -> throw BackupValidationException("数据库字段类型无效")
                    }
                }
                if (!database.insertBackupRow(table, values, ignoreConflicts = table in MediaQueueBackupPolicy.tables)) {
                    val key = if (table == "media_generation_usage") "task_id" else "id"
                    val retained = table in MediaQueueBackupPolicy.tables && database.withReadSql("SELECT 1 FROM `$table` WHERE `$key` = ?",
                        arrayOf<Any?>(row.requiredString(key))) { it.step() }
                    if (!retained) throw BackupValidationException("恢复数据库表失败: $table")
                }
            }
        }
    }

    private fun validateUnique(payload: DatabaseBackupPayload, table: String, column: String) {
        val values = payload.rows(table).map { it.requiredString(column) }
        if (values.any(String::isBlank) || values.size != values.toSet().size) {
            throw BackupValidationException("$table 主键为空或重复")
        }
    }

    private fun validateCompositeUnique(payload: DatabaseBackupPayload, table: String, columns: List<String>) {
        val values = payload.rows(table).map { row -> columns.map { column -> row.requiredString(column) } }
        if (values.size != values.toSet().size) throw BackupValidationException("$table 复合主键重复")
    }

    private fun requireReference(row: JsonObject, column: String, ids: Set<String>, label: String) {
        if (row.requiredString(column) !in ids) throw BackupValidationException("$label 外键无效")
    }

    private fun requireOptionalReference(row: JsonObject, column: String, ids: Set<String>, label: String) {
        row.optionalString(column)?.let { if (it !in ids) throw BackupValidationException("$label 外键无效") }
    }

    private fun requireCanonicalSnapshotContent(content: Set<BackupContent>) {
        val required = setOf(BackupContent.DATABASE, BackupContent.PREFERENCES, BackupContent.FILES)
        if (!content.containsAll(required) || content.any { it !in required && it != BackupContent.SECRETS }) {
            throw BackupValidationException("初版备份只支持 DATABASE + PREFERENCES + FILES，SECRETS 可选")
        }
    }

    private fun validateSnapshotLimits(
        databaseBytes: ByteArray,
        preferenceBytes: ByteArray,
        files: Map<String, ByteArray>,
        secretValues: Map<SecretId, ByteArray>,
        skills: SkillBackupPartition? = null,
        avatars: Map<String, ByteArray> = emptyMap(),
        portraits: Map<String, ByteArray> = emptyMap(),
    ) {
        if (databaseBytes.size.toLong() > BackupPackageLimits.MAX_ENTRY_BYTES ||
            preferenceBytes.size.toLong() > BackupPackageLimits.MAX_ENTRY_BYTES ||
            files.size + avatars.size + portraits.size + 2 + (if (secretValues.isEmpty()) 0 else 1) +
                (skills?.let { it.files.size + it.metadata.directories.size } ?: 0) > BackupPackageLimits.MAX_ENTRIES
        ) throw BackupValidationException("snapshot 超过备份 entry 限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        var total = databaseBytes.size.toLong() + preferenceBytes.size.toLong()
        (files.values + secretValues.values + skills?.files.orEmpty().values + avatars.values + portraits.values).forEach { bytes ->
            if (bytes.size > BackupPackageLimits.MAX_ENTRY_BYTES) {
                throw BackupValidationException("snapshot 内容项超过大小限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
            }
            total = Math.addExact(total, bytes.size.toLong())
            if (total > BackupPackageLimits.MAX_TOTAL_BYTES) throw BackupValidationException("snapshot 超过总大小限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
        if (total > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
            throw BackupValidationException("snapshot 超过 Android 内存安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
    }

    private fun requireCanonicalRestoreContent(validated: ValidatedBackup) {
        if (validated.manifest.layers != null) {
            if (validated.manifest.formatVersion != 3 || BackupLayer.CORE !in validated.manifest.layers || validated.blobs.isEmpty()) throw BackupValidationException("流式包缺少核心层")
            return
        }
        val paths = validated.manifest.entries.map { it.path }.toSet()
        if (validated.manifest.formatVersion !in 1..DefaultBackupPackageCodec.FORMAT_VERSION ||
            "database.json" !in paths || "preferences.json" !in paths ||
            validated.database.isEmpty() || validated.preferences.isEmpty() ||
            validated.files.keys.any { "files/$it" !in paths } ||
            paths.filter { it.startsWith("files/") }.map { it.removePrefix("files/") }.toSet() != validated.files.keys ||
            (("secrets.json" in paths) != validated.manifest.containsSecrets) ||
            (validated.secrets.isNotEmpty() && "secrets.json" !in paths)
        ) throw BackupValidationException("恢复包不是规范全量包")
        val skills = validated.skills
        val skillPaths = paths.filter { it.startsWith(SkillBackupPaths.PREFIX) }
            .map { it.removePrefix(SkillBackupPaths.PREFIX) }.toSet()
        if (validated.manifest.skills != skills?.metadata || skillPaths != skills?.files.orEmpty().keys ||
            paths.size + (skills?.metadata?.directories?.size ?: 0) > BackupPackageLimits.MAX_ENTRIES
        ) throw BackupValidationException("恢复技能分区与清单不一致")
        skills?.let { SkillBackupPaths.validate(it.metadata, it.files.keys, it.files.values.sumOf { bytes -> bytes.size.toLong() }) }
        val materializedTotal = validated.database.size.toLong() + validated.preferences.size +
            validated.files.values.sumOf { it.size.toLong() } + validated.secrets.values.sumOf { it.size.toLong() } +
            skills?.files.orEmpty().values.sumOf { it.size.toLong() } + validated.avatars.values.sumOf { it.size.toLong() } +
            validated.portraits.values.sumOf { it.size.toLong() }
        if (materializedTotal > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
            throw BackupValidationException("恢复包超过 Android 内存安全限制")
        }
    }

    private fun requireTrustedSourceRoot(value: String): TrustedSourceRoot {
        val root = Paths.get(value).toAbsolutePath().normalize()
        FileRestoreJournal.rejectSymlinkAncestors(root)
        val real = root.toRealPath(LinkOption.NOFOLLOW_LINKS)
        if (!Files.isDirectory(real, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(real) ||
            !SAFE_TOKEN.matches(real.fileName.toString())
        ) throw BackupValidationException("文件根目录不存在或身份无效")
        val expectedKey = fileKey(real)
        fun sameDirectory(left: Path?, right: Path): Boolean = left != null &&
            runCatching { Files.isSameFile(left, right) }.getOrDefault(false)
        val directBases = trustedSourceBases.filter { sameDirectory(real.parent, it) }
        if (directBases.size > 1) throw BackupValidationException("文件根目录匹配多个受信父目录")
        // 系统别名只在父目录身份相同后重拼；保留 base 顺序和拼法，兼容旧 journal 的 baseIndex。
        var restoreContainer: Path? = null
        val rebound = directBases.singleOrNull()?.resolve(real.fileName) ?: run {
            val container = real.parent ?: throw BackupValidationException("文件根目录没有父目录")
            if (!sameDirectory(container.parent, restoreParent) ||
                !RESTORE_ROOT.matches(container.fileName.toString()) || !isOwnedRestoreContainer(container)
            ) throw BackupValidationException("文件根目录不属于受信 app-private base 的直接子目录")
            restoreContainer = container
            restoreParent.resolve(container.fileName).resolve(real.fileName)
        }
        FileRestoreJournal.rejectSymlinkAncestors(rebound)
        if (!Files.isDirectory(rebound, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(rebound) ||
            fileKey(rebound) != expectedKey || fileKey(real) != expectedKey
        ) throw BackupValidationException("文件根目录在系统别名核验期间发生变化")
        return TrustedSourceRoot(root, rebound, expectedKey, restoreContainer)
    }

    private suspend fun fingerprint(payload: DatabaseBackupPayload): String {
        val digest = MessageDigest.getInstance("SHA-256")
        backupTables().sorted().forEach { table ->
            val rows = payload.rows(table)
            // 旧备份补出的空段不参与摘要，保留旧 marker 的摘要输入。
            if ((table == SftpMountBackupPolicy.TABLE || table == TOOL_LEDGER_TABLE) && rows.isEmpty()) return@forEach
            digest.update(table.toByteArray())
            rows.forEach { digest.update(canonicalRow(it).toByteArray()) }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun canonicalRow(row: JsonObject): String = row.entries.sortedBy { it.key }
        .joinToString(prefix = "{", postfix = "}") { (key, value) -> "$key=$value" }

    private fun fileKey(path: Path): String = Files.readAttributes(
        path,
        java.nio.file.attribute.BasicFileAttributes::class.java,
        LinkOption.NOFOLLOW_LINKS,
    ).fileKey()?.toString() ?: throw BackupValidationException("文件系统未提供稳定 fileKey")

    private suspend fun currentOldRootIdentity(layers: Set<BackupLayer>? = null): String {
        if (layers != null && BackupLayer.KNOWLEDGE !in layers && BackupLayer.WORKSPACE_FILES !in layers) return ""
        val budget = MaterializationBudget(BackupPackageLimits.MAX_IN_MEMORY_BYTES)
        val rows = database.withReadSql("SELECT * FROM `$FILE_TABLE`") { cursorRows(it, budget, FILE_TABLE) }
        val knowledgeRoots = database.withReadSql("SELECT workspace_root_uuid FROM sessions WHERE agent_id = '__system__'") { cursor -> buildSet { while (cursor.step()) if (!cursor.isNull(0)) add(cursor.getString(0)) } }
        fun selected(row: JsonObject) = layers == null ||
            (if (row.requiredString("workspace_root_uuid") in knowledgeRoots) BackupLayer.KNOWLEDGE else BackupLayer.WORKSPACE_FILES) in layers
        val retained = rows.filterNot(::selected)
        val groups = rows.filter(::selected).groupBy { row ->
            managedContainer(requireTrustedSourceRoot(row.requiredString("physical_root_path")).path)
        }
        return groups.entries.filter { (managed, _) -> retained.none { row ->
            Paths.get(row.requiredString("physical_root_path")).toAbsolutePath().normalize().startsWith(managed.path)
        } }.joinToString(",") { (managed, managedRows) ->
            val actual = restoreFileOperations.inventory(managed.path.parent, managed.path.fileName.toString())
            val expected = expectedManagedInventory(managed, managedRows, actual)
            if (actual != expected) throw BackupValidationException(
                "旧 managed root 包含未登记、缺失或异常内容；missing=${expected - actual}；unexpected=${actual - expected}",
            )
            val encodedKey = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(PersistentFileIdentity.read(managed.path).toByteArray())
            // 完整实际清单包含内部条目，提交复核与 journal 清理继续核验同一份路径及类型。
            "${managed.baseIndex}:$encodedKey:${inventoryToken(actual)}"
        }
    }

    private suspend fun requireWorkspaceMutationJournalRecovered() {
        val unfinished = database.workspaceMutationDao().getUnfinished()
        val blocking = unfinished.any { entity ->
            entity.state == com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage.PREPARED ||
                isUnfinishedSessionDeleteJournal(entity)
        }
        if (blocking) {
            throw BackupValidationException("存在未恢复的 workspace mutation journal")
        }
    }

    private fun isUnfinishedSessionDeleteJournal(
        entity: com.promenar.infinity.data.local.db.entity.WorkspaceMutationEntity,
    ): Boolean {
        if (entity.operationType != com.promenar.infinity.data.local.db.entity.WorkspaceMutationType.DELETE) return false
        val decoded = com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
            .decode(entity.payloadVersion, entity.payload)
        val target = (decoded as? com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult.Valid)
            ?.payload?.targetRelativePath ?: return true
        return WorkspaceInternalPaths.sessionStagingDirectories.any { target.startsWith("$it/") }
    }

    private suspend fun finishCommitted(record: RestoreJournalRecord) {
        requireOwnedRestoreRoot(restoreParent.resolve(record.newRootIdentity), record)
        record.skills?.let { requireSkillRestore().finish(record.txId, it) }
        record.avatars?.let { requireAvatarRestore().finish(record.txId, it) }
        record.portraits?.let { requirePortraitRestore().finish(record.txId, it) }
        preferences.finalizePrepared(record.txId)
        if (record.secretsIncluded) secrets.finalizePrepared(record.txId)
        deleteOldRoots(record)
        writeCompletedReceipt(record)
        crashHook.hit(RestoreCrashPoint.RECEIPT_PERSISTED)
        journal.delete()
    }

    private fun validateAvatarPartition(validated: ValidatedBackup) {
        val files = validated.avatarBlobs()
        val entries = validated.manifest.entries.filter { it.path.startsWith(AvatarBackupFiles.PREFIX) }
        if (entries.map { it.path.removePrefix(AvatarBackupFiles.PREFIX) }.toSet() != files.keys ||
            entries.size != files.size || validated.manifest.formatVersion < 3 && entries.isNotEmpty()
        ) throw BackupValidationException("头像分区与清单不一致")
        try {
            AvatarBackupFiles.validateSizes(files.mapValues { it.value.size })
            entries.forEach { entry ->
                val blob = files.getValue(entry.path.removePrefix(AvatarBackupFiles.PREFIX))
                if (entry.sizeBytes != blob.size || entry.sha256 != BackupStreams.digest(blob)) {
                    throw BackupValidationException("头像文件大小或摘要不一致")
                }
            }
        } catch (error: java.io.IOException) {
            throw BackupValidationException("暂存头像无法读取", error)
        }
    }

    private fun validatePortraitPartition(validated: ValidatedBackup) {
        val files = validated.portraitBlobs()
        val entries = validated.manifest.entries.filter { it.path.startsWith(PortraitBackupFiles.PREFIX) }
        if (entries.map { it.path.removePrefix(PortraitBackupFiles.PREFIX) }.toSet() != files.keys ||
            entries.size != files.size ||
            validated.manifest.formatVersion < 3 && (validated.manifest.portraitReferences == true || entries.isNotEmpty())
        ) throw BackupValidationException("立绘分区与清单不一致")
        PortraitBackupFiles.validateSizes(files.mapValues { it.value.size })
        try {
            entries.forEach { entry ->
                val blob = files.getValue(entry.path.removePrefix(PortraitBackupFiles.PREFIX))
                if ((validated.manifest.layers != null && entry.layer != BackupLayer.CORE) ||
                    entry.sizeBytes != blob.size || entry.sha256 != BackupStreams.digest(blob)
                ) {
                    throw BackupValidationException("立绘文件大小、摘要或层归属不一致")
                }
            }
        } catch (error: java.io.IOException) {
            throw BackupValidationException("暂存立绘无法读取", error)
        }
    }

    private fun validateRecordingPartition(validated: ValidatedBackup) {
        val files = validated.recordingBlobs()
        val entries = validated.manifest.entries.filter {
            it.path.startsWith(RecordingBackupFiles.PREFIX) || it.layer == BackupLayer.RECORDINGS
        }
        if (entries.size != files.size ||
            entries.map { it.path.removePrefix(RecordingBackupFiles.PREFIX) }.toSet() != files.keys ||
            entries.isNotEmpty() && (validated.manifest.formatVersion != 3 ||
                BackupLayer.RECORDINGS !in validated.manifest.layers.orEmpty())
        ) throw BackupValidationException("录音分区与清单不一致")
        entries.forEach { entry ->
            if (entry.layer != BackupLayer.RECORDINGS || !entry.path.startsWith(RecordingBackupFiles.PREFIX)) {
                throw BackupValidationException("录音条目层归属无效")
            }
            val relativePath = entry.path.removePrefix(RecordingBackupFiles.PREFIX)
            RecordingBackupFiles.requireRelativePath(relativePath)
            if (entry.sizeBytes != files.getValue(relativePath).size) {
                throw BackupValidationException("录音文件大小与清单不一致")
            }
        }
    }

    private fun requirePortraitRestore(): SkillRestoreTransaction = portraitRestore
        ?: throw BackupValidationException("立绘恢复 journal 存在，但立绘根目录未配置")

    private fun requireAvatarRestore(): SkillRestoreTransaction = avatarRestore
        ?: throw BackupValidationException("头像恢复 journal 存在，但头像根目录未配置")

    private fun requireSkillRestore(): SkillRestoreTransaction = skillRestore
        ?: throw BackupValidationException("技能恢复 journal 存在，但技能根目录未配置")

    private suspend fun writeDatabaseCommitMarker(record: RestoreJournalRecord) {
        database.executeBoundSql(
            "INSERT INTO audit_logs(id,action,resource_type,status,metadata,created_at) VALUES(?,?,?,?,?,?)",
            arrayOf<Any?>(
                databaseMarkerId(record.txId),
                DATABASE_MARKER_ACTION,
                "restore_transaction",
                "committed",
                record.expectedDatabaseFingerprint,
                System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun hasDatabaseCommitMarker(record: RestoreJournalRecord): Boolean =
        database.withReadSql(
            "SELECT metadata FROM audit_logs WHERE id = ? AND action = ? AND status = ?",
            arrayOf(databaseMarkerId(record.txId), DATABASE_MARKER_ACTION, "committed"),
        ) { cursor ->
            if (!cursor.step()) return@withReadSql false
            if (cursor.getString(0) != record.expectedDatabaseFingerprint) {
                throw BackupValidationException("Room restore marker 与 journal 不一致")
            }
            true
        }

    private suspend fun writeCompletedReceipt(record: RestoreJournalRecord) {
        database.executeBoundSql(
            "UPDATE audit_logs SET status = ?, metadata = ?, created_at = ? WHERE id = ? AND action = ?",
            arrayOf<Any?>(
                "completed",
                record.summary?.let { json.encodeToString(it) } ?: record.expectedDatabaseFingerprint,
                System.currentTimeMillis(),
                databaseMarkerId(record.txId),
                DATABASE_MARKER_ACTION,
            ),
        )
        if (!hasCompletedRestoreLocked(record.txId)) {
            throw BackupValidationException("恢复完成回执持久化失败")
        }
        database.executeBoundSql(
            "DELETE FROM audit_logs WHERE action = ? AND status = ? AND id NOT IN " +
                "(SELECT id FROM audit_logs WHERE action = ? AND status = ? AND id != ? " +
                "ORDER BY created_at DESC, id DESC LIMIT ?) AND id != ?",
            arrayOf<Any?>(
                DATABASE_MARKER_ACTION,
                "completed",
                DATABASE_MARKER_ACTION,
                "completed",
                databaseMarkerId(record.txId),
                MAX_COMPLETED_RECEIPTS - 1,
                databaseMarkerId(record.txId),
            ),
        )
    }

    override suspend fun completedRestoreSummary(operationId: String): BackupResultSummary? = withContext(Dispatchers.IO) {
        requireOperationId(operationId)
        database.withReadSql("SELECT metadata FROM audit_logs WHERE id = ? AND action = ? AND status = 'completed'", arrayOf(databaseMarkerId(operationId), DATABASE_MARKER_ACTION)) { cursor ->
            if (!cursor.step()) null else runCatching { json.decodeFromString<BackupResultSummary>(cursor.getString(0)) }.getOrNull()
        }
    }

    private suspend fun hasCompletedRestoreLocked(operationId: String): Boolean =
        database.withReadSql(
            "SELECT 1 FROM audit_logs WHERE id = ? AND action = ? AND status = ? LIMIT 1",
            arrayOf(databaseMarkerId(operationId), DATABASE_MARKER_ACTION, "completed"),
        ) { it.step() }

    private fun requireOperationId(operationId: String) {
        if (!OPERATION_ID.matches(operationId)) throw BackupValidationException("恢复 operationId 无效")
    }

    private fun databaseMarkerId(txId: String): String = "__infinity_restore_$txId"

    private fun deleteOldRoots(record: RestoreJournalRecord) {
        val identity = record.oldRootIdentity
        if (identity.isBlank()) return
        identity.split(',').forEach { encoded ->
            val parts = encoded.split(':', limit = 3)
            if (parts.size != 3) throw BackupValidationException("旧 root identity 无效")
            val baseIndex = parts[0].toIntOrNull() ?: throw BackupValidationException("旧 root base identity 无效")
            val base = if (baseIndex == RESTORE_BASE_INDEX) restoreParent else {
                trustedSourceBases.getOrNull(baseIndex) ?: throw BackupValidationException("旧 root base identity 无效")
            }
            val expectedKey = try {
                String(java.util.Base64.getUrlDecoder().decode(parts[1]))
            } catch (error: IllegalArgumentException) {
                throw BackupValidationException("旧 root identity 编码无效", error)
            }
            val expectedNonce = PersistentFileIdentity.nonce(expectedKey)
            val matches = Files.newDirectoryStream(base).use { stream ->
                stream.filter { child ->
                    !Files.isSymbolicLink(child) && Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS) &&
                        PersistentFileIdentity.encode(expectedNonce, fileKey(child)) == expectedKey &&
                        requireOldRootIdentity(child, expectedKey)
                }.toList()
            }
            if (matches.size > 1) throw BackupValidationException("旧 root fileKey 匹配不唯一")
            val root = matches.singleOrNull() ?: return@forEach
            val actualInventory = restoreFileOperations.inventory(base, root.fileName.toString())
            val expectedHashes = if (parts[2] == "-") emptySet() else parts[2].split('.').toSet()
            val cleanupMarker = root.resolve(OLD_CLEANUP_MARKER)
            val markerPresent = Files.exists(cleanupMarker, LinkOption.NOFOLLOW_LINKS) &&
                runCatching { readSmallNoFollow(cleanupMarker, 128).toString(Charsets.UTF_8) == record.txId }
                    .getOrDefault(false)
            val actualHashes = inventoryEntryHashes(actualInventory.filterNot { it.path == OLD_CLEANUP_MARKER }.toSet())
            val tombstoneName = ".restore-delete-${record.txId}-${sha256(expectedKey.toByteArray()).take(12)}"
            val terminalPartial = root.fileName.toString() == tombstoneName && actualInventory.isEmpty()
            if (!terminalPartial && ((!markerPresent && actualHashes != expectedHashes) ||
                (markerPresent && !expectedHashes.containsAll(actualHashes))
            )) {
                throw BackupValidationException("旧 managed root inventory 已变化，拒绝整根删除")
            }
            if (!terminalPartial && !markerPresent) {
                restoreFileOperations.writeNew(root, listOf(OLD_CLEANUP_MARKER), record.txId.toByteArray())
            }
            val expectedDeleteInventory = when {
                terminalPartial -> emptySet()
                markerPresent -> actualInventory
                else -> actualInventory + RestoreTreeEntry(OLD_CLEANUP_MARKER, false)
            }
            val deleteRoot = if (root.fileName.toString() == tombstoneName) root else {
                restoreFileOperations.moveTree(base, root.fileName.toString(), tombstoneName)
                FileRestoreJournal.syncDirectory(base)
                base.resolve(tombstoneName)
            }
            val deleteMarker = if (expectedDeleteInventory.any { it.path == OLD_CLEANUP_MARKER }) {
                OLD_CLEANUP_MARKER to record.txId
            } else null
            restoreFileOperations.deleteTree(
                base, deleteRoot.fileName.toString(), expectedKey, deleteMarker, expectedDeleteInventory
            )
            FileRestoreJournal.syncDirectory(base)
        }
    }

    private fun requireOldRootIdentity(path: Path, expected: String): Boolean {
        val actual = try {
            PersistentFileIdentity.read(path)
        } catch (error: Exception) {
            throw BackupValidationException("旧 managed root 持久身份读取失败", error)
        }
        if (actual != expected) throw BackupValidationException("旧 managed root nonce 与 journal 不一致")
        return true
    }

    private fun managedContainer(root: Path): ManagedContainer {
        val directIndex = trustedSourceBases.indexOf(root.parent)
        if (directIndex >= 0) return ManagedContainer(root, directIndex)
        val container = root.parent
        if (container?.parent == restoreParent && RESTORE_ROOT.matches(container.fileName.toString()) &&
            isOwnedRestoreContainer(container)
        ) return ManagedContainer(container, RESTORE_BASE_INDEX)
        throw BackupValidationException("无法确定 workspace root 的受信容器")
    }

    private fun expectedManagedInventory(
        managed: ManagedContainer,
        rows: List<JsonObject>,
        actual: Set<RestoreTreeEntry>,
    ): Set<RestoreTreeEntry> = buildSet {
        if (managed.baseIndex == RESTORE_BASE_INDEX) add(RestoreTreeEntry(OWNER_MARKER, false))
        rows.forEach { row ->
            val physicalRoot = requireTrustedSourceRoot(row.requiredString("physical_root_path")).path
            val prefix = if (physicalRoot == managed.path) emptyList() else listOf(physicalRoot.fileName.toString())
            val relative = prefix + normalizeMaterializedPath(row.requiredString("materialized_path"))
            val isDirectory = row.requiredBoolean("is_directory")
            val ancestorLimit = if (isDirectory) relative.size else relative.size - 1
            (1..ancestorLimit.coerceAtLeast(0)).forEach { depth ->
                add(RestoreTreeEntry(relative.take(depth).joinToString("/"), true))
            }
            if (!isDirectory) add(RestoreTreeEntry(relative.joinToString("/"), false))
        }
        // 身份可保存在扩展属性中；内部目录与身份文件只纳入实际存在的普通节点。
        val internalDirectoryNames = WorkspaceInternalPaths.directories +
            WorkspaceInternalPaths.tombstoneDirectories.filter { it.size == 1 }.map { it.single() }
        val internalDirectories = actual.filter {
            it.directory && it.path.substringAfterLast('/') in internalDirectoryNames
        }.map { it.path }
        actual.filterTo(this) { entry ->
            (!entry.directory && entry.path.substringAfterLast('/') in WorkspaceInternalPaths.rootIdentityNames) ||
                internalDirectories.any { entry.path == it || entry.path.startsWith("$it/") }
        }
    }

    private fun inventoryEntryHashes(entries: Set<RestoreTreeEntry>): Set<String> = entries.mapTo(linkedSetOf()) {
        sha256("${if (it.directory) 'd' else 'f'}:${it.path}".toByteArray())
    }

    private fun inventoryToken(entries: Set<RestoreTreeEntry>): String =
        inventoryEntryHashes(entries).sorted().joinToString(".").ifEmpty { "-" }

    private fun isOwnedRestoreContainer(container: Path): Boolean {
        val txId = container.fileName.toString().removePrefix("restore-")
        return runCatching { readSmallNoFollow(container.resolve(OWNER_MARKER), 128).toString(Charsets.UTF_8) == txId }
            .getOrDefault(false)
    }

    private fun deleteOwnedRestoreRoots(record: RestoreJournalRecord) {
        listOf("staging" to ".restore-${record.txId}.tmp", "new" to record.newRootIdentity)
            .forEach { (kind, originalName) ->
                val tombstoneName = ".restore-delete-${record.txId}-$kind"
                var root = listOf(restoreParent.resolve(originalName), restoreParent.resolve(tombstoneName))
                    .firstOrNull { Files.exists(it, LinkOption.NOFOLLOW_LINKS) } ?: return@forEach
                val terminalPartial = root.fileName.toString() == tombstoneName &&
                    restoreFileOperations.inventory(restoreParent, tombstoneName).isEmpty()
                if (!terminalPartial) {
                    requireOwnedRestoreRoot(root, record)
                }
                val expectedInventory = if (terminalPartial) emptySet() else {
                    restoreFileOperations.inventory(restoreParent, root.fileName.toString())
                }
                val expectedKey = if (kind == "new") {
                    record.newRootFileKey ?: PersistentFileIdentity.read(root)
                } else PersistentFileIdentity.read(root)
                if (root.fileName.toString() != tombstoneName) {
                    restoreFileOperations.moveTree(restoreParent, root.fileName.toString(), tombstoneName)
                    FileRestoreJournal.syncDirectory(restoreParent)
                    root = restoreParent.resolve(tombstoneName)
                }
                val marker = if (expectedInventory.any { it.path == OWNER_MARKER }) OWNER_MARKER to record.txId else null
                restoreFileOperations.deleteTree(
                    restoreParent,
                    tombstoneName,
                    expectedKey,
                    marker,
                    expectedInventory,
                )
            }
        FileRestoreJournal.syncDirectory(restoreParent)
    }

    private fun requireOwnedRestoreRoot(root: Path, record: RestoreJournalRecord) {
        if (root.parent != restoreParent || Files.isSymbolicLink(root) ||
            !Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
        ) throw BackupValidationException("恢复 root 身份无效")
        record.newRootFileKey?.let { expected ->
            if (root.fileName.toString() in setOf(record.newRootIdentity, ".restore-delete-${record.txId}-new") &&
                PersistentFileIdentity.read(root) != expected
            ) {
                throw BackupValidationException("恢复 root fileKey 已变化")
            }
        }
        val markerValue = readSmallNoFollow(root.resolve(OWNER_MARKER), 128).toString(Charsets.UTF_8)
        if (markerValue != record.txId) throw BackupValidationException("恢复 root owner marker 无效")
    }

    private fun readSmallNoFollow(path: Path, limit: Long): ByteArray {
        java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS).use { channel ->
            val attributes = Files.readAttributes(
                path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS
            )
            if (!attributes.isRegularFile || attributes.isSymbolicLink || attributes.size() > limit) {
                throw BackupValidationException("受信元数据文件无效")
            }
            val buffer = java.nio.ByteBuffer.allocate((limit + 1).toInt())
            var total = 0
            while (true) {
                val count = channel.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw BackupValidationException("受信元数据文件超过限制")
            }
            return buffer.array().copyOf(total)
        }
    }

    private fun logicalRoot(row: JsonObject): String =
        row.optionalString("workspace_root_uuid")?.takeIf(String::isNotBlank)
            ?: "path:${row.requiredString("physical_root_path")}"

    private fun safeRootToken(logicalRoot: String): String {
        return "root-${sha256(logicalRoot.toByteArray())}"
    }

    private fun normalizeMaterializedPath(value: String): List<String> {
        if (value.indexOf('\u0000') >= 0) throw BackupValidationException("文件路径包含 NUL")
        val normalizedSeparators = value.replace('\\', '/')
        val parts = normalizedSeparators.split('/').filter(String::isNotEmpty)
        if (parts.any { it == "." || it == ".." }) throw BackupValidationException("文件路径越界")
        if (parts.any { com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.hasInternalPrefix(it) }) {
            throw BackupValidationException("文件路径占用系统保留名称")
        }
        return parts
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun DatabaseBackupPayload.rows(table: String): List<JsonObject> =
        tables[table] ?: throw BackupValidationException("数据库 payload 缺少表: $table")

    private fun DatabaseBackupPayload.ids(table: String, column: String): Set<String> =
        rows(table).map { it.requiredString(column) }.toSet()

    private fun JsonObject.requiredString(column: String): String =
        (get(column) as? JsonPrimitive)?.contentOrNull
            ?: throw BackupValidationException("数据库字段缺失或类型无效: $column")

    private fun JsonObject.optionalString(column: String): String? {
        val value = get(column) ?: throw BackupValidationException("数据库字段缺失: $column")
        return if (value is JsonNull) null else (value as? JsonPrimitive)?.contentOrNull
            ?: throw BackupValidationException("数据库字段类型无效: $column")
    }

    private fun JsonObject.requiredLong(column: String): Long =
        (get(column) as? JsonPrimitive)?.longOrNull
            ?: throw BackupValidationException("数据库整数字段无效: $column")

    private fun JsonObject.requiredBoolean(column: String): Boolean {
        val primitive = get(column) as? JsonPrimitive
            ?: throw BackupValidationException("数据库布尔字段无效: $column")
        return primitive.booleanOrNull ?: when (primitive.longOrNull) {
            0L -> false
            1L -> true
            else -> throw BackupValidationException("数据库布尔字段无效: $column")
        }
    }

    private data class SnapshotFilesResult(
        val payload: DatabaseBackupPayload,
        val files: Map<String, ByteArray>,
    )

    private data class RoomColumn(
        val name: String,
        val affinity: String,
        val notNull: Boolean,
        val primaryKeyOrder: Int,
    )

    private data class ManagedContainer(val path: Path, val baseIndex: Int)

    private class MaterializationBudget(private val limit: Long) {
        private var used = 0L
        fun consume(bytes: Long) {
            used = Math.addExact(used, bytes)
            if (used > limit) throw BackupValidationException("数据库快照超过 Android 内存安全限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
    }

    private class ClosingSeekableByteChannel(
        private val delegate: java.nio.channels.SeekableByteChannel,
        private val directory: java.nio.file.DirectoryStream<Path>,
    ) : java.nio.channels.SeekableByteChannel by delegate {
        override fun close() {
            var failure: Throwable? = null
            runCatching { delegate.close() }.onFailure { failure = it }
            runCatching { directory.close() }.onFailure { error -> failure?.addSuppressed(error) ?: run { failure = error } }
            failure?.let { throw it }
        }
    }

    private companion object {
        const val MAX_CONFIGURATION_SNAPSHOT_ATTEMPTS = 3
        const val SNAPSHOT_SPACE_RESERVE = 16L * 1024 * 1024
        const val DATABASE_SCHEMA_VERSION = DATABASE_BACKUP_SCHEMA_VERSION
        const val LONG_TERM_MEMORY_TABLE = "long_term_memories"
        const val MAX_LONG_TERM_MEMORIES = LongTermMemoryValidation.MAX_MEMORIES
        const val PARAMETER_SCHEME_TABLE = "parameter_schemes"
        const val FILE_TABLE = "workspace_files"
        const val WORKSPACE_TABLE = "workspaces"
        const val OWNER_MARKER = ".restore-owner"
        const val OLD_CLEANUP_MARKER = ".restore-cleanup-owner"
        const val DATABASE_MARKER_ACTION = "__infinity_restore_commit"
        val SAFE_TOKEN = Regex("[A-Za-z0-9._-]{1,128}")
        val RESTORE_ROOT = Regex("restore-[A-Za-z0-9-]{1,72}")
        const val RESTORE_BASE_INDEX = -1
        const val MAX_COMPLETED_RECEIPTS = 64
        val OPERATION_ID = Regex("[A-Za-z0-9-]{1,64}")

        // 可移植数据包含向量与图谱；全文索引和即时抽取缓存仍由本地重建或失效。
        // 全文索引、任务缓存、审计日志和文件版本按本机规则处理；工具账本只导出未完成的交互。
        // SFTP 挂载通过专用逻辑表备份，快照和其他挂载保留在本机。
        // workspaces 只是目录登记：恢复后目录不存在时由使用方显示不可用，不随备份携带目录内容。
        // agent_rule_revisions（提示词历史）不在本表中，由 backupTables() 归入核心层；旧包缺这张表时按空表恢复。
        val INSERT_ORDER = listOf(
            WORKSPACE_TABLE,
            "agents",
            "character_cards",
            "player_personas",
            "lorebooks",
            "lorebook_entries",
            "story_scene_assets",
            "sessions",
            "session_participants",
            "messages",
            TOOL_LEDGER_TABLE,
            "story_rooms",
            "session_scene_assets",
            "session_lorebooks",
            "story_lore_embeddings",
            "story_runs",
            "story_turn_commits",
            "story_state_board_versions",
            "story_dice_rolls",
            "story_artifacts",
            "story_artifact_sources",
            "attachments",
            "artifacts",
            "context_summaries",
            "tags",
            "document_tags",
            "task_nodes",
            "state_board_versions",
            "productions",
            "session_productions",
            "media_generation_tasks",
            "media_generation_usage",
            LONG_TERM_MEMORY_TABLE,
            "custom_skills",
            "mcp_servers",
            "ssh_hosts",
            "keychain_entries",
            "keychain_usage",
            PARAMETER_SCHEME_TABLE,
            FILE_TABLE,
            "kg_folder_settings",
            "kg_collections",
            "kg_nodes",
            "kg_edges",
            "kg_evidence",
            "kg_collection_members",
            "kg_edge_mentions",
            "kg_edge_validity",
            "kg_entity_links",
            "vectors",
            "workspace_seq",
            "knowledge_citations",
        )
        val DERIVED_DELETE_ORDER = listOf(
            "memory_embedding_cache",
            "mcp_tool_snapshots", "workspace_mutations", "file_versions", "vectorization_tasks",
            "kg_jit_cache_sources", "kg_jit_cache", "vectors_fts", "audit_logs",
        )
        // 头像和立绘引用在冻结数据库后改写，其余会话表可在原始游标中直接分片。
        val DIRECT_SESSION_TABLES = BackupLayerPolicy.SESSION_TABLES - setOf("session_participants", "story_rooms", "session_scene_assets")
        val PORTABLE_LEDGER_STATUSES = setOf(
            ToolLedgerStatus.WAITING_INPUT.name, ToolLedgerStatus.INPUT_ANSWERED.name, ToolLedgerStatus.PENDING_APPROVAL.name,
        )
        val TIMELINE_TABLES = setOf("kg_edge_mentions", "kg_edge_validity", "kg_entity_links")
        val KEYCHAIN_TABLES = setOf("ssh_hosts", "keychain_entries", "keychain_usage")
        val GRAPH_TABLES = setOf("kg_collections", "kg_nodes", "kg_edges", "kg_evidence", "kg_collection_members") + TIMELINE_TABLES
        val GRAPH_VECTOR_TABLES = GRAPH_TABLES + "vectors"
        val GRAPH_LAYERS = setOf(BackupLayer.KNOWLEDGE, BackupLayer.WORKSPACE_FILES, BackupLayer.SESSIONS)
        val EMBEDDING_BLOB_TABLES = setOf("vectors", "story_lore_embeddings", "story_artifacts")
    }
}
