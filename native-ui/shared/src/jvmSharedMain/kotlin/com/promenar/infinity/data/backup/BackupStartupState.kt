package com.promenar.infinity.data.backup

sealed interface BackupStartupState {
    data object Recovering : BackupStartupState
    data object Ready : BackupStartupState
    data object Blocked : BackupStartupState
    data class DualDatabaseRecoveryRequired(val summary: String, val offerToken: String) : BackupStartupState
    data class DualDatabaseRecoveryBlocked(val detail: String) : BackupStartupState
}
