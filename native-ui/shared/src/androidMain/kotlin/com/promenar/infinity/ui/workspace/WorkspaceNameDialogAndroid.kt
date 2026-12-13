package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.workspace.FolderNameError

@Composable
internal fun folderNameErrorText(error: FolderNameError, project: Boolean): String =
    folderNameErrorText(error.toShared(), project)

internal fun FolderNameError.toShared(): WorkspaceFolderNameError = when (this) {
    FolderNameError.EMPTY -> WorkspaceFolderNameError.EMPTY
    FolderNameError.INVALID -> WorkspaceFolderNameError.INVALID
    FolderNameError.RESERVED -> WorkspaceFolderNameError.RESERVED
    FolderNameError.EXISTS -> WorkspaceFolderNameError.EXISTS
}
