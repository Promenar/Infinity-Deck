package com.promenar.infinity.data.backup.voice

import com.promenar.infinity.data.backup.BackupPathGuards
import com.promenar.infinity.data.backup.BackupValidationException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.util.UUID

/** 小部件文件的安全原子替换：拒绝符号链接与非普通文件，同目录临时文件落盘后原子改名。 */
internal object VoiceAtomicFiles {
    fun requireSafeTarget(target: Path) {
        val path = target.toAbsolutePath().normalize()
        try {
            BackupPathGuards.rejectSymlinkAncestors(path)
        } catch (error: BackupValidationException) {
            throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "恢复目标路径包含符号链接", error)
        }
        if (Files.exists(path, NOFOLLOW_LINKS) && !Files.isRegularFile(path, NOFOLLOW_LINKS)) {
            throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "恢复目标不是普通文件")
        }
        val parent = path.parent ?: throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "恢复目标缺少父目录")
        if (Files.exists(parent, NOFOLLOW_LINKS) && !Files.isDirectory(parent, NOFOLLOW_LINKS)) {
            throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "恢复目标的父路径不是目录")
        }
    }

    fun replace(target: Path, bytes: ByteArray) {
        val path = target.toAbsolutePath().normalize()
        requireSafeTarget(path)
        Files.createDirectories(path.parent)
        requireSafeTarget(path)
        val temporary = path.resolveSibling(".${path.fileName}.${UUID.randomUUID()}.part")
        try {
            FileChannel.open(temporary, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            requireSafeTarget(path)
            Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
