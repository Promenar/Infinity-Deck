package com.promenar.infinity.data.story.catalog

data class StoryDefaultModels(
    val chatModelId: String? = null,
    val speechModelId: String? = null,
    val portraitDisplayMode: StoryPortraitDisplayMode = StoryPortraitDisplayMode.AMBIENT,
    val hostModelId: String? = null,
)
