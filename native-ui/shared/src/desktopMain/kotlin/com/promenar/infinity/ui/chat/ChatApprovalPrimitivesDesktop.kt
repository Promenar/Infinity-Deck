package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable

@Composable
internal actual fun resolveApprovalToolTitle(name: String): String =
    knownApprovalToolTitleOrNull(name) ?: name
