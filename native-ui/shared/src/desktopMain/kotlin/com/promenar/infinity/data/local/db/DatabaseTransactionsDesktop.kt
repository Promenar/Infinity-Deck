package com.promenar.infinity.data.local.db

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job

/**
 * Desktop 侧 Room 2.8 的 `useWriterConnection` 会切入 `RoomDatabase.coroutineScope`（含独立 `SupervisorJob`），
 * 使调用方协程取消无法直接传进事务体；此处通过挂在调用方 `Job` 下的无子任务桥接 `Job` 实时转发取消信号，
 * 保证协程取消时立即中断事务、回滚写入并释放写连接，且不依赖任何内部协程 API。
 */
internal actual suspend fun <R> RoomDatabase.runInDatabaseTransaction(block: suspend () -> R): R {
    val callerJob = coroutineContext[Job]
    callerJob?.ensureActive()
    return useWriterConnection { transactor ->
        transactor.immediateTransaction {
            coroutineScope {
                val txJob = coroutineContext.job
                val cancelBridge = callerJob?.let { Job(parent = it) }
                val registration = cancelBridge?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        val cancellation = cause as? CancellationException
                            ?: CancellationException("事务调用方协程已取消", cause)
                        txJob.cancel(cancellation)
                    }
                }
                try {
                    callerJob?.ensureActive()
                    block()
                } finally {
                    registration?.dispose()
                    cancelBridge?.complete()
                }
            }
        }
    }
}

internal actual suspend fun RoomDatabase.isInPlatformDatabaseTransaction(): Boolean =
    useWriterConnection { it.inTransaction() }
