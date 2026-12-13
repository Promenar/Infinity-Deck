package com.promenar.infinity.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection

internal actual fun sqlMigration(
    startVersion: Int,
    endVersion: Int,
    migrateConnection: (SQLiteConnection) -> Unit,
): Migration = object : Migration(startVersion, endVersion) {
    override fun migrate(connection: SQLiteConnection) {
        migrateConnection(connection)
    }
}
