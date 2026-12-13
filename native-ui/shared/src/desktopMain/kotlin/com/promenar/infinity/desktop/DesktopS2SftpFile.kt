package com.promenar.infinity.desktop

import com.promenar.infinity.data.ssh.SftpLocalFile
import com.promenar.infinity.data.ssh.SftpLocalStat
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import java.io.InputStream
import java.io.OutputStream

/** SFTP 使用同一桌面无跟随文件后端及原子发布。 */
internal class DesktopS2SftpFile(
    private val backend: DesktopExternalFolderBackend,
    private val path: String,
) : SftpLocalFile {
    override suspend fun stat(): SftpLocalStat? = backend.stat(path)?.regular()?.revision()

    override suspend fun <T> read(reader: (InputStream) -> T): T =
        backend.readStream(path, 4L * 1024 * 1024 * 1024) { reader(it) }

    override suspend fun write(
        size: Long, overwrite: Boolean, expected: SftpLocalStat?, check: () -> Unit,
        beforeCommit: () -> Unit, onCommitted: (String) -> Unit, writer: (OutputStream) -> String,
    ): String {
        val current = backend.stat(path)?.regular()
        if (current?.revision() != expected || current != null && !overwrite) throw SshFailure("TARGET_CONFLICT")
        var digest: String? = null
        val saved = backend.writeBoundStream(path, size, current, { hash ->
            check(hash == digest) { "本地传输摘要不一致" }
            check()
            beforeCommit()
        }, onCommitted) { stream -> digest = writer(stream) }
        return requireNotNull(saved.sha256)
    }

    private fun ExternalFolderEntry.regular(): ExternalFolderEntry {
        if (isDirectory) throw SshFailure("UNSUPPORTED_TRANSFER_TARGET")
        return this
    }

    private fun ExternalFolderEntry.revision() = SftpLocalStat(size, "$identity:$lastModified:$size")
}
