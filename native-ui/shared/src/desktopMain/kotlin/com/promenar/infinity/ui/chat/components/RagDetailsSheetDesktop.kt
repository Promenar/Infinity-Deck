package com.promenar.infinity.ui.chat.components

import androidx.compose.runtime.Composable

@Composable
internal actual fun currentOpenLibraryDocument(): ((documentId: String, chunkContent: String?) -> Unit)? =
    LocalRagOpenLibraryDocument.current
