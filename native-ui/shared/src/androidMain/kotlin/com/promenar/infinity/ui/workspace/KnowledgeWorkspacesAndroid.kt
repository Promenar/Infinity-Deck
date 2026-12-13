package com.promenar.infinity.ui.workspace

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.workspace.WorkspaceLibrary

@Composable
internal actual fun rememberDefaultKnowledgeWorkspaceLibrary(): WorkspaceLibrary? =
    (LocalContext.current.applicationContext as? InfinityApplication)?.workspaceLibrary

@Composable
internal actual fun formatKnowledgeWorkspaceFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)
