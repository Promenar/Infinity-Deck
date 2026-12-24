package com.promenar.infinity.data.story.catalog

data class StoryDefaultModels(
    val chatModelId: String? = null,
    val speechModelId: String? = null,
    val portraitDisplayMode: StoryPortraitDisplayMode = StoryPortraitDisplayMode.AMBIENT,
    val hostModelId: String? = null,
    val sceneBackdropMode: StorySceneBackdropMode = StorySceneBackdropMode.FULLSCREEN,
    val sceneScrimLevel: StorySceneScrimLevel = StorySceneScrimLevel.BALANCED,
    val opaquePortraitScenePolicy: StoryOpaquePortraitScenePolicy = StoryOpaquePortraitScenePolicy.SCENE_FIRST,
)
