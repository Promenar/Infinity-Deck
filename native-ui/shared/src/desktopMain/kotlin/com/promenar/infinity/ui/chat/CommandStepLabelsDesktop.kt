package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberBackgroundJobLabels(): Map<String, String> = LocalBackgroundJobLabels.current

@Composable
internal actual fun currentAgentSessionId(): String? = LocalChatSessionId.current
