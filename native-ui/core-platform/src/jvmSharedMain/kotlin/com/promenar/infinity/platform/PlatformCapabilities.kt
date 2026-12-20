package com.promenar.infinity.platform

/** 能力表示当前制品范围，运行时权限仍由各平台服务核验。 */
data class PlatformCapabilities(
    val supportsLocalLinuxRuntime: Boolean = false,
    val supportsBuiltInTailscale: Boolean = false,
    val supportsBuiltInProxy: Boolean = false,
    val supportsVideoEditingFfmpeg: Boolean = false,
    val supportsLocalGgufInference: Boolean = false,
    val supportsDesktopPet: Boolean = false,
    val supportsComputerUse: Boolean = false,
    val supportsAppleContainer: Boolean = false,
    val supportsHaptics: Boolean = false,
    val supportsSystemDynamicColor: Boolean = false,
    val supportsCameraCapture: Boolean = false,
    val supportsAndroidForegroundService: Boolean = false,
    val supportsNativeMacWindowChrome: Boolean = false,
    val supportsSeatbeltShell: Boolean = false,
    val supportsBuiltInBrowser: Boolean = true,
    val supportsWkWebViewBrowser: Boolean = false,
    val supportsLocalStdioMcp: Boolean = false,
    val supportsSystemBackGesture: Boolean = false,
    val isDesktop: Boolean = false,
)

/** 宿主应用提供完整能力集；每次读取时调用，可反映运行期分发开关。 */
fun interface PlatformCapabilitiesProvider {
    fun capabilities(): PlatformCapabilities
}

/**
 * 进程级能力注册表。
 *
 * - 宿主（Infinity Deck、Infinity Voice）在应用启动时注册自己的提供器，覆盖平台基线；
 * - 未注册时返回 [PlatformCapabilitiesBaseline]，只声明平台硬件与系统层面的事实，不声明任何产品功能；
 * - 注册表不依赖任何宿主构建信息，底座模块与业务分发配置互不耦合。
 */
object PlatformCapabilitiesRegistry {
    @Volatile
    private var provider: PlatformCapabilitiesProvider? = null

    private val discoveredProvider: PlatformCapabilitiesProvider? by lazy {
        val loader = PlatformCapabilitiesProvider::class.java.classLoader
        runCatching {
            java.util.ServiceLoader.load(PlatformCapabilitiesProvider::class.java, loader).firstOrNull()
        }.getOrNull() ?: runCatching {
            Class.forName("com.promenar.infinity.platform.HostPlatformCapabilitiesProvider", true, loader)
                .getDeclaredConstructor()
                .newInstance() as? PlatformCapabilitiesProvider
        }.getOrNull()
    }

    /** 注册或替换宿主能力提供器；重复注册以最后一次为准。 */
    fun register(provider: PlatformCapabilitiesProvider) {
        this.provider = provider
    }

    /** 返回当前生效的能力集：已注册提供器优先，其次自动发现宿主 SPI 提供器，否则回落到平台基线。 */
    fun current(): PlatformCapabilities =
        (provider ?: discoveredProvider)?.capabilities() ?: PlatformCapabilitiesBaseline.capabilities()

    /** 是否已有宿主注册提供器。 */
    val isRegistered: Boolean get() = provider != null

    /** 仅供测试恢复初始状态。 */
    fun resetForTesting() {
        provider = null
    }
}

/** 平台基线能力：只包含与具体产品无关的系统事实（触感、动态取色、相机、返回手势、桌面形态等）。 */
expect object PlatformCapabilitiesBaseline {
    fun capabilities(): PlatformCapabilities
}
