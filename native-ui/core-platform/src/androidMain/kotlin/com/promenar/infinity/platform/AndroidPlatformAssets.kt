package com.promenar.infinity.platform

import android.content.Context
import java.io.FileNotFoundException
import java.io.IOException

class AndroidPlatformAssets(context: Context) : PlatformAssets {
    private val assets = context.safeApplicationContext().assets
    override fun open(relativePath: String) = assets.open(normalizedAssetPath(relativePath))
    override fun list(relativeDir: String) = assets.list(normalizedAssetPath(relativeDir)).orEmpty().sorted()
    override fun exists(relativePath: String): Boolean {
        val path = normalizedAssetPath(relativePath)
        return try {
            assets.open(path).use { true }
        } catch (_: FileNotFoundException) { list(path).isNotEmpty() }
        catch (_: IOException) { list(path).isNotEmpty() }
    }
}
