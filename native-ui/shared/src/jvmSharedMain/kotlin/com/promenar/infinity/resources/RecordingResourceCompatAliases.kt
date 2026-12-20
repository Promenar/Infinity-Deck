package com.promenar.infinity.resources

import com.promenar.infinity.recording.resources.Res as RecordingRes
import com.promenar.infinity.recording.resources.recording_asr_section as target_recording_asr_section
import com.promenar.infinity.recording.resources.recording_entry as target_recording_entry
import com.promenar.infinity.recording.resources.recording_refine_section_footer as target_recording_refine_section_footer
import com.promenar.infinity.recording.resources.recording_refine_strategy_title as target_recording_refine_strategy_title
import com.promenar.infinity.recording.resources.recording_settings as target_recording_settings
import com.promenar.infinity.recording.resources.recording_setup_asr as target_recording_setup_asr
import com.promenar.infinity.recording.resources.recording_setup_asr_detail as target_recording_setup_asr_detail
import com.promenar.infinity.recording.resources.recording_setup_download as target_recording_setup_download
import com.promenar.infinity.recording.resources.recording_setup_entry_subtitle as target_recording_setup_entry_subtitle
import com.promenar.infinity.recording.resources.recording_setup_intro as target_recording_setup_intro
import com.promenar.infinity.recording.resources.recording_setup_local as target_recording_setup_local
import com.promenar.infinity.recording.resources.recording_setup_local_detail as target_recording_setup_local_detail
import com.promenar.infinity.recording.resources.recording_setup_mb as target_recording_setup_mb
import com.promenar.infinity.recording.resources.recording_setup_privacy as target_recording_setup_privacy
import com.promenar.infinity.recording.resources.recording_setup_ready as target_recording_setup_ready
import com.promenar.infinity.recording.resources.recording_setup_recommended as target_recording_setup_recommended
import com.promenar.infinity.recording.resources.recording_setup_refine as target_recording_setup_refine
import com.promenar.infinity.recording.resources.recording_setup_refine_detail as target_recording_setup_refine_detail
import com.promenar.infinity.recording.resources.recording_setup_skip as target_recording_setup_skip
import com.promenar.infinity.recording.resources.recording_setup_speakers as target_recording_setup_speakers
import com.promenar.infinity.recording.resources.recording_setup_speakers_detail as target_recording_setup_speakers_detail
import com.promenar.infinity.recording.resources.recording_setup_title as target_recording_setup_title
import org.jetbrains.compose.resources.StringResource

/**
 * 录音字符串迁入 `:feature-recording-ui` 后保留给 `:app` 既有预览/仪器测试的零拷贝扩展转发，
 * 避免重复 XML 资源键。
 */
val Res.string.recording_asr_section: StringResource
    get() = RecordingRes.string.target_recording_asr_section

val Res.string.recording_entry: StringResource
    get() = RecordingRes.string.target_recording_entry

val Res.string.recording_refine_section_footer: StringResource
    get() = RecordingRes.string.target_recording_refine_section_footer

val Res.string.recording_refine_strategy_title: StringResource
    get() = RecordingRes.string.target_recording_refine_strategy_title

val Res.string.recording_settings: StringResource
    get() = RecordingRes.string.target_recording_settings

val Res.string.recording_setup_asr: StringResource
    get() = RecordingRes.string.target_recording_setup_asr

val Res.string.recording_setup_asr_detail: StringResource
    get() = RecordingRes.string.target_recording_setup_asr_detail

val Res.string.recording_setup_download: StringResource
    get() = RecordingRes.string.target_recording_setup_download

val Res.string.recording_setup_entry_subtitle: StringResource
    get() = RecordingRes.string.target_recording_setup_entry_subtitle

val Res.string.recording_setup_intro: StringResource
    get() = RecordingRes.string.target_recording_setup_intro

val Res.string.recording_setup_local: StringResource
    get() = RecordingRes.string.target_recording_setup_local

val Res.string.recording_setup_local_detail: StringResource
    get() = RecordingRes.string.target_recording_setup_local_detail

val Res.string.recording_setup_mb: StringResource
    get() = RecordingRes.string.target_recording_setup_mb

val Res.string.recording_setup_privacy: StringResource
    get() = RecordingRes.string.target_recording_setup_privacy

val Res.string.recording_setup_ready: StringResource
    get() = RecordingRes.string.target_recording_setup_ready

val Res.string.recording_setup_recommended: StringResource
    get() = RecordingRes.string.target_recording_setup_recommended

val Res.string.recording_setup_refine: StringResource
    get() = RecordingRes.string.target_recording_setup_refine

val Res.string.recording_setup_refine_detail: StringResource
    get() = RecordingRes.string.target_recording_setup_refine_detail

val Res.string.recording_setup_skip: StringResource
    get() = RecordingRes.string.target_recording_setup_skip

val Res.string.recording_setup_speakers: StringResource
    get() = RecordingRes.string.target_recording_setup_speakers

val Res.string.recording_setup_speakers_detail: StringResource
    get() = RecordingRes.string.target_recording_setup_speakers_detail

val Res.string.recording_setup_title: StringResource
    get() = RecordingRes.string.target_recording_setup_title
