package com.promenar.infinity.platform

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AndroidPlatformPathsTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `无参构造保持 Deck 录音会话目录`() {
        val paths = AndroidPlatformPaths(context)

        assertEquals("recording-sessions", AndroidPlatformPaths.DEFAULT_RECORDING_SUBDIRECTORY)
        assertEquals(context.filesDir.resolve("recording-sessions"), paths.recordingsDir)
        assertEquals(context.filesDir.resolve("workspaces"), paths.workspacesDir)
        assertEquals(context.cacheDir.resolve("temp"), paths.tempDir)
        assertEquals(context.dataDir.resolve("shared_prefs"), paths.prefsDir)
    }

    @Test
    fun `自定义录音子目录只改变录音目录`() {
        val deck = AndroidPlatformPaths(context)
        val voice = AndroidPlatformPaths(context, recordingSubdirectory = "recordings")

        assertEquals(context.filesDir.resolve("recordings"), voice.recordingsDir)
        assertEquals(deck.workspacesDir, voice.workspacesDir)
        assertEquals(deck.avatarsDir, voice.avatarsDir)
        assertEquals(deck.filesDir, voice.filesDir)
    }

    @Test
    fun `拒绝多级或跳转的录音子目录`() {
        for (invalid in listOf("", " ", ".", "..", "a/b", "a\\b")) {
            assertThrows(IllegalArgumentException::class.java) {
                AndroidPlatformPaths(context, recordingSubdirectory = invalid)
            }
        }
    }
}
