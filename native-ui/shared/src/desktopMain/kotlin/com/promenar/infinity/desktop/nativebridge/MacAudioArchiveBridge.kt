package com.promenar.infinity.desktop.nativebridge

internal object MacAudioArchiveBridge {
    val isAvailable: Boolean by lazy {
        System.getProperty("os.name", "").startsWith("Mac") &&
            System.getProperty("os.arch", "") in setOf("aarch64", "arm64") &&
            runCatching { NativeDylibLoader.load("macaudio") }.isSuccess
    }

    fun encodeWavToM4a(wavPath: String, m4aPath: String, sampleRate: Int, channels: Int, bitrate: Int): Long {
        requireAvailable()
        return nativeEncodeWavToM4a(wavPath, m4aPath, sampleRate, channels, bitrate)
    }

    /** 返回文件采样率、声道数及实际解码帧数。 */
    fun probeM4a(m4aPath: String): LongArray {
        requireAvailable()
        return nativeProbeM4a(m4aPath)
    }

    fun decodeM4aToWav(m4aPath: String, wavPath: String, targetSampleRate: Int, targetChannels: Int): Long {
        requireAvailable()
        return nativeDecodeM4aToWav(m4aPath, wavPath, targetSampleRate, targetChannels)
    }

    private fun requireAvailable() {
        if (!isAvailable) throw UnsupportedOperationException("当前平台不支持 M4A 音频归档")
    }

    @JvmStatic private external fun nativeEncodeWavToM4a(
        wavPath: String, m4aPath: String, sampleRate: Int, channels: Int, bitrate: Int,
    ): Long

    @JvmStatic private external fun nativeProbeM4a(m4aPath: String): LongArray

    @JvmStatic private external fun nativeDecodeM4aToWav(
        m4aPath: String, wavPath: String, targetSampleRate: Int, targetChannels: Int,
    ): Long
}
