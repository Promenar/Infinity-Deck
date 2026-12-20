package com.promenar.infinity.voice.sync

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.promenar.infinity.voice.brand.VoiceStorageConventions
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * 构建 Android 端单域录音实时同步 Room 数据库（持久化于应用 `noBackupFilesDir/databases/`）。
 */
public fun createAndroidVoiceSyncDatabase(
    context: Context,
    dbFile: File = File(
        File(context.applicationContext.noBackupFilesDir, "databases").apply { mkdirs() },
        VoiceStorageConventions.SYNC_DATABASE_FILE_NAME,
    ),
    queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
): VoiceSyncDatabase {
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder(
        context.applicationContext,
        VoiceSyncDatabase::class.java,
        dbFile.absolutePath,
    )
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .setQueryCoroutineContext(queryDispatcher)
        .build()
}

/**
 * 构建 Android 宿主测试专用的内存态 [VoiceSyncDatabase]。
 */
public fun createInMemoryAndroidVoiceSyncDatabase(
    context: Context,
    allowMainThreadQueries: Boolean = true,
    queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
): VoiceSyncDatabase {
    val builder = Room.inMemoryDatabaseBuilder(
        context.applicationContext,
        VoiceSyncDatabase::class.java,
    ).setQueryCoroutineContext(queryDispatcher)
    if (allowMainThreadQueries) {
        builder.allowMainThreadQueries()
    }
    return builder.build()
}
