package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
internal actual fun rememberProductionCacheDir(): File {
    val context = LocalContext.current
    return remember(context) { context.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".") }
}
