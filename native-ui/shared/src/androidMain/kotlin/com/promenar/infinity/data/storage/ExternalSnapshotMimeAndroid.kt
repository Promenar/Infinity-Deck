package com.promenar.infinity.data.storage

internal actual fun externalSnapshotMime(name: String): String =
    com.promenar.infinity.share.core.AndroidSafImportRequestFactory.resolveMime(null, name)
