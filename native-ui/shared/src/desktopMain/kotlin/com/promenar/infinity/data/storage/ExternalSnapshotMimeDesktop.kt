package com.promenar.infinity.data.storage

import com.promenar.infinity.platform.MimeTypes

internal actual fun externalSnapshotMime(name: String): String =
    MimeTypes.fromFileName(name) ?: "application/octet-stream"
