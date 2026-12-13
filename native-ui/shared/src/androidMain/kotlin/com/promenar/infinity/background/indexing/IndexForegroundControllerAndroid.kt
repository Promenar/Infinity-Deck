package com.promenar.infinity.background.indexing

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.promenar.infinity.data.rag.VectorizationQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal fun IndexForegroundController(
    context: Context,
    scope: CoroutineScope,
    queueState: StateFlow<VectorizationQueue.QueueState>,
    visible: StateFlow<Boolean>,
): IndexForegroundController {
    val app = context.applicationContext
    return IndexForegroundController(scope, queueState, visible) {
        ContextCompat.startForegroundService(app, Intent(app, IndexForegroundService::class.java))
    }
}
