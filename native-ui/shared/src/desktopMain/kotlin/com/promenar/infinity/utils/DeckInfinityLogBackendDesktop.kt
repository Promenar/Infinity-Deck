package com.promenar.infinity.utils

import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.io.File
import java.nio.file.Files

/** Infinity Deck 桌面日志后端：写入 AppDiagnostics，并保留最近 128 条已脱敏诊断供测试与诊断页读取。 */
object DeckDesktopLogBackend : InfinityLogBackend {
    private const val TAG = "InfinityLogger"
    private const val DIAGNOSTIC_CAPACITY = 128
    private val diagnostics = ArrayDeque<Diagnostic>(DIAGNOSTIC_CAPACITY)

    internal data class Diagnostic(val event: String, val fields: Map<String, Any?>)

    /** 幂等安装：仅在当前后端不是 Deck 后端时替换。 */
    fun ensureInstalled() {
        if (InfinityLogger.currentBackend !== this) InfinityLogger.install(this)
    }

    override fun diagnostic(event: String, fields: Map<String, Any?>) {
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

    internal fun snapshot(): List<Diagnostic> = synchronized(diagnostics) { diagnostics.toList() }

    override fun log(message: String) {
        if (!AppBuildInfo.debug) return
        println("[$TAG] ${redact(message)}")
    }

    override fun logError(tag: String, throwable: Throwable) {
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

internal actual fun installDeckLogBackend() = DeckDesktopLogBackend.ensureInstalled()

/** 安装 Deck 后端并初始化桌面诊断目录；调用方式与迁移前的 `InfinityLogger.init(logDir)` 一致。 */
fun InfinityLogger.init(logDir: File) {
    DeckDesktopLogBackend.ensureInstalled()
    Files.createDirectories(logDir.toPath())
    AppDiagnostics.initialize(logDir)
}

/** 读取 Deck 桌面后端最近的已脱敏诊断；调用方式与迁移前的 `InfinityLogger.diagnosticSnapshot()` 一致。 */
internal fun InfinityLogger.diagnosticSnapshot(): List<DeckDesktopLogBackend.Diagnostic> = DeckDesktopLogBackend.snapshot()
