package com.promenar.infinity.platform

import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import java.io.File
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** 依赖 Deck 主题存储的桌面偏好快照用例；其余桌面偏好用例已迁入 :core-platform。 */
class ThemePreferenceSnapshotDesktopTest {
    @TempDir lateinit var directory: File

    @Test fun `主题初始化与刷新各读取一次完整偏好快照`() {
        val store = DesktopKeyValueStoreFactory(directory).open("theme")
        store.edit(commit = true) {
            putString(ThemePreferenceStore.MODE_KEY, "system")
            putLong(ThemePreferenceStore.PRIMARY_COLOR_KEY, ThemePreferenceStore.BUILT_IN_PRIMARY_COLOR)
            putBoolean(ThemePreferenceStore.PURE_BLACK_KEY, false)
            putFloat(ThemePreferenceStore.TEXT_SCALE_KEY, 1.8f)
        }
        var reads = 0
        val snapshotOnly = object : KeyValueStore by store {
            override fun all(): Map<String, Any?> {
                reads++
                return store.all()
            }

            override fun contains(key: String): Boolean = error("主题逐键检查：$key")
            override fun getString(key: String, defaultValue: String?): String? = error("主题逐键读取：$key")
            override fun getLong(key: String, defaultValue: Long): Long = error("主题逐键读取：$key")
            override fun getInt(key: String, defaultValue: Int): Int = error("主题逐键读取：$key")
            override fun getFloat(key: String, defaultValue: Float): Float = error("主题逐键读取：$key")
            override fun getBoolean(key: String, defaultValue: Boolean): Boolean = error("主题逐键读取：$key")
        }
        val theme = ThemePreferenceStore(snapshotOnly)
        assertEquals(1, reads)
        assertEquals(InfinityThemeMode.SYSTEM, theme.state.value.mode)
        assertNull(theme.state.value.primaryColor)
        assertFalse(theme.state.value.pureBlack)
        assertEquals(1.4f, theme.state.value.textScale)

        store.edit(commit = true) { clear() }
        theme.onPreferenceKeyChanged(null)
        assertEquals(2, reads)
        assertEquals(InfinityThemeMode.DARK, theme.state.value.mode)
        assertTrue(theme.state.value.pureBlack)
        assertEquals(1f, theme.state.value.textScale)
    }
}
