package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.backup.BackupResultSummary
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.PendingRestoreMetadata
import com.promenar.infinity.data.backup.ValidatedBackup
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.SyncOffer
import java.nio.file.Path

internal interface SyncPackageStore {
    suspend fun estimate(): Map<BackupLayer, BackupLayerStats>
    suspend fun export(file: Path, layers: Set<BackupLayer>, password: CharArray): BackupResultSummary
    suspend fun stage(operationId: String, file: Path, password: CharArray, offer: SyncOffer)
    suspend fun authorize(operationId: String)
    suspend fun discard(operationId: String)
}

internal interface SyncBackupRepository {
    suspend fun estimate(): Map<BackupLayer, BackupLayerStats>
    suspend fun exportToFile(target: Path, options: BackupExportOptions): BackupResultSummary
    suspend fun stageSyncPackageFile(
        operationId: String,
        packageFile: Path,
        password: CharArray?,
        verify: (ValidatedBackup) -> Unit,
    ): PendingRestoreMetadata
    suspend fun authorizePendingRestore(operationId: String)
    suspend fun discardPendingRestore(operationId: String)
}

internal class RepositorySyncPackageStore(private val repository: SyncBackupRepository) : SyncPackageStore {
    override suspend fun estimate() = repository.estimate()

    override suspend fun export(file: Path, layers: Set<BackupLayer>, password: CharArray) =
        repository.exportToFile(file, BackupExportOptions(
            includeSecrets = BackupLayer.SECRETS in layers,
            encryptPackage = true,
            password = password,
            passwordConfirmation = password,
            layers = layers,
        ))

    override suspend fun stage(operationId: String, file: Path, password: CharArray, offer: SyncOffer) {
        val pending = repository.stageSyncPackageFile(operationId, file, password) { validated ->
            val manifest = validated.manifest
            if (validated.manifestDigest != offer.manifestDigest || manifest.layers != offer.scope.statistics ||
                (SecretCatalog.builtInProxyBackupSnapshot in validated.secrets) != offer.scope.includesBuiltInProxy ||
                manifest.containsSecrets && manifest.includesBuiltInProxy == null
            ) throw SyncException(SyncError.INTEGRITY)
        }
        try {
            if (BackupStreams.hex(pending.packageSha256) != offer.packageDigest) throw SyncException(SyncError.INTEGRITY)
        } finally { pending.packageSha256.fill(0) }
    }

    override suspend fun authorize(operationId: String) {
        repository.authorizePendingRestore(operationId)
    }

    override suspend fun discard(operationId: String) = repository.discardPendingRestore(operationId)
}

internal fun syncPassword(key: ByteArray): CharArray = CharArray(key.size * 2) { index ->
    val value = key[index / 2].toInt() and 255
    "0123456789abcdef"[if (index % 2 == 0) value ushr 4 else value and 15]
}
