package com.promenar.infinity.background.generation

import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow

interface GenerationForegroundController {
    val failures: Flow<ForegroundServiceFailure>
    fun track(snapshot: GenerationTaskSnapshot): ForegroundStartResult
    fun trackSubagents(): ForegroundStartResult = ForegroundStartResult.StartedWithNotifications
    fun trackTheater(): ForegroundStartResult = ForegroundStartResult.StartedWithNotifications
}

expect class ForegroundStartNotAllowedCause : IllegalStateException

sealed interface ForegroundStartResult {
    data object StartedWithNotifications : ForegroundStartResult
    data object StartedWithoutNotifications : ForegroundStartResult
    data class NotAllowed(val cause: ForegroundStartNotAllowedCause) : ForegroundStartResult
    data class PermissionDenied(val cause: SecurityException) : ForegroundStartResult
}

enum class ForegroundServiceFailureOutcome { GENERATION_STOPPED }

data class ForegroundServiceFailure(
    val taskId: String,
    val outcome: ForegroundServiceFailureOutcome,
)

internal interface ForegroundServiceFailureReporter {
    fun reportFailure(taskId: String, outcome: ForegroundServiceFailureOutcome)
}

/** 宿主只提供各类前台工作入口，失败通知由共享控制器派发。 */
internal class CallbackGenerationForegroundController(
    private val startGeneration: (GenerationTaskSnapshot) -> ForegroundStartResult,
    private val startSubagents: () -> ForegroundStartResult,
    private val startTheater: () -> ForegroundStartResult,
) : GenerationForegroundController, ForegroundServiceFailureReporter {
    private val mutableFailures = MutableSharedFlow<ForegroundServiceFailure>(extraBufferCapacity = 8)
    override val failures: Flow<ForegroundServiceFailure> = mutableFailures
    override fun track(snapshot: GenerationTaskSnapshot) = startGeneration(snapshot)
    override fun trackSubagents() = startSubagents()
    override fun trackTheater() = startTheater()

    override fun reportFailure(taskId: String, outcome: ForegroundServiceFailureOutcome) {
        mutableFailures.tryEmit(ForegroundServiceFailure(taskId, outcome))
    }
}

object NoOpGenerationForegroundController : GenerationForegroundController {
    override val failures: Flow<ForegroundServiceFailure> = emptyFlow()
    override fun track(snapshot: GenerationTaskSnapshot) = ForegroundStartResult.StartedWithNotifications
}
