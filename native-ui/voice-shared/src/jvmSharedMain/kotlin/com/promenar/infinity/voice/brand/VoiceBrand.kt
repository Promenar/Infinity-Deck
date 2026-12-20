package com.promenar.infinity.voice.brand

import com.promenar.infinity.data.sync.realtime.discovery.VOICE_REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import java.util.Properties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Infinity Voice 双端品牌、深链、局域网发现与配对协议配置。
 *
 * 默认值与仓库根 `native-ui/voice-brand.properties` 严格对齐，允许 Android `BuildConfig`
 * 或 macOS Desktop 系统属性在宿主启动期按需覆盖。
 */
@Serializable
public data class VoiceBrandConfig(
    val displayName: String = DEFAULT_DISPLAY_NAME,
    val applicationId: String = DEFAULT_APPLICATION_ID,
    val bundleId: String = DEFAULT_BUNDLE_ID,
    val deepLinkScheme: String = DEFAULT_DEEP_LINK_SCHEME,
    val openAction: String = DEFAULT_OPEN_ACTION,
    val openUri: String = "$deepLinkScheme://recording",
    val mdnsServiceType: String = VOICE_REALTIME_SYNC_SERVICE_TYPE,
    val pairingQrPrefix: String = RealtimePairingQrPayload.VOICE_PREFIX,
    val versionName: String = DEFAULT_VERSION_NAME,
    val versionCode: Int = DEFAULT_VERSION_CODE,
    val desktopPackageVersion: String = DEFAULT_DESKTOP_PACKAGE_VERSION,
) {
    init {
        require(displayName.isNotBlank()) { "品牌显示名称不能为空" }
        require(applicationId.isNotBlank()) { "应用包名不能为空" }
        require(bundleId.isNotBlank()) { "桌面 Bundle 标识不能为空" }
        require(deepLinkScheme.isNotBlank()) { "深链协议头不能为空" }
        require(openAction.isNotBlank()) { "打开录音 Action 不能为空" }
        require(openUri.isNotBlank()) { "打开录音深链 URI 不能为空" }
        require(mdnsServiceType.endsWith("._tcp.local.")) { "mDNS 服务类型须以 ._tcp.local. 结尾" }
        require(pairingQrPrefix.endsWith("/")) { "二维码配对协议前缀须以 / 结尾" }
        require(versionCode > 0) { "版本号整数须为正数" }
    }

    /** 转换为 `:core-recording` 宿主品牌契约。 */
    public fun toRecordingBrandConfig(): RecordingBrandConfig = RecordingBrandConfig(
        displayName = displayName,
        deepLinkScheme = deepLinkScheme,
        openAction = openAction,
    )

    /** 按非空键值覆盖当前品牌配置，供宿主从 `BuildConfig` 或系统属性注入。 */
    public fun withOverrides(overrides: Map<String, String?>): VoiceBrandConfig {
        fun pick(key: String, fallback: String): String =
            overrides[key]?.trim()?.takeIf(String::isNotEmpty) ?: fallback

        val nextScheme = pick(PROP_DEEP_LINK_SCHEME, deepLinkScheme)
        val defaultOpenUriForCurrent = "$deepLinkScheme://recording"
        val resolvedOpenUri = overrides[PROP_OPEN_URI]?.trim()?.takeIf(String::isNotEmpty)
            ?: if (openUri == defaultOpenUriForCurrent) "$nextScheme://recording" else openUri
        val resolvedVersionCode = overrides[PROP_VERSION_CODE]?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            ?: versionCode

        return copy(
            displayName = pick(PROP_DISPLAY_NAME, displayName),
            applicationId = pick(PROP_APPLICATION_ID, applicationId),
            bundleId = pick(PROP_BUNDLE_ID, bundleId),
            deepLinkScheme = nextScheme,
            openAction = pick(PROP_OPEN_ACTION, openAction),
            openUri = resolvedOpenUri,
            mdnsServiceType = pick(PROP_SYNC_SERVICE_TYPE, mdnsServiceType),
            pairingQrPrefix = pick(PROP_PAIRING_QR_PREFIX, pairingQrPrefix),
            versionName = pick(PROP_VERSION_NAME, versionName),
            versionCode = resolvedVersionCode,
            desktopPackageVersion = pick(PROP_DESKTOP_PACKAGE_VERSION, desktopPackageVersion),
        )
    }

    public companion object {
        public const val DEFAULT_DISPLAY_NAME: String = "Infinity Voice"
        public const val DEFAULT_APPLICATION_ID: String = "com.promenar.infinity.voice"
        public const val DEFAULT_BUNDLE_ID: String = "com.promenar.infinity.voice"
        public const val DEFAULT_DEEP_LINK_SCHEME: String = "infinityvoice"
        public const val DEFAULT_OPEN_ACTION: String = "com.promenar.infinity.voice.action.OPEN_RECORDING"
        public const val DEFAULT_OPEN_URI: String = "infinityvoice://recording"
        public const val DEFAULT_VERSION_NAME: String = "0.1.0-beta"
        public const val DEFAULT_VERSION_CODE: Int = 1
        public const val DEFAULT_DESKTOP_PACKAGE_VERSION: String = "1.0.1"

        public const val PROP_DISPLAY_NAME: String = "voice.displayName"
        public const val PROP_APPLICATION_ID: String = "voice.applicationId"
        public const val PROP_BUNDLE_ID: String = "voice.bundleId"
        public const val PROP_DEEP_LINK_SCHEME: String = "voice.deepLinkScheme"
        public const val PROP_OPEN_ACTION: String = "voice.openAction"
        public const val PROP_OPEN_URI: String = "voice.openUri"
        public const val PROP_SYNC_SERVICE_TYPE: String = "voice.syncServiceType"
        public const val PROP_PAIRING_QR_PREFIX: String = "voice.pairingQrPrefix"
        public const val PROP_VERSION_NAME: String = "voice.versionName"
        public const val PROP_VERSION_CODE: String = "voice.versionCode"
        public const val PROP_DESKTOP_PACKAGE_VERSION: String = "voice.desktopPackageVersion"

        public val Default: VoiceBrandConfig = VoiceBrandConfig()

        public fun fromProperties(
            properties: Properties,
            base: VoiceBrandConfig = Default,
        ): VoiceBrandConfig {
            val map = buildMap {
                for (name in properties.stringPropertyNames()) {
                    put(name, properties.getProperty(name))
                }
            }
            return base.withOverrides(map)
        }

        public fun fromSystemProperties(base: VoiceBrandConfig = Default): VoiceBrandConfig {
            val keys = listOf(
                PROP_DISPLAY_NAME,
                PROP_APPLICATION_ID,
                PROP_BUNDLE_ID,
                PROP_DEEP_LINK_SCHEME,
                PROP_OPEN_ACTION,
                PROP_OPEN_URI,
                PROP_SYNC_SERVICE_TYPE,
                PROP_PAIRING_QR_PREFIX,
                PROP_VERSION_NAME,
                PROP_VERSION_CODE,
                PROP_DESKTOP_PACKAGE_VERSION,
            )
            return base.withOverrides(keys.associateWith { key -> System.getProperty(key) })
        }
    }
}

/** 首次引导中用户选定的 AI 整理工作模式。 */
@Serializable
public enum class VoiceOnboardingAiMode {
    UNCONFIGURED,
    LOCAL_OFFLINE,
    CLOUD_BYOK,
    TRANSCRIPT_ONLY,
}

/** Infinity Voice 两步极简引导状态快照。 */
@Serializable
public data class VoiceOnboardingState(
    val completed: Boolean = false,
    val offlineModelDownloadSkipped: Boolean = false,
    val aiModeConfigured: Boolean = false,
    val aiMode: VoiceOnboardingAiMode = VoiceOnboardingAiMode.UNCONFIGURED,
)

/**
 * 基于 `KeyValueStore("voice_onboarding")` 持久化 Infinity Voice 两步极简引导状态：
 * 第 1 步：离线识别模型准备（允许跳过并稍后在离线模型中心下载）；
 * 第 2 步：AI 整理模式选择（端侧 GGUF / 云端 BYOK / 仅转写暂不启用 AI）。
 */
public class VoiceOnboardingStore(
    private val store: KeyValueStore,
) {
    public constructor(preferences: KeyValueStoreFactory) : this(preferences.open(NAMESPACE))

    private val lock = Any()
    private val _state = MutableStateFlow(readFromStore())
    public val state: StateFlow<VoiceOnboardingState> = _state.asStateFlow()

    public fun current(): VoiceOnboardingState = _state.value

    public fun markOfflineModelDownloadSkipped(skipped: Boolean = true): VoiceOnboardingState =
        update { it.copy(offlineModelDownloadSkipped = skipped) }

    public fun markAiModeConfigured(
        mode: VoiceOnboardingAiMode = VoiceOnboardingAiMode.LOCAL_OFFLINE,
        configured: Boolean = mode != VoiceOnboardingAiMode.UNCONFIGURED,
    ): VoiceOnboardingState = update {
        it.copy(
            aiModeConfigured = configured,
            aiMode = if (configured) mode else VoiceOnboardingAiMode.UNCONFIGURED,
        )
    }

    public fun markCompleted(completed: Boolean = true): VoiceOnboardingState =
        update { it.copy(completed = completed) }

    public fun completeWith(
        offlineModelDownloadSkipped: Boolean = current().offlineModelDownloadSkipped,
        aiMode: VoiceOnboardingAiMode = current().aiMode,
    ): VoiceOnboardingState = update {
        VoiceOnboardingState(
            completed = true,
            offlineModelDownloadSkipped = offlineModelDownloadSkipped,
            aiModeConfigured = aiMode != VoiceOnboardingAiMode.UNCONFIGURED,
            aiMode = aiMode,
        )
    }

    public fun restore(snapshot: VoiceOnboardingState): VoiceOnboardingState =
        update { snapshot }

    public fun reset(): VoiceOnboardingState =
        update { VoiceOnboardingState() }

    public fun update(transform: (VoiceOnboardingState) -> VoiceOnboardingState): VoiceOnboardingState =
        synchronized(lock) {
            val next = transform(_state.value)
            writeToStore(next)
            _state.value = next
            next
        }

    private fun readFromStore(): VoiceOnboardingState {
        val rawMode = store.getString(KEY_AI_MODE, null)
        val parsedMode = VoiceOnboardingAiMode.entries.firstOrNull { it.name == rawMode }
            ?: VoiceOnboardingAiMode.UNCONFIGURED
        val configured = store.getBoolean(
            KEY_AI_MODE_CONFIGURED,
            parsedMode != VoiceOnboardingAiMode.UNCONFIGURED,
        )
        return VoiceOnboardingState(
            completed = store.getBoolean(KEY_COMPLETED, false),
            offlineModelDownloadSkipped = store.getBoolean(KEY_SKIPPED_OFFLINE_MODELS, false),
            aiModeConfigured = configured,
            aiMode = if (configured) parsedMode else VoiceOnboardingAiMode.UNCONFIGURED,
        )
    }

    private fun writeToStore(value: VoiceOnboardingState) {
        store.edit(commit = true) {
            putBoolean(KEY_COMPLETED, value.completed)
            putBoolean(KEY_SKIPPED_OFFLINE_MODELS, value.offlineModelDownloadSkipped)
            putBoolean(KEY_AI_MODE_CONFIGURED, value.aiModeConfigured)
            putString(KEY_AI_MODE, value.aiMode.name)
        }
    }

    public companion object {
        public const val NAMESPACE: String = "voice_onboarding"
        private const val KEY_COMPLETED = "completed"
        private const val KEY_SKIPPED_OFFLINE_MODELS = "offline_model_download_skipped"
        private const val KEY_AI_MODE_CONFIGURED = "ai_mode_configured"
        private const val KEY_AI_MODE = "ai_mode"
    }
}
