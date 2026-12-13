package com.promenar.infinity.platform

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.security.SecretStore

// 类型别名保留 Android 既有调用签名。共享服务的主入口使用 Wave 0 平台端口。
expect abstract class LegacyContext
expect open class LegacyApplication
expect interface LegacyPreferences
expect abstract class LegacyImageUri {
    abstract override fun toString(): String
}

internal expect fun legacyPreferences(context: LegacyContext): KeyValueStoreFactory
internal expect fun legacyPreferences(application: LegacyApplication): KeyValueStoreFactory
internal expect fun legacyPaths(application: LegacyApplication): PlatformPaths
internal expect fun legacySecrets(application: LegacyApplication): SecretStore
internal expect fun LegacyPreferences.asKeyValueStore(name: String): KeyValueStore
internal expect fun legacyTokenUsageFactory(application: LegacyApplication): ViewModelProvider.Factory
