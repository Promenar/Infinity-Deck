package com.promenar.infinity.data.repository

import java.io.File
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Linux 命令不占扫描锁；只在索引提交阶段与命令开始/结束互斥。 */
internal object WorkspaceExternalMutationCoordinator {
    private class RootState {
        val commit = Mutex()
        val active = MutableStateFlow(0)
        val longTasks = MutableStateFlow(0)
        var epoch = 0L
    }
    private val roots = java.util.concurrent.ConcurrentHashMap<String, RootState>()
    private fun state(root: Path) = roots.computeIfAbsent(root.toFile().canonicalPath) { RootState() }

    suspend fun begin(root: Path): suspend () -> Unit = register(root, longRunning = false)

    private suspend fun register(root: Path, longRunning: Boolean): suspend () -> Unit {
        val state = state(root)
        val count = if (longRunning) state.longTasks else state.active
        state.commit.withLock { count.value++; state.epoch++ }
        val closed = AtomicBoolean()
        return {
            withContext(NonCancellable) {
                if (closed.compareAndSet(false, true)) state.commit.withLock { count.value--; state.epoch++ }
            }
        }
    }

    /** /workspace 与 /home/session 可以绑定同一个物理根；命令在每个实际根仅登记一次。 */
    suspend fun beginLinuxCommand(
        workspace: File,
        home: File?,
        longRunning: Boolean,
        protectHome: suspend () -> (suspend () -> Unit),
    ): suspend () -> Unit {
        val roots = listOfNotNull(workspace, home).map(File::getCanonicalFile).distinct()
        val releases = mutableListOf<suspend () -> Unit>()
        val closed = AtomicBoolean()
        val finish: suspend () -> Unit = {
            if (closed.compareAndSet(false, true)) withContext(NonCancellable) {
                var failure: Throwable? = null
                for (release in releases.asReversed()) {
                    try { release() } catch (error: Throwable) {
                        failure?.addSuppressed(error) ?: run { failure = error }
                    }
                }
                failure?.let { throw it }
            }
        }
        try {
            // 根身份先取证，收尾时先恢复再解除相应物理根的登记。
            val releaseHome = protectHome()
            try {
                for (root in roots) releases += register(root.toPath(), longRunning)
            } finally { releases += releaseHome }
        } catch (failure: Throwable) {
            try { finish() } catch (cleanup: Throwable) { failure.addSuppressed(cleanup) }
            throw failure
        }
        return finish
    }

    fun hasLongTasks(root: Path): Boolean = state(root).longTasks.value != 0

    suspend fun awaitIdle(root: Path) { state(root).active.first { it == 0 } }

    suspend fun scanEpoch(root: Path): Long = state(root).let { state ->
        state.commit.withLock {
            if (state.active.value != 0) throw WorkspaceScanInvalidatedException()
            state.epoch
        }
    }

    suspend fun <T> indexedMutation(root: Path, block: suspend () -> T): T = state(root).let { state ->
        state.commit.withLock {
            if (state.active.value != 0) throw WorkspaceScanInvalidatedException()
            block()
        }
    }

    suspend fun <T> commit(root: Path, epoch: Long, block: suspend () -> T): T = state(root).let { state ->
        state.commit.withLock {
            if (state.active.value != 0 || state.epoch != epoch) throw WorkspaceScanInvalidatedException()
            block()
        }
    }

}

internal class WorkspaceScanInvalidatedException : IllegalStateException("扫描期间发生 Linux 写入，需要重新扫描")
