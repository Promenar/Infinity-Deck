package com.promenar.infinity.ui.media

import coil3.ImageLoader
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.Options
import com.promenar.infinity.domain.media.WorkspaceMediaResolver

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
        actual override fun create(data: WorkspaceMediaModel, options: Options, imageLoader: ImageLoader): Fetcher =
            WorkspaceMediaFetcher(
                model = data,
                resolver = LabWorkspaceMediaResolvers.forSession(data.sessionId) ?: resolver(),
            )
    }
}
