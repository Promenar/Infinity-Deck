package com.promenar.infinity.utils

import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.io.File
import java.nio.file.Files

actual object InfinityLogger {
    private const val TAG = "InfinityLogger"
    private const val DIAGNOSTIC_CAPACITY = 128
    private val diagnostics = ArrayDeque<Diagnostic>(DIAGNOSTIC_CAPACITY)

    internal data class Diagnostic(val event: String, val fields: Map<String, Any?>)

    /** 初始化桌面诊断目录。 */
    fun init(logDir: File) {
        Files.createDirectories(logDir.toPath())
        AppDiagnostics.initialize(logDir)
    }

    actual fun diagnostic(event: String, fields: Map<String, Any?>) {
        AppDiagnostics.record(event, fields)
        val safeEvent = redact(event).take(96)
        val safeFields = sanitizeDiagnosticFields(fields).entries.associate { (key, value) ->
            SensitiveDataRedactor.redactSecretsOnly(key) to if (value is String) {
                SensitiveDataRedactor.redactSecretsOnly(value)
            } else {
                value
            }
        }
        synchronized(diagnostics) {
            if (diagnostics.size == DIAGNOSTIC_CAPACITY) diagnostics.removeFirst()
            diagnostics.addLast(Diagnostic(safeEvent, safeFields))
        }
    }

    internal fun diagnosticSnapshot(): List<Diagnostic> = synchronized(diagnostics) { diagnostics.toList() }

    actual fun log(message: String) {
        if (!AppBuildInfo.debug) return
        println("[$TAG] ${redact(message)}")
    }

    actual fun logError(tag: String, throwable: Throwable) {
        val safeTag = redact(tag).take(80)
        val debug = AppBuildInfo.debug
        val safeError = SensitiveDataRedactor.safeThrowable(throwable, debug)
        AppDiagnostics.recordError(safeTag, throwable)
        diagnostic("app.error", mapOf("tag" to safeTag, "error" to safeError))
        if (debug) System.err.println("[$TAG] ERROR [$safeTag]: $safeError")
    }

    private fun redact(text: String): String =
        SensitiveDataRedactor.redactSecretsOnly(SensitiveDataRedactor.redactMessage(text))
}
