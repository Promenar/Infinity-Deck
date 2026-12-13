package com.promenar.infinity.data.jobs

import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileSystems
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_DELETE
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY

internal actual val platformJobDirectoryWatcher = JobDirectoryWatcher { directory, changed ->
    val service = FileSystems.getDefault().newWatchService()
    try {
        directory.toPath().register(service, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE)
    } catch (failure: Throwable) {
        service.close()
        throw failure
    }
    Thread({
        try {
            val key = service.take()
            key.pollEvents()
            changed()
        } catch (_: ClosedWatchServiceException) {
            // 等待结束时关闭监听。
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            service.close()
        }
    }, "infinity-job-file-watch").apply {
        isDaemon = true
        start()
    }
    ({ service.close() })
}
