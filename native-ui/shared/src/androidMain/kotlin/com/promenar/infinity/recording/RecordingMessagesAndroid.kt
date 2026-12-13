package com.promenar.infinity.recording

import com.promenar.infinity.R

internal actual fun recordingMessageCode(message: RecordingMessage): Int = when (message) {
    RecordingMessage.ASR_INTEGRITY -> R.string.recording_asr_integrity
    RecordingMessage.ASR_NETWORK -> R.string.recording_asr_network
    RecordingMessage.ASR_OTHER -> R.string.recording_asr_other
    RecordingMessage.ASR_STORAGE -> R.string.recording_asr_storage
    RecordingMessage.CAPTURE_FAILED -> R.string.recording_capture_failed
    RecordingMessage.EXPORT_FAILED -> R.string.recording_export_failed
    RecordingMessage.HOTWORD_INVALID -> R.string.recording_hotword_invalid
    RecordingMessage.HOTWORD_STORAGE -> R.string.recording_hotword_storage
    RecordingMessage.ORGANIZE_FAILED -> R.string.recording_organize_failed
    RecordingMessage.PUBLISH_FAILED -> R.string.recording_publish_failed
    RecordingMessage.RECOGNIZE_FAILED -> R.string.recording_recognize_failed
    RecordingMessage.SPEAKER_ANALYSIS_FAILED -> R.string.recording_speaker_analysis_failed
    RecordingMessage.SPEAKER_DOWNLOAD_FAILED -> R.string.recording_speaker_download_failed
    RecordingMessage.SPEAKER_INTEGRITY -> R.string.recording_speaker_integrity
    RecordingMessage.SPEAKER_NETWORK -> R.string.recording_speaker_network
    RecordingMessage.SPEAKER_STORAGE -> R.string.recording_speaker_storage
    RecordingMessage.STORAGE_FAILED -> R.string.recording_storage_failed
}
