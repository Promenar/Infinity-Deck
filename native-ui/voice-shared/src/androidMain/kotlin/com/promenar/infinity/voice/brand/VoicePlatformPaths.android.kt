package com.promenar.infinity.voice.brand

import android.content.Context
import com.promenar.infinity.platform.AndroidPlatformPaths

/**
 * 构建 Infinity Voice Android 端隔离存储路径（录音会话位于 `filesDir/recordings`）。
 */
public fun createVoiceAndroidPlatformPaths(
    context: Context,
    recordingSubdirectory: String = VoiceStorageConventions.ANDROID_RECORDING_SUBDIRECTORY,
): AndroidPlatformPaths = AndroidPlatformPaths(
    context = context.applicationContext,
    recordingSubdirectory = recordingSubdirectory,
)
