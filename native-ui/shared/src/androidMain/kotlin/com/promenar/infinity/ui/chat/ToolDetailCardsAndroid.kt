package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.ui.chat.components.LocalAgentActivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Composable
internal actual fun currentBackgroundJobCardBridge(): BackgroundJobCardBridge? {
    LocalBackgroundJobCardBridge.current?.let { return it }
    val access = LocalAgentActivity.current ?: return null
    return remember(access) {
        object : BackgroundJobCardBridge {
            override fun observeRunning(jobId: String): Flow<Boolean> {
                val jobs = access.jobs ?: return flowOf(false)
                return jobs.observe(access.sessionId)
                    .map { list -> list.any { it.id == jobId && it.state == BackgroundJobState.RUNNING } }
                    .distinctUntilChanged()
            }

            override suspend fun stop(jobId: String) {
                access.jobs?.stop(jobId)
            }

            override val openLogAction: ((String) -> Unit)? = access.onOpenLog
        }
    }
}
