package com.promenar.infinity.desktop

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopAppPathsIsolationTest {
    @TempDir lateinit var home: File

    @Test
    fun `默认目录保持 Infinity Deck 已发布路径`() {
        val deck = DesktopAppPaths.forAppDirectory(DesktopAppPaths.DEFAULT_APP_DIRECTORY, home)
        val library = home.canonicalFile.resolve("Library")

        assertEquals(library.resolve("Application Support/Infinity Deck"), deck.dataDir)
        assertEquals(library.resolve("Logs/Infinity Deck"), deck.logsDir)
        assertEquals(library.resolve("Caches/Infinity Deck"), deck.cachesDir)
        assertEquals(deck.dataDir.resolve("db/infinity_v2.db"), deck.databaseFile)
        assertEquals("Infinity Deck", DesktopAppPaths.default().dataDir.name)
    }

    @Test
    fun `独立应用目录与 Deck 目录完全隔离`() {
        val deck = DesktopAppPaths.forAppDirectory(DesktopAppPaths.DEFAULT_APP_DIRECTORY, home)
        val voice = DesktopAppPaths.forAppDirectory("InfinityVoice", home)
        val library = home.canonicalFile.resolve("Library")

        assertEquals(library.resolve("Application Support/InfinityVoice"), voice.dataDir)
        assertEquals(library.resolve("Logs/InfinityVoice"), voice.logsDir)
        assertEquals(library.resolve("Caches/InfinityVoice"), voice.cachesDir)

        val deckRoots = listOf(deck.dataDir, deck.logsDir, deck.cachesDir)
        val voiceDirs = listOf(
            voice.dataDir, voice.logsDir, voice.cachesDir, voice.databaseFile, voice.recordingsDir,
            voice.recordingModelsDir, voice.workspacesDir, voice.portraitsDir, voice.syncStagingDir,
        )
        for (dir in voiceDirs) {
            for (root in deckRoots) {
                assertTrue(!dir.toPath().startsWith(root.toPath()), "$dir 不应落在 $root 内")
            }
        }
        assertNotEquals(deck.recordingsDir, voice.recordingsDir)
    }

    @Test
    fun `ensureCreated 只创建本应用目录`() {
        val voice = DesktopAppPaths.forAppDirectory("InfinityVoice", home)
        voice.ensureCreated()

        val library = home.canonicalFile.resolve("Library")
        assertTrue(voice.recordingsDir.isDirectory)
        assertTrue(!library.resolve("Application Support/Infinity Deck").exists())
        assertTrue(!library.resolve("Logs/Infinity Deck").exists())
        assertTrue(!library.resolve("Caches/Infinity Deck").exists())
    }

    @Test
    fun `拒绝多级或非法应用目录名`() {
        for (invalid in listOf("", " ", " Voice", "..", ".", "a/b", "a\\b", "Voice\u0000", "Voice\n")) {
            assertThrows<IllegalArgumentException>("应拒绝：$invalid") {
                DesktopAppPaths.forAppDirectory(invalid, home)
            }
        }
    }
}
