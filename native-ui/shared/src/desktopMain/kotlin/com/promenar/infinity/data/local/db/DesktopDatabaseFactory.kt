package com.promenar.infinity.data.local.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

class DesktopDatabaseHandle internal constructor(
    val database: InfinityDatabase,
    val dbFile: File?,
    private val releaseLock: () -> Unit,
) : AutoCloseable {
    private var closed = false

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        AutoCloseable { releaseLock() }.use { database.close() }
    }
}

object DesktopDatabaseFactory {
    private val activePaths = mutableSetOf<Path>()

    fun open(
        dbFile: File,
        queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): DesktopDatabaseHandle {
        val normalized = dbFile.toPath().toAbsolutePath().normalize()
        val parent = requireNotNull(normalized.parent) { "数据库文件必须位于目录内：$normalized" }
        Files.createDirectories(parent)
        val canonicalDbFile = normalized.toFile().canonicalFile
        val path = canonicalDbFile.toPath()
        synchronized(activePaths) {
            check(activePaths.add(path)) { "数据库文件已被其他实例占用：$path" }
        }

        try {
            val lockPath = path.resolveSibling("${path.fileName}.lock")
            // 保留锁文件，使等待中的其它进程始终面对同一个文件锁。
            val channel = FileChannel.open(lockPath, CREATE, WRITE)
            try {
                val lock = try {
                    channel.tryLock()
                } catch (failure: OverlappingFileLockException) {
                    throw IllegalStateException("数据库文件已被其他实例占用：$path", failure)
                } ?: throw IllegalStateException("数据库文件已被其他实例占用：$path")

                val database = Room.databaseBuilder<InfinityDatabase>(name = canonicalDbFile.path)
                    .setDriver(BundledSQLiteDriver())
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .setQueryCoroutineContext(queryDispatcher)
                    .addMigrations(*INFINITY_DATABASE_MIGRATIONS)
                    .addCallback(fileDatabaseCallback)
                    .build()
                return DesktopDatabaseHandle(database, canonicalDbFile) {
                    try {
                        channel.use { lock.release() }
                    } finally {
                        releasePath(path)
                    }
                }
            } catch (failure: Throwable) {
                runCatching { channel.close() }.exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        } catch (failure: Throwable) {
            releasePath(path)
            throw failure
        }
    }

    fun openInMemory(
        queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): DesktopDatabaseHandle {
        val database = Room.inMemoryDatabaseBuilder<InfinityDatabase>()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(queryDispatcher)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(connection: SQLiteConnection) {
                    connection.execSQL("PRAGMA foreign_keys = ON")
                }
            })
            .build()
        return DesktopDatabaseHandle(database, null) {}
    }

    private fun releasePath(path: Path) {
        synchronized(activePaths) { activePaths.remove(path) }
    }

    private val fileDatabaseCallback = object : RoomDatabase.Callback() {
        override fun onOpen(connection: SQLiteConnection) {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("PRAGMA busy_timeout = 5000")
            runCatching { normalizeLegacyMounts(connection) }
                .onFailure { InfinityLogger.logError("SessionMountNormalization", it) }
        }
    }

    private fun normalizeLegacyMounts(connection: SQLiteConnection) {
        normalizeSessionMounts(connection) { normalize ->
            connection.execSql("SAVEPOINT normalize_session_mounts")
            try {
                normalize()
                connection.execSql("RELEASE SAVEPOINT normalize_session_mounts")
            } catch (failure: Throwable) {
                runCatching {
                    connection.execSql("ROLLBACK TO SAVEPOINT normalize_session_mounts")
                    connection.execSql("RELEASE SAVEPOINT normalize_session_mounts")
                }.exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        }
    }
}
