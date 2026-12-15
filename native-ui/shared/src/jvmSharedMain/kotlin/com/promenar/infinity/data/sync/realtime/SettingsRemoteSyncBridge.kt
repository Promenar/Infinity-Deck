package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.manager.ProviderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** 将平台投影和提供商缓存发布放在同一写入边界。 */
internal class SettingsRemoteSyncBridge(
    private val providers: ProviderManager,
    private val applyRecordingLibrary: suspend (String, String?) -> Unit = { _, _ -> },
) {
    private val generations = MutableStateFlow<Map<String, Long>>(emptyMap())

    fun changes(namespace: String) = generations.map { it[namespace] ?: 0L }.distinctUntilChanged()

    suspend fun applySettings(
        keys: Map<String, Set<String>>,
        write: () -> Unit,
        readRecordingLibrary: (String) -> String?,
    ) {
        val namespaces = keys.keys
        val settings = keys["settings"].orEmpty()
        val reloadProviders = "provider" in namespaces || settings.any { key ->
            key.startsWith("extra_provider_") || key.startsWith("extra_providers_")
        }
        val reloadModels = reloadProviders || settings.any { key ->
            key.startsWith("model_info_") || key.startsWith("preset_") ||
                key.startsWith("media_channel_order_") || key.startsWith("model_timeout_") ||
                key in modelListKeys
        }
        val sessionHeadersChanged = settings.any { it.startsWith("session_header_") }
        if (reloadProviders || reloadModels || sessionHeadersChanged || "rag" in namespaces) {
            providers.applyRemoteConfiguration(reloadProviders, reloadModels, write)
        } else {
            write()
        }
        namespaces.filter { it in recordingNamespaces }.forEach { namespace ->
            applyRecordingLibrary(namespace, readRecordingLibrary(namespace))
        }
        val changed = buildSet {
            addAll(namespaces)
            if (sessionHeadersChanged) add("settings/session-headers")
            if ("language" in settings) add("settings/language")
            if ("haptic_enabled" in settings) add("settings/haptics")
            if (settings.any { it.startsWith("pet_") }) add("settings/pet")
            if (settings.any { it == "agent_skills_enabled" || it.startsWith("skill_store_") }) add("settings/skills")
        }
        generations.update { previous ->
            previous + changed.associateWith { (previous[it] ?: 0L) + 1L }
        }
    }

    fun applyCredentials(write: () -> Unit) =
        providers.applyRemoteConfiguration(reloadProviders = true, reloadModels = false, write = write)

    companion object {
        private val recordingNamespaces = setOf("recording_hotwords", "recording_voiceprints")
        private val modelListKeys = setOf(
            "all_models", "enabled_models", "all_models_order", "custom_model_pricing_overrides",
        )
    }
}
