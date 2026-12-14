package com.promenar.infinity.ui.chat.manager

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.IMessageRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.ui.chat.ChatStore
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MessageManagerOptimisticTest {
    @Test
    fun `消息落盘后在预览挂起期间已经可见`() = runTest {
        val session = Session(id = "session", agentId = "agent", title = "会话")
        val message = Message("message", MessageRole.USER, "新消息")
        val store = ChatStore().apply { upsertSession(session) }
        val insertStarted = CompletableDeferred<Unit>()
        val releaseInsert = CompletableDeferred<Unit>()
        val previewStarted = CompletableDeferred<Unit>()
        val releasePreview = CompletableDeferred<Unit>()
        val messages = mockk<IMessageRepository>()
        val sessions = mockk<ISessionRepository>()
        coEvery { messages.insert(message, session.id) } coAnswers {
            insertStarted.complete(Unit)
            releaseInsert.await()
        }
        coEvery { sessions.updatePartial(session.id, mapOf("lastMessage" to message.content)) } coAnswers {
            previewStarted.complete(Unit)
            releasePreview.await()
            throw IllegalStateException("模拟预览写入失败")
        }

        val manager = MessageManager(store, messages, sessions, this)
        val send = launch { manager.addMessage(session.id, message) }
        try {
            insertStarted.await()
            assertThat(store.getSession(session.id)!!.messages).isEmpty()
            releaseInsert.complete(Unit)
            previewStarted.await()
            assertThat(store.getSession(session.id)!!.messages).containsExactly(message)
            assertThat(store.getSession(session.id)!!.lastMessage).isEqualTo(message.content)
            assertThat(send.isCompleted).isFalse()
        } finally {
            releaseInsert.complete(Unit)
            releasePreview.complete(Unit)
        }
        send.join()
        assertThat(store.getSession(session.id)!!.messages).containsExactly(message)
    }
}
