package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.platform.KeyValueStoreFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val fixedCredentialIds = setOf(
    SecretCatalog.builtInProxyBackupSnapshot, SecretCatalog.tavilyApiKey, SecretCatalog.keenableApiKey,
    SecretCatalog.embeddingApiKey, SecretCatalog.webDavPassword, SecretCatalog.webDavAuthRecord,
    SecretId("git_credential_index_v1"),
)
private val hashedCredential = Regex(
    "(?:provider_api_key|vertex_service_account|ssh_credential_v1|git_credential_token_v1|mcp_bearer_v1):[0-9a-f]{64}",
)
private val keychainCredential = Regex("keychain_v1:[A-Za-z0-9_-]{1,128}(?::passphrase)?")

fun isSyncEligibleSecretId(id: SecretId): Boolean =
    id in fixedCredentialIds || hashedCredential.matches(id.value) || keychainCredential.matches(id.value)

class CredentialDomainApplier : DomainApplier {
    override val domain = SyncDomain.CREDENTIALS

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain, SyncLane.SECRET)
        require(mutation.recordKey == "value" && isSyncEligibleSecretId(SecretId(mutation.entityId))) {
            "凭据标识或记录键不允许同步"
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        return MergeResult.MERGED
    }
}

class CredentialProjector(
    private val database: InfinityDatabase,
    private val secrets: SecretStore,
    private val aead: SecretPayloadAead,
    private val preferences: KeyValueStoreFactory? = null,
    private val onBeforeMarkProjected: (Mutation) -> Unit = {},
) {
    suspend fun projectPending() = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock { projectInScope() }
    }

    internal var liveReload: SettingsRemoteSyncBridge? = null

    internal suspend fun projectInScope() {
        val dao = database.realtimeSyncDao()
        val lane = SyncLane.SECRET
        val domain = SyncDomain.CREDENTIALS
        val deletions = ProjectionDeletions(database, preferences)
        while (true) {
            val pending = dao.pendingProjection(lane.code, domain.code)
            val tombstones = deletions.pending(lane, domain)
            if (pending.isEmpty() && tombstones.isEmpty()) return

            val write = {
                for (record in pending) {
                    val mutation = record.mutation(domain, lane)
                    CredentialDomainApplier().validate(mutation)
                    val plaintext = aead.decrypt(mutation, record.payload)
                    try {
                        secrets.put(SecretId(mutation.entityId), plaintext)
                    } finally {
                        plaintext.fill(0)
                    }
                }
                for (row in tombstones) {
                    val id = SecretId(row.entityId)
                    if (row.recordKey == "value" && isSyncEligibleSecretId(id) && secrets.contains(id)) secrets.remove(id)
                }
            }
            val bridge = liveReload
            if (bridge == null) write() else bridge.applyCredentials(write)

            for (record in pending) {
                onBeforeMarkProjected(record.mutation(domain, lane).copy(payload = null))
            }
            database.markProjected(pending)
            for (tombstone in tombstones) deletions.mark(tombstone)
        }
    }
}
