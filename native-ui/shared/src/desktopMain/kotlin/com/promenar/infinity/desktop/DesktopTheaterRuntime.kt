package com.promenar.infinity.desktop

import com.promenar.infinity.data.story.agent.TheaterWorkspaceMedia
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import java.nio.file.Files
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformPaths

internal class DesktopTheaterRuntime(
    private val paths: PlatformPaths,
    preferences: KeyValueStoreFactory,
) : AutoCloseable {
    val defaultModels = StoryDefaultModelStore(preferences.open(StoryDefaultModelStore.PREFERENCES_NAME))

    fun workspaceMedia(resolver: WorkspaceMediaResolver): TheaterWorkspaceMedia =
        TheaterWorkspaceMedia(resolver, Files.createDirectories(paths.cacheDir.toPath()).toFile())

    override fun close() = defaultModels.close()
}
