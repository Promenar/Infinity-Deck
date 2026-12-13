package com.promenar.infinity.ui.rag

import android.content.SharedPreferences
import com.promenar.infinity.platform.asKeyValueStore

/** Android 兼容适配：复用原 `rag_index_baseline` SharedPreferences 名称与键名。 */
internal class SharedPreferencesIndexedChunkBaseline(
    prefs: SharedPreferences,
) : IndexedChunkBaseline by KeyValueIndexedChunkBaseline(prefs.asKeyValueStore(PREFS_NAME)) {
    companion object {
        const val PREFS_NAME = KeyValueIndexedChunkBaseline.PREFS_NAME
    }
}
