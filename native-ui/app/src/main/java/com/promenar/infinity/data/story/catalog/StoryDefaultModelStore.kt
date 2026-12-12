package com.promenar.infinity.data.story.catalog

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StoryDefaultModels(
    val chatModelId: String? = null,
    val speechModelId: String? = null,
    val portraitDisplayMode: StoryPortraitDisplayMode = StoryPortraitDisplayMode.AMBIENT,
    val hostModelId: String? = null,
)

class StoryDefaultModelStore(private val preferences: SharedPreferences) {
    private val lock = Any()
    private val models = MutableStateFlow(read())
    val state: StateFlow<StoryDefaultModels> = models.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == KEY_DEFAULT_CHAT_MODEL || key == KEY_DEFAULT_SPEECH_MODEL ||
            key == KEY_DEFAULT_PORTRAIT_MODE || key == KEY_DEFAULT_HOST_MODEL
        ) {
            synchronized(lock) { models.value = read() }
        }
    }.also(preferences::registerOnSharedPreferenceChangeListener)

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
        val editor = preferences.edit()
        if (modelId.isNullOrBlank()) editor.remove(key) else editor.putString(key, modelId)
        editor.apply()
        models.value = read()
    }

    companion object {
        const val KEY_DEFAULT_CHAT_MODEL = "theater_default_model"
        const val KEY_DEFAULT_PORTRAIT_MODE = "theater_default_portrait_mode"
        const val KEY_DEFAULT_SPEECH_MODEL = "theater_default_speech_model"
        const val KEY_DEFAULT_HOST_MODEL = "theater_default_host_model"
    }
}
