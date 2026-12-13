package com.promenar.infinity.data.backup

import android.util.AtomicFile
import java.io.InputStream
import java.io.OutputStream

internal fun StreamingPendingRestoreStore(base: AtomicFile, cryptor: PendingRestoreCryptor): StreamingPendingRestoreStore =
    StreamingPendingRestoreStore(base.baseFile, cryptor) { AndroidPendingRestoreAtomicFile(AtomicFile(it.toFile())) }

internal class AndroidPendingRestoreAtomicFile(private val file: AtomicFile) : PendingRestoreAtomicFile {
    override fun exists(): Boolean = file.baseFile.exists()
    override fun openRead(): InputStream = file.openRead()

    override fun write(block: (OutputStream) -> Unit) {
        val output = file.startWrite()
        try {
            block(output)
            output.fd.sync()
            file.finishWrite(output)
        } catch (failure: Throwable) {
            file.failWrite(output)
            throw failure
        }
    }

    override fun delete() = file.delete()
}
