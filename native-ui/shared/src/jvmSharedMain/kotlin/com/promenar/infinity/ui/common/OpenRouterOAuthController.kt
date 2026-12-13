package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class OpenRouterOAuthFailureKind {
    NETWORK_OR_BLOCKED,
    REJECTED,
    STATE_MISMATCH,
    BROWSER_UNAVAILABLE,
}

sealed interface OpenRouterOAuthUiState {
    data object Idle : OpenRouterOAuthUiState
    data class WaitingBrowser(val authUrl: String) : OpenRouterOAuthUiState
    data object Exchanging : OpenRouterOAuthUiState
    data class Failed(val kind: OpenRouterOAuthFailureKind) : OpenRouterOAuthUiState
}

/** 跨端 OAuth PKCE 对，隔离底层加密实现，便于 Wave 1 上浮 OpenRouterOAuth 后直接接入。 */
data class OpenRouterOAuthPkce(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
)

/** 跨端回环服务回调结果。 */
sealed interface OpenRouterOAuthCallbackOutcome {
    data class Authorized(val code: String) : OpenRouterOAuthCallbackOutcome
    data object StateMismatch : OpenRouterOAuthCallbackOutcome
    data object Rejected : OpenRouterOAuthCallbackOutcome
    data object Cancelled : OpenRouterOAuthCallbackOutcome
}

/** 跨端授权码换票结果。 */
sealed interface OpenRouterOAuthExchangeOutcome {
    data class Success(val apiKey: String) : OpenRouterOAuthExchangeOutcome
    data object NetworkOrBlocked : OpenRouterOAuthExchangeOutcome
    data object Rejected : OpenRouterOAuthExchangeOutcome
}

/** 跨端回环服务句柄抽象，关闭时释放本地监听端口。 */
interface OpenRouterOAuthLoopbackHandle : AutoCloseable {
    val callbackUrl: String
    suspend fun awaitCallback(expectedState: String): OpenRouterOAuthCallbackOutcome
}

/**
 * 纯跨端 OpenRouter OAuth 状态机与流转控制器：不依赖 Android Context/Intent/DeepLink，
 * 通过注入的浏览器打开、前台等待、回环监听、PKCE 与换票回调在 Android 与桌面端共享完整状态流转。
 */
@Stable
class OpenRouterOAuthStateMachine(
    private val scope: CoroutineScope,
    private val onApiKeyReceived: (String) -> Unit,
    private val awaitForeground: suspend () -> Unit = {},
    private val openBrowser: (String) -> Boolean,
    private val bindLoopback: () -> OpenRouterOAuthLoopbackHandle,
    private val generatePkce: () -> OpenRouterOAuthPkce,
    private val buildAuthUrl: (callbackUrl: String, codeChallenge: String, state: String) -> String,
    private val exchangeCode: suspend (code: String, codeVerifier: String) -> OpenRouterOAuthExchangeOutcome,
) {
    var uiState by mutableStateOf<OpenRouterOAuthUiState>(OpenRouterOAuthUiState.Idle)
        private set

    private var activeJob: Job? = null
    private var activeServer: OpenRouterOAuthLoopbackHandle? = null
    private var pendingExchange: PendingExchange? = null

    private class PendingExchange(val code: String, val codeVerifier: String)

    fun start() {
        cancel()
        if (!scope.isActive) return
        val server = try {
            bindLoopback()
        } catch (_: Exception) {
            uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED)
            return
        }
        activeServer = server
        val pkce = generatePkce()
        val authUrl = buildAuthUrl(server.callbackUrl, pkce.codeChallenge, pkce.state)
        if (!openBrowser(authUrl)) {
            server.close()
            activeServer = null
            uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.BROWSER_UNAVAILABLE)
            return
        }
        uiState = OpenRouterOAuthUiState.WaitingBrowser(authUrl)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val callback = try {
                server.awaitCallback(expectedState = pkce.state)
            } finally {
                server.close()
                if (activeServer === server) activeServer = null
            }
            ensureActive()
            when (callback) {
                is OpenRouterOAuthCallbackOutcome.Authorized -> {
                    val pending = PendingExchange(callback.code, pkce.codeVerifier)
                    pendingExchange = pending
                    uiState = OpenRouterOAuthUiState.Exchanging
                    exchangePending(pending, restartOnRejection = false)
                }
                OpenRouterOAuthCallbackOutcome.StateMismatch -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.STATE_MISMATCH)
                }
                OpenRouterOAuthCallbackOutcome.Rejected -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.REJECTED)
                }
                OpenRouterOAuthCallbackOutcome.Cancelled -> {
                    uiState = OpenRouterOAuthUiState.Idle
                }
            }
        }
        // 作用域可能在协程开始前取消，此时协程体内的 finally 不会执行。
        job.invokeOnCompletion { cause -> if (cause != null) server.close() }
        activeJob = job
        job.start()
    }

    fun retry() {
        if (!scope.isActive) {
            cancel()
            return
        }
        val pending = pendingExchange
        val failure = uiState as? OpenRouterOAuthUiState.Failed
        if (pending == null || failure?.kind != OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED) {
            start()
            return
        }
        uiState = OpenRouterOAuthUiState.Exchanging
        val job = scope.launch(start = CoroutineStart.LAZY) {
            exchangePending(pending, restartOnRejection = true)
        }
        activeJob = job
        job.start()
    }

    private suspend fun exchangePending(pending: PendingExchange, restartOnRejection: Boolean) {
        val context = currentCoroutineContext()
        try {
            awaitForeground()
            context.ensureActive()
            val exchange = exchangeCode(pending.code, pending.codeVerifier)
            context.ensureActive()
            when (exchange) {
                is OpenRouterOAuthExchangeOutcome.Success -> {
                    pendingExchange = null
                    uiState = OpenRouterOAuthUiState.Idle
                    onApiKeyReceived(exchange.apiKey)
                }
                OpenRouterOAuthExchangeOutcome.NetworkOrBlocked -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED)
                }
                OpenRouterOAuthExchangeOutcome.Rejected -> {
                    pendingExchange = null
                    if (restartOnRejection) start()
                    else uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.REJECTED)
                }
            }
        } catch (cancelled: CancellationException) {
            if (pendingExchange === pending) {
                pendingExchange = null
                uiState = OpenRouterOAuthUiState.Idle
            }
            throw cancelled
        }
    }

    fun reopenBrowser() {
        val current = uiState as? OpenRouterOAuthUiState.WaitingBrowser ?: return
        openBrowser(current.authUrl)
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        activeServer?.close()
        activeServer = null
        pendingExchange = null
        uiState = OpenRouterOAuthUiState.Idle
    }

    fun clearError() {
        if (uiState is OpenRouterOAuthUiState.Failed) {
            pendingExchange = null
            uiState = OpenRouterOAuthUiState.Idle
        }
    }
}

/** 通过平台操作桥拉起外部浏览器访问控制台或 OAuth 授权页。 */
@Composable
fun rememberPlatformOpenExternalUrl(): (String) -> Boolean {
    val uiActions = LocalPlatformUiActions.current
    return { url -> uiActions.openExternalUrl(url) }
}

/** 预设权益小徽章的语义色调。 */
enum class ProviderPresetBadgeChipTone { PRIMARY, SUCCESS, NEUTRAL }

/** 预设名称后置的紧凑权益小徽章（一键登录 / 含免费模型 / 免费额度 / 每日免费 / 新客试用等）。 */
@Composable
fun ProviderPresetBadgeChip(
    label: String,
    tone: ProviderPresetBadgeChipTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (bg, fg) = when (tone) {
        ProviderPresetBadgeChipTone.PRIMARY -> scheme.primary.copy(alpha = 0.16f) to scheme.primary
        ProviderPresetBadgeChipTone.SUCCESS -> domain.success.copy(alpha = 0.15f) to domain.success
        ProviderPresetBadgeChipTone.NEUTRAL -> scheme.surfaceContainerHighest.copy(alpha = 0.90f) to scheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
