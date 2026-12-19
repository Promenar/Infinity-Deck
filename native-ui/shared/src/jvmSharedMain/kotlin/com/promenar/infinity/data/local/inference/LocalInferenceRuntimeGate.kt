package com.promenar.infinity.data.local.inference

/**
 * 将宿主构建/运行时能力与已恢复的用户偏好分离，防止不含本地推理原生库的变体或独立应用进入本地加载链。
 */
class LocalInferenceRuntimeGate(
    private val availabilityProvider: () -> Boolean = ::currentDefaultAvailability,
) {
    constructor(isAvailable: Boolean) : this(availabilityProvider = { isAvailable })

    val isAvailable: Boolean
        get() = availabilityProvider()

    /**
     * 仅在当前构建包含本地推理能力时创建依赖。
     *
     * [factory] 保持惰性，避免无本地原生库的发行变体在构造远程能力时触发本地引擎门禁。
     */
    fun <T> createIfAvailable(factory: () -> T): T? =
        if (isAvailable) factory() else null

    fun startupModelPath(
        localModelsEnabled: Boolean,
        autoLoadEnabled: Boolean,
        persistedModelPath: String?,
    ): String? = persistedModelPath?.takeIf {
        isAvailable && localModelsEnabled && autoLoadEnabled && it.isNotBlank()
    }

    fun requireAvailable() {
        check(isAvailable) { "当前发行版本不包含本地推理能力" }
    }

    companion object {
        @Volatile
        private var configuredAvailabilityProvider: (() -> Boolean)? = null

        internal fun currentDefaultAvailability(): Boolean =
            configuredAvailabilityProvider?.invoke() ?: LocalInferenceRuntimePlatform.defaultAvailable()

        /**
         * 供独立宿主（如不含本地 LLM 的独立应用或 `:core-local-llm` 消费者）统一注入默认门控开关，
         * 无需直引主应用 `BuildConfig`。
         */
        fun configureDefault(isAvailable: Boolean) {
            configuredAvailabilityProvider = { isAvailable }
        }

        fun configureDefault(provider: () -> Boolean) {
            configuredAvailabilityProvider = provider
        }

        fun resetDefault() {
            configuredAvailabilityProvider = null
        }

        fun of(isAvailable: Boolean): LocalInferenceRuntimeGate =
            LocalInferenceRuntimeGate(isAvailable)

        fun of(provider: () -> Boolean): LocalInferenceRuntimeGate =
            LocalInferenceRuntimeGate(provider)

        fun enabled(): LocalInferenceRuntimeGate = LocalInferenceRuntimeGate(true)

        fun disabled(): LocalInferenceRuntimeGate = LocalInferenceRuntimeGate(false)

        fun fromBuildConfig(): LocalInferenceRuntimeGate =
            LocalInferenceRuntimeGate(::currentDefaultAvailability)

        fun fromBuildConfig(
            buildConfigAvailable: Boolean,
            supportedAbi: Boolean = LocalInferenceRuntimePlatform.isSupportedAbi(),
        ): LocalInferenceRuntimeGate =
            LocalInferenceRuntimeGate(buildConfigAvailable && supportedAbi)

        fun fromBuildConfig(provider: () -> Boolean): LocalInferenceRuntimeGate =
            LocalInferenceRuntimeGate(provider)
    }
}

internal expect object LocalInferenceRuntimePlatform {
    fun isSupportedAbi(): Boolean
    fun defaultAvailable(): Boolean
}
