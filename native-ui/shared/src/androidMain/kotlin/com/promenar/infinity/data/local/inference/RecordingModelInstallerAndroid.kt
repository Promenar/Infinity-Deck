package com.promenar.infinity.data.local.inference

import android.content.Context
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.recording.RecordingHardwareAdvisor
import java.io.File
import kotlinx.coroutines.CoroutineScope

fun ModelDownloader(context: Context): ModelDownloader = ModelDownloader(File(context.filesDir, "models"))

internal fun LocalModelRevisionStore(context: Context): LocalModelRevisionStore = LocalModelRevisionStore(
    File(context.filesDir, "models"), revisionPreferences(context),
)

internal fun RecordingModelInstaller(context: Context, scope: CoroutineScope): RecordingModelInstaller =
    RecordingModelInstaller(
        File(context.filesDir, "models"), revisionPreferences(context),
        ModelDownloader(context), scope,
        totalRamBytes = {
            runCatching { RecordingHardwareAdvisor.readMetrics(context).totalRamBytes }.getOrDefault(7_000_000_000L)
        },
    )


private fun revisionPreferences(context: Context) =
    context.getSharedPreferences("local_model_revision", Context.MODE_PRIVATE).asKeyValueStore("local_model_revision")
