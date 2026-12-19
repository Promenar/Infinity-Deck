package com.promenar.infinity.data.backup

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/**
 * 备份读写共用的路径防线：拒绝可替换的符号链接祖先，确认受信目录。
 *
 * 语义与 `:shared` 中 `FileRestoreJournal` 的同名伴生函数一致，集成时可由后者委托到这里。
 */
public object BackupPathGuards {
    /** 逐级检查路径（含末级）；位于可写父目录中的符号链接一律拒绝。 */
    public fun rejectSymlinkAncestors(path: Path) {
        val absolute = path.toAbsolutePath()
        var current: Path = absolute.root ?: throw BackupValidationException("受信路径缺少根目录")
        absolute.forEach { segment ->
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) {
                // Android 的 /data/user/0 是由系统控制、父目录不可写的稳定别名。
                // 只允许这种调用进程无法替换的系统祖先；任何位于可写父目录中的符号链接仍然失败关闭。
                val parent = current.parent
                if (parent == null || Files.isWritable(parent)) {
                    throw BackupValidationException("受信路径祖先包含可替换的符号链接")
                }
            }
        }
    }

    /** 确认目录存在且祖先不含可替换的符号链接，返回解析后的真实路径。 */
    public fun requireTrustedDirectory(path: Path): Path {
        val absolute = path.toAbsolutePath().normalize()
        if (!Files.isDirectory(absolute, LinkOption.NOFOLLOW_LINKS)) {
            throw BackupValidationException("受信恢复目录不存在或不是目录")
        }
        rejectSymlinkAncestors(absolute)
        return absolute.toRealPath(LinkOption.NOFOLLOW_LINKS)
    }
}
