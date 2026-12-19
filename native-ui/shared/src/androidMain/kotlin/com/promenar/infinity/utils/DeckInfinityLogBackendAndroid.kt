package com.promenar.infinity.utils

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.SessionTraceExporter
import java.io.File
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext

/** Infinity Deck Android 日志后端：结构化诊断写入 AppDiagnostics，调试输出受 BuildConfig.DEBUG 门控。 */
object DeckAndroidLogBackend : InfinityLogBackend {
    private const val TAG = "InfinityLogger"
    internal val isAndroid = System.getProperty("java.vendor") == "The Android Project"

    /** 发行版可用。调用方只提供经过审定的结构化元数据。 */
    override fun diagnostic(event: String, fields: Map<String, Any?>) = AppDiagnostics.record(event, fields)

    override fun log(message: String) {
        if (!com.promenar.infinity.BuildConfig.DEBUG) return
        val safeMessage = SensitiveDataRedactor.redactMessage(message)
        if (!isAndroid) {
            println("[$TAG] $safeMessage")
            return
        }
        Log.d(TAG, safeMessage)
    }

    override fun logError(tag: String, throwable: Throwable) {
        AppDiagnostics.recordError(tag, throwable)
        if (!com.promenar.infinity.BuildConfig.DEBUG) return
        val safeTag = SensitiveDataRedactor.redactMessage(tag).take(80)
        val safeError = SensitiveDataRedactor.safeThrowable(throwable, debug = true)
        if (!isAndroid) {
            System.err.println("[$TAG] ERROR [$safeTag]: $safeError")
            return
        }
        Log.e(TAG, "$safeTag: $safeError")
    }
}

internal actual fun installDeckLogBackend() {
    if (InfinityLogger.currentBackend !== DeckAndroidLogBackend) InfinityLogger.install(DeckAndroidLogBackend)
}

private val deckLoggerInitLock = Any()

private class DiagnosticExceptionHandler(
    private val delegate: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(thread: Thread, error: Throwable) {
        try {
            InfinityLogger.diagnostic("app.uncaught", mapOf("exception" to error.javaClass.simpleName))
            InfinityLogger.logError("FATAL EXCEPTION", error)
            runBlocking { withTimeoutOrNull(300) { AppDiagnostics.flush() } }
        } finally {
            delegate?.uncaughtException(thread, error)
        }
    }
}

/** 安装 Deck 后端并初始化诊断目录与未捕获异常处理器；调用方式与迁移前的 `InfinityLogger.init(context)` 一致。 */
fun InfinityLogger.init(context: Context) = synchronized(deckLoggerInitLock) {
    installDeckLogBackend()
    if (!DeckAndroidLogBackend.isAndroid) return@synchronized
    AppDiagnostics.initialize(context.filesDir)
    val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
    if (originalHandler is DiagnosticExceptionHandler) return@synchronized
    Thread.setDefaultUncaughtExceptionHandler(DiagnosticExceptionHandler(originalHandler))
}

suspend fun InfinityLogger.prepareDiagnosticExport(context: Context): File = AppDiagnostics.prepareJsonlExport(
    context.filesDir,
    (context.applicationContext as? InfinityApplication)?.startupIssueManager?.formatIssues().orEmpty(),
)

suspend fun InfinityLogger.prepareSessionTraceExport(context: Context, sessionId: String): File? {
    val app = context.applicationContext as? InfinityApplication ?: return null
    val lines = SessionTraceExporter(
        app.database.sessionDao(),
        app.database.messageDao(),
        app.database.toolExecutionLedgerDao(),
        snapshotTransaction = { read -> app.database.withTransaction { read() } },
    ).export(sessionId) ?: return null
    return AppDiagnostics.writeJsonlExport(context.filesDir, "infinity_session_trace-") { writer ->
        for (line in lines) {
            coroutineContext.ensureActive()
            writer.appendLine(line)
        }
    }
}
