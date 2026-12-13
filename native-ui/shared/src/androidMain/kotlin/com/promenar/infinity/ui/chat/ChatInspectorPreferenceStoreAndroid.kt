package com.promenar.infinity.ui.chat

import android.content.Context
import android.content.SharedPreferences
import com.promenar.infinity.platform.asKeyValueStore

/** Android 兼容构造：继续支持直接传入 [SharedPreferences]（含 `InMemoryPreferences` 单测替身）。 */
fun ChatInspectorPreferenceStore(
    preferences: SharedPreferences,
    maxEntries: Int = ChatInspectorPreferenceStore.DEFAULT_MAX_ENTRIES,
): ChatInspectorPreferenceStore = ChatInspectorPreferenceStore(
    preferences = preferences.asKeyValueStore(ChatInspectorPreferenceStore.PREFS_NAME),
    maxEntries = maxEntries,
)

/** Android 兼容构造：按原偏好文件名与键名从 [Context] 打开。 */
fun ChatInspectorPreferenceStore(
    context: Context,
    maxEntries: Int = ChatInspectorPreferenceStore.DEFAULT_MAX_ENTRIES,
): ChatInspectorPreferenceStore = ChatInspectorPreferenceStore(
    preferences = context.applicationContext.getSharedPreferences(
        ChatInspectorPreferenceStore.PREFS_NAME,
        Context.MODE_PRIVATE,
    ),
    maxEntries = maxEntries,
)
