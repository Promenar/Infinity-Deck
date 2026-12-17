package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

internal fun acceptDraftDrop(region: Rect?, point: Offset): Boolean = region?.contains(point) == true
