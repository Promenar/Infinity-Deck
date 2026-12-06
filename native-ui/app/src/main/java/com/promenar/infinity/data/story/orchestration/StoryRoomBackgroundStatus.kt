package com.promenar.infinity.data.story.orchestration

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class StoryBackgroundStageState { IDLE, RUNNING, SUCCESS, FAILED, UNCONFIGURED }

data class StoryBackgroundStageStatus(
    val state: StoryBackgroundStageState = StoryBackgroundStageState.IDLE,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val lastError: String? = null,
)

data class StoryRoomBackgroundStatus(
    val memoryEmbedding: StoryBackgroundStageStatus = StoryBackgroundStageStatus(),
    val graphExtraction: StoryBackgroundStageStatus = StoryBackgroundStageStatus(),
    val rollingSummary: StoryBackgroundStageStatus = StoryBackgroundStageStatus(),
    val loreIndexing: StoryBackgroundStageStatus = StoryBackgroundStageStatus(),
)

internal class StoryBackgroundStatusStore {
    private val mutable = MutableStateFlow<Map<String, StoryRoomBackgroundStatus>>(emptyMap())
    val state: StateFlow<Map<String, StoryRoomBackgroundStatus>> = mutable.asStateFlow()

    fun update(sessionId: String, transform: (StoryRoomBackgroundStatus) -> StoryRoomBackgroundStatus) {
        mutable.update { old ->
            val status = transform(old[sessionId] ?: StoryRoomBackgroundStatus())
            if (status == StoryRoomBackgroundStatus()) old - sessionId else old + (sessionId to status)
        }
    }

    fun remove(sessionId: String) {
        mutable.update { it - sessionId }
    }

    fun updateLore(sessionId: String, stages: Collection<StoryBackgroundStageStatus>) {
        val state = listOf(StoryBackgroundStageState.RUNNING, StoryBackgroundStageState.FAILED,
            StoryBackgroundStageState.UNCONFIGURED, StoryBackgroundStageState.SUCCESS).firstOrNull { candidate ->
            stages.any { it.state == candidate }
        } ?: StoryBackgroundStageState.IDLE
        update(sessionId) { it.copy(loreIndexing = StoryBackgroundStageStatus(
            state, stages.sumOf { stage -> stage.completedCount }, stages.sumOf { stage -> stage.totalCount },
            stages.firstNotNullOfOrNull { stage -> stage.lastError },
        )) }
    }
}
