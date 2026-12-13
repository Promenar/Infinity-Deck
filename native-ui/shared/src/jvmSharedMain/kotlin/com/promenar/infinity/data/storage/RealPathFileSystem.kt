package com.promenar.infinity.data.storage

import com.promenar.infinity.domain.storage.ExternalFolderBackend
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path

/** 常规操作保持目录绑定；FUSE 的 EXDEV 路径重试必须另行核验路径与句柄身份。 */
internal interface RealPathFileSystem {
    val supportsPathRename: Boolean get() = false
    fun openFileSystemRoot(): BoundRealPathDirectory
    fun statAbsolute(path: Path): RealPathFileState? = throw UnsupportedOperationException()
    fun moveAbsolute(source: Path, target: Path): Unit = throw UnsupportedOperationException()
}
internal interface BoundRealPathDirectory : Closeable {
    val readTimestampsMayDrift: Boolean get() = false
    fun state(): RealPathFileState
    fun availableBytes(): Long
    fun stat(name: String): RealPathFileState?
    fun names(): List<String>
    fun openDirectory(name: String): BoundRealPathDirectory
    fun openRead(name: String): BoundRealPathRead
    fun createFile(name: String): BoundRealPathWrite
    fun createDirectory(name: String)
    fun atomicReplace(source: String, target: String)
    fun moveNew(source: String, targetDirectory: BoundRealPathDirectory, target: String)
    fun moveReplacing(source: String, targetDirectory: BoundRealPathDirectory, target: String)
    fun linkNew(source: String, target: String): Boolean
    fun deleteFile(name: String)
    fun deleteDirectory(name: String)
}
internal interface BoundRealPathRead : Closeable { val input: InputStream; fun state(): RealPathFileState }
internal interface BoundRealPathWrite : Closeable { val output: OutputStream; fun state(): RealPathFileState; fun sync() }
internal data class RealPathFileState(val isDirectory: Boolean, val isRegularFile: Boolean, val isSymbolicLink: Boolean,
    val size: Long, val lastModified: Long, val objectId: String, val revision: String, val contentVersion: String = "$lastModified:$size",
    val modifiedTime: String = lastModified.toString(), val changedTime: String = revision, val linkCount: Long = 1)

internal expect fun defaultRealPathFileSystem(): RealPathFileSystem

internal expect fun platformExternalFolderBackend(
    root: File,
    fileSystem: RealPathFileSystem = defaultRealPathFileSystem(),
    available: () -> Boolean = { true },
    migrateTemporariesOnAccess: Boolean = true,
): ExternalFolderBackend

internal expect fun isPlatformRealPathAlreadyExists(failure: Throwable): Boolean
internal expect fun isPlatformRealPathMissing(failure: Throwable): Boolean
