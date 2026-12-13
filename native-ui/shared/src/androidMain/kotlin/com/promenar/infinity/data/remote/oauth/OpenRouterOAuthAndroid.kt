package com.promenar.infinity.data.remote.oauth

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 接收 `infinitydeck://oauth/openrouter` 深链唤醒事件（供 loopback 回调页自动切回应用或未来直接回调使用）。
 */
object OpenRouterOAuthDeepLinkBus {
    const val SCHEME = "infinitydeck"
    const val HOST = "oauth"
    const val PATH_PREFIX = "/openrouter"
    const val DONE_DEEP_LINK = OPENROUTER_DONE_DEEP_LINK

    private val _events = MutableSharedFlow<Uri>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<Uri> = _events.asSharedFlow()

    fun isOAuthCallbackIntent(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        return intent.action == Intent.ACTION_VIEW &&
            data.scheme.equals(SCHEME, ignoreCase = true) &&
            data.host.equals(HOST, ignoreCase = true) &&
            data.path.orEmpty().startsWith(PATH_PREFIX, ignoreCase = true)
    }

    fun dispatch(uri: Uri) {
        _events.tryEmit(uri)
    }
}
