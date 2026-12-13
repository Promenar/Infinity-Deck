package com.promenar.infinity.data.files

import androidx.sqlite.SQLiteStatement
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.SupportSQLiteConnection
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.execSql
import com.promenar.infinity.data.local.db.queryList
import java.io.File

internal fun SupportSQLiteDatabase.backfillResources(projectsRoot: File? = null) {
    ResourceRegistryBackfill.run(SupportSQLiteConnection(this), projectsRoot)
}

internal actual fun platformResourceRegistrySql(database: InfinityDatabase): ResourceRegistrySql =
    object : ResourceRegistrySql {
        private val connection get() = SupportSQLiteConnection(database.openHelper.writableDatabase)

        override suspend fun execSql(sqlText: String, vararg args: Any?) = connection.execSql(sqlText, *args)
        override suspend fun <T> queryList(sqlText: String, row: (SQLiteStatement) -> T) =
            connection.queryList(sqlText, mapper = row)
    }
