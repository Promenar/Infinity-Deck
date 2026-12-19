package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.recording.contracts.RecordingBinaryDownloadGateway
import com.promenar.infinity.recording.host.InfinityRecordingBinaryDownloadGateway
import com.promenar.infinity.recording.host.RecordingAsrHttpDownload
import com.promenar.infinity.recording.host.RecordingRefineHttpDownload
import java.io.File
import kotlinx.coroutines.CoroutineScope

internal fun RecordingAsrModelManager(
    context: Context,
    scope: CoroutineScope,
    downloadGateway: RecordingBinaryDownloadGateway = InfinityRecordingBinaryDownloadGateway(ModelDownloader(context)),
): RecordingAsrModelManager =
    RecordingAsrModelManager(
        File(context.filesDir, "asr-models"), scope, RecordingAsrHttpDownload(downloadGateway), { context.assets.open(it) },
    )

internal fun RecordingRefineModelManager(
    context: Context,
    scope: CoroutineScope,
    downloadGateway: RecordingBinaryDownloadGateway = InfinityRecordingBinaryDownloadGateway(ModelDownloader(context)),
): RecordingRefineModelManager =
    RecordingRefineModelManager(
        File(context.filesDir, "asr-models"),
        scope,
        RecordingRefineHttpDownload(downloadGateway),
    )

internal actual fun isPlatformStorageExhausted(error: Throwable): Boolean =
    error is android.system.ErrnoException && error.errno == android.system.OsConstants.ENOSPC
