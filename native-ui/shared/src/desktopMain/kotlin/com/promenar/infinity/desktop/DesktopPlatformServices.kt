package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.SessionHeaderIdentityStore
import com.promenar.infinity.data.local.SessionHeaderPreferences
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.queue.MediaUsageRepository
import com.promenar.infinity.data.model.catalog.BundledModelCatalog
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelCatalogUpdater
import com.promenar.infinity.data.model.catalog.ModelMetadataResolver
import com.promenar.infinity.data.rag.PreferencesKgUsageStore
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ModelRequestTimeouts
import com.promenar.infinity.data.repository.ProviderRepository
import com.promenar.infinity.data.repository.RolledBackSummaryUsageStore
import com.promenar.infinity.data.repository.TokenStatsRepository
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.wallpaper.DesktopWallpaperImageCodec
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.DesktopPlatformLocaleController
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.ui.developer.DeveloperModeStore
import com.promenar.infinity.ui.settings.AvatarStore
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import com.promenar.infinity.ui.settings.TokenUsageViewModel
import com.promenar.infinity.ui.settings.UsageMonitorAggregator
import com.promenar.infinity.ui.settings.UserProfileSettingsViewModel
import com.promenar.infinity.util.LocaleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** Wave 1 服务使用应用图持有的数据库和凭据存储。 */
class DesktopPlatformServices internal constructor(
    appPaths: DesktopAppPaths,
    database: InfinityDatabase,
    secretStore: SecretStore,
) : AutoCloseable {
    val paths = DesktopPlatformPaths(appPaths)
    val assets = DesktopPlatformAssets()
    val preferences = DesktopKeyValueStoreFactory(paths.prefsDir)
    private val settings = preferences.open(LocaleStore.PREFERENCES_NAME)

    val localeStore = LocaleStore(settings)
    val localeController by lazy { DesktopPlatformLocaleController(settings) }
    val developerModeStore = DeveloperModeStore(settings)
    val avatarStore = AvatarStore(paths.avatarsDir)
    val wallpaperAssetStore = WallpaperAssetStore(paths, DesktopWallpaperImageCodec)
    val diagnosticsExporter = DesktopDiagnosticsExporter(database)

    @Volatile
    private var resolver: ModelMetadataResolver = ModelCatalogRuntime.resolverFor(BundledModelCatalog.load(assets))

    val providerManager = ProviderManager.create(preferences, secretStore) { resolver }
    val providerRepository = ProviderRepository(providerManager)
    val onboardingStateStore = OnboardingStateStore(preferences, linuxOffered = false)
    val modelCatalogUpdater = ModelCatalogUpdater.create(paths, preferences) { catalog ->
        resolver = ModelCatalogRuntime.resolverForPublished(catalog)
        providerManager.refreshCatalogMetadata()
    }

    init {
        // 协议层的长连接在发起请求时读取最新超时设置。
        val timeouts = providerManager.modelTimeouts
        ModelRequestTimeouts.install { timeouts.value }
        runBlocking(Dispatchers.IO) { modelCatalogUpdater.loadCached() }
    }

    val sessionHeaders = SessionHeaderPreferences(settings)
    private val sessionIdentities = SessionHeaderIdentityStore(paths.noBackupFilesDir.resolve("session_headers"))
    val providerRequestRouter = DefaultProviderRequestRouter(
        providerManager,
        sessionIdentifier = sessionIdentities::identifier,
        sessionHeaderPreferences = sessionHeaders,
    )

    val knowledgeUsageStore = PreferencesKgUsageStore(preferences.open("kg_usage"))
    val tokenStatsRepository = TokenStatsRepository(
        database.messageDao(),
        kgUsageStore = knowledgeUsageStore,
        rolledBackSummaryUsageStore = RolledBackSummaryUsageStore(settings),
        petUsageStore = PreferencesKgUsageStore(preferences.open("pet_usage")),
    )
    val mediaUsageRepository = MediaUsageRepository(database.mediaGenerationDao())

    /** 按调用时的提供商、目录和定价创建一致的聚合输入。 */
    val usageMonitorAggregator: UsageMonitorAggregator
        get() = UsageMonitorAggregator(
            providerManager.providerModels.value,
            providerManager.providers.value,
            providerManager.unsupportedProviders.value,
            providerManager.allCustomModelPricings(),
            resolver,
        )

    fun providerSettingsViewModel() = ProviderSettingsViewModel(
        providerManager, sessionHeaders, { modelCatalogUpdater }, requestRouter = { providerRequestRouter },
    )

    fun userProfileSettingsViewModel(defaultName: () -> String) =
        UserProfileSettingsViewModel(settings, defaultName, avatarStore)

    fun tokenUsageViewModel() = TokenUsageViewModel(
        tokenStatsRepository,
        mediaUsageRepository,
        providerManager,
        usageAggregator = { usageMonitorAggregator },
    )

    override fun close() = providerManager.close()
}
