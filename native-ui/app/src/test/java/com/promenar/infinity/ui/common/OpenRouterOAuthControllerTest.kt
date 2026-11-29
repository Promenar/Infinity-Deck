package com.promenar.infinity.ui.common

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.remote.oauth.OpenRouterCallbackResult
import com.promenar.infinity.data.remote.oauth.OpenRouterExchangeResult
import com.promenar.infinity.data.remote.oauth.OpenRouterLoopbackServer
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OpenRouterOAuthControllerTest {
    @Test
    fun `生命周期短暂恢复后再次离开前台会继续等待`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val owner = TestLifecycleOwner()
            val lifecycle = owner.lifecycle
            val waiting = launch { lifecycle.awaitOpenRouterForeground() }
            runCurrent()
            assertThat(lifecycle.observerCount).isEqualTo(1)

            lifecycle.currentState = Lifecycle.State.RESUMED
            lifecycle.currentState = Lifecycle.State.STARTED
            runCurrent()
            assertThat(waiting.isActive).isTrue()
            assertThat(lifecycle.observerCount).isEqualTo(1)

            lifecycle.currentState = Lifecycle.State.RESUMED
            runCurrent()
            assertThat(waiting.isCompleted).isTrue()
            assertThat(waiting.isCancelled).isFalse()
            assertThat(lifecycle.observerCount).isEqualTo(0)

            lifecycle.awaitOpenRouterForeground()
            assertThat(owner.lifecycle.observerCount).isEqualTo(0)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `生命周期等待在协程取消或销毁时移除观察器`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val owner = TestLifecycleOwner()
            val lifecycle = owner.lifecycle
            val cancelledByCaller = launch { lifecycle.awaitOpenRouterForeground() }
            runCurrent()
            assertThat(lifecycle.observerCount).isEqualTo(1)

            cancelledByCaller.cancel()
            runCurrent()
            assertThat(lifecycle.observerCount).isEqualTo(0)

            val cancelledByDestroy = launch { lifecycle.awaitOpenRouterForeground() }
            runCurrent()
            assertThat(lifecycle.observerCount).isEqualTo(1)

            lifecycle.currentState = Lifecycle.State.DESTROYED
            runCurrent()
            assertThat(cancelledByDestroy.isCancelled).isTrue()
            assertThat(lifecycle.observerCount).isEqualTo(0)

            val alreadyDestroyed = launch { lifecycle.awaitOpenRouterForeground() }
            runCurrent()
            assertThat(alreadyDestroyed.isCancelled).isTrue()
            assertThat(owner.lifecycle.observerCount).isEqualTo(0)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class TestLifecycleOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
            currentState = Lifecycle.State.CREATED
        }
    }

    @Test
    fun `收到授权码后等待前台放行才换票并回调密钥`() = runTest {
        val foreground = CompletableDeferred<Unit>()
        val scenario = Scenario(this, awaitForeground = { foreground.await() })
        scenario.responses.add(OpenRouterExchangeResult.Success("synthetic-key"))

        scenario.controller.start()
        runCurrent()
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Exchanging)
        assertThat(scenario.exchanges).isEmpty()
        assertThat(scenario.receivedKeys).isEmpty()

        foreground.complete(Unit)
        runCurrent()
        assertThat(scenario.exchanges).hasSize(1)
        assertThat(scenario.receivedKeys).containsExactly("synthetic-key")
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Idle)
    }

    @Test
    fun `网络失败后等待前台并复用同一授权码和 verifier 换票`() = runTest {
        var foregroundGate = CompletableDeferred(Unit)
        val scenario = Scenario(this, awaitForeground = { foregroundGate.await() })
        scenario.responses.add(OpenRouterExchangeResult.NetworkOrBlocked())
        scenario.responses.add(OpenRouterExchangeResult.NetworkOrBlocked())
        scenario.responses.add(OpenRouterExchangeResult.Success("synthetic-key"))

        scenario.controller.start()
        runCurrent()
        val firstExchange = scenario.exchanges.single()
        assertThat(scenario.controller.uiState).isEqualTo(networkFailure)

        foregroundGate = CompletableDeferred()
        scenario.controller.retry()
        runCurrent()
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Exchanging)
        assertThat(scenario.exchanges).containsExactly(firstExchange)

        foregroundGate.complete(Unit)
        runCurrent()
        assertThat(scenario.controller.uiState).isEqualTo(networkFailure)

        scenario.controller.retry()
        runCurrent()
        assertThat(scenario.exchanges).containsExactly(firstExchange, firstExchange, firstExchange)
        assertThat(scenario.browserUrls).hasSize(1)
        assertThat(scenario.receivedKeys).containsExactly("synthetic-key")
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Idle)
    }

    @Test
    fun `重试被拒后自动发起新的浏览器授权并换取新授权码`() = runTest {
        val nextCallback = CompletableDeferred<OpenRouterCallbackResult>()
        val scenario = Scenario(this, callback = { index ->
            if (index == 0) OpenRouterCallbackResult.Authorized("test-code") else nextCallback.await()
        })
        scenario.responses.add(OpenRouterExchangeResult.NetworkOrBlocked())
        scenario.responses.add(OpenRouterExchangeResult.Rejected(400))
        scenario.responses.add(OpenRouterExchangeResult.Success("synthetic-key"))

        scenario.controller.start()
        runCurrent()
        val firstExchange = scenario.exchanges.single()
        assertThat(scenario.controller.uiState).isEqualTo(networkFailure)

        scenario.controller.retry()
        runCurrent()
        assertThat(scenario.browserUrls).hasSize(2)
        assertThat(scenario.controller.uiState).isInstanceOf(OpenRouterOAuthUiState.WaitingBrowser::class.java)
        assertThat(scenario.exchanges).containsExactly(firstExchange, firstExchange)

        nextCallback.complete(OpenRouterCallbackResult.Authorized("new-test-code"))
        runCurrent()
        val freshExchange = scenario.exchanges.last()
        assertThat(freshExchange.first).isEqualTo("new-test-code")
        assertThat(freshExchange.second).isNotEqualTo(firstExchange.second)
        assertThat(scenario.receivedKeys).containsExactly("synthetic-key")
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Idle)
    }

    @Test
    fun `取消时关闭回环服务并解除回调等待`() = runTest {
        var callbackCancelled = false
        val scenario = Scenario(this, callback = {
            try {
                awaitCancellation()
            } finally {
                callbackCancelled = true
            }
        })

        scenario.controller.start()
        runCurrent()
        assertThat(scenario.controller.uiState).isInstanceOf(OpenRouterOAuthUiState.WaitingBrowser::class.java)

        scenario.controller.cancel()
        runCurrent()
        verify { scenario.servers.single().close() }
        assertThat(callbackCancelled).isTrue()
        assertThat(scenario.exchanges).isEmpty()
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Idle)
    }

    @Test
    fun `取消前台等待后重试重新打开浏览器且不复用旧凭据`() = runTest {
        val foreground = CompletableDeferred<Unit>()
        var foregroundWaitCancelled = false
        val scenario = Scenario(this, awaitForeground = {
            try {
                foreground.await()
            } finally {
                foregroundWaitCancelled = true
            }
        }, callback = { index ->
            if (index == 0) OpenRouterCallbackResult.Authorized("test-code") else awaitCancellation()
        })

        scenario.controller.start()
        runCurrent()
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Exchanging)
        scenario.controller.cancel()
        runCurrent()
        assertThat(foregroundWaitCancelled).isTrue()
        assertThat(scenario.controller.uiState).isEqualTo(OpenRouterOAuthUiState.Idle)

        scenario.controller.retry()
        foreground.complete(Unit)
        runCurrent()
        assertThat(scenario.browserUrls).hasSize(2)
        assertThat(scenario.exchanges).isEmpty()
        assertThat(scenario.receivedKeys).isEmpty()
        scenario.controller.cancel()
    }

    private class Scenario(
        scope: CoroutineScope,
        awaitForeground: suspend () -> Unit = {},
        callback: suspend (Int) -> OpenRouterCallbackResult = { OpenRouterCallbackResult.Authorized("test-code") },
    ) {
        val servers = mutableListOf<OpenRouterLoopbackServer>()
        val browserUrls = mutableListOf<String>()
        val exchanges = mutableListOf<Pair<String, String>>()
        val responses = ArrayDeque<OpenRouterExchangeResult>()
        val receivedKeys = mutableListOf<String>()

        val controller = OpenRouterOAuthController(
            context = mockk(),
            scope = scope,
            onApiKeyReceived = { receivedKeys.add(it) },
            awaitForeground = awaitForeground,
            openBrowser = { browserUrls.add(it) },
            bindLoopbackServer = {
                val index = servers.size
                val server = mockk<OpenRouterLoopbackServer>(relaxUnitFun = true)
                every { server.callbackUrl } returns "http://127.0.0.1:${45000 + index}/callback"
                coEvery { server.awaitAuthorizationCode(any(), null) } coAnswers { callback(index) }
                servers.add(server)
                server
            },
            exchangeCode = { code, verifier ->
                exchanges.add(code to verifier)
                responses.removeFirst()
            },
        )
    }

    private val networkFailure = OpenRouterOAuthUiState.Failed(OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED)
}
