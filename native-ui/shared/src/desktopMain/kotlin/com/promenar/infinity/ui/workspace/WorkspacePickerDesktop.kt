package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberDefaultWorkspacePickerHost(): WorkspacePickerHost? = null

@Composable
internal actual fun WorkspacePickerPermissionResumeEffect(onResume: () -> Unit) = Unit
