package com.promenar.infinity.data.backup

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID

/** 录音分区按会话 UUID 保存已完成的文件，排除捕获日志与暂存文件。 */
public object RecordingBackupFiles {
    public const val PREFIX: String = "recordings/"
    private val allowedFiles = setOf("transcript.json", "envelope.json", "audio.m4a", "audio.wav")

    public data class ExportEntry(val relativePath: String, val file: File, val sizeBytes: Long)

    private fun isSessionId(id: String): Boolean =
        runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    /** 只接受 `<小写规范 UUID>/<白名单文件名>` 两段式相对路径。 */
    public fun requireRelativePath(relativePath: String) {
        val parts = relativePath.split('/')
        if (parts.size != 2 || !isSessionId(parts[0]) || parts[1] !in allowedFiles) {
            throw BackupValidationException("录音备份相对路径无效")
        }
    }

    public fun scanForExport(recordingsDir: File?): List<ExportEntry> {
        val root = recordingsDir?.toPath()?.toAbsolutePath()?.normalize() ?: return emptyList()
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) return emptyList()
        try {
            BackupPathGuards.rejectSymlinkAncestors(root)
        } catch (_: BackupValidationException) {
            return emptyList()
        }
        return buildList {
            root.toFile().listFiles().orEmpty().sortedBy { it.name }.forEach { session ->
                val directory = session.toPath()
                if (!isSessionId(session.name) || !Files.isDirectory(directory, NOFOLLOW_LINKS) ||
                    !Files.notExists(directory.resolve("capture.json"), NOFOLLOW_LINKS)
                ) {
                    return@forEach
                }

                exportEntry(session, "transcript.json")?.let(::add)
                exportEntry(session, "envelope.json")?.let(::add)
                val audioName = if (Files.notExists(directory.resolve("audio.m4a"), NOFOLLOW_LINKS)) {
                    "audio.wav"
                } else {
                    "audio.m4a"
                }
                exportEntry(session, audioName)?.takeIf { it.sizeBytes > 0 }?.let(::add)
            }
        }
    }

    private fun exportEntry(session: File, name: String): ExportEntry? {
        val file = session.resolve(name)
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        } catch (_: NoSuchFileException) {
            return null
        }
        if (!attributes.isRegularFile) return null
        return ExportEntry("${session.name}/$name", file, attributes.size())
    }

    public fun estimate(recordingsDir: File?): BackupLayerStats {
        val entries = scanForExport(recordingsDir)
        return BackupLayerStats(entries.size, entries.sumOf { it.sizeBytes })
    }

    /** 全部相对路径与目标校验通过后，才逐个以同目录临时文件原子替换。 */
    public fun restore(recordingsDir: File, blobs: Map<String, BackupBlob>) {
        if (blobs.isEmpty()) return
        blobs.keys.forEach(::requireRelativePath)
        val root = recordingsDir.toPath().toAbsolutePath().normalize()
        val targets = blobs.keys.associateWith { root.resolve(it) }
        // 全部路径校验完成后才创建目录或替换文件。
        targets.values.forEach { requireSafeTarget(root, it) }
        targets.forEach { (relativePath, target) ->
            requireSafeTarget(root, target)
            Files.createDirectories(target.parent)
            requireSafeTarget(root, target)
            val blob = blobs.getValue(relativePath)
            val size = blob.size
            val temporary = Files.createTempFile(target.parent, ".recording-", ".part")
            try {
                val copied = Files.newOutputStream(temporary, WRITE, NOFOLLOW_LINKS).use { output ->
                    blob.open().use { input -> BackupStreams.copy(input, output, size) }
                }
                if (copied != size) throw BackupValidationException("录音恢复内容大小不一致")
                requireSafeTarget(root, target)
                Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    private fun requireSafeTarget(root: Path, target: Path) {
        BackupPathGuards.rejectSymlinkAncestors(target)
        for (directory in listOf(root, target.parent)) {
            if (!Files.notExists(directory, NOFOLLOW_LINKS) && !Files.isDirectory(directory, NOFOLLOW_LINKS)) {
                throw BackupValidationException("录音恢复目录无效")
            }
        }
        if (!Files.notExists(target, NOFOLLOW_LINKS) && !Files.isRegularFile(target, NOFOLLOW_LINKS)) {
            throw BackupValidationException("录音恢复目标不是普通文件")
        }
    }
}
