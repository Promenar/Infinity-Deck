package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.ui.common.legacyGeneratedImageRoots

@Composable
internal actual fun rememberPlatformLegacyGeneratedRoots(): List<String> {
    val context = LocalContext.current
    return remember(context) {
        legacyGeneratedImageRoots(runCatching { context.filesDir }.getOrNull())
    }
}
