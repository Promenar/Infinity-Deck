package com.promenar.infinity.recording

import java.io.File

/** 跨端音频回放状态与控制端口，由各端播放器实现。 */
public interface RecordingUiPlayback {
    public val playing: Boolean
    public var position: Float
    public val playbackSpeed: Float get() = 1.0f
    public fun refreshPosition()
    public fun play(file: File, timeMs: Long, onError: () -> Unit): Boolean
    public fun pause()
    public fun release()
    public fun setPlaybackSpeed(speed: Float) = Unit
}
