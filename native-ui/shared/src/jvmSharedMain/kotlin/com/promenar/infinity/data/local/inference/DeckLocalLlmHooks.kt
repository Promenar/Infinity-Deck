package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.CatalogEnvelopeVerifier
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.PublishedModelCatalog
import com.promenar.infinity.data.proxy.BuiltInProxyRouting
import com.promenar.infinity.data.proxy.InstalledBuiltInProxyRouting
import com.promenar.infinity.data.proxy.applyOptionalBuiltInProxy
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.platform.defaultPlatformCapabilities
import okhttp3.OkHttpClient

/**
 * Infinity Deck 启动阶段向 `:core-local-llm` 注册的宿主钩子：
 * 1. 构建变体本地推理可用性（侧载 / 桌面端 vs Play 发行版）；
 * 2. 合并远端热更新后的运行时推荐模型清单；
 * 3. 签名目录校验器的完整云端模型目录（[PublishedModelCatalog]）解析器；
 * 4. 模型下载器的按需内置代理客户端修饰钩子。
 */
fun installDeckLocalLlmHooks() {
    LocalInferenceRuntimeGate.registerHostBuildAvailability { AppBuildInfo.localInferenceAvailable }
    LocalModelRecommendationLoader.registerRuntimeProvider { ModelCatalogRuntime.localRecommendations }
    CatalogEnvelopeVerifier.registerDefaultPayloadParser { PublishedModelCatalog.fromJson(it) }
    ModelDownloader.registerDefaultClientDecorator { builder ->
        if (defaultPlatformCapabilities().supportsBuiltInProxy) {
            builder.applyOptionalBuiltInProxy(
                routing = { InstalledBuiltInProxyRouting.routing },
                publicTargetOnly = true,
            )
        }
    }
}

/** 保留 Deck 内置代理测试与调用方基于 [BuiltInProxyRouting] 构造下载客户端的兼容扩展。 */
internal fun ModelDownloader.Companion.createDefaultModelDownloadClient(
    builtInProxy: () -> BuiltInProxyRouting,
): OkHttpClient = createDefaultModelDownloadClient { builder ->
    builder.applyOptionalBuiltInProxy(routing = builtInProxy, publicTargetOnly = true)
}
