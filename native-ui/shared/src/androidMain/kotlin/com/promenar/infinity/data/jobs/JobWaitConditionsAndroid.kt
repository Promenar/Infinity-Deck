package com.promenar.infinity.data.jobs

import android.os.FileObserver

internal actual val platformJobDirectoryWatcher: JobDirectoryWatcher = JobDirectoryWatcher { directory, changed ->
    val observer = object : FileObserver(directory, FileObserver.CREATE or FileObserver.MOVED_TO or FileObserver.CLOSE_WRITE or
        FileObserver.ATTRIB or FileObserver.DELETE_SELF or FileObserver.MOVE_SELF) {
        override fun onEvent(event: Int, path: String?) { changed() }
    }
    observer.startWatching()
    ({ observer.stopWatching() })
}
