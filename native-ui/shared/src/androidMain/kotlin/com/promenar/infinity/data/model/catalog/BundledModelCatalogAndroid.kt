package com.promenar.infinity.data.model.catalog

import android.app.Application
import com.promenar.infinity.platform.AndroidPlatformAssets

fun BundledModelCatalog.Companion.load(application: Application): BundledModelCatalog =
    load(AndroidPlatformAssets(application))

fun ModelCatalogRuntime.initialize(application: Application) =
    initialize(AndroidPlatformAssets(application))
