package com.promenar.infinity.recording

// 保留既有 Android 界面和宿主测试所用的资源 ID。
internal enum class RecordingMessage {
    ASR_INTEGRITY,
    ASR_NETWORK,
    ASR_OTHER,
    ASR_STORAGE,
    CAPTURE_FAILED,
    EXPORT_FAILED,
    HOTWORD_INVALID,
    HOTWORD_STORAGE,
    ORGANIZE_FAILED,
    PUBLISH_FAILED,
    RECOGNIZE_FAILED,
    SPEAKER_ANALYSIS_FAILED,
    SPEAKER_DOWNLOAD_FAILED,
    SPEAKER_INTEGRITY,
    SPEAKER_NETWORK,
    SPEAKER_STORAGE,
    STORAGE_FAILED,
    ;

    val code: Int get() = recordingMessageCode(this)
}

internal expect fun recordingMessageCode(message: RecordingMessage): Int
