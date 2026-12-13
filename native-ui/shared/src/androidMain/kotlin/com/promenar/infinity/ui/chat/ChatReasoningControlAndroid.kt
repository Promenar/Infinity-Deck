package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape

@Composable
internal actual fun rememberComposerChipShape(): Shape = LocalComposerIslandStyle.current.chipShape
