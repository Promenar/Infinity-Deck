package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretMutationRevision
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.cas.CasManifestDomainApplier
import com.promenar.infinity.data.sync.realtime.cas.DEFAULT_MAX_OBJECT_BYTES
import com.promenar.infinity.data.sync.realtime.store.MAX_SYNC_PAYLOAD_BYTES
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.store.SyncOpLogEntity
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.store.SyncReplicaStateEntity
import com.promenar.infinity.data.sync.realtime.store.SyncStoryCommitNodeEntity
import com.promenar.infinity.data.sync.realtime.store.SyncTombstoneEntity
import com.promenar.infinity.data.sync.realtime.store.nextSyncCounter
import com.promenar.infinity.data.sync.realtime.store.writeMutationBody
import com.promenar.infinity.data.sync.realtime.store.writeSyncBytes
import com.promenar.infinity.data.sync.realtime.store.writeSyncText
import com.promenar.infinity.data.sync.realtime.store.writeSyncVersion
import com.promenar.infinity.platform.KeyValueStoreFactory
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

class RealtimeSyncDomainRegistry(
    private val database: InfinityDatabase,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val aead: SecretPayloadAead = SecretPayloadAead(secrets),
    maxObjectBytes: Long = DEFAULT_MAX_OBJECT_BYTES,
    private val onRemoteSessionDeleted: (suspend (String) -> Unit)? = null,
) {
    val appliers: Map<SyncDomain, DomainApplier> = listOf(
        SettingsDomainApplier(), CredentialDomainApplier(), ConfigurationDomainApplier(), SessionDomainApplier(),
        MessageDomainApplier(), ToolLedgerDomainApplier(), StoryCatalogDomainApplier(), StoryTurnDomainApplier(),
        WorkspaceDomainApplier(), CasManifestDomainApplier(maxObjectBytes), RecordingDomainApplier(),
    ).associateBy { it.domain }

    val settingsProjector = SettingsProjector(database, preferences)
    val credentialProjector = CredentialProjector(database, secrets, aead, preferences)
    internal val recordingProjector = RecordingProjector(database, preferences)

    internal fun attachSettingsRemoteSyncBridge(bridge: SettingsRemoteSyncBridge) {
        settingsProjector.liveReload = bridge
        credentialProjector.liveReload = bridge
    }

    internal fun attachRecordingRemoteSyncBridge(bridge: RecordingRemoteSyncBridge) {
        recordingProjector.liveReload = bridge
    }

    fun createOpLogStore(
        peerTrust: RoomPeerTrustStore,
        isCurrentConnection: (PeerFence) -> Boolean,
        clockMillis: () -> Long = System::currentTimeMillis,
    ) = RoomSyncOpLogStore(database, peerTrust, aead, appliers.mapValues { (_, applier) ->
        object : DomainApplier by applier {
            override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
                coroutineContext[LocalCapture]?.validateInTransaction(mutation)
                return applier.merge(tx, mutation)
            }
        }
    }, isCurrentConnection, clockMillis)

    fun seeder(store: RoomSyncOpLogStore, localDeviceId: DeviceId): RealtimeSyncSeeder =
        RealtimeSyncSeeder(database, store, localDeviceId, preferences, secrets, appliers)

    fun localBridge(
        store: RoomSyncOpLogStore,
        localDeviceId: DeviceId,
        debounceMillis: Long = 250L,
    ): RealtimeSyncLocalBridge =
        RealtimeSyncLocalBridge(database, store, localDeviceId, preferences, secrets, aead, this, debounceMillis = debounceMillis)

    /** 复制入口在持久确认后完成平台投影，启动也可单独重放。 */
    fun withProjection(store: RoomSyncOpLogStore, localBridge: RealtimeSyncLocalBridge? = null): SyncOpLogStore = object : SyncOpLogStore by store {
        override suspend fun applyDelta(peer: PeerFence, batch: DeltaBatch): DurableAck =
            applyAndProject(localBridge, batch.lane) { store.applyDelta(peer, batch) }

        override suspend fun applyBaseline(peer: PeerFence, baseline: VerifiedBaseline): DurableAck =
            applyAndProject(localBridge, baseline.lane) { store.applyBaseline(peer, baseline) }
    }

    private suspend fun applyAndProject(
        localBridge: RealtimeSyncLocalBridge?,
        lane: SyncLane,
        apply: suspend () -> DurableAck,
    ): DurableAck = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock {
            val ack = if (localBridge == null) apply() else {
                projectInScope()
                localBridge.captureBeforeRemoteApply(lane, apply)
            }
            projectInScope()
            ack
        }
    }

    suspend fun projectAllPending() = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock { projectInScope() }
    }

    internal suspend fun projectInScope() {
        settingsProjector.projectInScope()
        recordingProjector.projectInScope()
        onRemoteSessionDeleted?.let { cleanup ->
            com.promenar.infinity.data.session.RemoteSessionDeletionCleanup(database).resume(cleanup)
        }
        if (database.realtimeSyncDao().replicaState()?.secretsEnabled != false) credentialProjector.projectInScope()
    }
}

internal data class RecordKey(val lane: SyncLane, val domain: SyncDomain, val entity: String, val key: String) {
    constructor(mutation: Mutation) : this(mutation.lane, mutation.domain, mutation.entityId, mutation.recordKey)
}

/** 扫描到的源数据已经落盘。局部标记只作用于该次提交的本机载荷，挂起的远端记录继续正常合并。 */
private class LocalCapture(
    val changes: Map<RecordKey, Mutation>,
    private val validate: suspend () -> Unit,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<LocalCapture>

    private var validated = false

    suspend fun validateInTransaction(mutation: Mutation) {
        if (validated) return
        check(mutation.isCapturedLocalWrite()) { "本机同步作者与扫描身份不一致" }
        validate()
        validated = true
    }
}

internal suspend fun Mutation.isCapturedLocalWrite(): Boolean =
    coroutineContext[LocalCapture]?.changes?.get(RecordKey(this))?.let { captured ->
        captured.version.writerId == version.writerId && captured.deletedAtMs == deletedAtMs &&
            captured.payload.contentEquals(payload)
    } == true

class RealtimeSyncSeeder internal constructor(
    private val database: InfinityDatabase,
    private val store: RoomSyncOpLogStore,
    private val localDeviceId: DeviceId,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val appliers: Map<SyncDomain, DomainApplier>,
) {
    suspend fun seedExistingRecords() = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock {
            LocalWorkspaceBindingStore(database).initializeExisting()
            val reader = BusinessSnapshot(database, localDeviceId, preferences, secrets, appliers)
                .readPages(store.ensureInitialized().secretsEnabled)
            var previous = emptyList<Mutation>()
            try {
                store.seedExistingRecords { offset ->
                    previous.wipeSecrets()
                    var page: List<SnapshotRecord>?
                    do {
                        currentCoroutineContext().ensureActive()
                        page = reader.next()?.records
                        previous = page.orEmpty().mapNotNull { it.mutation }
                    } while (page != null && previous.isEmpty())
                    previous = previous.mapIndexed { index, mutation ->
                        val next = offset + index + 1
                        mutation.copy(version = LamportVersion(next, localDeviceId, next))
                    }
                    database.runInDatabaseTransaction {
                        for (record in previous) if (record.domain == SyncDomain.STORY_TURN) indexStoryCommit(database, record)
                    }
                    previous
                }
            } finally {
                previous.wipeSecrets()
            }
        }
    }
}

internal typealias SnapshotCheck = suspend () -> Boolean
internal data class SnapshotRecord(val key: RecordKey, val mutation: Mutation?, val check: SnapshotCheck? = null)

/** Room 页以 rowid 为锚点，字段键按声明顺序输出。 */
internal class BusinessSnapshot(
    private val database: InfinityDatabase,
    private val device: DeviceId,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val appliers: Map<SyncDomain, DomainApplier>,
) {
    private val dao = database.realtimeSyncDao()
    private val scannedMessages = hashSetOf<Pair<String, String>>()
    private val unfinishedAtScan = hashSetOf<Pair<String, String>>()
    var needsMessageRescan = false
        private set
    var parentFinishedDuringScan = false
        private set

    // 父节点必须已有同步记录，或已在本次扫描较早位置选入。只查看业务状态会遗漏跨页完结竞态。
    private suspend fun messageAvailable(session: String, id: String): Boolean {
        val available = (session to id) in scannedMessages ||
            dao.record(SyncLane.DATA.code, SyncDomain.MESSAGE.code, session, id) != null
        if (!available) {
            needsMessageRescan = true
            // 调用方已确认父链完整，若前页仍是流式状态，即使本轮没有其他写入也需重扫。
            if ((session to id) in unfinishedAtScan) parentFinishedDuringScan = true
        }
        return available
    }

    private fun record(domain: SyncDomain, entity: String, key: String, value: JsonElement, dependency: String? = null): SnapshotRecord {
        val mutation = newMutation(device, domain, entity, key, value, dependency)
        val valid = try {
            require(mutation.payload!!.size <= MAX_SYNC_PAYLOAD_BYTES) { "同步记录超过单条载荷上限" }
            appliers.getValue(domain).validate(mutation)
            true
        } catch (_: IllegalArgumentException) {
            false
        }
        return SnapshotRecord(RecordKey(mutation), mutation.takeIf { valid })
    }

    private fun dormant(domain: SyncDomain, entity: String, key: String) = SnapshotRecord(RecordKey(SyncLane.DATA, domain, entity, key), null)

    inner class Reader(private val sources: List<PageSource>) {
        private var sourceIndex = 0
        private var anchor = Long.MIN_VALUE

        suspend fun next(): Page? {
            while (sourceIndex < sources.size) {
                val page = sources[sourceIndex].read(anchor)
                if (page != null) {
                    anchor = page.anchor
                    return page
                }
                sourceIndex++
                anchor = Long.MIN_VALUE
            }
            return null
        }
    }

    data class Page(val anchor: Long, val records: List<SnapshotRecord>)
    fun interface PageSource { suspend fun read(after: Long): Page? }

    private fun table(
        source: SyncTable,
        onRead: ((SnapshotCheck) -> Unit)? = null,
        storyMessagesOnly: Boolean = false,
        limit: Int = PAGE_SIZE,
        convert: suspend (JsonObject) -> List<SnapshotRecord>,
    ) = PageSource { after ->
        val rows = if (storyMessagesOnly) storyMessagePage(after) else source.page(database, after, limit)
        onRead?.invoke {
            val current = if (storyMessagesOnly) storyMessagePage(after) else source.page(database, after, limit)
            current == rows
        }
        if (rows.isEmpty()) null else {
            val records = rows.flatMap { (_, row) ->
                val ids = source.keys.map { key -> row.getValue(source.fields.first { it.column == key }.name).requiredText() }
                val sourceMatches: SnapshotCheck = { source.read(database, *ids.toTypedArray()) == row }
                convert(row).map { record ->
                    val dependencies = record.check
                    val combined: SnapshotCheck = if (dependencies == null) sourceMatches else suspend { sourceMatches() && dependencies() }
                    record.copy(check = combined)
                }
            }
            Page(rows.last().first, records)
        }
    }

    private suspend fun storyMessagePage(after: Long): List<Pair<Long, JsonObject>> {
        val columns = messageTable.fields.joinToString(",") { "m.${it.column}" }
        return database.withReadSql(
            """SELECT m.rowid, $columns FROM messages m JOIN story_rooms r ON r.session_id = m.session_id
               WHERE m.rowid > ? ORDER BY m.rowid LIMIT $LARGE_PAYLOAD_PAGE_SIZE""", arrayOf(after),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val values = messageTable.fields.mapIndexed { index, field -> field.name to field.read(rows, index + 1) }
                    add(rows.getLong(0) to JsonObject(values.toMap()))
                }
            }
        }
    }

    fun readPages(
        includeSecrets: Boolean,
        domains: Set<SyncDomain> = SyncDomain.entries.toSet(),
        onRead: ((SnapshotCheck) -> Unit)? = null,
    ): Reader = Reader(buildList {
        if (SyncDomain.WORKSPACE in domains) add(table(workspaceTable, onRead) { row ->
            val id = row["id"].requiredText()
            if (row["kind"].textValue() in externalWorkspaceKinds) {
                return@table listOf(dormant(SyncDomain.WORKSPACE, id, "meta"))
            }
            var value = workspacePayload(row)
            val previous = previous(SyncDomain.WORKSPACE, id, "meta")?.objectValue()
            val actual = row["location"].requiredText()
            if (previous != null && (isProjectedWorkspaceConflict(id, actual) || previous["portableLocation"] == JsonNull)) {
                value = previous.withValue("displayName", row.getValue("displayName"))
            }
            listOf(record(SyncDomain.WORKSPACE, id, "meta", value))
        })
        if (SyncDomain.CONFIGURATION in domains) for (spec in configurationTables) add(table(spec.table, onRead) { row ->
            val id = row["id"].requiredText()
            val entity = "${spec.prefix}:$id"
            var value = row
            if (row["avatarPath"].textValue()?.let(::portablePath) == false) value = value.withValue("avatarPath", JsonNull)
            var defaultWorkspaceCheck: SnapshotCheck? = null
            if (spec.prefix == "agent") {
                val wsId = row["defaultWorkspaceId"].textValue()
                if (wsId != null) {
                    val kind = database.workspaceKind(wsId)
                    if (kind !in portableWorkspaceKinds) value = value.withValue("defaultWorkspaceId", JsonNull)
                    defaultWorkspaceCheck = { database.workspaceKind(wsId) == kind }
                }
            }
            if (spec.prefix == "ssh") {
                val prior = previous(SyncDomain.CONFIGURATION, entity, "config")?.objectValue()?.get("alias").textValue()
                if (prior != null) {
                    val fallback = sshConflictAlias(prior, id)
                    val alias = row["alias"].requiredText()
                    if (alias.startsWith(fallback) && alias.removePrefix(fallback).all { it == '~' }) {
                        value = value.withValue("alias", JsonPrimitive(prior))
                    }
                }
            }
            spec.entries(value).map { (key, payload) ->
                record(SyncDomain.CONFIGURATION, entity, key, payload).let { rec ->
                    if (key == "default_workspace_id" && defaultWorkspaceCheck != null) rec.copy(check = defaultWorkspaceCheck) else rec
                }
            }
        })
        if (SyncDomain.SESSION in domains) add(table(sessionTable, onRead) { row ->
            val id = row["id"].requiredText()
            val meta = dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, id, ENTITY_META)
            val fromPeer = meta != null && meta.writerId != device.value
            val priorMeta = if (fromPeer) meta?.let { parseSyncJson(it.payload).objectValue().withoutLegacySessionRoot() } else null
            buildList {
                add(record(SyncDomain.SESSION, id, ENTITY_META, JsonObject(row.filterKeys { it in sessionMetaColumns })))
                for (field in sessionFields) {
                    var rawValue = row.getValue(field.name)
                    var fieldCheck: SnapshotCheck? = null
                    if (field.column == "workspace_id") {
                        val wsId = rawValue.textValue()
                        if (wsId != null) {
                            val kind = database.workspaceKind(wsId)
                            if (kind !in portableWorkspaceKinds) rawValue = JsonNull
                            fieldCheck = { database.workspaceKind(wsId) == kind }
                        }
                    }
                    val value = normalizeSessionField(field.column, rawValue)
                    val initial = priorMeta?.get(field.name)
                    if (fromPeer && value == normalizeSessionField(field.column, initial ?: defaultSessionField(field, row.getValue("createdAt"))) &&
                        dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, id, field.column) == null) continue
                    add(record(SyncDomain.SESSION, id, field.column, value, sessionDependency(id)).let { rec ->
                        if (fieldCheck != null) rec.copy(check = fieldCheck) else rec
                    })
                }
            }
        })
        if (SyncDomain.STORY_CATALOG in domains) for (spec in storyCatalogTables) add(table(spec.table, onRead) { row ->
            val session = row["sessionId"].textValue()
            val id = if (spec.prefix == "room") checkNotNull(session) { "房间缺少会话标识" } else row["id"].requiredText()
            val entity = "${spec.prefix}:$id"
            if (spec.prefix == "participant" && database.exists(
                    "SELECT 1 FROM sync_tombstones WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
                    SyncLane.DATA.code, SyncDomain.STORY_CATALOG.code, entity, ENTITY_DELETE,
                )) return@table listOf(dormant(SyncDomain.STORY_CATALOG, entity, "body"))
            var value = sanitizeCatalogPaths(row)
            val prior = previous(SyncDomain.STORY_CATALOG, entity, "body")?.objectValue()
            if (spec.prefix == "room" && prior != null) {
                val priorHead = prior["activeHeadMessageId"].textValue()
                // 远端头消息尚未投影时，扫描不能用暂时保留的低修订本机头覆盖权威快照。
                if (priorHead != null && roomHeadAtLeastAsNew(prior, value) &&
                    prior["activeHeadMessageId"] != value["activeHeadMessageId"] &&
                    !database.hasSyncTombstone(SyncDomain.MESSAGE, id, priorHead)) {
                    value = value.withValue("activeHeadMessageId", prior.getValue("activeHeadMessageId"))
                        .withValue("headRevision", prior["headRevision"] ?: JsonPrimitive(0))
                }
            }
            if (prior != null) {
                for (field in listOf("sourcePlayerPersonaId", "characterCardId", "sourceAgentId", "sourceLorebookId")) {
                    val ref = prior[field].textValue() ?: continue
                    if (value[field] == JsonNull && database.missingCatalogReference(field, ref)) value = value.withValue(field, JsonPrimitive(ref))
                }
            }
            val dependency = when (spec.prefix) {
                "room", "participant" -> sessionDependency(row["sessionId"].requiredText())
                "lore_entry" -> recordDependency(SyncDomain.STORY_CATALOG, "lorebook:${row["lorebookId"].requiredText()}", "body")
                "session_lorebook" -> roomDependency(row["sessionId"].requiredText())
                else -> null
            }
            listOf(record(SyncDomain.STORY_CATALOG, entity, "body", value, dependency))
        })
        if (SyncDomain.MESSAGE in domains) add(table(messageTable, onRead, limit = LARGE_PAYLOAD_PAGE_SIZE) { row ->
            val session = row["sessionId"].requiredText()
            val id = row["id"].requiredText()
            val parent = row["parentMessageId"].textValue()
            val dependency = parent?.let { messageDependency(session, it) } ?: sessionDependency(session)
            val unfinished = row["status"].textValue() in unfinishedMessageStatuses
            if (unfinished) unfinishedAtScan += session to id
            if (unfinished || parent != null && (!committedAncestorChain(session, parent) || !messageAvailable(session, parent))) {
                listOf(dormant(SyncDomain.MESSAGE, session, id))
            } else {
                val prior = previous(SyncDomain.MESSAGE, session, id)?.objectValue()
                val captured = record(SyncDomain.MESSAGE, session, id, projectedMessage(row, prior), dependency)
                if (captured.mutation != null) scannedMessages += session to id
                listOf(if (parent == null) captured else captured.copy(check = { committedAncestorChain(session, parent) }))
            }
        })
        if (SyncDomain.TOOL_LEDGER in domains) add(table(ledgerTable, onRead) { row ->
            val session = row["sessionId"].requiredText()
            val assistant = row["assistantMessageId"].requiredText()
            val entity = ToolLedgerKey.encode(session, assistant, row["toolCallId"].requiredText())
            val prior = database.ledgerState(entity)
            val assistantWriter = if (prior == null) dao.record(SyncLane.DATA.code, SyncDomain.MESSAGE.code, session, assistant)?.writerId
                else null
            val priorStatus = prior?.get("status").textValue()
            val status = row["status"].textValue()
            val foreignOwner = prior?.get("ownerDeviceId").textValue()?.let { it != device.value } == true
            val advancesInteraction = priorStatus in interactiveLedgerStatuses && priorStatus != status &&
                (status in terminalLedgerStatuses || status == "INPUT_ANSWERED" || status == "APPROVED")
            if (foreignOwner && !advancesInteraction ||
                priorStatus in terminalLedgerStatuses && status !in terminalLedgerStatuses ||
                assistantWriter?.let { it != device.value } == true ||
                !committedAncestorChain(session, assistant) || !messageAvailable(session, assistant)) {
                listOf(dormant(SyncDomain.TOOL_LEDGER, entity, "state"))
            } else {
                val revision = prior?.get("requestRevision")?.integerValue() ?: 0L
                val next = if (prior != null && priorStatus != status) revision + 1 else revision
                listOf(record(SyncDomain.TOOL_LEDGER, entity, "state", ledgerPayload(row, device, next), messageDependency(session, assistant))
                    .copy(check = { committedAncestorChain(session, assistant) }))
            }
        })
        if (SyncDomain.STORY_TURN in domains) {
            if (onRead != null) for (sidecar in listOf(turnTable, boardTable, diceTable, artifactTable)) {
                val limit = if (sidecar == turnTable) LARGE_PAYLOAD_PAGE_SIZE else PAGE_SIZE
                add(table(sidecar, onRead, limit = limit) { emptyList() })
            }
            add(table(messageTable, onRead, storyMessagesOnly = true) { row -> storyTurn(row) })
        }
        if (SyncDomain.SETTINGS in domains) for ((namespace, name) in preferenceStores) add(PageSource { after ->
            val all = preferences.open(name).all().toSortedMap().entries.drop(pageOffset(after)).take(PAGE_SIZE)
            if (all.isEmpty()) null else Page(pageOffset(after).toLong() + all.size, all.map { (key, value) ->
                val identity = RecordKey(SyncLane.DATA, SyncDomain.SETTINGS, namespace, key)
                val payload = if (allowedPreference(namespace, key)) preferencePayload(value) else null
                val mutation = payload?.let { Mutation(identity.lane, identity.domain, namespace, key, LamportVersion(0, device, 0), it) }
                SnapshotRecord(identity, mutation?.takeIf {
                    try {
                        appliers.getValue(identity.domain).validate(it)
                        true
                    } catch (_: IllegalArgumentException) {
                        false
                    }
                })
            })
        })
        if (includeSecrets && SyncDomain.CREDENTIALS in domains) {
            var ids: List<SecretId>? = null
            add(PageSource { after ->
                val selected = (ids ?: secrets.ids().filter(::isSyncEligibleSecretId).sortedBy { it.value }.also { ids = it })
                    .drop(pageOffset(after)).take(SECRET_PAGE_SIZE)
                if (selected.isEmpty()) null else {
                    val records = mutableListOf<SnapshotRecord>()
                    try {
                        for (id in selected) {
                            val key = RecordKey(SyncLane.SECRET, SyncDomain.CREDENTIALS, id.value, "value")
                            val bytes = secrets.get(id)
                            records += SnapshotRecord(key, bytes?.let {
                                Mutation(key.lane, key.domain, key.entity, key.key, LamportVersion(0, device, 0), it)
                            })
                        }
                        Page(pageOffset(after).toLong() + selected.size, records)
                    } catch (failure: Throwable) {
                        records.mapNotNull { it.mutation }.wipeSecrets()
                        throw failure
                    }
                }
            })
        }
    })

    private fun pageOffset(anchor: Long): Int = if (anchor == Long.MIN_VALUE) 0 else anchor.toInt()

    private suspend fun committedAncestorChain(session: String, id: String): Boolean =
        !database.exists(
            """WITH RECURSIVE ancestors(id, parent_message_id, status) AS (
               SELECT id, parent_message_id, status FROM messages WHERE session_id = ? AND id = ?
               UNION SELECT m.id, m.parent_message_id, m.status FROM messages m
               JOIN ancestors a ON m.id = a.parent_message_id WHERE m.session_id = ?
               ) SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM ancestors)
                  OR EXISTS (SELECT 1 FROM ancestors WHERE status IN ('pending', 'streaming', 'generating'))
                  OR EXISTS (SELECT 1 FROM ancestors a WHERE a.parent_message_id IS NOT NULL
                      AND NOT EXISTS (SELECT 1 FROM ancestors p WHERE p.id = a.parent_message_id))""",
            session, id, session,
        )

    private suspend fun storyTurn(row: JsonObject): List<SnapshotRecord> {
        val id = row["id"].requiredText()
        val session = row["sessionId"].requiredText()
        val key = "commit:$id"
        if (!committedAncestorChain(session, id) || !messageAvailable(session, id)) {
            return listOf(dormant(SyncDomain.STORY_TURN, session, key))
        }
        val turn = turnTable.read(database, id)
        val board = boardTable.related(database, "anchor_message_id", id).singleOrNull()
        val dice = diceTable.related(database, "anchor_message_id", id)
        val artifacts = artifactTable.related(database, "anchor_message_id", id)
        val prior = previous(SyncDomain.STORY_TURN, session, key)?.objectValue()
        val node = dao.storyCommit(id)
        if (turn == null && board == null && dice.isEmpty() && artifacts.isEmpty() && node == null && prior == null) return emptyList()
        val parent = row["parentMessageId"].textValue()
        val message = projectedMessage(row, prior?.get("message") as? JsonObject)
        val payload = buildJsonObject {
            put("commitId", id)
            put("roomId", session)
            put("logicalTurnId", node?.logicalTurnId ?: prior?.get("logicalTurnId").textValue() ?: parent ?: "__root__")
            put("parentCommitId", parent)
            put("message", message)
            put("turnCommit", turn ?: JsonNull)
            put("stateBoardVersion", board ?: JsonNull)
            put("diceRolls", JsonArray(dice))
            put("artifacts", JsonArray(artifacts))
        }
        return listOf(record(SyncDomain.STORY_TURN, session, key, payload, roomDependency(session)).copy(check = {
            database.roomPresent(session) && committedAncestorChain(session, id) &&
                turnTable.read(database, id) == turn &&
                boardTable.related(database, "anchor_message_id", id).singleOrNull() == board &&
                diceTable.related(database, "anchor_message_id", id) == dice &&
                artifactTable.related(database, "anchor_message_id", id) == artifacts
        }))
    }

    private suspend fun projectedMessage(row: JsonObject, prior: JsonObject?): JsonObject {
        val portable = projectMessagePaths(row)
        val sourceParticipant = prior?.get("storyParticipantId").textValue()
        return if (portable["storyParticipantId"] == JsonNull && sourceParticipant != null &&
            !database.exists("SELECT 1 FROM session_participants WHERE id = ?", sourceParticipant)) {
            portable.withValue("storyParticipantId", JsonPrimitive(sourceParticipant))
        } else portable
    }

    private suspend fun previous(domain: SyncDomain, entity: String, key: String): JsonElement? =
        dao.record(SyncLane.DATA.code, domain.code, entity, key)?.let { parseSyncJson(it.payload) }

    private fun isProjectedWorkspaceConflict(id: String, actual: String): Boolean =
        actual.startsWith("sync-") && actual.removePrefix(workspaceConflictPrefix(id)).toIntOrNull()?.let { it >= 0 } == true

    private companion object { const val SECRET_PAGE_SIZE = 16 }
}

internal suspend fun indexStoryCommit(database: InfinityDatabase, mutation: Mutation) {
    val payload = mutation.json().objectValue()
    database.realtimeSyncDao().putStoryCommit(SyncStoryCommitNodeEntity(
        payload["commitId"].requiredText(), mutation.entityId, payload["logicalTurnId"].requiredText(),
        payload["parentCommitId"].textValue(),
    ))
}

private fun List<Mutation>.wipeSecrets() = forEach { if (it.lane == SyncLane.SECRET) it.payload?.fill(0) }

internal class LocalCaptureRequests(private val debounceMillis: Long) {
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val pending = mutableSetOf<SyncDomain>()
    private var immediate = false

    init {
        require(debounceMillis >= 0) { "本机同步捕获的防抖窗口不能为负数" }
    }

    fun request(domains: Set<SyncDomain>, immediately: Boolean = false) {
        if (domains.isEmpty()) return
        synchronized(pending) {
            pending.addAll(domains)
            immediate = immediate || immediately
            wake.trySend(Unit)
        }
    }

    suspend fun next(): Set<SyncDomain> {
        while (true) {
            wake.receive()
            if (debounceMillis > 0) {
                // 连续流式写入时也应定期捕获，立即请求可提前结束防抖。
                withTimeoutOrNull(maxOf(1_000L, debounceMillis)) {
                    while (!synchronized(pending) { immediate } &&
                        withTimeoutOrNull(debounceMillis) { wake.receive() } != null
                    ) {
                        currentCoroutineContext().ensureActive()
                    }
                }
            }
            val domains = synchronized(pending) {
                pending.toSet().also {
                    pending.clear()
                    immediate = false
                }
            }
            if (domains.isNotEmpty()) return domains
        }
    }

    fun close() {
        wake.close()
    }
}

class RealtimeSyncLocalBridge internal constructor(
    private val database: InfinityDatabase,
    private val store: RoomSyncOpLogStore,
    private val localDeviceId: DeviceId,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val aead: SecretPayloadAead,
    private val registry: RealtimeSyncDomainRegistry,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val debounceMillis: Long = 250L,
) {
    private val dao = database.realtimeSyncDao()
    private var observation: Job? = null
    @Volatile private var activeSignals: LocalCaptureRequests? = null

    fun requestImmediateCapture(domains: Set<SyncDomain> = allDomains) {
        activeSignals?.request(domains, immediately = true)
    }

    suspend fun captureLocalChangesOnce(): List<CommitReceipt> = captureLocalChangesOnce(allDomains)

    private suspend fun captureLocalChangesOnce(domains: Set<SyncDomain>): List<CommitReceipt> = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock {
            if (domains.any { it in projectedDomains }) registry.projectInScope()
            captureInScope(domains).first
        }
    }

    internal suspend fun captureBeforeRemoteApply(lane: SyncLane, apply: suspend () -> DurableAck): DurableAck {
        val domains = if (lane == SyncLane.SECRET) setOf(SyncDomain.CREDENTIALS) else allDomains - SyncDomain.CREDENTIALS
        return checkNotNull(captureInScope(domains, apply).second)
    }

    private data class CapturePage(val changes: List<Mutation>, val checks: Map<RecordKey, SnapshotCheck>)

    private class SnapshotChanged : Exception()

    private suspend fun captureInScope(
        domains: Set<SyncDomain>,
        remoteApply: (suspend () -> DurableAck)? = null,
    ): Pair<List<CommitReceipt>, DurableAck?> {
        val receipts = mutableListOf<CommitReceipt>()
        while (true) {
            currentCoroutineContext().ensureActive()
            var replica = dao.replicaState()?.takeIf { it.seedState == RoomSyncOpLogStore.SEED_READY }
                ?: return receipts to remoteApply?.invoke()
            val secretRevision = SecretMutationRevision.current().takeIf {
                replica.secretsEnabled && SyncDomain.CREDENTIALS in domains
            }
            val remoteChecks = mutableListOf<SnapshotCheck>()
            val onRead: ((SnapshotCheck) -> Unit)? = if (remoteApply == null) null else { check -> remoteChecks.add(check) }
            val snapshot = BusinessSnapshot(database, localDeviceId, preferences, secrets, registry.appliers)
            val pages = prepareChanges(replica, domains, snapshot, onRead)
            try {
                for ((changes, checks) in pages) {
                    for ((key, group) in changes.groupBy { it.lane to it.domain }) {
                        for (batch in frameBatches(group)) {
                            val expected = replica
                            val receipt = if (key.first == SyncLane.SECRET) {
                                commitCredentials(batch, expected, checkNotNull(secretRevision))
                            } else {
                                val byKey = batch.associateBy(::RecordKey)
                                withContext(LocalCapture(byKey) {
                                    validateSnapshot(expected) { byKey.keys.mapNotNull(checks::get).distinct().all { it() } }
                                }) {
                                    store.commitLocal(LocalMutationBatch(key.first, key.second, batch))
                                }
                            }
                            receipts += receipt
                            replica = expected.copy(
                                lamport = receipt.version.lamport,
                                writerSeq = receipt.version.writerSeq,
                                dataSeq = if (receipt.lane == SyncLane.DATA) receipt.seq else expected.dataSeq,
                                secretSeq = if (receipt.lane == SyncLane.SECRET) receipt.seq else expected.secretSeq,
                            )
                            if (batch.any { it.deletedAtMs != null && it.domain in projectedDomains }) {
                                withContext(NonCancellable) { markLocalDeletionProjections() }
                            }
                        }
                    }
                }
                // 本轮较晚位置刚捕获的父消息，可立即补扫较早跳过的子记录。
                val capturedMessages = pages.any { page -> page.changes.any { it.domain == SyncDomain.MESSAGE && it.deletedAtMs == null } }
                if (snapshot.parentFinishedDuringScan || snapshot.needsMessageRescan && capturedMessages) continue
                val ack = remoteApply?.let { apply ->
                    database.runInDatabaseTransaction {
                        validateSnapshot(replica)
                        validateSecretRevision(secretRevision)
                        if (!remoteChecks.all { it() }) throw SnapshotChanged()
                        apply()
                    }
                }
                return receipts to ack
            } catch (_: SnapshotChanged) {
                // 舍弃扫描期间失效的快照，已经独立提交的批次由下一轮按版本去重。
            } finally {
                pages.forEach { it.changes.wipeSecrets() }
            }
            delay(10)
        }
    }

    private suspend fun prepareChanges(
        replica: SyncReplicaStateEntity,
        domains: Set<SyncDomain>,
        snapshot: BusinessSnapshot,
        onRead: ((SnapshotCheck) -> Unit)?,
    ): List<CapturePage> {
        val reader = snapshot.readPages(replica.secretsEnabled, domains, onRead)
        val seen = hashSetOf<RecordKey>()
        val pages = mutableListOf<CapturePage>()
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val page = reader.next() ?: break
                val retained = mutableListOf<Mutation>()
                try {
                    for (record in page.records) {
                        seen += record.key
                        val mutation = record.mutation ?: continue
                        if (changed(mutation)) retained += mutation
                    }
                    if (retained.isNotEmpty()) {
                        val keys = retained.mapTo(hashSetOf(), ::RecordKey)
                        val checks = page.records.mapNotNull { record ->
                            record.check?.takeIf { record.key in keys }?.let { record.key to it }
                        }.toMap()
                        pages += CapturePage(retained, checks)
                    }
                } catch (failure: Throwable) {
                    retained.wipeSecrets()
                    retained.clear()
                    throw failure
                } finally {
                    for (record in page.records) {
                        val mutation = record.mutation ?: continue
                        if (mutation.lane == SyncLane.SECRET && mutation !in retained) mutation.payload?.fill(0)
                    }
                }
            }
            val removed = deletions(seen, replica.secretsEnabled, domains)
            if (removed.isNotEmpty()) {
                val checks = removed.filter { it.lane == SyncLane.DATA && it.domain != SyncDomain.SETTINGS }.associate {
                    val check: SnapshotCheck = { !deletionSourceExists(it) }
                    RecordKey(it) to check
                }
                pages += CapturePage(removed, checks)
            }
            return pages
        } catch (failure: Throwable) {
            pages.forEach { it.changes.wipeSecrets() }
            throw failure
        }
    }

    private suspend fun validateSnapshot(expected: SyncReplicaStateEntity, check: SnapshotCheck? = null): SyncReplicaStateEntity {
        val current = dao.replicaState() ?: throw SnapshotChanged()
        if (current.replicaEpoch != expected.replicaEpoch || current.seedState != expected.seedState ||
            current.policyEpoch != expected.policyEpoch || current.secretsEnabled != expected.secretsEnabled ||
            current.lamport != expected.lamport ||
            current.writerSeq != expected.writerSeq || current.dataSeq != expected.dataSeq ||
            current.secretSeq != expected.secretSeq || check?.invoke() == false
        ) throw SnapshotChanged()
        return current
    }

    private fun validateSecretRevision(expected: Long?) {
        if (expected != null && ((expected and 1L) != 0L || SecretMutationRevision.current() != expected)) throw SnapshotChanged()
    }

    private suspend fun commitCredentials(
        batch: List<Mutation>,
        expected: SyncReplicaStateEntity,
        secretRevision: Long,
    ): CommitReceipt {
        validateSecretRevision(secretRevision)
        var lamport = expected.lamport
        var writerSeq = expected.writerSeq
        val assigned = batch.map { proposed ->
            lamport = nextSyncCounter(lamport)
            writerSeq = nextSyncCounter(writerSeq)
            proposed.copy(version = LamportVersion(lamport, localDeviceId, writerSeq)).also {
                registry.appliers.getValue(SyncDomain.CREDENTIALS).validate(it)
                require(it.dependencyKey == null && (it.payload?.size ?: 0) <= MAX_SYNC_PAYLOAD_BYTES) {
                    "本机凭据存在无效的同步依赖或载荷"
                }
            }
        }
        val records = assigned.map { mutation -> mutation.payload?.let { aead.encrypt(mutation, it) } }
        val seq = nextSyncCounter(expected.secretSeq)
        val first = assigned.first()
        val entry = SyncOpLogEntity(
            SyncLane.SECRET.code, seq, localDeviceId.value, first.version.writerSeq, first.version.lamport,
            SyncDomain.CREDENTIALS.code, encodeCredentialFrame(assigned), clockMillis(),
        )
        return database.runInDatabaseTransaction {
            val current = validateSnapshot(expected)
            if (!current.secretsEnabled) throw SnapshotChanged()
            validateSecretRevision(secretRevision)
            // 凭据领域没有依赖投影。记录、墓碑、日志和副本计数在同一事务提交。
            for ((index, mutation) in assigned.withIndex()) {
                val lane = mutation.lane.code
                val domain = mutation.domain.code
                val entity = mutation.entityId
                val key = mutation.recordKey
                val version = mutation.version
                val deletedAt = mutation.deletedAtMs
                if (deletedAt == null) {
                    dao.putRecord(SyncRecordEntity(
                        lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq,
                        checkNotNull(records[index]), RoomSyncOpLogStore.PROJECTED,
                    ))
                    dao.deleteTombstone(lane, domain, entity, key)
                } else {
                    dao.putTombstone(SyncTombstoneEntity(
                        lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq, deletedAt,
                    ))
                    dao.deleteRecord(lane, domain, entity, key)
                }
                dao.deleteSupersededPending(lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq)
            }
            dao.appendLog(entry)
            dao.putReplicaState(current.copy(lamport = lamport, writerSeq = writerSeq, secretSeq = seq))
            validateSecretRevision(secretRevision)
            CommitReceipt(current.replicaEpoch, SyncLane.SECRET, seq, assigned.last().version)
        }
    }

    /** 沿用 RoomSyncOpLogStore 的日志头与变更体格式，密文按实际分配版本绑定。 */
    private fun encodeCredentialFrame(assigned: List<Mutation>): ByteArray {
        val encoded = ByteArrayOutputStream()
        DataOutputStream(encoded).use { wire ->
            wire.writeInt(assigned.size)
            for (mutation in assigned) {
                wire.writeInt(mutation.domain.code)
                wire.writeSyncText(mutation.entityId)
                wire.writeSyncText(mutation.recordKey)
                wire.writeSyncVersion(mutation.version)
                val body = object : ByteArrayOutputStream(mutation.payload?.size?.plus(6) ?: 10) {
                    fun wipe() = buf.fill(0)
                }
                try {
                    DataOutputStream(body).writeMutationBody(mutation)
                    val plain = body.toByteArray()
                    try {
                        wire.writeSyncBytes(aead.encrypt(mutation, plain), MAX_SYNC_PAYLOAD_BYTES + 128 * 1024)
                    } finally {
                        plain.fill(0)
                    }
                } finally {
                    body.wipe()
                }
            }
        }
        return encoded.toByteArray()
    }

    private suspend fun deletionSourceExists(mutation: Mutation): Boolean {
        val entity = mutation.entityId
        return when (mutation.domain) {
            SyncDomain.SESSION -> sessionTable.read(database, entity) != null
            SyncDomain.MESSAGE -> database.exists("SELECT 1 FROM messages WHERE session_id = ? AND id = ?", entity, mutation.recordKey)
            SyncDomain.WORKSPACE -> workspaceTable.read(database, entity)?.get("kind")?.textValue() in portableWorkspaceKinds
            SyncDomain.CONFIGURATION -> configurationTables.firstOrNull { it.prefix == entity.substringBefore(':') }
                ?.table?.read(database, entity.substringAfter(':')) != null
            SyncDomain.STORY_CATALOG -> storyCatalogTables.firstOrNull { it.prefix == entity.substringBefore(':') }
                ?.table?.read(database, entity.substringAfter(':')) != null
            SyncDomain.TOOL_LEDGER -> {
                val (session, assistant, call) = ToolLedgerKey.decode(entity)
                ledgerTable.read(database, session, assistant, call) != null
            }
            else -> false
        }
    }

    internal suspend fun markLocalDeletionProjections() {
        val deletions = ProjectionDeletions(database, preferences)
        for (tombstone in dao.unshadowedTombstones(SyncLane.DATA.code, SyncDomain.SETTINGS.code) +
            dao.unshadowedTombstones(SyncLane.SECRET.code, SyncDomain.CREDENTIALS.code)) {
            if (tombstone.writerId == localDeviceId.value) deletions.mark(tombstone)
        }
    }

    @Synchronized
    fun start(scope: CoroutineScope, onFailure: (Exception) -> Unit = {}): Job {
        observation?.takeIf { it.isActive }?.let { return it }
        val signals = LocalCaptureRequests(debounceMillis)
        activeSignals = signals
        return scope.launch(Dispatchers.IO) {
            coroutineScope {
                val secretObserver = secrets.observeChanges { id ->
                    if (isSyncEligibleSecretId(id)) signals.request(setOf(SyncDomain.CREDENTIALS))
                }
                try {
                    launch {
                        database.invalidationTracker.createFlow(*observedTables, emitInitialState = false).collect { tables ->
                            signals.request(tables.flatMap { domainsByTable.getValue(it) }.toSet())
                        }
                    }
                    for (name in preferenceStores.values) launch {
                        preferences.open(name).observeKeys().collect { signals.request(setOf(SyncDomain.SETTINGS)) }
                    }
                    launch {
                        delay(INITIAL_CAPTURE_DELAY_MS)
                        while (isActive) {
                            signals.request(allDomains, immediately = true)
                            delay(FULL_CAPTURE_INTERVAL_MS)
                        }
                    }
                    while (isActive) {
                        val domains = signals.next()
                        try {
                            captureLocalChangesOnce(domains)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            onFailure(failure)
                            delay(1_000)
                            signals.request(allDomains)
                        }
                    }
                } finally {
                    secretObserver.close()
                }
            }
        }.also { job ->
            observation = job
            job.invokeOnCompletion {
                synchronized(this) {
                    if (activeSignals === signals) activeSignals = null
                    signals.close()
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        activeSignals = null
        observation?.cancel()
        observation = null
    }

    private suspend fun changed(mutation: Mutation): Boolean {
        if (mutation.domain in entityTombstoneDomains && database.blockedByEntityDeletion(mutation)) return false
        val previous = dao.record(mutation.lane.code, mutation.domain.code, mutation.entityId, mutation.recordKey) ?: return true
        if (mutation.lane == SyncLane.SECRET) {
            val plaintext = aead.decrypt(previous.mutation(mutation.domain, mutation.lane), previous.payload)
            return try {
                !java.security.MessageDigest.isEqual(plaintext, checkNotNull(mutation.payload))
            } finally {
                plaintext.fill(0)
            }
        }
        if (previous.payload.contentEquals(mutation.payload)) return false
        val prior = parseSyncJson(previous.payload)
        val local = mutation.json()
        if (mutation.domain == SyncDomain.SESSION) {
            if (mutation.recordKey == ENTITY_META) {
                return JsonObject(prior.objectValue().filterKeys { it in sessionMetaColumns }) != local
            }
            if (mutation.recordKey == "loop_status" && prior.textValue() == "waiting_for_input" &&
                local.textValue() == "paused" && isDerivedPause(mutation.entityId)) return false
            return normalizeSessionField(mutation.recordKey, prior) != local
        }
        if (mutation.domain == SyncDomain.SETTINGS) {
            return !canonicalPreferencePayload(previous.mutation(mutation.domain, mutation.lane)).contentEquals(mutation.payload)
        }
        if (mutation.domain == SyncDomain.MESSAGE) {
            val normalized = normalizeMessage(prior.objectValue(), mutation.entityId, mutation.recordKey)
            return !equivalentRow(normalized, local.objectValue(), mapOf("isArchived" to JsonPrimitive(0), "isError" to JsonPrimitive(0)))
        }
        if (mutation.domain == SyncDomain.STORY_CATALOG && mutation.entityId.startsWith("room:")) {
            val defaults = mapOf(
                "spoilerLocked" to JsonPrimitive(false), "maxAutoReplies" to JsonPrimitive(3),
                "allowBackstageActions" to JsonPrimitive(false), "allowSelfStateWrite" to JsonPrimitive(false),
                "headRevision" to JsonPrimitive(0), "policyRevision" to JsonPrimitive(0),
            )
            return !equivalentRow(prior.objectValue(), local.objectValue(), defaults)
        }
        return prior != local
    }

    private fun equivalentRow(prior: JsonObject, current: JsonObject, defaults: Map<String, JsonElement>): Boolean =
        (prior.keys + current.keys).all { key -> (prior[key] ?: defaults[key] ?: JsonNull) == (current[key] ?: JsonNull) }

    private suspend fun isDerivedPause(session: String): Boolean {
        val local = sessionTable.read(database, session) ?: return false
        val stamp = dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, session, "updated_at")
            ?.let { parseSyncJson(it.payload) } ?: dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, session, ENTITY_META)
            ?.let { parseSyncJson(it.payload).objectValue() }
            ?.let { it["updatedAt"] ?: it["createdAt"] }
        if (stamp != local["updatedAt"]) return false
        val prefix = ToolLedgerKey.encode(session, "_", "_").substringBefore('.') + "."
        return database.withReadSql(
            """SELECT payload FROM sync_records WHERE lane = ? AND domain = ? AND record_key = 'state'
               AND writer_id <> ? AND substr(entity_id, 1, ?) = ?""",
            arrayOf(SyncLane.DATA.code, SyncDomain.TOOL_LEDGER.code, localDeviceId.value, prefix.length, prefix),
        ) { rows ->
            var reconciled = false
            while (!reconciled && rows.step()) {
                reconciled = parseSyncJson(rows.getBlob(0)).objectValue()["status"].textValue() in reconciledLedgerStatuses
            }
            reconciled
        }
    }

    private fun frameBatches(mutations: List<Mutation>): List<List<Mutation>> = buildList {
        var batch = mutableListOf<Mutation>()
        var bytes = 0L
        for (mutation in mutations) {
            val size = (mutation.payload?.size ?: 0).toLong() +
                4L * (mutation.entityId.length + mutation.recordKey.length + (mutation.dependencyKey?.length ?: 0)) + 256
            if (batch.isNotEmpty() && (batch.size == COMMIT_BATCH_SIZE || bytes + size > 32L * 1024 * 1024)) {
                add(batch)
                batch = mutableListOf()
                bytes = 0L
            }
            batch.add(mutation)
            bytes += size
        }
        if (batch.isNotEmpty()) add(batch)
    }

    private suspend fun deletions(seen: Set<RecordKey>, includeSecrets: Boolean, domains: Set<SyncDomain>): List<Mutation> {
        val selected = domains.filter { it != SyncDomain.CREDENTIALS || includeSecrets }
        if (selected.isEmpty()) return emptyList()
        val placeholders = selected.joinToString(",") { "?" }
        val seenEntities = seen.mapTo(hashSetOf()) { it.domain to it.entity }
        val live = database.withReadSql(
            """SELECT lane, domain, entity_id, record_key FROM sync_records
               WHERE domain IN ($placeholders) AND (projection_state = 0 OR domain NOT IN (?, ?))
               ORDER BY lane, domain, entity_id, record_key""",
            (selected.map { it.code } + listOf(SyncDomain.SETTINGS.code, SyncDomain.CREDENTIALS.code)).toTypedArray(),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val key = RecordKey(SyncLane.entries.first { it.code == rows.getInt(0) },
                        SyncDomain.entries.first { it.code == rows.getInt(1) }, rows.getString(2), rows.getString(3))
                    if (key !in seen) add(key)
                }
            }
        }
        val whenDeleted = clockMillis()
        return live.mapNotNull { missing ->
            val key = when (missing.domain) {
                SyncDomain.CONFIGURATION, SyncDomain.SESSION, SyncDomain.STORY_CATALOG -> {
                    if ((missing.domain to missing.entity) in seenEntities) return@mapNotNull null
                    ENTITY_DELETE
                }
                SyncDomain.TOOL_LEDGER -> {
                    if (missing.key != "state" || database.ledgerState(missing.entity)?.get("ownerDeviceId").textValue() != localDeviceId.value) {
                        return@mapNotNull null
                    }
                    missing.key
                }
                SyncDomain.STORY_TURN, SyncDomain.CAS_MANIFEST, SyncDomain.RECORDING -> return@mapNotNull null
                else -> missing.key
            }
            Mutation(missing.lane, missing.domain, missing.entity, key, LamportVersion(0, localDeviceId, 0), null, whenDeleted)
        }.distinctBy(::RecordKey)
    }

    private companion object {
        const val COMMIT_BATCH_SIZE = 32
        const val INITIAL_CAPTURE_DELAY_MS = 1_500L
        const val FULL_CAPTURE_INTERVAL_MS = 300_000L
        val allDomains = SyncDomain.entries.toSet()
        val projectedDomains = setOf(SyncDomain.SETTINGS, SyncDomain.CREDENTIALS)
        val entityTombstoneDomains = setOf(SyncDomain.CONFIGURATION, SyncDomain.SESSION, SyncDomain.STORY_CATALOG)
        val domainsByTable = buildMap {
            for (spec in configurationTables) put(spec.table.name, setOf(SyncDomain.CONFIGURATION))
            for (spec in storyCatalogTables) put(spec.table.name, setOf(SyncDomain.STORY_CATALOG, SyncDomain.STORY_TURN, SyncDomain.MESSAGE))
            put(workspaceTable.name, setOf(SyncDomain.WORKSPACE))
            put(sessionTable.name, setOf(SyncDomain.SESSION))
            put(messageTable.name, setOf(SyncDomain.MESSAGE, SyncDomain.TOOL_LEDGER, SyncDomain.STORY_TURN))
            put(ledgerTable.name, setOf(SyncDomain.TOOL_LEDGER, SyncDomain.SESSION))
            for (table in listOf(turnTable, boardTable, diceTable, artifactTable)) put(table.name, setOf(SyncDomain.STORY_TURN))
        }
        val observedTables = domainsByTable.keys.toTypedArray()
    }
}
