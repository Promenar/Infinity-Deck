package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.RecordingSpeakerHttpDownload
import java.io.File
import kotlinx.coroutines.CoroutineScope

internal fun RecordingSpeakerModelManager(context: Context, scope: CoroutineScope): RecordingSpeakerModelManager =
    RecordingSpeakerModelManager(
        File(context.filesDir, "speaker-models/v1"),
        scope,
        RecordingSpeakerHttpDownload(ModelDownloader(context)),
        logger = InfinityRecordingLogger,
    )
