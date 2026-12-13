package com.promenar.infinity.data.story.agent

import android.content.Context
import android.net.Uri
import com.promenar.infinity.data.story.catalog.StoryVideoMetadata
import com.promenar.infinity.data.story.catalog.readVideoMetadata
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import java.io.File

internal fun TheaterWorkspaceMedia(
    context: Context,
    resolver: WorkspaceMediaResolver,
    stagingDirectory: File,
    inspectVideo: (File) -> StoryVideoMetadata = { readVideoMetadata(context, Uri.fromFile(it)) },
): TheaterWorkspaceMedia = TheaterWorkspaceMedia(resolver, stagingDirectory, inspectVideo)
