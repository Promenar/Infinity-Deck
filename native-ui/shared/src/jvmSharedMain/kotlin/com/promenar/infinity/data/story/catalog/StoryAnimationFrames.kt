package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.Closeable

internal expect interface StoryAnimationFrames : Closeable
internal expect fun decodeStoryAnimation(bytes: ByteArray, format: StoryPortraitContainer.Format): StoryAnimationFrames
internal expect fun storyAnimationFramePng(
    frames: StoryAnimationFrames, timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int,
): ByteArray
