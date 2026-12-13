package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderException
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal object DesktopWorkspaceAccess : SharedWorkspaceAccess, SharedStorageVolumes {
    override val supported = true
    override fun hasPermission() = true
    override fun roots(): List<File> = File.listRoots()?.toList().orEmpty()

    override fun normalize(path: String): String = root(path).path

    override fun root(location: String): File {
        val raw = Path.of(location)
        if (!raw.isAbsolute || raw.normalize() != raw) invalid()
        var current = requireNotNull(raw.root)
        for (part in raw) {
            current = current.resolve(part)
            val attributes = Files.readAttributes(current, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (!attributes.isDirectory || attributes.isSymbolicLink) invalid()
        }
        return raw.toFile()
    }

    override fun backend(root: File): ExternalFolderBackend = DesktopExternalFolderBackend(root)

    private fun invalid(): Nothing = throw ExternalFolderException("INVALID_PATH", "工作区路径经过链接或不是目录")
}
