package com.promenar.infinity.desktop

import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths

/** 为桌面应用图提供剧场与录音后端入口。 */
internal class DesktopWave4StoryAndRecordingRuntime(
    val theater: DesktopTheaterRuntime,
    val recording: DesktopRecordingRuntime,
) : AutoCloseable {
    val storyDefaultModelStore get() = theater.defaultModels
    val recordingModelInstaller get() = recording.modelInstaller
    val recordingLibrary get() = recording.library
    val recordingController get() = recording.controller
    val recordingExporter get() = recording.exporter

    suspend fun shutdown() {
        try {
            recording.shutdown()
        } finally {
            theater.close()
        }
    }

    override fun close() {
        try {
            recording.close()
        } finally {
            theater.close()
        }
    }

    companion object {
        fun open(
            paths: PlatformPaths,
            preferences: KeyValueStoreFactory = DesktopKeyValueStoreFactory(paths.prefsDir),
            assets: PlatformAssets = DesktopPlatformAssets(),
        ): DesktopWave4StoryAndRecordingRuntime {
            val theater = DesktopTheaterRuntime(paths, preferences)
            return try {
                DesktopWave4StoryAndRecordingRuntime(theater, DesktopRecordingRuntime(paths, preferences, assets))
            } catch (failure: Throwable) {
                theater.close()
                throw failure
            }
        }
    }
}
