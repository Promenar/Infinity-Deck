package com.promenar.infinity.utils

import java.util.Locale

expect object InfinityLogger {
    fun diagnostic(event: String, fields: Map<String, Any?> = emptyMap())
    fun log(message: String)
    fun logError(tag: String, throwable: Throwable)
}

private val forbiddenDiagnosticFieldFragments = setOf(
    "authorization", "apikey", "api_key", "secret", "password", "cookie",
    "prompt", "content", "message", "request", "response", "body", "url",
)
private val diagnosticKey = Regex("[^A-Za-z0-9_.-]")

internal fun sanitizeDiagnosticFields(fields: Map<String, Any?>): Map<String, Any?> =
    fields.entries.take(16).associate { (key, value) ->
        val safeKey = key.replace(diagnosticKey, "_").take(48)
        val lowerKey = safeKey.lowercase(Locale.ROOT)
        val forbidden = (safeKey != "firstTokenMs" && "token" in lowerKey) ||
            (safeKey != "messageId" && forbiddenDiagnosticFieldFragments.any(lowerKey::contains))
        safeKey to if (forbidden) {
            "[omitted]"
        } else when (value) {
            null, is Boolean, is Byte, is Short, is Int, is Long -> value
            is Float -> value.takeIf(Float::isFinite)
            is Double -> value.takeIf(Double::isFinite)
            is String -> if (value.length <= 4_096) SensitiveDataRedactor.redactMessage(value) else "[omitted]"
            else -> "[omitted]"
        }
    }
