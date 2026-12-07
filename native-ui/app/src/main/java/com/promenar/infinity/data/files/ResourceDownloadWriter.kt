package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.copyExternalStream
import com.promenar.infinity.data.storage.streamHash
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.storage.RemoteResourceTarget
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class ResourceDownloadWriter(
    private val resolve: suspend (String) -> FileBackendHandle,
    private val guard: FileMutationGuard,
    private val indexExisting: suspend (FileBackendHandle, String) -> Unit = { _, _ -> },
) {
    suspend fun target(parent: FileRef, name: String): RemoteResourceTarget = withContext(Dispatchers.IO) {
        val handle = resolve(parent.locationId)
        val path = joinFilePath(parent.path, name)
        guard.run(listOf(handle)) {
            handle.requireMutablePath(path)
            RemoteResourceTarget(parent.locationId, path, parentIdentity(handle, parentFilePath(path)))
        }
    }

    suspend fun publish(target: RemoteResourceTarget, verifiedFile: File, size: Long, digest: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val handle = resolve(target.locationId)
                val path = normalizeFilePath(target.path)
                guard.run(listOf(handle)) {
                    handle.requireMutablePath(path)
                    val parent = parentFilePath(path)
                    if (parentIdentity(handle, parent) != target.parentIdentity) {
                        throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                    }
                    val existing = handle.backend.stat(path)
                    if (existing != null) {
                        if (existing.isDirectory || existing.size != size || handle.backend.streamHash(path) != digest) {
                            throw SshFailure("TARGET_CONFLICT")
                        }
                        if (parentIdentity(handle, parent) != target.parentIdentity) {
                            throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                        }
                        indexExisting(handle, path)
                        return@run true
                    }
                    val parentPath = handle.physicalRoot?.toPath()?.resolve(parent.removePrefix("/"))
                    val fileKey = parentPath?.let(::directoryKey)
                    suspend fun verifyParent() {
                        if (parentPath != null) {
                            if (directoryKey(parentPath) != fileKey) throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                        } else if (parentIdentity(handle, parent) != target.parentIdentity) {
                            throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                        }
                    }
                    if (parentIdentity(handle, parent) != target.parentIdentity) throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                    verifiedFile.inputStream().use { input ->
                        handle.backend.writeStream(path, size, createOnly = true) { output ->
                            verifyParent()
                            if (copyExternalStream(input, output) != digest) throw SshFailure("CHECKSUM_MISMATCH")
                            verifyParent()
                        }
                    }
                    if (!withContext(NonCancellable) { handle.confirmCreated() }) throw SshFailure("INDEX_QUEUE_PENDING")
                    false
                }
            } catch (failure: FileOpException) {
                throw SshFailure(when (failure.code) {
                    FileOpCode.READ_ONLY -> "READ_ONLY"
                    FileOpCode.CONFLICT, FileOpCode.NAME_EXISTS -> "TARGET_CONFLICT"
                    FileOpCode.NOT_FOUND, FileOpCode.PERMISSION_LOST -> "LOCAL_AUTHORIZATION_CHANGED"
                    else -> "IO_FAILED"
                })
            }
        }

    private suspend fun parentIdentity(handle: FileBackendHandle, parent: String): String {
        val entry = requireEntry(handle.backend, parent)
        if (!entry.isDirectory) throw FileOpException(FileOpCode.NOT_FOUND, "下载目标目录不存在")
        val identity = entry.identity ?: throw FileOpException(FileOpCode.UNSUPPORTED, "无法绑定下载目标目录身份")
        val mount = handle.mount
        val physicalKey = handle.physicalRoot?.toPath()?.resolve(parent.removePrefix("/"))?.let(::directoryKey).orEmpty()
        return com.promenar.infinity.infra.util.Sha256Utils.hash(
            listOf(handle.locationId, mount?.sourceType.orEmpty(), mount?.sourceId.orEmpty(), identity, physicalKey).joinToString("\u0000"),
        )
    }

    private fun directoryKey(path: java.nio.file.Path): String {
        val attrs = java.nio.file.Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java,
            java.nio.file.LinkOption.NOFOLLOW_LINKS)
        if (!attrs.isDirectory) throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
        return attrs.fileKey()?.toString() ?: throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
    }

}
