package com.promenar.infinity.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.data.remote.oauth.OpenRouterCallbackResult
import com.promenar.infinity.data.remote.oauth.OpenRouterExchangeResult
import com.promenar.infinity.data.remote.oauth.OpenRouterLoopbackServer
import com.promenar.infinity.data.remote.oauth.OpenRouterOAuth
import com.promenar.infinity.ui.settings.ProviderBadgeTone
import com.promenar.infinity.ui.settings.ProviderPresetBadge
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

@Stable
class OpenRouterOAuthController(
    context: Context,
    private val scope: CoroutineScope,
    private val onApiKeyReceived: (String) -> Unit,
    private val awaitForeground: suspend () -> Unit = {},
    private val openBrowser: (String) -> Boolean = { openExternalBrowserUrl(context, it) },
    private val bindLoopbackServer: () -> OpenRouterLoopbackServer = { OpenRouterLoopbackServer.bind() },
    private val exchangeCode: suspend (code: String, codeVerifier: String) -> OpenRouterExchangeResult = { code, verifier ->
        OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(code, verifier)
    },
) {
    var uiState by mutableStateOf<OpenRouterOAuthUiState>(OpenRouterOAuthUiState.Idle)
        private set

    private var activeJob: Job? = null
    private var activeServer: OpenRouterLoopbackServer? = null
    private var pendingExchange: PendingExchange? = null

    private class PendingExchange(val code: String, val codeVerifier: String)

    fun start() {
        cancel()
        if (!scope.isActive) return
        val server = try {
            bindLoopbackServer()
        } catch (_: Exception) {
            uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED)
            return
        }
        activeServer = server
        val pkce = OpenRouterOAuth.generatePkcePair()
        val authUrl = OpenRouterOAuth.buildAuthorizationUrl(
            callbackUrl = server.callbackUrl,
            codeChallenge = pkce.codeChallenge,
            state = pkce.state,
        )
        if (!openBrowser(authUrl)) {
            server.close()
            activeServer = null
            uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.BROWSER_UNAVAILABLE)
            return
        }
        uiState = OpenRouterOAuthUiState.WaitingBrowser(authUrl)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val callback = try {
                server.awaitAuthorizationCode(expectedState = pkce.state)
            } finally {
                server.close()
                if (activeServer === server) activeServer = null
            }
            ensureActive()
            when (callback) {
                is OpenRouterCallbackResult.Authorized -> {
                    val pending = PendingExchange(callback.code, pkce.codeVerifier)
                    pendingExchange = pending
                    uiState = OpenRouterOAuthUiState.Exchanging
                    exchangePending(pending, restartOnRejection = false)
                }
                OpenRouterCallbackResult.StateMismatch -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.STATE_MISMATCH)
                }
                OpenRouterCallbackResult.TimedOut, is OpenRouterCallbackResult.Failed -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.REJECTED)
                }
                OpenRouterCallbackResult.Cancelled -> {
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
                is OpenRouterExchangeResult.Success -> {
                    pendingExchange = null
                    uiState = OpenRouterOAuthUiState.Idle
                    onApiKeyReceived(exchange.apiKey)
                }
                is OpenRouterExchangeResult.NetworkOrBlocked -> {
                    uiState = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED)
                }
                is OpenRouterExchangeResult.Rejected, OpenRouterExchangeResult.InvalidResponse -> {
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

@Composable
fun rememberOpenRouterOAuthController(
    onApiKeyReceived: (String) -> Unit,
): OpenRouterOAuthController {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onApiKeyReceived)
    val controller = remember(context, scope, lifecycle) {
        OpenRouterOAuthController(
            context = context,
            scope = scope,
            onApiKeyReceived = { latestCallback(it) },
            awaitForeground = { lifecycle.awaitOpenRouterForeground() },
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.cancel() }
    }
    return controller
}

internal suspend fun Lifecycle.awaitOpenRouterForeground() = withContext(Dispatchers.Main.immediate) {
    while (!currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        if (currentState == Lifecycle.State.DESTROYED) throw CancellationException("OAuth 生命周期已销毁")
        val foreground = CompletableDeferred<Unit>()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> foreground.complete(Unit)
                Lifecycle.Event.ON_DESTROY -> foreground.cancel()
                else -> Unit
            }
        }
        try {
            addObserver(observer)
            foreground.await()
        } finally {
            removeObserver(observer)
        }
    }
}

/** 安全拉起外部系统浏览器访问控制台或 OAuth 授权页。 */
fun openExternalBrowserUrl(context: Context, url: String): Boolean = runCatching {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

/** 预设名称后置的紧凑权益小徽章（一键登录 / 含免费模型 / 免费额度 / 每日免费 / 新客试用等）。 */
@Composable
fun ProviderPresetBadgeChip(
    badge: ProviderPresetBadge,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (bg, fg) = when (badge.tone) {
        ProviderBadgeTone.PRIMARY -> scheme.primary.copy(alpha = 0.16f) to scheme.primary
        ProviderBadgeTone.SUCCESS -> domain.success.copy(alpha = 0.15f) to domain.success
        ProviderBadgeTone.NEUTRAL -> scheme.surfaceContainerHighest.copy(alpha = 0.90f) to scheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(badge.labelRes),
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
