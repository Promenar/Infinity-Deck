package com.promenar.infinity.data.local.inference

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher

internal object LocalInferenceDispatcher {
    private val nextThread = AtomicInteger()

    // 隔离阻塞的本地推理调用，为界面线程保留调度机会。
    val dispatcher: CoroutineDispatcher = Executors.newFixedThreadPool(2) {
        Thread(it, "infinity-local-inference-${nextThread.incrementAndGet()}").apply {
            isDaemon = true
            priority = (Thread.NORM_PRIORITY - 2).coerceAtLeast(Thread.MIN_PRIORITY)
        }
    }.asCoroutineDispatcher()
}
