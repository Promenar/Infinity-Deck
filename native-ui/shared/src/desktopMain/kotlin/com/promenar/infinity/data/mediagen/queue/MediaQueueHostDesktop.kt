package com.promenar.infinity.data.mediagen.queue

import com.promenar.infinity.platform.LegacyContext

internal actual fun platformMediaQueueHost(context: LegacyContext): MediaQueueHost = inProcessMediaQueueHost(MediaQueueMessages { it.name })
