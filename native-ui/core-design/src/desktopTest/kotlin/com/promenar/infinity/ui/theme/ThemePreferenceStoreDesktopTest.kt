package com.promenar.infinity.ui.theme

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class ThemePreferenceStoreDesktopTest {

    private class FakeKeyValueStore(
        override val name: String = ThemePreferenceStore.PREFERENCES_NAME,
    ) : KeyValueStore {
        val data = LinkedHashMap<String, Any?>()
        val changes = MutableSharedFlow<String?>(extraBufferCapacity = 32)

        override fun getString(key: String, defaultValue: String?): String? = data[key] as? String ?: defaultValue
        override fun getInt(key: String, defaultValue: Int): Int = data[key] as? Int ?: defaultValue
        override fun getLong(key: String, defaultValue: Long): Long = data[key] as? Long ?: defaultValue
        override fun getFloat(key: String, defaultValue: Float): Float = data[key] as? Float ?: defaultValue
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = data[key] as? Boolean ?: defaultValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? =
            (data[key] as? Set<String>)?.toSet() ?: defaultValue
        override fun contains(key: String): Boolean = key in data
        override fun all(): Map<String, Any?> = data.toMap()
        override fun observeKeys(): Flow<String?> = changes

        override fun edit(): KeyValueEditor = object : KeyValueEditor {
            private val staged = LinkedHashMap<String, Any?>()
            private val removals = LinkedHashSet<String>()
            private var cleared = false

            override fun putString(key: String, value: String?) = apply { staged[key] = value; removals.remove(key) }
            override fun putInt(key: String, value: Int) = apply { staged[key] = value; removals.remove(key) }
            override fun putLong(key: String, value: Long) = apply { staged[key] = value; removals.remove(key) }
            override fun putFloat(key: String, value: Float) = apply { staged[key] = value; removals.remove(key) }
            override fun putBoolean(key: String, value: Boolean) = apply { staged[key] = value; removals.remove(key) }
            override fun putStringSet(key: String, value: Set<String>?) = apply { staged[key] = value?.toSet(); removals.remove(key) }
            override fun remove(key: String) = apply { removals.add(key); staged.remove(key) }
            override fun clear() = apply { cleared = true; staged.clear(); removals.clear() }
            override fun apply() { commit() }
            override fun commit(): Boolean {
                if (cleared) data.clear()
                removals.forEach(data::remove)
                staged.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
                val touched = removals + staged.keys
                if (cleared || touched.size > 1) changes.tryEmit(null)
                else touched.singleOrNull()?.let(changes::tryEmit)
                return true
            }
        }
    }

    private data class FakeWallpaperSpec(val preset: String) : ThemeWallpaperSpec {
        override val isActive: Boolean get() = preset != "none"
    }

    @AfterEach
    fun tearDown() {
        ThemeWallpaperRegistry.resetForTesting()
    }

    @Test
    fun `缺省状态采用深色纯黑与冰蓝主色，且不耦合壁纸实现`() {
        val backing = FakeKeyValueStore()
        val store = ThemePreferenceStore(backing)
        val state = store.state.value

        assertThat(state.mode).isEqualTo(InfinityThemeMode.DARK)
        assertThat(state.colorSource).isEqualTo(InfinityColorSource.INFINITY)
        assertThat(state.primaryColor).isEqualTo(InfinityDefaultPrimaryColor)
        assertThat(state.pureBlack).isTrue()
        assertThat(state.wallpaper).isEqualTo(NoThemeWallpaper)
    }

    @Test
    fun `内置淡紫显式零值标记、字号钳制与最近自定义色去重持久化`() {
        val backing = FakeKeyValueStore()
        val store = ThemePreferenceStore(backing)

        store.setPrimaryColor(null)
        assertThat(store.state.value.primaryColor).isNull()
        assertThat(backing.data[ThemePreferenceStore.PRIMARY_COLOR_KEY]).isEqualTo(ThemePreferenceStore.BUILT_IN_PRIMARY_COLOR)
        assertThat(ThemePreferenceStore(backing).state.value.primaryColor).isNull()

        store.setTextScale(enabled = true, scale = 2.5f)
        assertThat(store.state.value.textScale).isWithin(0.001f).of(1.4f)

        (1..10).forEach(store::rememberCustomColor)
        store.rememberCustomColor(5)
        assertThat(store.state.value.recentCustomColors).hasSize(ThemePreferenceStore.RECENT_CUSTOM_COLOR_LIMIT)
        assertThat(store.state.value.recentCustomColors.first()).isEqualTo(5)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `可插拔壁纸适配器注册后支持读写往返与按键热更新`() = runTest {
        ThemeWallpaperRegistry.register(
            object : ThemeWallpaperAdapter {
                override val default: ThemeWallpaperSpec = FakeWallpaperSpec("none")
                override val preferenceKeys: Set<String> = setOf(ThemePreferenceStore.WALLPAPER_PRESET_KEY)
                override fun read(snapshot: Map<String, Any?>): ThemeWallpaperSpec =
                    FakeWallpaperSpec((snapshot[ThemePreferenceStore.WALLPAPER_PRESET_KEY] as? String) ?: "none")
                override fun write(editor: KeyValueEditor, value: ThemeWallpaperSpec): ThemeWallpaperSpec {
                    val spec = (value as? FakeWallpaperSpec) ?: FakeWallpaperSpec("none")
                    editor.putString(ThemePreferenceStore.WALLPAPER_PRESET_KEY, spec.preset)
                    return spec
                }
            },
        )
        val backing = FakeKeyValueStore()
        val store = ThemePreferenceStore(backing, observeScope = backgroundScope)
        runCurrent()

        assertThat(store.state.value.wallpaper).isEqualTo(FakeWallpaperSpec("none"))

        store.setWallpaperSpec(FakeWallpaperSpec("aurora"))
        assertThat(store.state.value.wallpaper).isEqualTo(FakeWallpaperSpec("aurora"))
        assertThat(store.state.value.wallpaper.isActive).isTrue()

        backing.data[ThemePreferenceStore.WALLPAPER_PRESET_KEY] = "pine_mist"
        backing.changes.emit(ThemePreferenceStore.WALLPAPER_PRESET_KEY)
        runCurrent()
        assertThat(store.state.value.wallpaper).isEqualTo(FakeWallpaperSpec("pine_mist"))

        store.resetWallpaper()
        assertThat(store.state.value.wallpaper).isEqualTo(FakeWallpaperSpec("none"))
    }
}
