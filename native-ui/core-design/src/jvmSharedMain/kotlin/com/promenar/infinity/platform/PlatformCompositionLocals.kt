package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf

// 平台基础契约位于 :core-platform；Compose 侧注入点集中于 :core-design，保持原包名与符号零破坏。

val LocalKeyValueStoreFactory = staticCompositionLocalOf<KeyValueStoreFactory> {
    error("尚未提供平台偏好工厂")
}

val LocalPlatformLifecycleBridge = staticCompositionLocalOf<PlatformLifecycleBridge> {
    error("尚未提供平台生命周期桥")
}

val LocalAppLocale = staticCompositionLocalOf { "system" }

val LocalPlatformLocaleController = staticCompositionLocalOf<PlatformLocaleController> {
    error("尚未提供平台语言控制器")
}

/**
 * 当前平台与宿主能力集；默认读取 [PlatformCapabilitiesRegistry.current]，
 * 使 Deck（经 `installDeckPlatformCapabilities()` 注册）与独立应用（如 Infinity Voice）共享同一 CompositionLocal。
 */
val LocalPlatformCapabilities = staticCompositionLocalOf { PlatformCapabilitiesRegistry.current() }
