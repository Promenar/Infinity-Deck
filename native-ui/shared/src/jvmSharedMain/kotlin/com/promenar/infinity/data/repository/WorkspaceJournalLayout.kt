package com.promenar.infinity.data.repository

import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

internal object WorkspaceJournalLayout {
    data class LayoutNode(
        val directory: Boolean,
        val fileKey: String,
        val size: Long,
        val modifiedAt: java.nio.file.attribute.FileTime,
    )

    fun ordinaryLayout(root: Path): Map<String, LayoutNode> {
        val result = linkedMapOf<String, LayoutNode>()
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            private fun record(path: Path, attributes: BasicFileAttributes) {
                requireConsistent(!attributes.isSymbolicLink &&
                    (attributes.isDirectory || attributes.isRegularFile), "工作区包含符号链接或非普通节点")
                val key = attributes.fileKey()?.toString() ?: throw WorkspaceMutationRecoveryException("工作区节点缺少稳定身份")
                result[root.relativize(path).joinToString("/")] = LayoutNode(
                    attributes.isDirectory, key, attributes.size(), attributes.lastModifiedTime(),
                )
            }

            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                record(dir, attrs)
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                record(file, attrs)
                return FileVisitResult.CONTINUE
            }
        })
        requireConsistent(result[""]?.directory == true && !Files.isSymbolicLink(root) &&
            Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS), "工作区根不是普通目录")
        return result
    }

    private fun requireConsistent(condition: Boolean, message: String) {
        if (!condition) throw WorkspaceMutationRecoveryException(message)
    }
}
