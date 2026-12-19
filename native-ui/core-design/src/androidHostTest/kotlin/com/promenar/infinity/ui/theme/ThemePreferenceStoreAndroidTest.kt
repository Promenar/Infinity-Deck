package com.promenar.infinity.ui.theme

import android.content.Context
import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Test

class ThemePreferenceStoreAndroidTest {

    @Test
    fun `Android SharedPreferences 重载支持即时写入与外部变更同步`() {
        val listenerSlot = slot<SharedPreferences.OnSharedPreferenceChangeListener>()
        val backing = LinkedHashMap<String, Any?>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } answers {
            backing[firstArg()] = secondArg<String?>()
            editor
        }
        every { editor.putBoolean(any(), any()) } answers {
            backing[firstArg()] = secondArg<Boolean>()
            editor
        }
        every { editor.apply() } returns Unit

        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { backing.toMap() }
            every { edit() } returns editor
            every { registerOnSharedPreferenceChangeListener(capture(listenerSlot)) } returns Unit
        }
        val context = mockk<Context>(relaxed = true) {
            every { getSharedPreferences(ThemePreferenceStore.PREFERENCES_NAME, Context.MODE_PRIVATE) } returns prefs
        }

        val store = ThemePreferenceStore(context)
        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.DARK)

        store.setMode(InfinityThemeMode.LIGHT)
        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.LIGHT)
        verify { editor.putString(ThemePreferenceStore.MODE_KEY, "light") }

        backing[ThemePreferenceStore.PURE_BLACK_KEY] = false
        listenerSlot.captured.onSharedPreferenceChanged(prefs, ThemePreferenceStore.PURE_BLACK_KEY)
        assertThat(store.state.value.pureBlack).isFalse()
    }
}
