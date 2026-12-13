package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.workspace.WorkspaceLibrary
import com.promenar.infinity.platform.PlatformFormatters

@Composable
internal actual fun rememberDefaultKnowledgeWorkspaceLibrary(): WorkspaceLibrary? =
    LocalKnowledgeWorkspaceLibrary.current

@Composable
internal actual fun formatKnowledgeWorkspaceFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)
