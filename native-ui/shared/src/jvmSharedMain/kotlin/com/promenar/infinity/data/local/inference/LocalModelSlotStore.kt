package com.promenar.infinity.data.local.inference

import com.promenar.infinity.platform.KeyValueStore

/**
 * 持久化本地推理三个槽位（主生成器、嵌入、重排序）上次成功加载的模型路径。
 * 属于设备本机状态，自动恢复和空闲卸载由独立的偏好控制。
 */
internal class LocalModelSlotStore(
    private val settingsStore: KeyValueStore,
    private val legacyProviderStore: KeyValueStore? = null,
) {
    fun readSlotPath(slot: SlotType): String? {
        val current = settingsStore.getString(keyFor(slot), null)?.takeIf { it.isNotBlank() }
        if (current != null || slot != SlotType.MAIN) return current
        return legacyProviderStore?.getString(KEY_MAIN_MODEL, null)?.takeIf { it.isNotBlank() }
    }

    fun readAllSlotPaths(): Map<SlotType, String> = buildMap {
        SlotType.entries.forEach { slot ->
            readSlotPath(slot)?.let { put(slot, it) }
        }
    }

    fun readAutoLoadOnStartup(): Boolean = settingsStore.getBoolean(KEY_LOCAL_AUTO_LOAD_ON_STARTUP, false)

    fun writeAutoLoadOnStartup(enabled: Boolean) {
        settingsStore.edit { putBoolean(KEY_LOCAL_AUTO_LOAD_ON_STARTUP, enabled) }
    }

    fun readIdleUnloadTimeout(default: LocalIdleUnloadTimeout): LocalIdleUnloadTimeout {
        if (!settingsStore.contains(KEY_LOCAL_IDLE_UNLOAD_MINUTES)) return default
        return LocalIdleUnloadTimeout.fromStoredMinutes(
            settingsStore.getInt(KEY_LOCAL_IDLE_UNLOAD_MINUTES, default.minutes),
            default,
        )
    }

    fun writeIdleUnloadTimeout(timeout: LocalIdleUnloadTimeout) {
        settingsStore.edit { putInt(KEY_LOCAL_IDLE_UNLOAD_MINUTES, timeout.minutes) }
    }

    fun readRestorableSlotPaths(
        localModelsEnabled: Boolean,
        pinnedMainPath: String? = null,
        autoLoadOnStartup: Boolean = readAutoLoadOnStartup(),
        fileExists: (String) -> Boolean = { true },
    ): Map<SlotType, String> {
        if (!localModelsEnabled || !autoLoadOnStartup) return emptyMap()
        val saved = readAllSlotPaths()
        return buildMap {
            val mainCandidate = pinnedMainPath?.takeIf { it.isNotBlank() } ?: saved[SlotType.MAIN]
            if (mainCandidate != null && fileExists(mainCandidate)) {
                put(SlotType.MAIN, mainCandidate)
            }
            listOf(SlotType.EMBEDDING, SlotType.RERANK).forEach { slot ->
                val path = saved[slot]
                if (path != null && fileExists(path)) {
                    put(slot, path)
                }
            }
        }
    }

    fun saveSlotPath(slot: SlotType, modelPath: String) {
        if (modelPath.isBlank()) return
        settingsStore.edit { putString(keyFor(slot), modelPath) }
        if (slot == SlotType.MAIN) {
            legacyProviderStore?.edit { putString(KEY_MAIN_MODEL, modelPath) }
        }
    }

    fun clearSlot(slot: SlotType) {
        settingsStore.edit { remove(keyFor(slot)) }
        if (slot == SlotType.MAIN) {
            legacyProviderStore?.edit { remove(KEY_MAIN_MODEL) }
        }
    }

    fun clearModelPath(filePath: String) {
        if (filePath.isBlank()) return
        SlotType.entries.forEach { slot ->
            if (readSlotPath(slot) == filePath) {
                clearSlot(slot)
            }
        }
    }

    private fun keyFor(slot: SlotType): String = when (slot) {
        SlotType.MAIN -> KEY_MAIN_MODEL
        SlotType.EMBEDDING -> KEY_EMBEDDING_MODEL
        SlotType.RERANK -> KEY_RERANK_MODEL
    }

    companion object {
        const val KEY_LOCAL_AUTO_LOAD = "local_auto_load"
        const val KEY_LOCAL_AUTO_LOAD_ON_STARTUP = "local_auto_load_on_startup"
        const val KEY_LOCAL_IDLE_UNLOAD_MINUTES = "local_idle_unload_minutes"
        const val KEY_MAIN_MODEL = "last_local_model"
        const val KEY_EMBEDDING_MODEL = "last_local_embedding_model"
        const val KEY_RERANK_MODEL = "last_local_rerank_model"
    }
}
