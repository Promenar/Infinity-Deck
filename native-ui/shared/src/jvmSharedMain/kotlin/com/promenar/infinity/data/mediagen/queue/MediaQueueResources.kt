package com.promenar.infinity.data.mediagen.queue

import com.promenar.infinity.domain.mediagen.MediaTaskFailure
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_queue_remote_failed
import com.promenar.infinity.resources.media_queue_poll_failed
import com.promenar.infinity.resources.media_queue_download_failed
import com.promenar.infinity.resources.media_queue_result_unknown
import com.promenar.infinity.resources.media_queue_channel_unavailable
import com.promenar.infinity.resources.media_queue_invalid_output
import org.jetbrains.compose.resources.getString

suspend fun loadMediaQueueMessages(): MediaQueueMessages {
    val texts = mapOf(
        MediaTaskFailure.REMOTE to getString(Res.string.media_queue_remote_failed),
        MediaTaskFailure.POLL to getString(Res.string.media_queue_poll_failed),
        MediaTaskFailure.DOWNLOAD to getString(Res.string.media_queue_download_failed),
        MediaTaskFailure.SUBMISSION_UNKNOWN to getString(Res.string.media_queue_result_unknown),
        MediaTaskFailure.CHANNEL_UNAVAILABLE to getString(Res.string.media_queue_channel_unavailable),
        MediaTaskFailure.INVALID_OUTPUT to getString(Res.string.media_queue_invalid_output),
    )
    return MediaQueueMessages(texts::getValue)
}
