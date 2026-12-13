package com.promenar.infinity.data.repository

import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal actual fun readPlatformPersistentIdentity(path: Path, before: BasicFileAttributes): String? = null

internal actual fun readPlatformPersistentIdentityFromFd(fd: Int, fileKey: Any?): String =
    throw UnsupportedOperationException("此平台不支持通过文件描述符读取持久身份")
