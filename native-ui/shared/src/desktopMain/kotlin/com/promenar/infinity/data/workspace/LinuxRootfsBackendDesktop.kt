package com.promenar.infinity.data.workspace

import com.promenar.infinity.domain.linux.LinuxFileSystem
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderException

internal actual fun platformLinuxSessionRootfsBackend(files: LinuxFileSystem): ExternalFolderBackend =
    throw ExternalFolderException("UNSUPPORTED", "桌面未提供 Android Linux 根目录")
