package com.promenar.infinity.data.story.catalog

import android.content.SharedPreferences
import com.promenar.infinity.platform.asKeyValueStore

fun StoryDefaultModelStore(preferences: SharedPreferences): StoryDefaultModelStore = StoryDefaultModelStore(
    preferences.asKeyValueStore(StoryDefaultModelStore.PREFERENCES_NAME),
) { refresh ->
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (StoryDefaultModelStore.observes(key)) refresh()
    }
    preferences.registerOnSharedPreferenceChangeListener(listener)
    AutoCloseable { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
}
