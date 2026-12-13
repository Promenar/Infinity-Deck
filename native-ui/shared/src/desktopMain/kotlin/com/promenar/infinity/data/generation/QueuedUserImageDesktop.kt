package com.promenar.infinity.data.generation

import com.promenar.infinity.data.media.annotation.ImageAnnotationPreviewCodec
import java.util.Base64

internal actual suspend fun encodeQueuedAnnotationPreview(bytes: ByteArray): String? =
    "data:image/png;base64," + Base64.getEncoder().encodeToString(ImageAnnotationPreviewCodec.strip(bytes))
