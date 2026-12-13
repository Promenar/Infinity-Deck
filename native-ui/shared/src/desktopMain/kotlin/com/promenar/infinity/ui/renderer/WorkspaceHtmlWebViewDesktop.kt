package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import java.io.File

@Composable
internal actual fun rememberPlatformHtmlMediaRootResolver(): (suspend (String) -> File?)? =
    LocalWorkspaceHtmlMediaRootResolver.current
