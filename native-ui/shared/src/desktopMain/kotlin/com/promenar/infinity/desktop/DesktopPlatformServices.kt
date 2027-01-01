package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.SessionHeaderIdentityStore
import com.promenar.infinity.data.local.SessionHeaderPreferences
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.queue.MediaUsageRepository
import com.promenar.infinity.data.model.catalog.CatalogEnvelopeVerifier
import com.promenar.infinity.data.model.catalog.CatalogTransport
import com.promenar.infinity.data.model.catalog.ModelCatalogCache
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelCatalogUpdater
import com.promenar.infinity.data.model.catalog.ModelMetadataResolver
import com.promenar.infinity.data.model.catalog.PagesCatalogTransport
import com.promenar.infinity.data.model.catalog.catalogPublicKeys
import com.promenar.infinity.data.rag.PreferencesKgUsageStore
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ModelRequestTimeouts
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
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
import com.promenar.infinity.utils.InfinityLogger
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** Wave 1 服务使用应用图持有的数据库和凭据存储。 */
class DesktopPlatformServices internal constructor(
    appPaths: DesktopAppPaths,
    database: InfinityDatabase,
    secretStore: SecretStore,
    val paths: DesktopPlatformPaths = DesktopPlatformPaths(appPaths),
    val assets: DesktopPlatformAssets = DesktopPlatformAssets(),
    val preferences: DesktopKeyValueStoreFactory = DesktopKeyValueStoreFactory(paths.prefsDir),
    installGlobalTimeouts: Boolean = true,
    autoCheckModelCatalog: Boolean = installGlobalTimeouts,
    catalogTransport: CatalogTransport = PagesCatalogTransport(),
    catalogVerifier: CatalogEnvelopeVerifier = CatalogEnvelopeVerifier(catalogPublicKeys()),
    catalogClock: () -> Long = System::currentTimeMillis,
    localRuntimeSlot: (() -> SlotState?)? = null,
    localRuntimeEnabled: () -> Boolean = { false },
    localRuntimeStoredModels: (() -> List<StoredModel>)? = null,
    localRuntimeOverrides: () -> Map<String, LocalModelOverride> = { emptyMap() },
    private val deferStartupWork: Boolean = false,
) : AutoCloseable {
    private val settings = preferences.open(LocaleStore.PREFERENCES_NAME)

    val localeStore = LocaleStore(settings)
    val localeController = DesktopPlatformLocaleController(settings)
    val developerModeStore = DeveloperModeStore(settings)
    val avatarStore = AvatarStore(avatarDirectory(paths))
    val wallpaperAssetStore = WallpaperAssetStore(paths, DesktopWallpaperImageCodec)
    val diagnosticsExporter = DesktopDiagnosticsExporter(database)

    @Volatile
    private var resolver: ModelMetadataResolver = run {
        // 与 Android 端 InfinityApplication 保持一致：桌面启动时初始化全局 ModelCatalogRuntime，
        // 确保 DefaultModelsScreen / ModelPicker / ModelEditor / 费用聚合等全部共享消费者都读到完整目录。
        ModelCatalogRuntime.initialize(assets)
        ModelCatalogRuntime.resolver
    }

    val providerManager = ProviderManager.create(preferences, secretStore) { resolver }
    val providerRepository = ProviderRepository(providerManager)
    val onboardingStateStore = OnboardingStateStore(preferences, linuxOffered = false)
    private val catalogSchedule = preferences.open("catalog_update_schedule")
    val modelCatalogUpdater = ModelCatalogUpdater(
        cache = ModelCatalogCache(paths.noBackupFilesDir.resolve("model-catalog"), catalogVerifier),
        verifier = catalogVerifier,
        transport = catalogTransport,
        lastCheckedAt = { catalogSchedule.getLong("checkedAt", 0) },
        markCheckedAt = { catalogSchedule.edit().putLong("checkedAt", it).apply() },
        onInstalled = { catalog ->
            if (installGlobalTimeouts) {
                ModelCatalogRuntime.installPublished(catalog)
                resolver = ModelCatalogRuntime.resolver
            } else {
                resolver = ModelCatalogRuntime.resolverForPublished(catalog)
            }
            providerManager.refreshCatalogMetadata()
        },
        clock = catalogClock,
    )

    private val deferredWorkStarted = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val autoCheckCatalogOnStartup = autoCheckModelCatalog
    private val catalogScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    @Volatile private var catalogStartupCheck: Job? = null

    init {
        // 协议层的长连接在发起请求时读取最新超时设置。
        val timeouts = providerManager.modelTimeouts
        if (installGlobalTimeouts) ModelRequestTimeouts.install { timeouts.value }
        if (!deferStartupWork) {
            runBlocking(Dispatchers.IO) { modelCatalogUpdater.loadCached() }
            launchCatalogStartupCheckIfNeeded()
        }
    }

    private fun launchCatalogStartupCheckIfNeeded() {
        if (closed.get() || !autoCheckCatalogOnStartup || catalogStartupCheck != null) return
        val job = catalogScope.launch {
            try {
                if (closed.get()) return@launch
                modelCatalogUpdater.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("DesktopModelCatalogStartup", failure)
            }
        }
        catalogStartupCheck = job
        if (closed.get()) job.cancel()
    }

    /** 窗后 Stage 2 调用：异步载入本地目录缓存并启动后台节流检查。 */
    internal suspend fun startDeferredWork() {
        if (closed.get() || !deferredWorkStarted.compareAndSet(false, true)) return
        if (deferStartupWork) {
            withContext(Dispatchers.IO) {
                if (!closed.get()) runCatching { modelCatalogUpdater.loadCached() }
            }
            launchCatalogStartupCheckIfNeeded()
        }
    }

    val sessionHeaders = SessionHeaderPreferences(settings)
    private val sessionIdentities = SessionHeaderIdentityStore(paths.noBackupFilesDir.resolve("session_headers"))
    private val defaultProviderRequestRouter = DefaultProviderRequestRouter(
        providerManager,
        sessionIdentifier = sessionIdentities::identifier,
        sessionHeaderPreferences = sessionHeaders,
        localRuntimeSlot = localRuntimeSlot,
        localRuntimeEnabled = localRuntimeEnabled,
    )
    val providerRequestRouter: ProviderRequestRouter = if (localRuntimeStoredModels == null) {
        defaultProviderRequestRouter
    } else {
        object : ProviderRequestRouter by defaultProviderRequestRouter {
            override fun resolve(modelId: String): ProviderResolution = resolve(modelId, false)

            override fun resolve(modelId: String, allowDisabledModel: Boolean): ProviderResolution =
                LocalSessionModelBridge.withRuntime(
                    slotReader = { localRuntimeSlot?.invoke() },
                    enabledReader = localRuntimeEnabled,
                    storedModelsReader = localRuntimeStoredModels,
                    overridesReader = localRuntimeOverrides,
                ) {
                    defaultProviderRequestRouter.resolve(modelId, allowDisabledModel)
                }
        }
    }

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

    fun providerSettingsViewModel(remoteHeaderChanges: kotlinx.coroutines.flow.Flow<Long>? = null) = ProviderSettingsViewModel(
        providerManager, sessionHeaders, { modelCatalogUpdater }, requestRouter = { providerRequestRouter },
        remoteHeaderChanges = remoteHeaderChanges,
    )

    fun userProfileSettingsViewModel(
        remoteChanges: kotlinx.coroutines.flow.Flow<Long>? = null,
        defaultName: () -> String,
    ) =
        UserProfileSettingsViewModel(settings, defaultName, avatarStore, remoteChanges)

    fun tokenUsageViewModel() = TokenUsageViewModel(
        tokenStatsRepository,
        mediaUsageRepository,
        providerManager,
        usageAggregator = { usageMonitorAggregator },
    )

    internal suspend fun reloadAfterRestore() {
        modelCatalogUpdater.loadCached()
        ProviderConfigurationRevision.publishMutation {
            providerManager.refreshAll()
            providerManager.refreshCatalogMetadata()
        }
        localeController.applyLanguage(localeStore.read())
        developerModeStore.setEnabled(settings.getBoolean(DeveloperModeStore.KEY_ENABLED, false))
        developerModeStore.setAdbBridgeEnabled(settings.getBoolean(DeveloperModeStore.KEY_ADB_BRIDGE_ENABLED, true))
    }

    override fun close() {
        closed.set(true)
        runBlocking { catalogStartupCheck?.cancelAndJoin() }
        catalogScope.coroutineContext[Job]?.cancel()
        providerManager.close()
    }

    internal companion object {
        // v3 恢复独立替换头像和立绘根目录，两个事务不能共享旧桌面立绘目录。
        fun avatarDirectory(paths: DesktopPlatformPaths) = paths.filesDir.resolve("avatars")
    }
}
