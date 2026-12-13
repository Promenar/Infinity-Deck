package com.promenar.infinity.background.generation

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import kotlinx.coroutines.flow.Flow

actual typealias ForegroundStartNotAllowedCause = ForegroundServiceStartNotAllowedException

class AndroidGenerationForegroundController(
    context: Context,
) : GenerationForegroundController, ForegroundServiceFailureReporter {
    private val applicationContext = context.applicationContext
    private val callbacks = CallbackGenerationForegroundController(
        startGeneration = { snapshot -> start(GenerationForegroundService.trackIntent(applicationContext, snapshot)) },
        startSubagents = { start(GenerationForegroundService.trackSubagentsIntent(applicationContext)) },
        startTheater = { start(GenerationForegroundService.trackTheaterIntent(applicationContext)) },
    )

    override val failures: Flow<ForegroundServiceFailure> get() = callbacks.failures
    override fun track(snapshot: GenerationTaskSnapshot) = callbacks.track(snapshot)
    override fun trackSubagents() = callbacks.trackSubagents()
    override fun trackTheater() = callbacks.trackTheater()

    private fun start(intent: android.content.Intent): ForegroundStartResult = try {
        ContextCompat.startForegroundService(
            applicationContext,
            intent,
        )
        if (
            Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            ForegroundStartResult.StartedWithNotifications
        } else {
            ForegroundStartResult.StartedWithoutNotifications
        }
    } catch (error: ForegroundServiceStartNotAllowedException) {
        ForegroundStartResult.NotAllowed(error)
    } catch (error: SecurityException) {
        ForegroundStartResult.PermissionDenied(error)
    }

    override fun reportFailure(taskId: String, outcome: ForegroundServiceFailureOutcome) {
        callbacks.reportFailure(taskId, outcome)
    }
}
