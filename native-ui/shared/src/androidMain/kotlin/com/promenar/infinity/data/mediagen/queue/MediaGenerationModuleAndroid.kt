package com.promenar.infinity.data.mediagen.queue

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.promenar.infinity.R
import com.promenar.infinity.background.mediagen.MediaGenerationForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.domain.mediagen.MediaTaskFailure

internal actual fun platformMediaQueueHost(context: Context): MediaQueueHost {
    val app = context.applicationContext
    return object : MediaQueueHost {
        override val messages = MediaQueueMessages { failure -> app.getString(mediaQueueErrorResource(failure)) }

        override suspend fun start(resume: () -> Unit) = withContext(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) { resume() }
            })
        }

        override suspend fun run(queue: PersistentMediaGenerationQueue) {
            ContextCompat.startForegroundService(app, Intent(app, MediaGenerationForegroundService::class.java))
        }
    }
}

fun mediaQueueErrorResource(failure: MediaTaskFailure): Int = when (failure) {
    MediaTaskFailure.REMOTE -> R.string.media_queue_remote_failed
    MediaTaskFailure.POLL -> R.string.media_queue_poll_failed
    MediaTaskFailure.DOWNLOAD -> R.string.media_queue_download_failed
    MediaTaskFailure.SUBMISSION_UNKNOWN -> R.string.media_queue_result_unknown
    MediaTaskFailure.CHANNEL_UNAVAILABLE -> R.string.media_queue_channel_unavailable
    MediaTaskFailure.INVALID_OUTPUT -> R.string.media_queue_invalid_output
}
