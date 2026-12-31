package com.promenar.infinity.data.skills

import com.promenar.infinity.data.storage.BoundRealPathDirectory
import com.promenar.infinity.data.storage.RealPathFileSystem
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

/** 平台可在交付最终目录句柄前对整条路径进行一次完整校验。 */
internal interface SkillCatalogDirectoryTraversal {
    fun openPath(segments: List<String>): BoundRealPathDirectory
}

/** 文件访问边界；复制、清理与读取均不跟随符号链接。 */
internal open class SkillCatalogFiles(private val fileSystem: RealPathFileSystem = defaultRealPathFileSystem()) {
    private data class Anchor(val root: Path, val directory: BoundRealPathDirectory)
    private val activeAnchor = ThreadLocal<Anchor>()

    fun <T> withAnchor(trustedRoot: File, skillRoot: File, block: () -> T): T {
        val root = trustedRoot.absoluteFile.normalize().toPath()
        val skill = skillRoot.absoluteFile.normalize().toPath()
        require(skill.startsWith(root))
        val absolute = root.parent?.toFile()?.canonicalFile?.toPath()
            ?.resolve(root.fileName)?.resolve(root.relativize(skill)) ?: skill
        val directories = mutableListOf<BoundRealPathDirectory>()
        val previous = activeAnchor.get()
        try {
            val rootDirectory = fileSystem.openFileSystemRoot().also(directories::add)
            val directory = openPath(rootDirectory, absolute.map(Path::toString), directories)
            activeAnchor.set(Anchor(skill, directory))
            return block()
        } finally {
            if (previous == null) activeAnchor.remove() else activeAnchor.set(previous)
            directories.asReversed().forEach { runCatching { it.close() } }
        }
    }

    open fun read(file: File, limit: Int, anchor: File): ByteArray {
        val output = ByteArrayOutputStream(minOf(limit, 8192))
        stream(file, limit.toLong(), anchor) { chunk, count -> output.write(chunk, 0, count) }
        return output.toByteArray()
    }

    /**
     * 逐块读取不超过 [limit] 字节的文件交给 [sink]，返回总字节数；读取结束时文件版本变化则失败。
     * 技能扫描用它计算摘要，大文件不必整体读入内存。
     */
    open fun stream(file: File, limit: Long, anchor: File, sink: (ByteArray, Int) -> Unit): Long {
        val root = anchor.absoluteFile.normalize().toPath()
        val target = file.absoluteFile.normalize().toPath()
        require(target.startsWith(root) && target != root) { "文件不在技能读取根目录内" }
        // 只解析可信根外的系统路径别名；技能根与其内目录全部由目录句柄逐段打开。
        val cached = activeAnchor.get()?.takeIf { target.startsWith(it.root) && target != it.root && it.root.startsWith(root) }
        val absolute = if (cached != null) cached.root.relativize(target) else
            root.parent?.toFile()?.canonicalFile?.toPath()
                ?.resolve(root.fileName)?.resolve(root.relativize(target)) ?: target
        val directories = mutableListOf<BoundRealPathDirectory>()
        try {
            // 从平台根目录句柄逐段打开，避免技能路径中的符号链接。
            val rootDirectory = cached?.directory ?: fileSystem.openFileSystemRoot().also(directories::add)
            val directory = openPath(rootDirectory, absolute.parent?.map(Path::toString).orEmpty(), directories)
            directory.openRead(absolute.fileName.toString()).use { source ->
                val before = source.state()
                if (!before.isRegularFile || before.isSymbolicLink) throw AgentSkillFormatException("不是普通文件：${file.name}")
                if (before.size > limit) throw AgentSkillFormatException("文件超过 ${limitLabel(limit)} 读取上限：${file.name}")
                val chunk = ByteArray(minOf(64 * 1024L, maxOf(before.size, 4096L)).toInt())
                var total = 0L
                while (true) {
                    val count = source.input.read(chunk)
                    if (count < 0) {
                        if (source.state().revision != before.revision) throw IOException("读取期间文件发生变化：${file.name}")
                        return total
                    }
                    if (count > limit - total) {
                        throw AgentSkillFormatException("文件超过 ${limitLabel(limit)} 读取上限：${file.name}")
                    }
                    total += count
                    sink(chunk, count)
                }
            }
        } finally {
            directories.asReversed().forEach { directory -> runCatching { directory.close() } }
        }
    }

    private fun openPath(
        start: BoundRealPathDirectory, segments: List<String>, directories: MutableList<BoundRealPathDirectory>,
    ): BoundRealPathDirectory {
        if (segments.isEmpty()) return start
        if (start is SkillCatalogDirectoryTraversal) return start.openPath(segments).also(directories::add)
        var directory = start
        for (segment in segments) directory = directory.openDirectory(segment).also(directories::add)
        return directory
    }

    private fun limitLabel(limit: Long): String =
        if (limit >= 1024 * 1024 && limit % (1024 * 1024) == 0L) "${limit / 1024 / 1024} MiB" else "${limit / 1024} KiB"

    open fun rename(source: File, target: File): Boolean = source.renameTo(target)

    fun <T> installTree(userRoot: File, stateRoot: File, name: String, entries: Map<String, ByteArray>, overwrite: Boolean,
        validate: (File) -> Unit, commit: (Boolean) -> T): T =
        SkillInstallationFiles(fileSystem).install(userRoot, stateRoot, name, entries, overwrite, validate, commit)

    /** 允许合并已有目录，以便删除失败后恢复已移除的源文件。 */
    open fun copyTree(source: File, target: File) {
        val sourcePath = source.toPath()
        val targetPath = target.toPath()
        Files.walkFileTree(sourcePath, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                val destination = targetPath.resolve(sourcePath.relativize(dir))
                if (Files.exists(destination, NOFOLLOW_LINKS)) {
                    if (!Files.isDirectory(destination, NOFOLLOW_LINKS)) throw IOException("回收目标不是目录")
                } else {
                    Files.createDirectory(destination)
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.copy(
                    file, targetPath.resolve(sourcePath.relativize(file)),
                    NOFOLLOW_LINKS, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES,
                )
                return FileVisitResult.CONTINUE
            }
        })
    }

    open fun deleteTree(root: File) {
        if (!Files.exists(root.toPath(), NOFOLLOW_LINKS)) return
        Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                if (exc != null) throw exc
                Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
    }
}
