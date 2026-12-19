package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf

// 平台契约已迁入 :core-platform（零 Compose）；Compose 注入点保留在 :shared，包名与符号名不变。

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
