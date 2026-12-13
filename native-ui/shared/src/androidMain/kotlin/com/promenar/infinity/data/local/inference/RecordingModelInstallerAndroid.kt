package com.promenar.infinity.data.local.inference

import android.content.Context
import com.promenar.infinity.platform.asKeyValueStore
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
    )


private fun revisionPreferences(context: Context) =
    context.getSharedPreferences("local_model_revision", Context.MODE_PRIVATE).asKeyValueStore("local_model_revision")
