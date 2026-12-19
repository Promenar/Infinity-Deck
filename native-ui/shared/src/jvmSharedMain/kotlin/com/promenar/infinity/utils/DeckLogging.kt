package com.promenar.infinity.utils

import java.util.Locale

// InfinityLogger 门面与 InfinityLogBackend 契约已迁入 :core-platform。
// 本文件保留 Deck 专属部分：诊断字段脱敏（依赖 SensitiveDataRedactor，自原 jvmSharedMain/utils/InfinityLogger.kt 原样迁出）
// 与 Deck 日志后端安装入口（由 AppDiagnostics.initialize 调用，保证任何初始化诊断目录的路径都接入 Deck 后端）。

/** 幂等安装当前平台的 Deck 日志后端（Android：DeckAndroidLogBackend；桌面：DeckDesktopLogBackend）。 */
internal expect fun installDeckLogBackend()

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
