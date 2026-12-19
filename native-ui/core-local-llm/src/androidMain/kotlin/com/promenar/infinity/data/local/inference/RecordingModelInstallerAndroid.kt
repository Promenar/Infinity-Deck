package com.promenar.infinity.data.local.inference

import android.content.Context
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.AndroidPlatformAssets
import java.io.File
import kotlinx.coroutines.CoroutineScope

fun ModelDownloader(context: Context): ModelDownloader = ModelDownloader(File(context.filesDir, "models"))

fun LocalModelRevisionStore(context: Context): LocalModelRevisionStore = LocalModelRevisionStore(
    File(context.filesDir, "models"),
    revisionPreferences(context),
)

fun RecordingModelInstaller(context: Context, scope: CoroutineScope): RecordingModelInstaller {
    val assets = AndroidPlatformAssets(context)
    return RecordingModelInstaller(
        modelsDir = File(context.filesDir, "models"),
        preferences = revisionPreferences(context),
        downloader = ModelDownloader(context),
        scope = scope,
        totalRamBytes = { readAndroidTotalRamBytes(context) },
        recommendations = { LocalModelRecommendationLoader.current(assets) },
    )
}

private fun revisionPreferences(context: Context) =
    AndroidKeyValueStoreFactory(context).open("local_model_revision")
