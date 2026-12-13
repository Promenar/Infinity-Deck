package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** 桌面端未注入外部 GitHub 登录槽位时直接关闭宿主。 */
@Composable
internal actual fun DefaultSecretGitHubLoginContent(
    onLoggedIn: () -> Unit,
    onClose: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onClose()
    }
}
