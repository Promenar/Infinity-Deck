package com.promenar.infinity.ui.chat

import android.os.Trace
import android.util.Log
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.Snapshot
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * 复现并守护「提交上一张问答卡后，下一张问答卡复入同一保存槽位时残留旧自定义回答」缺陷。
 * 使用真实 Compose Recomposer + SaveableStateHolder 模拟 LazyColumn 离场保存与复入恢复链路。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AskUserCardStateIsolationTest {

    private class NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    private suspend fun withComposition(
        scope: TestScope,
        block: suspend (composition: Composition, advanceFrame: () -> Unit) -> Unit,
    ) {
        mockkStatic(Log::class, Trace::class)
        every { Log.e(any(), any(), any()) } answers { throw thirdArg<Throwable>() }
        every { Trace.beginSection(any()) } returns Unit
        every { Trace.endSection() } returns Unit
        val clock = BroadcastFrameClock()
        val context = scope.coroutineContext + clock
        val recomposer = Recomposer(context)
        val composition = Composition(NoOpApplier(), recomposer)
        val running = scope.launch(context, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        var frameNanos = 0L
        val advanceFrame = {
            Snapshot.sendApplyNotifications()
            scope.runCurrent()
            frameNanos += 16_000_000L
            clock.sendFrame(frameNanos)
            scope.runCurrent()
        }
        try {
            block(composition, advanceFrame)
        } finally {
            composition.dispose()
            recomposer.cancel()
            running.join()
            unmockkStatic(Log::class, Trace::class)
        }
    }

    @Test
    fun `上一轮问答卡离场后，新问题复入同一保存槽位不会带入旧自定义回答`() = runTest {
        val visible = mutableStateOf(true)
        val stateKey = mutableStateOf("session-1:msg-1:call-1")
        var observed: AskUserDraftState? = null
        withComposition(this) { composition, advanceFrame ->
            composition.setContent {
                val holder = rememberSaveableStateHolder()
                if (visible.value) {
                    holder.SaveableStateProvider(key = "ask_question") {
                        observed = rememberAskUserDraftState(stateKey = stateKey.value, count = 2)
                    }
                }
            }
            advanceFrame()

            // 第一轮问答：切到第 2 题并填写自定义回答。
            val first = checkNotNull(observed)
            first.tab = 1
            first.drafts = listOf(
                AskUserQuestionDraft(customSelected = true, customText = "上一轮自定义回答"),
                AskUserQuestionDraft(selected = setOf(0)),
            )
            advanceFrame()

            // 模拟提交后离开组合（SaveableStateHolder 持久化当前槽位），随后新问题复入同一槽位。
            visible.value = false
            advanceFrame()

            stateKey.value = "session-1:msg-2:call-2"
            visible.value = true
            advanceFrame()

            val second = checkNotNull(observed)
            assertThat(second.tab).isEqualTo(0)
            assertThat(second.drafts).containsExactly(
                AskUserQuestionDraft(),
                AskUserQuestionDraft(),
            ).inOrder()
        }
    }

    @Test
    fun `同一问答卡离场后复入同一保存槽位仍保留本轮草稿`() = runTest {
        val visible = mutableStateOf(true)
        var observed: AskUserDraftState? = null
        withComposition(this) { composition, advanceFrame ->
            composition.setContent {
                val holder = rememberSaveableStateHolder()
                if (visible.value) {
                    holder.SaveableStateProvider(key = "ask_question") {
                        observed = rememberAskUserDraftState(stateKey = "session-1:msg-1:call-1", count = 1)
                    }
                }
            }
            advanceFrame()

            val first = checkNotNull(observed)
            first.drafts = listOf(AskUserQuestionDraft(customSelected = true, customText = "本轮未提交草稿"))
            advanceFrame()

            visible.value = false
            advanceFrame()
            visible.value = true
            advanceFrame()

            val restored = checkNotNull(observed)
            assertThat(restored.drafts).containsExactly(
                AskUserQuestionDraft(customSelected = true, customText = "本轮未提交草稿"),
            )
        }
    }

    @Test
    fun `保密输入卡离场后换新请求复入同一保存槽位不会带入上一轮用户名`() = runTest {
        val visible = mutableStateOf(true)
        val stateKey = mutableStateOf("session-1:msg-1:call-1")
        var observed: androidx.compose.runtime.MutableState<String>? = null
        withComposition(this) { composition, advanceFrame ->
            composition.setContent {
                val holder = rememberSaveableStateHolder()
                if (visible.value) {
                    holder.SaveableStateProvider(key = "secret_input") {
                        observed = rememberSecretInputUsername(
                            stateKey = stateKey.value,
                            defaultUsername = "",
                        )
                    }
                }
            }
            advanceFrame()

            checkNotNull(observed).value = "alice-old"
            advanceFrame()

            visible.value = false
            advanceFrame()

            stateKey.value = "session-1:msg-2:call-1"
            visible.value = true
            advanceFrame()

            assertThat(checkNotNull(observed).value).isEmpty()
        }
    }
}
