package com.promenar.infinity.voice.sync

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * 构建 macOS Desktop 端单域录音实时同步 Room 数据库（使用跨平台 `BundledSQLiteDriver` 与 WAL 模式）。
 */
public fun createDesktopVoiceSyncDatabase(
    dbFile: File,
    queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
): VoiceSyncDatabase {
    val canonical = dbFile.canonicalFile
    canonical.parentFile?.mkdirs()
    return Room.databaseBuilder<VoiceSyncDatabase>(name = canonical.path)
        .setDriver(BundledSQLiteDriver())
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .setQueryCoroutineContext(queryDispatcher)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onOpen(connection: SQLiteConnection) {
                connection.execSQL("PRAGMA foreign_keys = ON")
                connection.execSQL("PRAGMA busy_timeout = 5000")
            }
        })
        .build()
}

/**
 * 构建 macOS Desktop / JVM 测试专用的内存态 [VoiceSyncDatabase]。
 */
public fun createInMemoryDesktopVoiceSyncDatabase(
    queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
): VoiceSyncDatabase = Room.inMemoryDatabaseBuilder<VoiceSyncDatabase>()
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(queryDispatcher)
    .addCallback(object : RoomDatabase.Callback() {
        override fun onOpen(connection: SQLiteConnection) {
            connection.execSQL("PRAGMA foreign_keys = ON")
        }
    })
    .build()
