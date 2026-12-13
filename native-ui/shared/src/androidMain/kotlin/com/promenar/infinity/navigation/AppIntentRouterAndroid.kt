package com.promenar.infinity.navigation

import android.content.Intent

actual typealias PlatformAppIntent = Intent

internal actual fun extractPlatformIntentPayload(
    intent: PlatformAppIntent,
    sessionExtraKey: String,
    requestExtraKey: String,
): PlatformIntentPayload = PlatformIntentPayload(
    action = intent.action,
    sessionId = intent.getStringExtra(sessionExtraKey),
    requestId = intent.getStringExtra(requestExtraKey),
    uri = intent.dataString,
)
