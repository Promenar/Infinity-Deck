package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File

internal expect suspend fun encodeStoryAnimation(
    frames: StoryAnimationFrames,
    crop: NormalizedCropRect,
    width: Int,
    height: Int,
    startMs: Long,
    endMs: Long,
    destination: File,
)
