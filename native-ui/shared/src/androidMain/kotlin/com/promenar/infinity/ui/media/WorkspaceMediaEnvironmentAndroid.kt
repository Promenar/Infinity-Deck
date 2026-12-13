package com.promenar.infinity.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.media.WorkspaceMediaResolver

@Composable
internal actual fun rememberPlatformSessionMediaHost(sandboxed: Boolean): PlatformSessionMediaHost? {
    val context = LocalContext.current
    val application = (context.applicationContext as? InfinityApplication)?.takeUnless { sandboxed }
    return remember(application) {
        application?.let { app ->
            object : PlatformSessionMediaHost {
                override val resolver: WorkspaceMediaResolver get() = app.workspaceMediaResolver
                override fun cleanupShareCache() = MediaFileActions.cleanupShareCache(app)
            }
        }
    }
}
