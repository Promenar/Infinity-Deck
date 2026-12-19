package com.promenar.infinity.data.model.catalog

import android.content.Context
import com.promenar.infinity.platform.AndroidPlatformAssets

fun LocalModelRecommendationLoader.load(context: Context): List<LocalModelRecommendation> =
    load(AndroidPlatformAssets(context))

fun LocalModelRecommendationLoader.loadOrEmpty(context: Context): List<LocalModelRecommendation> =
    loadOrEmpty(AndroidPlatformAssets(context))

fun LocalModelRecommendationLoader.initializeBundled(context: Context): List<LocalModelRecommendation> =
    initializeBundled(AndroidPlatformAssets(context))
