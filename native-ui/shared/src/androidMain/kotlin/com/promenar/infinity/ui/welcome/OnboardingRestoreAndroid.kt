package com.promenar.infinity.ui.welcome

import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.PendingRestoreMetadata
import com.promenar.infinity.data.remote.webdav.RemoteBackup
import com.promenar.infinity.data.remote.webdav.WebDavConfig
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.ui.settings.BackupErrorCode
import com.promenar.infinity.ui.settings.BackupOperation
import com.promenar.infinity.ui.settings.BackupOperations
import com.promenar.infinity.ui.settings.BackupSuccessCode
import java.io.InputStream

/**
 * 引导页使用的 Android 恢复操作：完全委托设置页的恢复管线，只在暂存成功后记下向导恢复标记，
 * 丢弃暂存后撤销标记。标记写入失败时抛出，管线会丢弃本次暂存并显示恢复失败。
 */
internal class OnboardingRestoreOperations(
    private val delegate: BackupOperations,
    private val store: OnboardingStateStore,
) : BackupOperations by delegate {
    override suspend fun stageLocalRestore(operationId: String, input: InputStream, password: CharArray?): PendingRestoreMetadata =
        delegate.stageLocalRestore(operationId, input, password).also { recordStaged(it) }

    override suspend fun stageRemoteRestore(
        operationId: String,
        config: WebDavConfig,
        selected: RemoteBackup,
        password: CharArray?,
    ): PendingRestoreMetadata = delegate.stageRemoteRestore(operationId, config, selected, password).also { recordStaged(it) }

    override suspend fun discardPendingRestore(operationId: String) {
        delegate.discardPendingRestore(operationId)
        store.clearRestoreStaged()
    }

    private fun recordStaged(staged: PendingRestoreMetadata) {
        check(store.recordRestoreStaged(staged.txId)) { "向导恢复标记写入失败" }
    }
}

internal fun RemoteBackup.toOnboardingRemoteItem(): OnboardingRemoteBackupItem = OnboardingRemoteBackupItem(
    fileName = fileName,
    sizeBytes = sizeBytes,
    lastModifiedEpochMillis = lastModifiedEpochMillis,
    id = fileName,
)

internal fun BackupOperation.toOnboardingRestoreStatus(): OnboardingRestoreStatus = when (this) {
    BackupOperation.Idle,
    BackupOperation.Testing,
    BackupOperation.Exporting,
    BackupOperation.Uploading,
    -> OnboardingRestoreStatus.Idle
    BackupOperation.Initializing -> OnboardingRestoreStatus.Initializing
    BackupOperation.SavingConfig -> OnboardingRestoreStatus.SavingConfig
    BackupOperation.ListingRemote -> OnboardingRestoreStatus.ListingRemote
    BackupOperation.StagingRestore -> OnboardingRestoreStatus.Restoring(cancellable = true)
    BackupOperation.CancellingRestore -> OnboardingRestoreStatus.CancellingRestore
    BackupOperation.Restarting -> OnboardingRestoreStatus.Restarting
    is BackupOperation.Success -> when (code) {
        BackupSuccessCode.REMOTE_LISTED -> OnboardingRestoreStatus.RemoteListed(itemCount)
        BackupSuccessCode.CONFIG_SAVED -> OnboardingRestoreStatus.ConfigSaved
        else -> OnboardingRestoreStatus.Idle
    }
    is BackupOperation.Blocked -> OnboardingRestoreStatus.Blocked(code.toOnboardingErrorKind())
    is BackupOperation.Error -> OnboardingRestoreStatus.Error(
        reason?.toOnboardingErrorKind() ?: code.toOnboardingErrorKind(),
    )
}

private fun BackupFailureReason.toOnboardingErrorKind(): OnboardingRestoreErrorKind = when (this) {
    BackupFailureReason.CAPACITY_EXCEEDED -> OnboardingRestoreErrorKind.CAPACITY_EXCEEDED
    BackupFailureReason.WORKSPACE_FILE_MISMATCH -> OnboardingRestoreErrorKind.WORKSPACE_FILE_MISMATCH
    BackupFailureReason.SKILL_CONTENT_UNSUPPORTED -> OnboardingRestoreErrorKind.SKILL_CONTENT_UNSUPPORTED
}

private fun BackupErrorCode.toOnboardingErrorKind(): OnboardingRestoreErrorKind = when (this) {
    BackupErrorCode.PASSWORD_REQUIRED -> OnboardingRestoreErrorKind.PASSWORD_REQUIRED
    BackupErrorCode.PASSWORD_MISMATCH -> OnboardingRestoreErrorKind.PASSWORD_MISMATCH
    BackupErrorCode.CONFIGURATION_MISSING -> OnboardingRestoreErrorKind.CONFIGURATION_MISSING
    BackupErrorCode.CONNECTION_FAILED -> OnboardingRestoreErrorKind.CONNECTION_FAILED
    BackupErrorCode.REMOTE_LIST_FAILED -> OnboardingRestoreErrorKind.REMOTE_LIST_FAILED
    BackupErrorCode.STALE_SELECTION -> OnboardingRestoreErrorKind.STALE_SELECTION
    BackupErrorCode.EXPORT_FAILED,
    BackupErrorCode.UPLOAD_FAILED,
    BackupErrorCode.DOCUMENT_CREATE_FAILED,
    BackupErrorCode.RESTORE_FAILED,
    -> OnboardingRestoreErrorKind.RESTORE_FAILED
    BackupErrorCode.RESTART_FAILED -> OnboardingRestoreErrorKind.RESTART_FAILED
    BackupErrorCode.RESTORE_CLEANUP_FAILED -> OnboardingRestoreErrorKind.RESTORE_CLEANUP_FAILED
    BackupErrorCode.DOCUMENT_OPEN_FAILED -> OnboardingRestoreErrorKind.DOCUMENT_OPEN_FAILED
}
