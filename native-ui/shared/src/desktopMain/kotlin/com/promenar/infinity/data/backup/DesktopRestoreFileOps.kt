package com.promenar.infinity.data.backup

import com.promenar.infinity.data.repository.PersistentFileIdentity
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/**
 * macOS OpenJDK（BsdFileSystemProvider）不提供 SecureDirectoryStream；
 * 桌面端按逐段 NOFOLLOW_LINKS、fileKey 身份复核、CREATE_NEW + fsync 与原子移动保持同等恢复树边界。
 */
internal object DesktopRestoreFileOps : RestoreFileOperations {
    override fun createTransactionRoot(parent: Path, name: String) {
        val dir = requireDirectoryNoFollow(parent)
        requireSafeSegment(name)
        Files.createDirectory(dir.resolve(name))
        FileRestoreJournal.syncDirectory(dir)
    }

    override fun createDirectory(root: Path, relative: List<String>) {
        require(relative.isNotEmpty())
        val parent = walkDirectoriesNoFollow(root, relative.dropLast(1))
        val name = requireSafeSegment(relative.last())
        Files.createDirectory(parent.resolve(name))
        FileRestoreJournal.syncDirectory(parent)
    }

    override fun writeNew(root: Path, relative: List<String>, bytes: ByteArray) =
        writeStream(root, relative, BackupBlob.Bytes(bytes))

    override fun writeStream(root: Path, relative: List<String>, blob: BackupBlob) {
        require(relative.isNotEmpty()) { "恢复文件相对路径不能为空" }
        val parent = walkDirectoriesNoFollow(root, relative.dropLast(1))
        val target = parent.resolve(requireSafeSegment(relative.last()))
        val options = setOf<OpenOption>(
            StandardOpenOption.CREATE_NEW,
            StandardOpenOption.WRITE,
            LinkOption.NOFOLLOW_LINKS,
        )
        FileChannel.open(target, options).use { channel ->
            blob.open().use { input ->
                BackupStreams.copy(input, Channels.newOutputStream(channel), blob.size)
            }
            channel.force(true)
        }
    }

    override fun initializeWorkspaceRootIdentity(root: Path, relative: List<String>, nonce: String): String {
        require(relative.isNotEmpty() && nonce.isNotBlank())
        val targetDir = walkDirectoriesNoFollow(root, relative)
        val key = Files.readAttributes(targetDir, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS).fileKey()
            ?: throw BackupValidationException("恢复 workspace root 缺少 fileKey")
        val marker = PersistentFileIdentity.marker(nonce, key).toByteArray(Charsets.UTF_8)
        val markerPath = targetDir.resolve(".infinity_root_identity")
        FileChannel.open(
            markerPath,
            setOf<OpenOption>(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS),
        ).use { channel ->
            var offset = 0
            while (offset < marker.size) {
                offset += channel.write(ByteBuffer.wrap(marker, offset, marker.size - offset))
            }
            channel.force(true)
        }
        return PersistentFileIdentity.encode(nonce, key)
    }

    override fun moveTree(parent: Path, sourceName: String, targetName: String) {
        moveTreeBetween(parent, sourceName, parent, targetName)
    }

    override fun moveTreeBetween(sourceParent: Path, sourceName: String, targetParent: Path, targetName: String) {
        val srcParent = requireDirectoryNoFollow(sourceParent)
        val dstParent = requireDirectoryNoFollow(targetParent)
        val src = srcParent.resolve(requireSafeSegment(sourceName))
        val dst = dstParent.resolve(requireSafeSegment(targetName))
        if (Files.isSymbolicLink(src) || !Files.exists(src, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("待移动恢复源节点无效")
        }
        if (Files.exists(dst, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("恢复目标路径已存在")
        }
        Files.move(src, dst, StandardCopyOption.ATOMIC_MOVE)
        FileRestoreJournal.syncDirectory(dstParent)
    }

    override fun inventory(parent: Path, childName: String): Set<RestoreTreeEntry> {
        val child = requireDirectoryNoFollow(requireDirectoryNoFollow(parent).resolve(requireSafeSegment(childName)))
        return buildSet { collectInventory(child, "", this) }
    }

    override fun verifyAndSync(root: Path, expected: Set<RestoreTreeEntry>) {
        val parent = root.parent ?: throw BackupValidationException("恢复 root 缺少父目录")
        val name = root.fileName.toString()
        if (inventory(parent, name) != expected) {
            throw BackupValidationException("恢复 staging inventory 与预期不一致")
        }
        Files.walk(root).use { stream ->
            stream.filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) }
                .sorted(Comparator.reverseOrder())
                .forEach(FileRestoreJournal::syncDirectory)
        }
        if (inventory(parent, name) != expected) {
            throw BackupValidationException("恢复 staging 在 fsync 期间发生变化")
        }
    }

    override fun deleteTree(
        parent: Path,
        childName: String,
        expectedFileKey: String,
        marker: Pair<String, String>?,
        expectedInventory: Set<RestoreTreeEntry>?,
    ) {
        val parentDir = requireDirectoryNoFollow(parent)
        val childRoot = requireDirectoryNoFollow(parentDir.resolve(requireSafeSegment(childName)))
        val attributes = Files.readAttributes(childRoot, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        val expectedOperationKey = attributes.fileKey()
            ?: throw BackupValidationException("待删除恢复目录缺少 fileKey")
        if (PersistentFileIdentity.read(childRoot) != expectedFileKey ||
            PersistentFileIdentity.encode(PersistentFileIdentity.nonce(expectedFileKey), expectedOperationKey) != expectedFileKey
        ) {
            throw BackupValidationException("待删除恢复目录持久身份已变化")
        }
        expectedInventory?.let { expected ->
            val actual = buildSet { collectInventory(childRoot, "", this) }
            if (actual != expected) throw BackupValidationException("待删除目录 inventory 已变化")
        }
        marker?.let { (name, expected) ->
            val markerPath = childRoot.resolve(requireSafeSegment(name))
            val bytes = FileRestoreJournal.readBoundedNoFollow(markerPath, 128, "恢复 owner marker")
            try {
                if (bytes.toString(Charsets.UTF_8) != expected) {
                    throw BackupValidationException("待删除恢复目录 owner marker 无效")
                }
            } finally {
                bytes.fill(0)
            }
        }
        deleteChildren(childRoot, marker?.first)
        marker?.let { Files.delete(childRoot.resolve(requireSafeSegment(it.first))) }
        val finalKey = Files.readAttributes(childRoot, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS).fileKey()
        if (finalKey != expectedOperationKey) {
            throw BackupValidationException("待删除恢复目录 fileKey 在清理期间发生变化")
        }
        Files.delete(childRoot)
    }

    private fun walkDirectoriesNoFollow(root: Path, segments: List<String>): Path {
        var current = requireDirectoryNoFollow(root)
        segments.forEach { segment ->
            current = requireDirectoryNoFollow(current.resolve(requireSafeSegment(segment)))
        }
        return current
    }

    private fun requireDirectoryNoFollow(path: Path): Path {
        if (Files.isSymbolicLink(path) || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("受信目录身份无效")
        }
        return path
    }

    private fun requireSafeSegment(segment: String): String {
        if (segment.isBlank() || segment == "." || segment == ".." || '/' in segment || '\\' in segment) {
            throw BackupValidationException("恢复路径段非法")
        }
        return segment
    }

    private fun collectInventory(directory: Path, prefix: String, result: MutableSet<RestoreTreeEntry>) {
        Files.newDirectoryStream(directory).use { stream ->
            stream.forEach { entry ->
                val name = entry.fileName.toString()
                val relative = if (prefix.isEmpty()) name else "$prefix/$name"
                val attributes = Files.readAttributes(entry, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                if (attributes.isSymbolicLink) throw BackupValidationException("恢复树 inventory 包含符号链接")
                when {
                    attributes.isDirectory -> {
                        result += RestoreTreeEntry(relative, true)
                        collectInventory(entry, relative, result)
                    }
                    attributes.isRegularFile -> result += RestoreTreeEntry(relative, false)
                    else -> throw BackupValidationException("恢复树 inventory 包含非普通节点")
                }
            }
        }
    }

    private fun deleteChildren(directory: Path, skipMarker: String? = null) {
        Files.newDirectoryStream(directory).use { stream ->
            stream.toList().forEach { entry ->
                val name = entry.fileName.toString()
                if (skipMarker != null && name == skipMarker) return@forEach
                val attributes = Files.readAttributes(entry, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                if (attributes.isSymbolicLink) throw BackupValidationException("待删除恢复目录包含符号链接")
                if (attributes.isDirectory) {
                    deleteChildren(entry)
                }
                Files.delete(entry)
            }
        }
    }
}
