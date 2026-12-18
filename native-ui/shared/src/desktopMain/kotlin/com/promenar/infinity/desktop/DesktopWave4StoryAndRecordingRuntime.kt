package com.promenar.infinity.desktop

import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.recording.RecordingActivityMonitor
import com.promenar.infinity.recording.RecordingActivitySnapshot
import com.promenar.infinity.recording.RecordingMaintenanceGate
import com.promenar.infinity.recording.RecordingMaintenanceLease
import com.promenar.infinity.recording.toActivitySnapshot
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** 为桌面应用图提供剧场与录音后端入口。 */
internal class DesktopWave4StoryAndRecordingRuntime private constructor(
    val theater: DesktopTheaterRuntime,
    private val openRecording: () -> DesktopRecordingRuntime,
) : AutoCloseable, RecordingActivityMonitor, RecordingMaintenanceGate {
    private val recordings = MutableStateFlow(openRecording())
    val recordingChanges = recordings.asStateFlow()
    val recording get() = recordingChanges.value
    @OptIn(ExperimentalCoroutinesApi::class)
    override val activity: Flow<RecordingActivitySnapshot> = recordingChanges
        .flatMapLatest { it.controller.state.map { s -> s.toActivitySnapshot() } }
        .distinctUntilChanged()

    override fun currentActivity(): RecordingActivitySnapshot = recording.controller.state.value.toActivitySnapshot()

    val storyDefaultModelStore get() = theater.defaultModels
    val recordingModelInstaller get() = recording.modelInstaller
    val recordingLibrary get() = recording.library
    val recordingController get() = recording.controller
    val recordingExporter get() = recording.exporter
    private val maintenanceMutex = Mutex()
    private var paused = false
    private var closed = false
    private var activeLease: MaintenanceLease? = null

    override suspend fun acquireMaintenanceLease(reason: String): RecordingMaintenanceLease = maintenanceMutex.withLock {
        check(!closed) { "桌面录音运行时已关闭" }
        check(activeLease == null && !paused) { "录音已暂停维护" }
        check(!currentActivity().hasActiveMutation) { "请先结束录音或转写" }
        pauseRecordingLocked()
        MaintenanceLease(reason).also { activeLease = it }
    }

    /** 控制器在构造时读取录音、热词和声纹，恢复文件前先等写入停止。 */
    suspend fun pauseRecordingForRestore() = maintenanceMutex.withLock {
        check(!closed) { "桌面录音运行时已关闭" }
        check(activeLease == null) { "录音维护租约尚未释放" }
        if (paused) return@withLock
        check(!currentActivity().hasActiveMutation) { "请先结束录音或转写" }
        pauseRecordingLocked()
    }

    private suspend fun pauseRecordingLocked() {
        paused = true
        withContext(NonCancellable) { recording.shutdown() }
    }

    suspend fun reloadRecording() = maintenanceMutex.withLock {
        check(!closed) { "桌面录音运行时已关闭" }
        check(activeLease == null) { "录音维护租约尚未释放" }
        check(paused)
        reloadRecordingLocked()
    }

    private suspend fun reloadRecordingLocked() {
        val next = openRecording()
        try {
            withTimeout(15_000L) { next.controller.state.first { it.ready } }
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                runCatching { next.shutdown() }.onFailure(failure::addSuppressed)
            }
            throw failure
        }
        recordings.value = next
        paused = false
    }

    suspend fun reloadRecordingIfPaused() = maintenanceMutex.withLock {
        if (!closed && paused && activeLease == null) reloadRecordingLocked()
    }

    suspend fun shutdown() = maintenanceMutex.withLock {
        if (closed) return@withLock
        closed = true
        activeLease = null
        withContext(NonCancellable) {
            closeDesktopResources({ recording.shutdown() }, { theater.close() })
        }
    }

    override fun close() = runBlocking(Dispatchers.IO) { shutdown() }

    private inner class MaintenanceLease(override val reason: String) : RecordingMaintenanceLease {
        private val released = AtomicBoolean(false)

        override suspend fun release() = withContext(NonCancellable) {
            maintenanceMutex.withLock {
                if (!released.compareAndSet(false, true) || activeLease !== this@MaintenanceLease) return@withLock
                activeLease = null
                if (!closed) reloadRecordingLocked()
            }
        }

        override fun close() = runBlocking(Dispatchers.IO) { release() }
    }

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
