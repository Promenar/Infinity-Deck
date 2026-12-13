package com.promenar.infinity.data.model.catalog

import android.app.Application

private const val ASSET_PATH = "model-catalog/models-dev.normalized.json"

fun BundledModelCatalog.Companion.load(application: Application): BundledModelCatalog =
    fromJson(application.assets.open(ASSET_PATH).bufferedReader().use { it.readText() })

fun ModelCatalogRuntime.initialize(application: Application) =
    initialize { BundledModelCatalog.load(application) }
