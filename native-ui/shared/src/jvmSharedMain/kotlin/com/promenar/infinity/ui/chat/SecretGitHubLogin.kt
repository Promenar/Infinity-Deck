package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable

@Composable
internal expect fun DefaultSecretGitHubLoginContent(
    onLoggedIn: () -> Unit,
    onClose: () -> Unit,
)

/**
 * 保密输入卡上的“改用浏览器登录 GitHub”宿主：
 * 支持通过 [githubLoginSlot] 注入自定义登录面板；未提供时使用平台默认实现（Android 端复用 `GitHubLoginSheet`，桌面端未配置时直接关闭）。
 */
@Composable
internal fun SecretGitHubLoginHost(
    onLoggedIn: () -> Unit,
    onClose: () -> Unit,
    githubLoginSlot: (@Composable () -> Unit)? = null,
) {
    if (githubLoginSlot != null) {
        githubLoginSlot()
    } else {
        DefaultSecretGitHubLoginContent(onLoggedIn = onLoggedIn, onClose = onClose)
    }
}
