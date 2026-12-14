package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.cas.CasManifestDomainApplier
import com.promenar.infinity.data.sync.realtime.cas.DEFAULT_MAX_OBJECT_BYTES
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.store.SyncStoryCommitNodeEntity
import com.promenar.infinity.data.sync.realtime.store.MAX_SYNC_PAYLOAD_BYTES
import com.promenar.infinity.platform.KeyValueStoreFactory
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
        WorkspaceDomainApplier(), CasManifestDomainApplier(maxObjectBytes),
    ).associateBy { it.domain }

    val settingsProjector = SettingsProjector(database, preferences)
    val credentialProjector = CredentialProjector(database, secrets, aead, preferences)

    fun createOpLogStore(
        peerTrust: RoomPeerTrustStore,
        isCurrentConnection: (PeerFence) -> Boolean,
        clockMillis: () -> Long = System::currentTimeMillis,
    ) = RoomSyncOpLogStore(database, peerTrust, aead, appliers, isCurrentConnection, clockMillis)

    fun seeder(store: RoomSyncOpLogStore, localDeviceId: DeviceId): RealtimeSyncSeeder =
        RealtimeSyncSeeder(database, store, localDeviceId, preferences, secrets, appliers)

    fun localBridge(store: RoomSyncOpLogStore, localDeviceId: DeviceId): RealtimeSyncLocalBridge =
        RealtimeSyncLocalBridge(database, store, localDeviceId, preferences, secrets, aead, this)

    /** 复制入口在持久确认后完成平台投影，启动也可单独重放。 */
    fun withProjection(store: RoomSyncOpLogStore, localBridge: RealtimeSyncLocalBridge? = null): SyncOpLogStore = object : SyncOpLogStore by store {
        override suspend fun applyDelta(peer: PeerFence, batch: DeltaBatch): DurableAck =
            applyAndProject(localBridge) { store.applyDelta(peer, batch) }

        override suspend fun applyBaseline(peer: PeerFence, baseline: VerifiedBaseline): DurableAck =
            applyAndProject(localBridge) { store.applyBaseline(peer, baseline) }
    }

    private suspend fun applyAndProject(localBridge: RealtimeSyncLocalBridge?, apply: suspend () -> DurableAck): DurableAck = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock {
            val ack = if (localBridge == null) apply() else {
                projectInScope()
                database.runInDatabaseTransaction {
                    localBridge.captureInScope()
                    apply()
                }.also { localBridge.markLocalDeletionProjections() }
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
private class LocalCapture(val changes: Map<RecordKey, Mutation>) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<LocalCapture>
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
                        page = database.runInDatabaseTransaction { reader.next() }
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

private data class SnapshotRecord(val key: RecordKey, val mutation: Mutation?)

/** Room 页以 rowid 为锚点，字段键按声明顺序输出，凭据值只保留在当前处理页。 */
private class BusinessSnapshot(
    private val database: InfinityDatabase,
    private val device: DeviceId,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val appliers: Map<SyncDomain, DomainApplier>,
) {
    private val dao = database.realtimeSyncDao()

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

        suspend fun next(): List<SnapshotRecord>? {
            while (sourceIndex < sources.size) {
                val page = sources[sourceIndex].read(anchor)
                if (page != null) {
                    anchor = page.anchor
                    return page.records
                }
                sourceIndex++
                anchor = Long.MIN_VALUE
            }
            return null
        }
    }

    data class Page(val anchor: Long, val records: List<SnapshotRecord>)
    fun interface PageSource { suspend fun read(after: Long): Page? }

    private fun table(source: SyncTable, convert: suspend (JsonObject) -> List<SnapshotRecord>) = PageSource { after ->
        val rows = source.page(database, after)
        if (rows.isEmpty()) null else Page(rows.last().first, rows.flatMap { convert(it.second) })
    }

    fun readPages(includeSecrets: Boolean): Reader = Reader(buildList {
        add(table(workspaceTable) { row ->
            val id = row["id"].requiredText()
            var value = workspacePayload(row)
            val previous = previous(SyncDomain.WORKSPACE, id, "meta")?.objectValue()
            val actual = row["location"].requiredText()
            if (previous != null && (isProjectedWorkspaceConflict(id, actual) || previous["portableLocation"] == JsonNull)) {
                value = previous.withValue("displayName", row.getValue("displayName"))
            }
            listOf(record(SyncDomain.WORKSPACE, id, "meta", value))
        })
        for (spec in configurationTables) add(table(spec.table) { row ->
            val id = row["id"].requiredText()
            val entity = "${spec.prefix}:$id"
            var value = row
            if (row["avatarPath"].textValue()?.let(::portablePath) == false) value = value.withValue("avatarPath", JsonNull)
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
            spec.entries(value).map { (key, payload) -> record(SyncDomain.CONFIGURATION, entity, key, payload) }
        })
        add(table(sessionTable) { row ->
            val id = row["id"].requiredText()
            val meta = dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, id, ENTITY_META)
            val fromPeer = meta != null && meta.writerId != device.value
            val priorMeta = if (fromPeer) meta?.let { parseSyncJson(it.payload).objectValue().withoutLegacySessionRoot() } else null
            buildList {
                add(record(SyncDomain.SESSION, id, ENTITY_META, JsonObject(row.filterKeys { it in sessionMetaColumns })))
                for (field in sessionFields) {
                    val value = normalizeSessionField(field.column, row.getValue(field.name))
                    val initial = priorMeta?.get(field.name)
                    if (fromPeer && value == normalizeSessionField(field.column, initial ?: defaultSessionField(field, row.getValue("createdAt"))) &&
                        dao.record(SyncLane.DATA.code, SyncDomain.SESSION.code, id, field.column) == null) continue
                    add(record(SyncDomain.SESSION, id, field.column, value, sessionDependency(id)))
                }
            }
        })
        for (spec in storyCatalogTables) add(table(spec.table) { row ->
            val session = row["sessionId"].textValue()
            val id = if (spec.prefix == "room") checkNotNull(session) { "房间缺少会话标识" } else row["id"].requiredText()
            val entity = "${spec.prefix}:$id"
            if (spec.prefix == "participant" && database.exists(
                    "SELECT 1 FROM sync_tombstones WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
                    SyncLane.DATA.code, SyncDomain.STORY_CATALOG.code, entity, ENTITY_DELETE,
                )) return@table listOf(dormant(SyncDomain.STORY_CATALOG, entity, "body"))
            var value = sanitizeCatalogPaths(row)
            val prior = previous(SyncDomain.STORY_CATALOG, entity, "body")?.objectValue()
            if (spec.prefix == "room") {
                value = value.withValue("activeHeadMessageId", prior?.get("activeHeadMessageId") ?: JsonNull)
                    .withValue("headRevision", prior?.get("headRevision") ?: JsonPrimitive(0))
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
        add(table(messageTable) { row ->
            val session = row["sessionId"].requiredText()
            val id = row["id"].requiredText()
            val parent = row["parentMessageId"].textValue()
            val dependency = parent?.let { messageDependency(session, it) } ?: sessionDependency(session)
            if (row["status"].textValue() in unfinishedMessageStatuses ||
                parent != null && !committedAncestorChain(session, parent)) {
                listOf(dormant(SyncDomain.MESSAGE, session, id))
            } else {
                val prior = previous(SyncDomain.MESSAGE, session, id)?.objectValue()
                listOf(record(SyncDomain.MESSAGE, session, id, projectedMessage(row, prior), dependency))
            }
        })
        add(table(ledgerTable) { row ->
            val session = row["sessionId"].requiredText()
            val assistant = row["assistantMessageId"].requiredText()
            val entity = ToolLedgerKey.encode(session, assistant, row["toolCallId"].requiredText())
            val prior = database.ledgerState(entity)
            val assistantWriter = if (prior == null) dao.record(SyncLane.DATA.code, SyncDomain.MESSAGE.code, session, assistant)?.writerId
                else null
            if (prior?.get("ownerDeviceId").textValue()?.let { it != device.value } == true ||
                prior?.get("status").textValue() in terminalLedgerStatuses && row["status"].textValue() !in terminalLedgerStatuses ||
                assistantWriter?.let { it != device.value } == true ||
                !committedAncestorChain(session, assistant)) {
                listOf(dormant(SyncDomain.TOOL_LEDGER, entity, "state"))
            } else {
                val revision = prior?.get("requestRevision")?.integerValue() ?: 0L
                val next = if (prior != null && prior["status"] != row["status"]) revision + 1 else revision
                listOf(record(SyncDomain.TOOL_LEDGER, entity, "state", ledgerPayload(row, device, next), messageDependency(session, assistant)))
            }
        })
        add(table(messageTable) { row -> storyTurn(row) })
        for ((namespace, name) in preferenceStores) add(PageSource { after ->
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
        if (includeSecrets) {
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
                  OR EXISTS (SELECT 1 FROM ancestors WHERE status IN ('pending', 'streaming', 'generating'))""",
            session, id, session,
        )

    private suspend fun storyTurn(row: JsonObject): List<SnapshotRecord> {
        val id = row["id"].requiredText()
        val session = row["sessionId"].requiredText()
        val key = "commit:$id"
        if (!database.roomPresent(session) || !committedAncestorChain(session, id)) {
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
        return listOf(record(SyncDomain.STORY_TURN, session, key, payload, roomDependency(session)))
    }

    private suspend fun projectedMessage(row: JsonObject, prior: JsonObject?): JsonObject {
        val sourceParticipant = prior?.get("storyParticipantId").textValue()
        return if (row["storyParticipantId"] == JsonNull && sourceParticipant != null &&
            !database.exists("SELECT 1 FROM session_participants WHERE id = ?", sourceParticipant)) {
            row.withValue("storyParticipantId", JsonPrimitive(sourceParticipant))
        } else row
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

class RealtimeSyncLocalBridge internal constructor(
    private val database: InfinityDatabase,
    private val store: RoomSyncOpLogStore,
    private val localDeviceId: DeviceId,
    private val preferences: KeyValueStoreFactory,
    private val secrets: SecretStore,
    private val aead: SecretPayloadAead,
    private val registry: RealtimeSyncDomainRegistry,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.realtimeSyncDao()
    private var observation: Job? = null

    suspend fun captureLocalChangesOnce(): List<CommitReceipt> = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock {
            registry.projectInScope()
            captureInScope().also { markLocalDeletionProjections() }
        }
    }

    internal suspend fun captureInScope(): List<CommitReceipt> {
        val replica = store.ensureInitialized()
        if (replica.seedState != RoomSyncOpLogStore.SEED_READY) return emptyList()
        val reader = BusinessSnapshot(database, localDeviceId, preferences, secrets, registry.appliers)
            .readPages(replica.secretsEnabled)
        val seen = hashSetOf<RecordKey>()
        val receipts = mutableListOf<CommitReceipt>()
        database.runInDatabaseTransaction {
            while (true) {
                currentCoroutineContext().ensureActive()
                val page = reader.next() ?: break
                val mutations = page.mapNotNull { it.mutation }
                try {
                    seen.addAll(page.map { it.key })
                    receipts += commitChanged(mutations.filter { changed(it) })
                } finally {
                    mutations.wipeSecrets()
                }
            }
            receipts += commitChanged(deletions(seen, replica.secretsEnabled))
        }
        return receipts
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
        return scope.launch(Dispatchers.IO) {
            coroutineScope {
                val signals = Channel<Unit>(Channel.CONFLATED)
                val secretObserver = secrets.observeChanges { id -> if (isSyncEligibleSecretId(id)) signals.trySend(Unit) }
                try {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        database.invalidationTracker.createFlow(*observedTables).collect { signals.trySend(Unit) }
                    }
                    for (name in preferenceStores.values) launch(start = CoroutineStart.UNDISPATCHED) {
                        preferences.open(name).observeKeys().collect { signals.trySend(Unit) }
                    }
                    signals.trySend(Unit)
                    for (signal in signals) {
                        try {
                            captureLocalChangesOnce()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            onFailure(failure)
                            delay(1_000)
                            signals.trySend(Unit)
                        }
                    }
                } finally {
                    secretObserver.close()
                    signals.close()
                }
            }
        }.also { observation = it }
    }

    @Synchronized
    fun stop() {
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

    private suspend fun commitChanged(changes: List<Mutation>): List<CommitReceipt> = buildList {
        for ((key, group) in changes.groupBy { it.lane to it.domain }) {
            for (batch in frameBatches(group)) {
                currentCoroutineContext().ensureActive()
                withContext(LocalCapture(batch.associateBy(::RecordKey))) {
                    add(store.commitLocal(LocalMutationBatch(key.first, key.second, batch)))
                }
            }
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

    private suspend fun deletions(seen: Set<RecordKey>, includeSecrets: Boolean): List<Mutation> {
        val live = database.withReadSql(
            """SELECT lane, domain, entity_id, record_key FROM sync_records
               WHERE projection_state = 0 OR domain NOT IN (?, ?) ORDER BY lane, domain, entity_id, record_key""",
            arrayOf(SyncDomain.SETTINGS.code, SyncDomain.CREDENTIALS.code),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val key = RecordKey(SyncLane.entries.first { it.code == rows.getInt(0) },
                        SyncDomain.entries.first { it.code == rows.getInt(1) }, rows.getString(2), rows.getString(3))
                    if (key !in seen && (includeSecrets || key.lane != SyncLane.SECRET)) add(key)
                }
            }
        }
        val whenDeleted = clockMillis()
        return live.mapNotNull { missing ->
            val key = when (missing.domain) {
                SyncDomain.CONFIGURATION, SyncDomain.SESSION, SyncDomain.STORY_CATALOG -> {
                    if (seen.any { it.domain == missing.domain && it.entity == missing.entity }) return@mapNotNull null
                    ENTITY_DELETE
                }
                SyncDomain.TOOL_LEDGER -> {
                    if (missing.key != "state" || database.ledgerState(missing.entity)?.get("ownerDeviceId").textValue() != localDeviceId.value) {
                        return@mapNotNull null
                    }
                    missing.key
                }
                SyncDomain.STORY_TURN, SyncDomain.CAS_MANIFEST -> return@mapNotNull null
                else -> missing.key
            }
            Mutation(missing.lane, missing.domain, missing.entity, key, LamportVersion(0, localDeviceId, 0), null, whenDeleted)
        }.distinctBy(::RecordKey)
    }

    private companion object {
        const val COMMIT_BATCH_SIZE = 32
        val entityTombstoneDomains = setOf(SyncDomain.CONFIGURATION, SyncDomain.SESSION, SyncDomain.STORY_CATALOG)
        val observedTables = (configurationTables.map { it.table.name } + storyCatalogTables.map { it.table.name } +
            listOf(workspaceTable, sessionTable, messageTable, ledgerTable, turnTable, boardTable, diceTable, artifactTable).map { it.name }).toTypedArray()
    }
}
