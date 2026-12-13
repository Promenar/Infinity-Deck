package com.promenar.infinity.ui.ssh

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.git.remote.GitCredentialStore
import com.promenar.infinity.data.git.remote.GitHubDeviceLogin
import com.promenar.infinity.data.git.remote.LazyGitCredentialStore
import com.promenar.infinity.data.git.remote.OAuthDeviceLogin
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.ssh.SshTerminalIdlePolicy
import com.promenar.infinity.data.ssh.SshUserPromptBroker
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.keychain.KeychainRepository
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.ui.chat.LocalToolLiveOutput
import java.io.File
import java.net.URI
import okhttp3.OkHttpClient

/**
 * 桌面端钥匙串 / Git 凭据 / SSH 主机与终端 / 远程面板共享的真实后端宿主。
 * 统一绑定 [DesktopAppGraph] 的数据库、钥匙串存储、SSH 主机库、偏好设置、用户提示代理与 SSH 运行时。
 */
class DesktopKeychainSshHost private constructor(
    val graph: DesktopAppGraph,
    val sshRuntime: SshRuntime,
    private val ownsRuntime: Boolean,
    val toolLiveOutputStore: ToolLiveOutputStore,
    val gitCredentialStore: GitCredentialStore,
    val gitHubDeviceLogin: GitHubDeviceLogin?,
    private val ownedHttpClient: OkHttpClient?,
    val settingsPrefs: KeyValueStore,
) : AutoCloseable {
    val keychainRepository: KeychainRepository get() = graph.keychainRepository
    val sshHostStore: SshHostStore get() = graph.sshHostStore
    val sshUserPrompts: SshUserPromptBroker get() = graph.wave2S2.sshPrompts

    override fun close() {
        if (ownsRuntime) {
            SshUserTerminals.closeFor(sshRuntime)
            runCatching { sshRuntime.close() }
        }
        ownedHttpClient?.let { client ->
            runCatching {
                client.dispatcher.cancelAll()
                client.connectionPool.evictAll()
                client.dispatcher.executorService.shutdown()
            }
        }
    }

    companion object {
        fun create(
            graph: DesktopAppGraph,
            sshRuntime: SshRuntime? = null,
            toolLiveOutputStore: ToolLiveOutputStore = ToolLiveOutputStore(),
            gitCredentialStore: GitCredentialStore = SecretGitCredentialStore(graph.secretStore),
            gitHubDeviceLogin: GitHubDeviceLogin? = null,
        ): DesktopKeychainSshHost {
            val settingsPrefs = graph.preferences.open(SshTerminalIdlePolicy.PREFERENCES_NAME)
            val ownsRuntime = sshRuntime == null
            val resolvedRuntime = sshRuntime ?: SshRuntime(
                store = graph.sshHostStore,
                uiIdleTimeoutMs = { SshTerminalIdlePolicy.read(settingsPrefs).timeoutMillis },
                liveOutput = toolLiveOutputStore,
            )
            var ownedHttp: OkHttpClient? = null
            val resolvedGitHubLogin = gitHubDeviceLogin ?: AppBuildInfo.githubOAuthClientId
                .takeIf(String::isNotBlank)
                ?.let { clientId ->
                    val http = OkHttpClient().also { ownedHttp = it }
                    OAuthDeviceLogin(
                        clientId = clientId,
                        httpClient = http,
                        credentials = LazyGitCredentialStore { gitCredentialStore },
                    )
                }
            return DesktopKeychainSshHost(
                graph = graph,
                sshRuntime = resolvedRuntime,
                ownsRuntime = ownsRuntime,
                toolLiveOutputStore = toolLiveOutputStore,
                gitCredentialStore = gitCredentialStore,
                gitHubDeviceLogin = resolvedGitHubLogin,
                ownedHttpClient = ownedHttp,
                settingsPrefs = settingsPrefs,
            )
        }
    }
}

val LocalDesktopKeychainSshHost = staticCompositionLocalOf<DesktopKeychainSshHost?> { null }

/**
 * 为桌面端钥匙串 / SSH / 远程面板子树提供 [LocalDesktopKeychainSshHost]、[LocalToolLiveOutput]、
 * [LocalViewModelStoreOwner]（当外层未提供时）以及可选的 [SshUserPromptHost]。
 */
@Composable
fun ProvideDesktopKeychainSshHost(
    graph: DesktopAppGraph,
    sshRuntime: SshRuntime? = null,
    toolLiveOutputStore: ToolLiveOutputStore? = null,
    mountUserPromptHost: Boolean = true,
    content: @Composable () -> Unit,
) {
    val existingHost = LocalDesktopKeychainSshHost.current
    if (existingHost != null && existingHost.graph === graph && (sshRuntime == null || existingHost.sshRuntime === sshRuntime)) {
        content()
        return
    }
    val existingLiveOutput = LocalToolLiveOutput.current
    val resolvedLiveOutput = toolLiveOutputStore ?: existingLiveOutput ?: remember(graph) { ToolLiveOutputStore() }
    val host = remember(graph, sshRuntime, resolvedLiveOutput) {
        DesktopKeychainSshHost.create(
            graph = graph,
            sshRuntime = sshRuntime,
            toolLiveOutputStore = resolvedLiveOutput,
        )
    }
    val existingOwner = LocalViewModelStoreOwner.current
    val fallbackOwner = remember(host, existingOwner == null) {
        if (existingOwner != null) null
        else object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(host, fallbackOwner) {
        onDispose {
            fallbackOwner?.viewModelStore?.clear()
            host.close()
        }
    }
    val owner = existingOwner ?: requireNotNull(fallbackOwner)
    CompositionLocalProvider(
        LocalDesktopKeychainSshHost provides host,
        LocalToolLiveOutput provides host.toolLiveOutputStore,
        LocalViewModelStoreOwner provides owner,
    ) {
        content()
        if (mountUserPromptHost) {
            SshUserPromptHost(host.sshUserPrompts)
        }
    }
}

/**
 * 安全解析桌面文件选择器返回的路径或 `file:` URI（忽略大小写识别 `file:`，非法 URI 容错返回 null，不抛未捕获异常）。
 */
internal fun resolveDesktopFileOrUri(pathOrUri: String): File? {
    val trimmed = pathOrUri.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file:", ignoreCase = true)) {
        val parsed = runCatching {
            val uri = URI(trimmed)
            if (uri.scheme.equals("file", ignoreCase = true) && !uri.isOpaque) File(uri) else null
        }.getOrNull()
        return parsed
    }
    return runCatching { File(trimmed) }.getOrNull()
}
