package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.utils.InfinityLogger
import java.io.FileNotFoundException

/**
 * 独立的本地推荐模型目录加载器（零 `models-dev.normalized.json` 依赖）。
 *
 * - Android：经 [PlatformAssets] 读取随 AAR 合并入宿主 APK 的 `model-catalog/local-model-recommendations.json`；
 * - 桌面端 / JVM 宿主测试：优先读取 [PlatformAssets]，当宿主未将其纳入主索引时自动回落至本模块打包的
 *   classpath 资源 `/infinity-local-llm/model-catalog/local-model-recommendations.json`；
 * - 运行时提供器：主应用可注册自身的运行时推荐目录合并结果以透出远端热更新，
 *   独立录音应用 Infinity Voice 则无需初始化庞大云端目录即可直接读取并按 [LocalModelPurpose.RECORDING_ORGANIZE] 过滤。
 */
object LocalModelRecommendationLoader {
    const val ASSET_PATH = "model-catalog/local-model-recommendations.json"
    const val CLASSPATH_RESOURCE = "infinity-local-llm/model-catalog/local-model-recommendations.json"
    private const val FALLBACK_CLASSPATH_RESOURCE = "model-catalog/local-model-recommendations.json"

    @Volatile
    private var runtimeProvider: (() -> List<LocalModelRecommendation>)? = null

    @Volatile
    private var cachedBundled: List<LocalModelRecommendation>? = null
    private val cacheLock = Any()

    /** 从指定 [PlatformAssets] 读取并解析本地推荐目录；若该资产源未包含条目则回退至模块内置 classpath 资源。 */
    fun load(assets: PlatformAssets): List<LocalModelRecommendation> {
        val text = try {
            assets.readText(ASSET_PATH)
        } catch (_: FileNotFoundException) {
            return loadFromClasspath()
        }
        return LocalModelRecommendation.fromJson(text)
    }

    /** 直接从本模块 classpath 资源读取内置本地推荐目录（桌面端与独立单测无需构造 [PlatformAssets]）。 */
    fun loadFromClasspath(
        classLoader: ClassLoader = LocalModelRecommendationLoader::class.java.classLoader,
    ): List<LocalModelRecommendation> {
        val stream = classLoader.getResourceAsStream(CLASSPATH_RESOURCE)
            ?: classLoader.getResourceAsStream(FALLBACK_CLASSPATH_RESOURCE)
            ?: LocalModelRecommendationLoader::class.java.getResourceAsStream("/$CLASSPATH_RESOURCE")
            ?: throw FileNotFoundException("缺少内置本地推荐模型目录资源：$CLASSPATH_RESOURCE")
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return LocalModelRecommendation.fromJson(text)
    }

    /** 安全读取内置本地推荐目录；失败时记录错误日志并返回空列表。 */
    fun loadOrEmpty(assets: PlatformAssets? = null): List<LocalModelRecommendation> =
        runCatching {
            if (assets != null) load(assets) else loadFromClasspath()
        }.getOrElse { error ->
            InfinityLogger.logError("local_model_catalog_load_failed", error)
            emptyList()
        }

    /** 按用途与可选平台读取兼容当前引擎版本的内置推荐清单（例如 [LocalModelPurpose.RECORDING_ORGANIZE]）。 */
    fun loadForPurpose(
        purpose: LocalModelPurpose,
        platform: LocalModelPlatform? = null,
        assets: PlatformAssets? = null,
    ): List<LocalModelRecommendation> =
        filterRecommendationsByPurpose(
            recommendations = if (assets != null) load(assets) else current(),
            purpose = purpose,
            platform = platform,
        )

    /** 使用平台资产初始化内置缓存，便于 Android 进程在不注册外部目录运行时时供安装器直接读取。 */
    fun initializeBundled(assets: PlatformAssets): List<LocalModelRecommendation> {
        val loaded = loadOrEmpty(assets)
        if (loaded.isNotEmpty()) {
            synchronized(cacheLock) {
                cachedBundled = loaded
            }
        }
        return loaded
    }

    /** 注册宿主运行时推荐清单提供器（用于透出远端签名目录热更新后的合并结果）。 */
    fun registerRuntimeProvider(provider: (() -> List<LocalModelRecommendation>)?) {
        runtimeProvider = provider
    }

    fun resetRuntimeProvider() {
        runtimeProvider = null
    }

    /**
     * 获取当前生效的推荐模型清单：
     * 已注册宿主运行时提供器且非空时优先返回（或直接尊重提供器结果），否则返回模块内置目录缓存。
     */
    fun current(assets: PlatformAssets? = null): List<LocalModelRecommendation> {
        runtimeProvider?.let { provider ->
            val provided = provider()
            if (provided.isNotEmpty()) return provided
        }
        cachedBundled?.let { return it }
        return synchronized(cacheLock) {
            cachedBundled ?: loadOrEmpty(assets).also { loaded ->
                if (loaded.isNotEmpty()) cachedBundled = loaded
            }
        }
    }

    /** 仅供测试清理内置缓存与运行时提供器。 */
    fun resetForTesting() {
        runtimeProvider = null
        synchronized(cacheLock) {
            cachedBundled = null
        }
    }
}
