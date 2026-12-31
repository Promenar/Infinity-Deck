package com.promenar.infinity.data.storage

import com.promenar.infinity.data.skills.SkillCatalogDirectoryTraversal
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderException
import java.io.File
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes

internal actual fun defaultRealPathFileSystem(): RealPathFileSystem = DesktopRealPathFileSystem

internal actual fun platformExternalFolderBackend(
    root: File,
    fileSystem: RealPathFileSystem,
    available: () -> Boolean,
    migrateTemporariesOnAccess: Boolean,
): ExternalFolderBackend = DesktopExternalFolderBackend(root, available)

private object DesktopRealPathFileSystem : RealPathFileSystem {
    override fun openFileSystemRoot(): BoundRealPathDirectory =
        DesktopBoundDirectory(Path.of(File.separator), null)
}

private class DesktopBoundDirectory(private val path: Path, private val parent: DesktopBoundDirectory?) : BoundRealPathDirectory, SkillCatalogDirectoryTraversal {
    private val key = requireNotNull(fileState(path)).also {
        if (!it.isDirectory || it.isSymbolicLink) invalid()
    }.objectId

    override fun close() = Unit
    override fun state(): RealPathFileState {
        parent?.state()
        val current = fileState(path) ?: changed()
        if (!current.isDirectory || current.isSymbolicLink || current.objectId != key) changed()
        return current
    }

    override fun availableBytes(): Long = Files.getFileStore(checked()).usableSpace
    override fun stat(name: String): RealPathFileState? = fileState(child(name)).also { state() }
    override fun names(): List<String> = Files.newDirectoryStream(checked()).use { stream ->
        state()
        stream.map { it.fileName.toString() }.also { state() }
    }

    override fun openDirectory(name: String): BoundRealPathDirectory = DesktopBoundDirectory(child(name), this).also {
        it.state()
    }

    override fun openPath(segments: List<String>): BoundRealPathDirectory {
        state()
        var directory = this
        // 中间段仅读取不跟随链接的元信息，返回最终句柄前重新校验完整祖先链。
        for (segment in segments) {
            directory = DesktopBoundDirectory(directory.path.resolve(validName(segment)), directory)
        }
        directory.state()
        return directory
    }

    override fun openRead(name: String): BoundRealPathRead {
        val file = child(name)
        val before = fileState(file) ?: throw NoSuchFileException(file.toString())
        if (!before.isRegularFile || before.isSymbolicLink) invalid()
        val channel = FileChannel.open(file, READ, NOFOLLOW_LINKS)
        return try {
            verifyFile(file, before.objectId)
            object : BoundRealPathRead {
                override val input = Channels.newInputStream(channel)
                override fun state() = verifyFile(file, before.objectId)
                override fun close() = channel.close()
            }
        } catch (failure: Throwable) {
            channel.close()
            throw failure
        }
    }

    override fun createFile(name: String): BoundRealPathWrite {
        val file = child(name)
        val channel = FileChannel.open(file, CREATE_NEW, WRITE, NOFOLLOW_LINKS)
        return try {
            state()
            val created = fileState(file) ?: changed()
            if (!created.isRegularFile || created.isSymbolicLink) changed()
            object : BoundRealPathWrite {
                override val output = Channels.newOutputStream(channel)
                override fun state() = verifyFile(file, created.objectId)
                override fun sync() = channel.force(true)
                override fun close() = channel.close()
            }
        } catch (failure: Throwable) {
            channel.close()
            throw failure
        }
    }

    override fun createDirectory(name: String) { Files.createDirectory(child(name)); state() }

    override fun atomicReplace(source: String, target: String) = moveReplacing(source, this, target)

    override fun moveNew(source: String, targetDirectory: BoundRealPathDirectory, target: String) {
        val other = targetDirectory as DesktopBoundDirectory
        val from = child(source)
        val to = other.child(target)
        val original = fileState(from) ?: throw NoSuchFileException(from.toString())
        if (original.isSymbolicLink) invalid()
        if (original.isRegularFile) {
            Files.createLink(to, from)
            try { verifyFile(from, original.objectId); Files.delete(from) }
            catch (failure: Exception) {
                runCatching { if (other.verifyFile(to, original.objectId).isRegularFile) Files.delete(to) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        } else {
            Files.move(from, to)
        }
        state()
        other.state()
    }

    override fun moveReplacing(source: String, targetDirectory: BoundRealPathDirectory, target: String) {
        val other = targetDirectory as DesktopBoundDirectory
        val from = child(source)
        val to = other.child(target)
        if (fileState(from)?.isSymbolicLink != false || fileState(to)?.isSymbolicLink == true) invalid()
        Files.move(from, to, ATOMIC_MOVE, REPLACE_EXISTING)
        state()
        other.state()
    }

    override fun linkNew(source: String, target: String): Boolean {
        val from = child(source)
        if (fileState(from)?.isRegularFile != true) invalid()
        Files.createLink(child(target), from)
        state()
        return true
    }

    override fun deleteFile(name: String) {
        val file = child(name)
        if (fileState(file)?.isDirectory == true) invalid()
        Files.delete(file)
        state()
    }

    override fun deleteDirectory(name: String) {
        val file = child(name)
        if (fileState(file)?.isDirectory != true) invalid()
        Files.delete(file)
        state()
    }

    private fun checked() = path.also { state() }

    private fun child(name: String): Path = checked().resolve(validName(name))

    private fun validName(name: String): String {
        if (name.isEmpty() || name in setOf(".", "..") || '/' in name || '\\' in name || '\u0000' in name) invalid()
        return name
    }

    private fun verifyFile(file: Path, expected: String): RealPathFileState {
        state()
        val now = fileState(file) ?: changed()
        if (!now.isRegularFile || now.isSymbolicLink || now.objectId != expected) changed()
        return now
    }

    private companion object {
        fun invalid(): Nothing = throw ExternalFolderException("INVALID_PATH", "外部目录路径无效")
        fun changed(): Nothing = throw ExternalFolderException("CONFLICT", "外部目录路径已变化")

        fun fileState(path: Path): RealPathFileState? {
            val attributes = try { Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS) }
                catch (_: NoSuchFileException) { return null }
            val key = attributes.fileKey()?.toString() ?: changed()
            val modified = attributes.lastModifiedTime()
            val revision = "$key:$modified:${attributes.size()}"
            return RealPathFileState(attributes.isDirectory, attributes.isRegularFile, attributes.isSymbolicLink,
                attributes.size(), modified.toMillis(), key, revision, modifiedTime = modified.toString())
        }
    }
}

internal actual fun isPlatformRealPathAlreadyExists(failure: Throwable): Boolean =
    failure is java.nio.file.FileAlreadyExistsException

internal actual fun isPlatformRealPathMissing(failure: Throwable): Boolean = failure is NoSuchFileException
