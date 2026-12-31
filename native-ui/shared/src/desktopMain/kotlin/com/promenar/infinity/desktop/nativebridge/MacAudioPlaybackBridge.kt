package com.promenar.infinity.desktop.nativebridge

import java.io.IOException

internal object MacAudioPlaybackBridge {
    val isAvailable: Boolean by lazy {
        System.getProperty("os.name", "").startsWith("Mac") &&
            System.getProperty("os.arch", "") in setOf("aarch64", "arm64") &&
            runCatching { NativeDylibLoader.load("macaudio") }.isSuccess
    }

    fun open(path: String): Long {
        if (!isAvailable) throw IOException("macOS 原生音频播放桥不可用。")
        return nativeOpen(path)
    }

    fun play(handle: Long) = nativePlay(handle)

    fun pause(handle: Long) = nativePause(handle)

    fun seekTo(handle: Long, positionMs: Long) = nativeSeekTo(handle, positionMs)

    fun stop(handle: Long) = nativeStop(handle)

    fun setRate(handle: Long, rate: Float) = nativeSetRate(handle, rate)

    fun currentPositionMs(handle: Long): Long = nativeCurrentPositionMs(handle)

    fun durationMs(handle: Long): Long = nativeDurationMs(handle)

    fun isPlaying(handle: Long): Boolean = nativeIsPlaying(handle)

    /** 释放原生会话。调用方须同时清空已持有的句柄。 */
    fun close(handle: Long) {
        if (handle != 0L) nativeClose(handle)
    }

    fun filmFrames(path: String): Array<ByteArray>? = if (isAvailable) nativeFilmFrames(path) else null

    @JvmStatic private external fun nativeFilmFrames(path: String): Array<ByteArray>?
    @JvmStatic private external fun nativeOpen(path: String): Long
    @JvmStatic private external fun nativePlay(handle: Long)
    @JvmStatic private external fun nativePause(handle: Long)
    @JvmStatic private external fun nativeSeekTo(handle: Long, positionMs: Long)
    @JvmStatic private external fun nativeStop(handle: Long)
    @JvmStatic private external fun nativeSetRate(handle: Long, rate: Float)
    @JvmStatic private external fun nativeCurrentPositionMs(handle: Long): Long
    @JvmStatic private external fun nativeDurationMs(handle: Long): Long
    @JvmStatic private external fun nativeIsPlaying(handle: Long): Boolean
    @JvmStatic private external fun nativeClose(handle: Long)
}
