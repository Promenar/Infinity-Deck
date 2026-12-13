package com.promenar.infinity.navigation

/** 桌面端启动意图载体：支持动作+参数或 `infinity://` 深链 URI。 */
actual class PlatformAppIntent(
    val action: String? = null,
    val sessionId: String? = null,
    val requestId: String? = null,
    val uri: String? = null,
)

internal actual fun extractPlatformIntentPayload(
    intent: PlatformAppIntent,
    sessionExtraKey: String,
    requestExtraKey: String,
): PlatformIntentPayload = PlatformIntentPayload(
    action = intent.action,
    sessionId = intent.sessionId,
    requestId = intent.requestId,
    uri = intent.uri,
)
