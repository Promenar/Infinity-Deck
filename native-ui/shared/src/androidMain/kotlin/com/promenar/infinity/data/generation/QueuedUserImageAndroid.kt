package com.promenar.infinity.data.generation

internal actual suspend fun encodeQueuedAnnotationPreview(bytes: ByteArray): String? =
    com.promenar.infinity.ui.chat.ChatImageEncoder.encodeAnnotatedPreview(bytes)
