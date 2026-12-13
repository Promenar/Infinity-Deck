package com.promenar.infinity.desktop

import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** 为桌面应用图提供剧场与录音后端入口。 */
internal class DesktopWave4StoryAndRecordingRuntime private constructor(
    val theater: DesktopTheaterRuntime,
    private val openRecording: () -> DesktopRecordingRuntime,
) : AutoCloseable {
    private val recordings = MutableStateFlow(openRecording())
    val recordingChanges = recordings.asStateFlow()
    val recording get() = recordingChanges.value
    val storyDefaultModelStore get() = theater.defaultModels
    val recordingModelInstaller get() = recording.modelInstaller
    val recordingLibrary get() = recording.library
    val recordingController get() = recording.controller
    val recordingExporter get() = recording.exporter
    private var paused = false

    /** 控制器在构造时读取录音、热词和声纹，恢复文件前先等写入停止。 */
    suspend fun pauseRecordingForRestore() {
        val state = recording.controller.state.value
        check(state.activeId == null && !state.opening && state.recognizingId == null) { "请先结束录音或转写" }
        if (!paused) {
            paused = true
            recording.shutdown()
        }
    }

    suspend fun reloadRecording() {
        check(paused)
        val next = openRecording()
        try {
            withTimeout(15_000L) { next.controller.state.first { it.ready } }
        } catch (failure: Throwable) {
            runCatching { next.shutdown() }.onFailure(failure::addSuppressed)
            throw failure
        }
        recordings.value = next
        paused = false
    }

    suspend fun reloadRecordingIfPaused() {
        if (paused) reloadRecording()
    }

    suspend fun shutdown() = closeDesktopResources({ recording.shutdown() }, { theater.close() })

    override fun close() = runBlocking(Dispatchers.IO) { shutdown() }

    companion object {
        fun open(
            paths: PlatformPaths,
            preferences: KeyValueStoreFactory = DesktopKeyValueStoreFactory(paths.prefsDir),
            assets: PlatformAssets = DesktopPlatformAssets(),
            recordingFactory: () -> DesktopRecordingRuntime = { DesktopRecordingRuntime(paths, preferences, assets) },
        ): DesktopWave4StoryAndRecordingRuntime {
            val theater = DesktopTheaterRuntime(paths, preferences)
            return try {
                DesktopWave4StoryAndRecordingRuntime(theater, recordingFactory)
            } catch (failure: Throwable) {
                runCatching { theater.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }
}
