package com.promenar.infinity.ui.media

import android.content.Context
import android.net.Uri
import coil3.ImageLoader
import coil3.decode.ContentMetadata
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.Options
import coil3.toUri
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import okio.FileSystem
import okio.buffer
import okio.source

actual class WorkspaceMediaFetcher actual constructor(
    private val model: WorkspaceMediaModel,
    private val resolver: WorkspaceMediaResolver,
    private val openContentVideoSource: (String) -> ImageSource?,
) : Fetcher {
    actual override suspend fun fetch(): FetchResult =
        fetchWorkspaceMedia(model, resolver, openContentVideoSource)

    actual class Factory actual constructor(
        private val resolver: () -> WorkspaceMediaResolver,
    ) : Fetcher.Factory<WorkspaceMediaModel> {
        private var contentVideoSourceOpener: (String) -> ImageSource? = { null }

        /** Android 兼容构造：保留原有接 Context 打开 SAF 视频文件描述符的入口。 */
        constructor(
            context: Context,
            resolver: () -> WorkspaceMediaResolver,
        ) : this(resolver) {
            val appContext = context.applicationContext ?: context
            contentVideoSourceOpener = { uri ->
                val descriptor = appContext.contentResolver.openAssetFileDescriptor(Uri.parse(uri), "r")
                descriptor?.let {
                    ImageSource(
                        source = it.createInputStream().source().buffer(),
                        fileSystem = FileSystem.SYSTEM,
                        metadata = ContentMetadata(uri.toUri(), it),
                    )
                }
            }
        }

        actual override fun create(data: WorkspaceMediaModel, options: Options, imageLoader: ImageLoader): Fetcher =
            WorkspaceMediaFetcher(
                model = data,
                resolver = LabWorkspaceMediaResolvers.forSession(data.sessionId) ?: resolver(),
                openContentVideoSource = contentVideoSourceOpener,
            )
    }
}
