package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.git.remote.LazyGitCredentialStore
import com.promenar.infinity.data.git.remote.OAuthDeviceLogin
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.settings.GitCredentialSettingsViewModel
import com.promenar.infinity.ui.settings.GitHubLoginSheet
import com.promenar.infinity.ui.settings.GitHubLoginSheetActions
import com.promenar.infinity.ui.settings.GitHubLoginState
import com.promenar.infinity.ui.settings.openGitHubVerification
import com.promenar.infinity.ui.settings.rememberGitCredentialSettingsViewModelFactory
import okhttp3.OkHttpClient

/**
 * 桌面端默认实现：复用设置 › 钥匙串 / Git 凭据同源的设备码登录与授权面板，
 * 登录成功后 github.com 凭据经同一密钥存储写入并回调保密输入协调器；未配置 OAuth client_id 时安全关闭。
 */
@Composable
internal actual fun DefaultSecretGitHubLoginContent(
    onLoggedIn: () -> Unit,
    onClose: () -> Unit,
) {
    val latestOnLoggedIn by rememberUpdatedState(onLoggedIn)
    val latestOnClose by rememberUpdatedState(onClose)
    val latestUiActions by rememberUpdatedState(LocalPlatformUiActions.current)

    val hostFactory = rememberGitCredentialSettingsViewModelFactory()
    val graph = LocalDesktopSessionSettingsGraph.current
    val clientId = AppBuildInfo.githubOAuthClientId
    val fallbackFactory = remember(hostFactory == null, graph, clientId) {
        if (hostFactory != null || graph == null || clientId.isBlank()) {
            null
        } else {
            viewModelFactory {
                initializer {
                    val http = OkHttpClient()
                    val store = SecretGitCredentialStore(graph.secretStore)
                    val login = OAuthDeviceLogin(
                        clientId = clientId,
                        httpClient = http,
                        credentials = LazyGitCredentialStore { store },
                    )
                    GitCredentialSettingsViewModel(
                        store = { store },
                        githubLogin = login,
                    ).also { vm ->
                        vm.addCloseable(
                            AutoCloseable {
                                runCatching {
                                    http.dispatcher.cancelAll()
                                    http.connectionPool.evictAll()
                                    http.dispatcher.executorService.shutdown()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val factory = hostFactory ?: fallbackFactory
    if (factory == null) {
        LaunchedEffect(Unit) {
            latestOnClose()
        }
        return
    }

    val vmKey = if (hostFactory != null) {
        "secret_input_github_login:host"
    } else {
        "secret_input_github_login:${System.identityHashCode(graph)}:$clientId"
    }
    val viewModel: GitCredentialSettingsViewModel = viewModel(
        key = vmKey,
        factory = factory,
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        if (viewModel.state.value.githubLoginAvailable) {
            viewModel.startGitHubLogin()
        } else {
            latestOnClose()
        }
    }
    val loggedIn = state.githubLogin is GitHubLoginState.Success
    LaunchedEffect(loggedIn) {
        if (loggedIn) latestOnLoggedIn()
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.closeGitHubLogin()
        }
    }
    val close = {
        viewModel.closeGitHubLogin()
        latestOnClose()
    }
    GitHubLoginSheet(
        state = state.githubLogin,
        actions = GitHubLoginSheetActions(
            onCancel = close,
            onRetry = viewModel::startGitHubLogin,
            onOpenBrowser = { uri, code -> openGitHubVerification(latestUiActions, uri, code) },
            onDone = close,
        ),
    )
}
