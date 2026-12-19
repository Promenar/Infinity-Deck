package com.promenar.infinity.platform

// PlatformCapabilities 数据模型与 PlatformCapabilitiesRegistry 位于 :core-platform；
// LocalPlatformCapabilities 位于 :core-design（默认读取 PlatformCapabilitiesRegistry.current()）。
// Deck 能力集仍由本模块 PlatformCapabilitiesAndroid.kt / PlatformCapabilitiesDesktop.kt 的 actual 提供，
// 并在应用启动时注册到 PlatformCapabilitiesRegistry。

expect fun defaultPlatformCapabilities(): PlatformCapabilities

/** 注册 Deck 能力提供器；幂等，可在 Application.onCreate 与桌面图创建时各调用一次。 */
fun installDeckPlatformCapabilities() {
    PlatformCapabilitiesRegistry.register { defaultPlatformCapabilities() }
}
