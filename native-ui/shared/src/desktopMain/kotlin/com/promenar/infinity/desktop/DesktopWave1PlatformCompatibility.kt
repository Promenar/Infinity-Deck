package com.promenar.infinity.platform

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.desktop.DesktopPlatformServices

actual abstract class LegacyContext internal constructor(internal val services: DesktopPlatformServices)

actual open class LegacyApplication internal constructor(
    internal val services: DesktopPlatformServices,
    internal val secrets: SecretStore,
)

actual interface LegacyPreferences {
    fun store(name: String): KeyValueStore
}

actual abstract class LegacyImageUri {
    internal abstract val file: java.io.File
    actual abstract override fun toString(): String
}

internal actual fun legacyPreferences(context: LegacyContext): KeyValueStoreFactory = context.services.preferences

internal actual fun legacyPreferences(application: LegacyApplication): KeyValueStoreFactory =
    application.services.preferences

internal actual fun legacyPaths(application: LegacyApplication): PlatformPaths = application.services.paths

internal actual fun legacySecrets(application: LegacyApplication): SecretStore = application.secrets

internal actual fun LegacyPreferences.asKeyValueStore(name: String): KeyValueStore = store(name)

internal actual fun legacyTokenUsageFactory(application: LegacyApplication): ViewModelProvider.Factory =
    viewModelFactory { initializer { application.services.tokenUsageViewModel() } }
