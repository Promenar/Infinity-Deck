package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.startup.diagnostics.DiagnosticTraceMode
import com.promenar.infinity.startup.diagnostics.SessionTraceExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 导出可分享的逐行 JSON 诊断，使用共享轨迹的脱敏和机密工具省略规则。 */
class DesktopDiagnosticsExporter internal constructor(database: InfinityDatabase) {
    private val exporter = SessionTraceExporter(
        sessions = database.sessionDao(),
        messages = database.messageDao(),
        ledger = database.toolExecutionLedgerDao(),
        mode = DiagnosticTraceMode.STRICT_SHAREABLE,
        snapshotTransaction = { read -> database.runInDatabaseTransaction { read() } },
    )

    suspend fun exportNdjson(sessionId: String): String? = withContext(Dispatchers.IO) {
        exporter.export(sessionId)?.joinToString(separator = "\n", postfix = "\n")
    }
}
