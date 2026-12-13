package com.promenar.infinity.startup

import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor

internal actual object StartupIssueDiagnostics {
    actual fun safeIdentifier(value: String): String = DiagnosticRedactor.safeIdentifier(value)

    actual fun summary(error: Throwable): String = DiagnosticRedactor.summary(error)

    actual fun record(step: String, scopeKind: String, scopeId: String, error: Throwable) {
        AppDiagnostics.recordStartupIssue(step, scopeKind, scopeId, error)
    }
}
