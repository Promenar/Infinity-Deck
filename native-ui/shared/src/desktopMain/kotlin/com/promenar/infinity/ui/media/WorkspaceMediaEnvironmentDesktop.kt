package com.promenar.infinity.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import java.io.File

@Composable
internal actual fun rememberPlatformSessionMediaHost(sandboxed: Boolean): PlatformSessionMediaHost? {
    val resolver = LocalSessionWorkspaceMediaResolver.current?.takeUnless { sandboxed } ?: return null
    return remember(resolver) {
        object : PlatformSessionMediaHost {
            override val resolver: WorkspaceMediaResolver get() = resolver
            override fun cleanupShareCache() {
                MediaFileActions.cleanupShareCache(File(System.getProperty("java.io.tmpdir")))
            }
        }
    }
}
