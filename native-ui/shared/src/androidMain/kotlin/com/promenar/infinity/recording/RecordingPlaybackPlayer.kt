package com.promenar.infinity.recording

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

/** 在播放器应用线程上驱动本地录音的流式回放，位置统一使用毫秒。 */
internal class RecordingPlaybackPlayer internal constructor(
    private val playerFactory: () -> Player,
    private val uriFactory: (File) -> Uri = Uri::fromFile,
) : RecordingUiPlayback {
    constructor(context: Context) : this(
        playerFactory = { ExoPlayer.Builder(context.applicationContext).build() },
    )

    private var player: Player? = null
    private var listener: Player.Listener? = null
    private var loadedFile: File? = null
    private var errorCallback: (() -> Unit)? = null
    private var currentSpeed by mutableFloatStateOf(1.0f)

    override var playing by mutableStateOf(false)
        private set
    override var position by mutableFloatStateOf(0f)
    override val playbackSpeed: Float get() = currentSpeed

    override fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizeRecordingPlaybackSpeed(speed)
        currentSpeed = normalized
        player?.setPlaybackParameters(PlaybackParameters(normalized))
    }

    private fun ensurePlayer(): Player {
        player?.let { return it }
        val current = playerFactory()
        player = current
        if (current is ExoPlayer) {
            val attributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build()
            current.setAudioAttributes(attributes, true)
            current.setHandleAudioBecomingNoisy(true)
        }

        val attached = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (listener !== this) return
                playing = isPlaying
                refreshPosition()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (listener !== this || playWhenReady) return
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                ) {
                    playing = false
                    refreshPosition()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (listener !== this || playbackState != Player.STATE_ENDED) return
                current.pause()
                playing = false
                position = 0f
            }

            override fun onPlayerError(error: PlaybackException) {
                if (listener !== this) return
                val callback = errorCallback
                release()
                callback?.invoke()
            }
        }
        listener = attached
        current.addListener(attached)
        return current
    }

    override fun play(file: File, timeMs: Long, onError: () -> Unit): Boolean {
        if (!file.isFile) {
            release()
            return false
        }
        errorCallback = onError
        return try {
            val current = ensurePlayer()
            val fileKey = file.absoluteFile
            if (loadedFile != fileKey) {
                current.setMediaItem(MediaItem.fromUri(uriFactory(file)))
                current.prepare()
                if (player !== current) return false
                loadedFile = fileKey
            }
            val targetMs = timeMs.coerceAtLeast(0L)
            position = targetMs.toFloat()
            current.seekTo(targetMs)
            current.setPlaybackParameters(PlaybackParameters(playbackSpeed))
            current.playWhenReady = true
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    override fun refreshPosition() {
        val current = player ?: return
        // 播放结束后底层仍可能报告末尾时间，保持已复位的时间轴。
        position = if (current.playbackState == Player.STATE_ENDED) 0f else current.currentPosition.toFloat()
    }

    override fun pause() {
        player?.pause()
        refreshPosition()
        playing = false
    }

    override fun release() {
        val current = player
        val attached = listener
        player = null
        listener = null
        loadedFile = null
        errorCallback = null
        playing = false
        position = 0f

        if (current != null) {
            // 先清空引用，避免释放过程中迟到的监听事件污染下一次播放。
            attached?.let { runCatching { current.removeListener(it) } }
            runCatching { current.release() }
        }
    }
}
