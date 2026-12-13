package com.promenar.infinity.data.git

import java.nio.channels.SeekableByteChannel
import java.nio.file.DirectoryStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.NotDirectoryException
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SecureDirectoryStream
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.BasicFileAttributes

internal actual fun readDescriptorGitWorkTree(
    rootPath: Path,
    segments: List<String>,
    path: String,
    expected: BasicFileAttributes,
    readChannel: (SeekableByteChannel) -> GitFileContent,
    readLink: () -> GitFileContent,
): GitFileContent? {
    val stream: DirectoryStream<Path> = Files.newDirectoryStream(rootPath)
    @Suppress("UNCHECKED_CAST")
    var current = stream as? SecureDirectoryStream<Path> ?: run {
        stream.close()
        return null
    }
    try {
        val actual = descriptorAttributes(current, Paths.get("."))
        if (actual?.isDirectory != true || actual.fileKey() != expected.fileKey()) {
            throw GitUnsafePathException(path, "工作区根目录在打开期间发生替换")
        }
        for (segment in segments.dropLast(1)) {
            val name = Paths.get(segment)
            val state = descriptorAttributes(current, name) ?: return GitFileContent.Absent
            if (state.isSymbolicLink) throw GitUnsafePathException(path, "路径经过符号链接：$path")
            if (!state.isDirectory) return GitFileContent.Absent
            val next = try {
                current.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)
            } catch (_: NoSuchFileException) {
                return GitFileContent.Absent
            } catch (_: NotDirectoryException) {
                return GitFileContent.Absent
            }
            current.close()
            current = next
        }
        val name = Paths.get(segments.last())
        val state = descriptorAttributes(current, name) ?: return GitFileContent.Absent
        return when {
            state.isSymbolicLink -> readLink()
            state.isRegularFile -> readDescriptorFile(current, name, readChannel)
            else -> GitFileContent.Absent
        }
    } finally {
        runCatching { current.close() }
    }
}

private fun descriptorAttributes(directory: SecureDirectoryStream<Path>, name: Path): BasicFileAttributes? = try {
    directory.getFileAttributeView(name, BasicFileAttributeView::class.java, LinkOption.NOFOLLOW_LINKS).readAttributes()
} catch (_: NoSuchFileException) {
    null
}

private fun readDescriptorFile(directory: SecureDirectoryStream<Path>, name: Path, readChannel: (SeekableByteChannel) -> GitFileContent): GitFileContent {
    val channel = try {
        directory.newByteChannel(name, setOf<OpenOption>(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))
    } catch (_: NoSuchFileException) {
        return GitFileContent.Absent
    }
    return channel.use { readChannel(channel) }
}
