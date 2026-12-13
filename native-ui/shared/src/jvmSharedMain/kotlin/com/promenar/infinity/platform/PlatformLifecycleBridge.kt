package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

interface PlatformLifecycleBridge {
    val isForeground: StateFlow<Boolean>
    /** 已在前台时等待一次离开后重新进入；后台时等待下一次进入。 */
    suspend fun awaitNextForeground() { isForeground.dropWhile { it }.first { it } }
    fun postLocalNotification(title: String, body: String)
}
val LocalPlatformLifecycleBridge = staticCompositionLocalOf<PlatformLifecycleBridge> {
    error("尚未提供平台生命周期桥")
}
