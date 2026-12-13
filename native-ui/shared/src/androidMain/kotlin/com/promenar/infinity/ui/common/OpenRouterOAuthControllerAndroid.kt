package com.promenar.infinity.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.data.remote.oauth.OpenRouterCallbackResult
import com.promenar.infinity.data.remote.oauth.OpenRouterExchangeResult
import com.promenar.infinity.data.remote.oauth.OpenRouterLoopbackServer
import com.promenar.infinity.data.remote.oauth.OpenRouterOAuth
import com.promenar.infinity.ui.settings.ProviderBadgeTone
import com.promenar.infinity.ui.settings.ProviderPresetBadge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android 宿主绑定的 OpenRouter OAuth 控制器薄壳：复用跨端 [OpenRouterOAuthStateMachine]，
 * 并对接现有 Android Intent / Lifecycle / OpenRouterLoopbackServer。
 */
@Stable
class OpenRouterOAuthController(
    context: Context,
    scope: CoroutineScope,
    onApiKeyReceived: (String) -> Unit,
    awaitForeground: suspend () -> Unit = {},
    openBrowser: (String) -> Boolean = { openExternalBrowserUrl(context, it) },
    bindLoopbackServer: () -> OpenRouterLoopbackServer = { OpenRouterLoopbackServer.bind() },
    exchangeCode: suspend (code: String, codeVerifier: String) -> OpenRouterExchangeResult = { code, verifier ->
        OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(code, verifier)
    },
) {
    private val stateMachine = OpenRouterOAuthStateMachine(
        scope = scope,
        onApiKeyReceived = onApiKeyReceived,
        awaitForeground = awaitForeground,
        openBrowser = openBrowser,
        bindLoopback = {
            val server = bindLoopbackServer()
            object : OpenRouterOAuthLoopbackHandle {
                override val callbackUrl: String get() = server.callbackUrl
                override suspend fun awaitCallback(expectedState: String): OpenRouterOAuthCallbackOutcome =
                    when (val result = server.awaitAuthorizationCode(expectedState = expectedState)) {
                        is OpenRouterCallbackResult.Authorized -> OpenRouterOAuthCallbackOutcome.Authorized(result.code)
                        OpenRouterCallbackResult.StateMismatch -> OpenRouterOAuthCallbackOutcome.StateMismatch
                        OpenRouterCallbackResult.TimedOut, is OpenRouterCallbackResult.Failed ->
                            OpenRouterOAuthCallbackOutcome.Rejected
                        OpenRouterCallbackResult.Cancelled -> OpenRouterOAuthCallbackOutcome.Cancelled
                    }
                override fun close() = server.close()
            }
        },
        generatePkce = {
            val pair = OpenRouterOAuth.generatePkcePair()
            OpenRouterOAuthPkce(pair.codeVerifier, pair.codeChallenge, pair.state)
        },
        buildAuthUrl = { callbackUrl, codeChallenge, state ->
            OpenRouterOAuth.buildAuthorizationUrl(
                callbackUrl = callbackUrl,
                codeChallenge = codeChallenge,
                state = state,
            )
        },
        exchangeCode = { code, codeVerifier ->
            when (val result = exchangeCode(code, codeVerifier)) {
                is OpenRouterExchangeResult.Success -> OpenRouterOAuthExchangeOutcome.Success(result.apiKey)
                is OpenRouterExchangeResult.NetworkOrBlocked -> OpenRouterOAuthExchangeOutcome.NetworkOrBlocked
                is OpenRouterExchangeResult.Rejected, OpenRouterExchangeResult.InvalidResponse ->
                    OpenRouterOAuthExchangeOutcome.Rejected
            }
        },
    )

    val uiState: OpenRouterOAuthUiState
        get() = stateMachine.uiState

    fun start() = stateMachine.start()
    fun retry() = stateMachine.retry()
    fun reopenBrowser() = stateMachine.reopenBrowser()
    fun cancel() = stateMachine.cancel()
    fun clearError() = stateMachine.clearError()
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

/** Android 尚未迁移页面传入 [ProviderPresetBadge] 时的薄兼容重载。 */
@Composable
fun ProviderPresetBadgeChip(
    badge: ProviderPresetBadge,
    modifier: Modifier = Modifier,
) {
    val tone = when (badge.tone) {
        ProviderBadgeTone.PRIMARY -> ProviderPresetBadgeChipTone.PRIMARY
        ProviderBadgeTone.SUCCESS -> ProviderPresetBadgeChipTone.SUCCESS
        ProviderBadgeTone.NEUTRAL -> ProviderPresetBadgeChipTone.NEUTRAL
    }
    ProviderPresetBadgeChip(
        label = stringResource(badge.labelRes),
        tone = tone,
        modifier = modifier,
    )
}
