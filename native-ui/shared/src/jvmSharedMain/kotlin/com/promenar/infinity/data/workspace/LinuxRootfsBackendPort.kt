package com.promenar.infinity.data.workspace

import com.promenar.infinity.domain.linux.LinuxFileSystem
import com.promenar.infinity.domain.storage.ExternalFolderBackend

internal expect fun platformLinuxSessionRootfsBackend(files: LinuxFileSystem): ExternalFolderBackend
