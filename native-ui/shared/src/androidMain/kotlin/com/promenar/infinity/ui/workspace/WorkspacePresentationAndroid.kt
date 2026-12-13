package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceLabel
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.workspace_missing_name
import org.jetbrains.compose.resources.stringResource

fun SessionWorkspace.toUi(): SessionWorkspaceUi = when (this) {
    SessionWorkspace.Private -> SessionWorkspaceUi.Private
    is SessionWorkspace.Directory -> SessionWorkspaceUi.Directory(
        workspace.id, workspace.displayName, workspace.kind, workspace.location,
    )
    is SessionWorkspace.Unavailable -> SessionWorkspaceUi.Unavailable(
        workspaceId, workspace?.displayName, workspace?.kind, workspace?.location, reason,
    )
}

@Composable
fun workspaceLabelText(label: WorkspaceLabel): String = when (label) {
    WorkspaceLabel.Private -> privateWorkspaceLabel()
    is WorkspaceLabel.Registered -> label.name
    is WorkspaceLabel.Missing -> stringResource(Res.string.workspace_missing_name)
}
