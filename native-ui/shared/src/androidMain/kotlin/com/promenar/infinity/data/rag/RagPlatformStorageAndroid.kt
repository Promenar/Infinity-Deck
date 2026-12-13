package com.promenar.infinity.data.rag

import com.promenar.infinity.InfinityApplication
import java.io.File

internal actual fun defaultRagCheckpointRoot(directory: String, persistent: Boolean): File {
    val app = InfinityApplication.instance
    return File(if (persistent) app.filesDir else app.cacheDir, directory)
}
