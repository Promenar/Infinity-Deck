package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.workspace.SessionWorkspace
import java.io.File

@Composable
internal actual fun rememberPlatformHtmlMediaRootResolver(): (suspend (String) -> File?)? {
    val application = LocalContext.current.applicationContext as? InfinityApplication
    return remember(application) {
        if (application != null) {
            val resolver: suspend (String) -> File? = { sessionId -> application.htmlMediaRoot(sessionId) }
            resolver
        } else {
            null
        }
    }
}

private suspend fun InfinityApplication.htmlMediaRoot(sessionId: String): File? =
    when (val workspace = sessionWorkspaceResolver.resolve(sessionId)) {
        is SessionWorkspace.Directory -> workspace.root
        SessionWorkspace.Private -> {
            val rootId = sessionRepository.getById(sessionId)?.workspaceRootUuid
            rootId?.let { workspaceRepository.getByUuid(it, it)?.physicalRootPath?.takeIf(String::isNotBlank)?.let(::File) }
        }
        is SessionWorkspace.Unavailable -> null
    }
