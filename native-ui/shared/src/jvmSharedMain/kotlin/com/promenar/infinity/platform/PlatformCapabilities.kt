package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf

// PlatformCapabilities 数据模型、PlatformCapabilitiesProvider 与 PlatformCapabilitiesRegistry 已迁入 :core-platform。
// Deck 能力集仍由本模块 PlatformCapabilitiesAndroid.kt / PlatformCapabilitiesDesktop.kt 的 actual 提供（文件不变），
// 并在应用启动时注册到 PlatformCapabilitiesRegistry，供 :core-platform 侧消费者读取同一能力集。

expect fun defaultPlatformCapabilities(): PlatformCapabilities

/** 注册 Deck 能力提供器；幂等，可在 Application.onCreate 与桌面图创建时各调用一次。 */
fun installDeckPlatformCapabilities() {
    PlatformCapabilitiesRegistry.register { defaultPlatformCapabilities() }
}

val LocalPlatformCapabilities = staticCompositionLocalOf { defaultPlatformCapabilities() }
