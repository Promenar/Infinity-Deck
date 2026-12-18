package com.promenar.infinity.recording

import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class RecordingPlaybackPlayerTest {
    @TempDir
    lateinit var root: File

    @Test
    fun exoPlayerConfiguresSpeechAudioFocusAndNoisyHandling() {
        val exoPlayer = mockk<ExoPlayer>(relaxed = true)
        val fixture = Fixture(exoPlayer)
        val attributes = slot<AudioAttributes>()

        assertTrue(fixture.playback.play(audioFile("recording.wav"), 0L) {})

        verifyOrder {
            exoPlayer.setAudioAttributes(capture(attributes), true)
            exoPlayer.setHandleAudioBecomingNoisy(true)
            exoPlayer.prepare()
        }
        assertEquals(C.USAGE_MEDIA, attributes.captured.usage)
        assertEquals(C.AUDIO_CONTENT_TYPE_SPEECH, attributes.captured.contentType)
    }

    @Test
    fun speedPresetsAndClampingWorkBeforePlayerCreation() {
        val fixture = Fixture()
        val playback = fixture.playback
        assertEquals(1.0f, playback.playbackSpeed)
        assertEquals(0.75f, RECORDING_PLAYBACK_MIN_SPEED)
        assertEquals(2.0f, RECORDING_PLAYBACK_MAX_SPEED)
        assertEquals(listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f), RECORDING_PLAYBACK_SPEED_PRESETS)

        RECORDING_PLAYBACK_SPEED_PRESETS.forEach { speed ->
            playback.setPlaybackSpeed(speed)
            assertEquals(speed, playback.playbackSpeed)
        }
        playback.setPlaybackSpeed(1.1f)
        assertEquals(1.1f, playback.playbackSpeed)
        playback.setPlaybackSpeed(-1f)
        assertEquals(RECORDING_PLAYBACK_MIN_SPEED, playback.playbackSpeed)
        playback.setPlaybackSpeed(3f)
        assertEquals(RECORDING_PLAYBACK_MAX_SPEED, playback.playbackSpeed)
        assertEquals(0, fixture.factoryCalls)
    }

    @Test
    fun invalidSpeedsLeaveCurrentSpeedAndPlayerParametersUnchanged() {
        val fixture = Fixture()
        val playback = fixture.playback
        playback.setPlaybackSpeed(1.25f)
        assertTrue(playback.play(audioFile("recording.wav"), 0L) {})

        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach { invalid ->
            assertThrows<IllegalArgumentException> { normalizeRecordingPlaybackSpeed(invalid) }
            assertThrows<IllegalArgumentException> { playback.setPlaybackSpeed(invalid) }
            assertEquals(1.25f, playback.playbackSpeed)
        }
        assertEquals(listOf(1.25f), fixture.parameters.map { it.speed })
    }

    @Test
    fun speedAppliesImmediatelyAndPersistsAcrossResumeAndFileSwitch() {
        val fixture = Fixture()
        val playback = fixture.playback
        val wav = audioFile("recording.wav")
        playback.setPlaybackSpeed(1.25f)
        assertTrue(playback.play(wav, 0L) {})
        assertEquals(1.25f, fixture.parameters.last().speed)
        fixture.listener.captured.onIsPlayingChanged(true)

        playback.setPlaybackSpeed(1.5f)
        assertEquals(1.5f, fixture.parameters.last().speed)
        playback.setPlaybackSpeed(5f)
        assertEquals(2f, fixture.parameters.last().speed)
        playback.setPlaybackSpeed(0.1f)
        assertEquals(0.75f, fixture.parameters.last().speed)
        playback.pause()
        assertTrue(playback.play(wav, 300L) {})
        assertTrue(playback.play(audioFile("archive.m4a"), 500L) {})

        assertEquals(listOf(1.25f, 1.5f, 2f, 0.75f, 0.75f, 0.75f), fixture.parameters.map { it.speed })
        assertTrue(fixture.parameters.all { it.pitch == 1f })
        assertEquals(0.75f, playback.playbackSpeed)
    }

    @Test
    fun playsWavAndM4aSeeksAndReusesLoadedMediaItem() {
        val fixture = Fixture()
        val playback = fixture.playback
        val wav = audioFile("recording.wav")
        val m4a = audioFile("archive.m4a")

        assertTrue(playback.play(wav, -50L) {})
        assertEquals(0f, playback.position)
        verifyOrder {
            fixture.player.setMediaItem(any<MediaItem>())
            fixture.player.prepare()
            fixture.player.seekTo(0L)
            fixture.player.setPlaybackParameters(PlaybackParameters(1f))
            fixture.player.playWhenReady = true
        }
        fixture.currentPosition = 420L
        fixture.listener.captured.onIsPlayingChanged(true)
        assertTrue(playback.playing)
        assertEquals(420f, playback.position)

        fixture.currentPosition = 537L
        playback.refreshPosition()
        assertEquals(537f, playback.position)
        fixture.currentPosition = 621L
        playback.pause()
        assertFalse(playback.playing)
        assertEquals(621f, playback.position)
        verify(exactly = 1) { fixture.player.pause() }

        assertTrue(playback.play(wav, 875L) {})
        assertEquals(875f, playback.position)
        assertEquals(1, fixture.mediaItems.size)
        assertTrue(playback.play(m4a, 125L) {})
        assertEquals(125f, playback.position)
        assertEquals(2, fixture.mediaItems.size)
        assertNotSame(fixture.mediaItems[0], fixture.mediaItems[1])
        assertSame(fixture.uris.getValue(wav), fixture.mediaItems[0].localConfiguration?.uri)
        assertSame(fixture.uris.getValue(m4a), fixture.mediaItems[1].localConfiguration?.uri)
        assertEquals(1, fixture.factoryCalls)
        verify(exactly = 2) { fixture.player.prepare() }
        verify(exactly = 1) { fixture.player.seekTo(875L) }
        verify(exactly = 1) { fixture.player.seekTo(125L) }
        verify(exactly = 3) { fixture.player.playWhenReady = true }
    }

    @Test
    fun missingFileLeavesPlaybackIdle() {
        val fixture = Fixture()
        val missing = File(root, "missing.wav")
        assertFalse(fixture.playback.play(missing, 500L) { error("不应触发异步错误回调") })
        assertEquals(0, fixture.factoryCalls)
        assertFalse(fixture.playback.playing)
        assertEquals(0f, fixture.playback.position)

        assertTrue(fixture.playback.play(audioFile("recording.wav"), 250L) {})
        fixture.listener.captured.onIsPlayingChanged(true)
        assertFalse(fixture.playback.play(missing, 500L) {})
        assertFalse(fixture.playback.playing)
        assertEquals(0f, fixture.playback.position)
        verify(exactly = 1) { fixture.player.release() }
    }

    @Test
    fun audioFocusLossAndBecomingNoisyPreserveExactPosition() {
        val fixture = Fixture()
        val playback = fixture.playback
        val file = audioFile("recording.wav")
        val reasons = listOf(
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
        )

        reasons.forEachIndexed { index, reason ->
            assertTrue(playback.play(file, 0L) {})
            val listener = fixture.listener.captured
            listener.onIsPlayingChanged(true)
            assertTrue(playback.playing)
            val interruptedAt = 1437L + index
            fixture.currentPosition = interruptedAt
            listener.onPlayWhenReadyChanged(false, reason)
            assertFalse(playback.playing)
            assertEquals(interruptedAt.toFloat(), playback.position)
            listener.onIsPlayingChanged(false)
            assertEquals(interruptedAt.toFloat(), playback.position)
        }
        verify(exactly = 0) { fixture.player.release() }
    }

    @Test
    fun endedPausesAndKeepsPositionAtZeroDuringRefresh() {
        val fixture = Fixture()
        val playback = fixture.playback
        assertTrue(playback.play(audioFile("recording.wav"), 100L) {})
        fixture.listener.captured.onIsPlayingChanged(true)
        fixture.currentPosition = 2000L
        every { fixture.player.playbackState } returns Player.STATE_ENDED

        fixture.listener.captured.onPlaybackStateChanged(Player.STATE_ENDED)
        assertFalse(playback.playing)
        assertEquals(0f, playback.position)
        verify(exactly = 1) { fixture.player.pause() }

        fixture.listener.captured.onIsPlayingChanged(false)
        playback.refreshPosition()
        assertEquals(0f, playback.position)
    }

    @Test
    fun playerErrorReleasesAndInvokesLatestCallbackAfterReset() {
        val fixture = Fixture()
        val playback = fixture.playback
        val file = audioFile("recording.wav")
        var errors = 0
        assertTrue(playback.play(file, 100L) { error("旧回调已被替换") })
        assertTrue(playback.play(file, 200L) {
            assertFalse(playback.playing)
            assertEquals(0f, playback.position)
            errors++
        })
        val listener = fixture.listener.captured
        listener.onIsPlayingChanged(true)
        listener.onPlayerError(mockk<PlaybackException>())

        assertEquals(1, errors)
        assertFalse(playback.playing)
        assertEquals(0f, playback.position)
        verifyOrder {
            fixture.player.removeListener(listener)
            fixture.player.release()
        }
        listener.onPlayerError(mockk<PlaybackException>())
        playback.release()
        assertEquals(1, errors)
        verify(exactly = 1) { fixture.player.release() }
    }

    @Test
    fun releaseIsIdempotentAndClearsProgressAndListener() {
        val fixture = Fixture()
        val playback = fixture.playback
        playback.setPlaybackSpeed(1.5f)
        assertTrue(playback.play(audioFile("recording.wav"), 500L) {})
        val listener = fixture.listener.captured
        listener.onIsPlayingChanged(true)
        assertTrue(playback.playing)
        assertEquals(500f, playback.position)

        playback.release()
        playback.release()
        listener.onIsPlayingChanged(true)
        playback.refreshPosition()
        assertFalse(playback.playing)
        assertEquals(0f, playback.position)
        assertEquals(1.5f, playback.playbackSpeed)
        verify(exactly = 1) { fixture.player.removeListener(listener) }
        verify(exactly = 1) { fixture.player.release() }
    }

    @Test
    fun synchronousPreparationFailureReturnsFalseAndReleasesPlayer() {
        val fixture = Fixture()
        every { fixture.player.prepare() } throws IllegalStateException("准备失败")

        assertFalse(fixture.playback.play(audioFile("recording.wav"), 300L) {})
        assertFalse(fixture.playback.playing)
        assertEquals(0f, fixture.playback.position)
        verify(exactly = 1) { fixture.player.removeListener(fixture.listener.captured) }
        verify(exactly = 1) { fixture.player.release() }
    }

    private fun audioFile(name: String): File = File(root, name).apply { createNewFile() }

    private class Fixture(val player: Player = mockk(relaxed = true)) {
        val listener = slot<Player.Listener>()
        val mediaItems = mutableListOf<MediaItem>()
        val parameters = mutableListOf<PlaybackParameters>()
        val uris = mutableMapOf<File, Uri>()
        var currentPosition = 0L
        var factoryCalls = 0
            private set

        val playback = RecordingPlaybackPlayer(
            playerFactory = {
                factoryCalls++
                player
            },
            uriFactory = { file -> uris.getOrPut(file) { mockk<Uri>(relaxed = true) } },
        )

        init {
            every { player.addListener(capture(listener)) } just Runs
            every { player.setMediaItem(capture(mediaItems)) } just Runs
            every { player.setPlaybackParameters(capture(parameters)) } just Runs
            every { player.playbackState } returns Player.STATE_READY
            every { player.currentPosition } answers { currentPosition }
            every { player.seekTo(any<Long>()) } answers { currentPosition = firstArg() }
        }
    }
}
