package com.promenar.infinity.data.media

import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaSource
import java.io.InputStream

internal data class MediaMetadata(val width: Int? = null, val height: Int? = null, val durationMs: Long? = null)

internal fun interface WorkspaceMediaMetadataReader {
    fun read(kind: MediaKind, source: MediaSource, open: () -> InputStream): MediaMetadata
}
