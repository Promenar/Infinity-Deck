package com.promenar.infinity.data.files

import androidx.sqlite.SQLiteStatement
import com.promenar.infinity.data.local.db.InfinityDatabase

internal interface ResourceRegistrySql {
    suspend fun execSql(sqlText: String, vararg args: Any?)
    suspend fun <T> queryList(sqlText: String, row: (SQLiteStatement) -> T): List<T>
}

internal expect fun platformResourceRegistrySql(database: InfinityDatabase): ResourceRegistrySql
