package com.promenar.infinity.ui.browser

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.browser.BROWSER_ACTION_TIMEOUT_MS
import com.promenar.infinity.data.browser.BROWSER_CONTROL_TIMEOUT_MS
import com.promenar.infinity.data.browser.BROWSER_HANDOFF_TIMEOUT_MS
import com.promenar.infinity.data.browser.BrowserActionKind
import com.promenar.infinity.data.browser.BrowserAgentAction
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserOperationLifetime
import com.promenar.infinity.data.browser.withBrowserTimeout
import com.promenar.infinity.data.browser.BrowserPagePool
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgentBrowserSessionTimeoutTest {
    @Test
    fun `用户未交回时普通工具单次等待八秒后返回操作权错误`() = runTest {
        val session = AgentBrowserSession(mockk<Context>(), "", "", this, BrowserPagePool(1))
        session.takeOver()
        val result = async {
            runCatching { session.listTabs() }.exceptionOrNull() as? BrowserActionException
        }
        advanceTimeBy(BROWSER_CONTROL_TIMEOUT_MS - 1)
        assertThat(result.isCompleted).isFalse()
        advanceTimeBy(1)
        runCurrent()
        assertThat(result.isCompleted).isTrue()
        assertThat(result.await()?.code).isEqualTo("USER_TIMEOUT")
    }

    @Test
    fun `关闭会话立即中断操作权等待`() = runTest {
        val session = AgentBrowserSession(mockk<Context>(), "", "", this, BrowserPagePool(1))
        session.takeOver()
        val result = async {
            runCatching { session.listTabs() }.exceptionOrNull() as? BrowserActionException
        }
        runCurrent()
        session.destroy()
        runCurrent()
        assertThat(result.isCompleted).isTrue()
        assertThat(result.await()?.code).isEqualTo("NO_PAGE")
    }

    @Test
    fun `等待脚本回调时渲染进程退出立即失败并取消回调等待`() = runTest {
        val page = BrowserOperationLifetime()
        var cancelled = false
        val result = async {
            runCatching {
                page.run {
                    try { awaitCancellation() } finally { cancelled = true }
                }
            }.exceptionOrNull() as? BrowserActionException
        }
        runCurrent()
        page.end("RENDERER_GONE", "页面渲染进程已结束")
        page.end("NO_PAGE", "标签页已关闭")
        runCurrent()
        assertThat(result.isCompleted).isTrue()
        assertThat(cancelled).isTrue()
        assertThat(result.await()?.code).isEqualTo("RENDERER_GONE")
        assertThat(testScheduler.currentTime).isEqualTo(0)
    }

    @Test
    fun `累计等待受单一总超时限制且区分空回调与超时`() = runTest {
        val page = BrowserOperationLifetime()
        val result = async {
            runCatching {
                withBrowserTimeout(BROWSER_ACTION_TIMEOUT_MS, "BROWSER_TIMEOUT", "操作超时") {
                    delay(BROWSER_CONTROL_TIMEOUT_MS - 1)
                    page.run { awaitCancellation() }
                }
            }.exceptionOrNull() as? BrowserActionException
        }
        advanceTimeBy(BROWSER_ACTION_TIMEOUT_MS)
        runCurrent()
        assertThat(result.await()?.code).isEqualTo("BROWSER_TIMEOUT")
        assertThat(testScheduler.currentTime).isEqualTo(BROWSER_ACTION_TIMEOUT_MS)
        assertThat(withBrowserTimeout<String?>(100, "TIMEOUT", "超时") { null }).isNull()
    }

    @Test
    fun `显式验证码交接可越过普通工具时限并在用户交回后恢复`() = runTest {
        val session = AgentBrowserSession(mockk<Context>(), "", "", this, BrowserPagePool(1))
        val control = session.control
        control.requestHandoff(BrowserHandoffReason.VERIFICATION, BrowserAgentAction(BrowserActionKind.TYPE))
        val handoff = async { control.awaitHandBack(BROWSER_HANDOFF_TIMEOUT_MS) }
        val ordinary = async {
            runCatching { session.listTabs() }.exceptionOrNull() as? BrowserActionException
        }
        advanceTimeBy(BROWSER_ACTION_TIMEOUT_MS + 1)
        assertThat(ordinary.await()?.code).isEqualTo("USER_TIMEOUT")
        assertThat(handoff.isCompleted).isFalse()
        control.handBack()
        assertThat(handoff.await()).isTrue()
        session.destroy()
    }
}
