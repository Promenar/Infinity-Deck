package com.promenar.infinity.recording

import java.io.File
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip

internal class DesktopAudioPlaybackPlayer : RecordingAudioPlayer {
    private var clip: Clip? = null

    @Synchronized
    override fun open(wavFile: File) {
        close()
        val next = AudioSystem.getClip()
        try {
            AudioSystem.getAudioInputStream(wavFile).use { next.open(it) }
            clip = next
        } catch (failure: Throwable) {
            runCatching { next.close() }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    @Synchronized
    override fun play() {
        val current = clip ?: return
        if (current.microsecondPosition >= current.microsecondLength) current.framePosition = 0
        current.start()
    }

    @Synchronized
    override fun pause() {
        clip?.stop()
    }

    @Synchronized
    override fun seekTo(positionMs: Long) {
        val current = clip ?: return
        val maxMs = current.microsecondLength / 1_000L
        current.microsecondPosition = if (positionMs > maxMs) {
            current.microsecondLength
        } else {
            positionMs.coerceAtLeast(0L) * 1_000L
        }
    }

    @Synchronized
    override fun stop() {
        val current = clip ?: return
        current.stop()
        current.framePosition = 0
    }

    @Synchronized
    override fun currentPositionMs(): Long = (clip?.microsecondPosition ?: 0L) / 1_000L

    @Synchronized
    override fun durationMs(): Long = (clip?.microsecondLength ?: 0L) / 1_000L

    @Synchronized
    override fun isPlaying(): Boolean = clip?.isRunning == true

    @Synchronized
    override fun close() {
        val current = clip ?: return
        clip = null
        current.close()
    }
}
