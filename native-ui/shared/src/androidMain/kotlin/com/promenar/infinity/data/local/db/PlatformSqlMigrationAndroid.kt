package com.promenar.infinity.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.SupportSQLiteConnection

internal actual fun sqlMigration(
    startVersion: Int,
    endVersion: Int,
    migrateConnection: (SQLiteConnection) -> Unit,
): Migration = object : Migration(startVersion, endVersion) {
    override fun migrate(db: SupportSQLiteDatabase) {
        migrateConnection(SupportSQLiteConnection(db))
    }

    override fun migrate(connection: SQLiteConnection) {
        migrateConnection(connection)
    }
}
