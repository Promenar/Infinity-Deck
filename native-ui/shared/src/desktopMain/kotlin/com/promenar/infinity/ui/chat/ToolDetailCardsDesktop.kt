package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable

@Composable
internal actual fun currentBackgroundJobCardBridge(): BackgroundJobCardBridge? =
    LocalBackgroundJobCardBridge.current
