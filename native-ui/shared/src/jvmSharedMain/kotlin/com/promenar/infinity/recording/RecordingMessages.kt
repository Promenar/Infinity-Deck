package com.promenar.infinity.recording

// 跨端录音后端错误消息枚举，映射为稳定的正整数消息码供界面层解析。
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

internal fun recordingMessageCode(message: RecordingMessage): Int = message.ordinal + 1
