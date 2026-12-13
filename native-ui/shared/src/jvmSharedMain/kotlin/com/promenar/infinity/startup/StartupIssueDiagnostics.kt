package com.promenar.infinity.startup

internal expect object StartupIssueDiagnostics {
    fun safeIdentifier(value: String): String
    fun summary(error: Throwable): String
    fun record(step: String, scopeKind: String, scopeId: String, error: Throwable)
}
