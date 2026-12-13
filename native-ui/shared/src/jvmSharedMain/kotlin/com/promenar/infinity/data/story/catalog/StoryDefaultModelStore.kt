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

    private fun read() = StoryDefaultModels(
        preferences.getString(KEY_DEFAULT_CHAT_MODEL, null)?.takeIf(String::isNotBlank),
        preferences.getString(KEY_DEFAULT_SPEECH_MODEL, null)?.takeIf(String::isNotBlank),
        StoryPortraitDisplayMode.fromKey(preferences.getString(KEY_DEFAULT_PORTRAIT_MODE, null)),
        hostModelId = preferences.getString(KEY_DEFAULT_HOST_MODEL, null)?.takeIf(String::isNotBlank),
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
        private val keys = setOf(KEY_DEFAULT_CHAT_MODEL, KEY_DEFAULT_SPEECH_MODEL, KEY_DEFAULT_PORTRAIT_MODE, KEY_DEFAULT_HOST_MODEL)
        internal fun observes(key: String?): Boolean = key == null || key in keys
    }
}
