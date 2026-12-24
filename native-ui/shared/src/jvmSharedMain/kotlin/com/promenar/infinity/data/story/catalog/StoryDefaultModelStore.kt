package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class StoryDefaultModelStore internal constructor(
    private val preferences: KeyValueStore,
    observe: ((() -> Unit) -> AutoCloseable)?,
) : AutoCloseable {
    constructor(preferences: KeyValueStore) : this(preferences, null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val models = MutableStateFlow(read())
    val state: StateFlow<StoryDefaultModels> = models.asStateFlow()

    private val subscription = if (observe != null) observe(::refresh) else {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.observeKeys().collect { key ->
                if (key == null || key in keys) refresh()
            }
        }
        null
    }

    private fun refresh() = synchronized(lock) { models.value = read() }

    override fun close() {
        subscription?.close()
        scope.cancel()
    }

    fun current(): StoryDefaultModels = read()

    fun setChatModelId(modelId: String?) = write(KEY_DEFAULT_CHAT_MODEL, modelId)

    fun setSpeechModelId(modelId: String?) = write(KEY_DEFAULT_SPEECH_MODEL, modelId)

    fun setHostModelId(modelId: String?) = write(KEY_DEFAULT_HOST_MODEL, modelId)

    fun setPortraitDisplayMode(mode: StoryPortraitDisplayMode) = write(KEY_DEFAULT_PORTRAIT_MODE, mode.key)

    fun setSceneBackdropMode(mode: StorySceneBackdropMode) = write(KEY_DEFAULT_SCENE_BACKDROP_MODE, mode.name)

    fun setSceneScrimLevel(level: StorySceneScrimLevel) = write(KEY_DEFAULT_SCENE_SCRIM_LEVEL, level.name)

    fun setOpaquePortraitScenePolicy(policy: StoryOpaquePortraitScenePolicy) = write(KEY_DEFAULT_OPAQUE_PORTRAIT_SCENE_POLICY, policy.name)

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T {
        val stored = preferences.getString(key, null)
        return enumValues<T>().firstOrNull { it.name == stored } ?: default
    }

    private fun read() = StoryDefaultModels(
        preferences.getString(KEY_DEFAULT_CHAT_MODEL, null)?.takeIf(String::isNotBlank),
        preferences.getString(KEY_DEFAULT_SPEECH_MODEL, null)?.takeIf(String::isNotBlank),
        StoryPortraitDisplayMode.fromKey(preferences.getString(KEY_DEFAULT_PORTRAIT_MODE, null)),
        hostModelId = preferences.getString(KEY_DEFAULT_HOST_MODEL, null)?.takeIf(String::isNotBlank),
        sceneBackdropMode = readEnum(KEY_DEFAULT_SCENE_BACKDROP_MODE, StorySceneBackdropMode.FULLSCREEN),
        sceneScrimLevel = readEnum(KEY_DEFAULT_SCENE_SCRIM_LEVEL, StorySceneScrimLevel.BALANCED),
        opaquePortraitScenePolicy = readEnum(KEY_DEFAULT_OPAQUE_PORTRAIT_SCENE_POLICY, StoryOpaquePortraitScenePolicy.SCENE_FIRST),
    )

    private fun write(key: String, modelId: String?) = synchronized(lock) {
        preferences.edit {
            if (modelId.isNullOrBlank()) remove(key) else putString(key, modelId)
        }
        models.value = read()
    }

    companion object {
        const val PREFERENCES_NAME = "infinity_settings"
        const val KEY_DEFAULT_CHAT_MODEL = "theater_default_model"
        const val KEY_DEFAULT_PORTRAIT_MODE = "theater_default_portrait_mode"
        const val KEY_DEFAULT_SPEECH_MODEL = "theater_default_speech_model"
        const val KEY_DEFAULT_HOST_MODEL = "theater_default_host_model"
        const val KEY_DEFAULT_SCENE_BACKDROP_MODE = "theater_default_scene_backdrop_mode"
        const val KEY_DEFAULT_SCENE_SCRIM_LEVEL = "theater_default_scene_scrim_level"
        const val KEY_DEFAULT_OPAQUE_PORTRAIT_SCENE_POLICY = "theater_default_opaque_portrait_scene_policy"
        private val keys = setOf(KEY_DEFAULT_CHAT_MODEL, KEY_DEFAULT_SPEECH_MODEL, KEY_DEFAULT_PORTRAIT_MODE,
            KEY_DEFAULT_HOST_MODEL, KEY_DEFAULT_SCENE_BACKDROP_MODE, KEY_DEFAULT_SCENE_SCRIM_LEVEL,
            KEY_DEFAULT_OPAQUE_PORTRAIT_SCENE_POLICY)
        internal fun observes(key: String?): Boolean = key == null || key in keys
    }
}
