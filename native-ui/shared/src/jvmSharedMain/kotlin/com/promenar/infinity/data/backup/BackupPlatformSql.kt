package com.promenar.infinity.data.backup

import com.promenar.infinity.data.local.db.InfinityDatabase

internal enum class BackupSqlType { NULL, INTEGER, FLOAT, STRING, BLOB }

internal expect suspend fun InfinityDatabase.insertBackupRow(
    table: String,
    values: Map<String, Any?>,
    ignoreConflicts: Boolean,
): Boolean

internal expect fun platformProxyBackupValidator(): ((ByteArray) -> Unit)?
