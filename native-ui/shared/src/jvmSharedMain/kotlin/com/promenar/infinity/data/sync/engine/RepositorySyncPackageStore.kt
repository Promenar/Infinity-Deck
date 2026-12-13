package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.ValidatedBackup
import com.promenar.infinity.data.repository.BackupRepository
import java.nio.file.Path

internal fun RepositorySyncPackageStore(repository: Lazy<BackupRepository>): RepositorySyncPackageStore =
    RepositorySyncPackageStore(RepositorySyncBackupAdapter(repository))

private class RepositorySyncBackupAdapter(private val repository: Lazy<BackupRepository>) : SyncBackupRepository {
    override suspend fun estimate() = repository.value.estimate()

    override suspend fun exportToFile(target: Path, options: BackupExportOptions) =
        repository.value.exportToFile(target, options)

    override suspend fun stageSyncPackageFile(
        operationId: String,
        packageFile: Path,
        password: CharArray?,
        verify: (ValidatedBackup) -> Unit,
    ) = repository.value.stageSyncPackageFile(operationId, packageFile, password, verify)

    override suspend fun authorizePendingRestore(operationId: String) {
        repository.value.authorizePendingRestore(operationId)
    }

    override suspend fun discardPendingRestore(operationId: String) {
        repository.value.discardPendingRestore(operationId)
    }
}
