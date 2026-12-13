package com.promenar.infinity.data.workspace

import com.promenar.infinity.domain.storage.ExternalFolderBackend
import java.io.File

enum class LinuxHomeAvailability { UNSUPPORTED, NOT_READY, READY }

interface LinuxWorkspaceDirectories {
    fun availability(): LinuxHomeAvailability
    fun root(location: String? = null): File
    fun location(directory: String = "/root"): String
    fun directory(directory: String): File
    fun children(directory: String): List<WorkspaceFolder>
    fun createDirectory(parent: String, name: String): CreateFolderResult
    fun backend(location: String, expected: File): ExternalFolderBackend
}
