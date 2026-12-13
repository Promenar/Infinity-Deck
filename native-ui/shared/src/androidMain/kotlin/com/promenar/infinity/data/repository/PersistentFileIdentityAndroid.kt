package com.promenar.infinity.data.repository

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal actual fun readPlatformPersistentIdentity(path: Path, before: BasicFileAttributes): String? {
    if (System.getProperty("java.vm.name") != "Dalvik") return null
    val fd = android.system.Os.open(path.toString(), android.system.OsConstants.O_RDONLY or
        android.system.OsConstants.O_NOFOLLOW or android.system.OsConstants.O_NONBLOCK or android.system.OsConstants.O_CLOEXEC, 0)
    return try {
        android.os.ParcelFileDescriptor.dup(fd).use { descriptor ->
            val opened = Files.readAttributes(java.nio.file.Paths.get("/proc/self/fd/${descriptor.fd}"), BasicFileAttributes::class.java)
            if (opened.fileKey() != before.fileKey()) throw SecurityException("持久身份节点在打开期间被替换")
            readPlatformPersistentIdentityFromFd(descriptor.fd, opened.fileKey())
        }
    } finally { android.system.Os.close(fd) }
}

/** 只接收调用者持有的 FD；nonce 位于独立属性，不覆盖创建归属令牌。 */
internal actual fun readPlatformPersistentIdentityFromFd(fd: Int, fileKey: Any?): String {
    val nonce = PersistentFileIdentity.claimPersistentNonce(
        read = { AndroidWorkspaceFileIdentity.readPersistent(fd) },
        create = { AndroidWorkspaceFileIdentity.createPersistent(fd, it) },
        sync = { android.os.ParcelFileDescriptor.fromFd(fd).use { android.system.Os.fsync(it.fileDescriptor) } },
    )
    return PersistentFileIdentity.encode(nonce, fileKey)
}
