package com.promenar.infinity.recording.host

import com.promenar.infinity.recording.contracts.RecordingAtomicFiles
import com.promenar.infinity.recording.contracts.RecordingLogger
import com.promenar.infinity.utils.AtomicFileOps
import com.promenar.infinity.utils.InfinityLogger
import java.io.File

internal object InfinityRecordingLogger : RecordingLogger {
    override fun diagnostic(event: String, fields: Map<String, Any?>) {
        InfinityLogger.diagnostic(event, fields)
    }

    override fun info(event: String, fields: Map<String, String>) {
        InfinityLogger.diagnostic(event, fields + ("level" to "info"))
    }

    override fun warn(event: String, fields: Map<String, String>) {
        InfinityLogger.diagnostic(event, fields + ("level" to "warn"))
    }

    override fun error(event: String, cause: Throwable?, fields: Map<String, String>) {
        if (cause != null) {
            InfinityLogger.logError(event, cause)
        }
        if (cause == null || fields.isNotEmpty()) {
            InfinityLogger.diagnostic(event, fields + ("level" to "error"))
        }
    }
}

internal object InfinityRecordingAtomicFiles : RecordingAtomicFiles {
    override fun writeBytesAtomically(target: File, bytes: ByteArray) =
        AtomicFileOps.writeBytesAtomically(target, bytes)

    override fun writeTextAtomically(target: File, text: String) =
        AtomicFileOps.writeTextAtomically(target, text)
}
