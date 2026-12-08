package com.promenar.infinity.background.generation

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.domain.ask.AskUserAnswer
import com.promenar.infinity.navigation.AndroidSessionOpenIntentFactory
import com.promenar.infinity.navigation.AndroidSessionOpenTokenStore
import com.promenar.infinity.navigation.AppIntentRouter
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import io.mockk.every
import io.mockk.spyk

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AskUserNotificationsTest {
    @Test fun `后台静默提醒的超时与令牌有效期一致且回答后撤销`() = verifyReminder(
        AskUserAnswer(answers = mapOf("方案" to listOf("甲"))),
    )

    @Test fun `后台静默提醒在跳过提问后撤销`() = verifyReminder(AskUserAnswer(skipped = true))

    @Suppress("DEPRECATION")
    private fun verifyReminder(answer: AskUserAnswer) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).allowMainThreadQueries().build()
        val manager = context.getSystemService(NotificationManager::class.java)
        val shadow = shadowOf(manager)
        manager.cancelAll()
        val repository = AskUserLedgerRepository(database)
        database.sessionDao().insert(SessionEntity("s", "a", createdAt = 1, updatedAt = 1))
        database.messageDao().insert(Message("u", MessageRole.USER, "处理任务", createdAt = 1).toEntity("s"))
        database.messageDao().insert(Message("m", MessageRole.ASSISTANT, "", parentMessageId = "u", createdAt = 2).toEntity("s"))
        val question = repository.createBatch("s", "m", listOf(ToolCall("q", "ask_user",
            """{"questions":[{"header":"方案","question":"选哪个？","options":[{"label":"甲"},{"label":"乙"}]}]}""")), AskUserTool().toProtocolTool()).pending!!
        val router = AppIntentRouter(AndroidSessionOpenTokenStore(context))
        // JVM 任务不打包 Android 资源，平台文字通过合成上下文提供。
        val notificationContext = spyk(context)
        every { notificationContext.getString(R.string.ask_user_notification_channel) } returns "待回答提醒"
        every { notificationContext.getString(R.string.ask_user_notification_channel_description) } returns "应用在后台时静默提醒有待回答的提问"
        every { notificationContext.getString(R.string.ask_user_notification_title) } returns "需要你的回答"
        every { notificationContext.getString(R.string.ask_user_notification_text) } returns "打开会话回答"
        val notifications = AskUserNotifications(notificationContext, repository, AndroidSessionOpenIntentFactory(context, router))
        val job = launch(Dispatchers.Unconfined) { notifications.observe() }
        try {
            withTimeout(10_000) { while (shadow.allNotifications.isEmpty()) delay(10) }
            val notification = shadow.allNotifications.single()
            assertThat(notification.channelId).isEqualTo("ask_user_reminder")
            val channel = checkNotNull(manager.getNotificationChannel("ask_user_reminder"))
            assertThat(channel.name.toString()).isEqualTo("待回答提醒")
            assertThat(channel.description).isEqualTo("应用在后台时静默提醒有待回答的提问")
            assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_LOW)
            assertThat(channel.sound).isNull()
            assertThat(channel.shouldVibrate()).isFalse()
            assertThat(notification.timeoutAfter).isEqualTo(AppIntentRouter.SESSION_OPEN_TOKEN_TTL_MILLIS)
            assertThat(notification.priority).isEqualTo(NotificationCompat.PRIORITY_LOW)
            assertThat(notification.sound).isNull()
            assertThat(notification.vibrate).isNull()
            assertThat(notification.groupAlertBehavior).isEqualTo(Notification.GROUP_ALERT_SUMMARY)
            assertThat(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE).isNotEqualTo(0)
            assertThat(notification.flags and Notification.FLAG_AUTO_CANCEL).isNotEqualTo(0)
            assertThat(notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("需要你的回答")
            val intent = shadowOf(notification.contentIntent).savedIntent
            val restartedRouter = AppIntentRouter(AndroidSessionOpenTokenStore(context))
            assertThat(restartedRouter.offer(intent)).isTrue()
            assertThat(restartedRouter.pending.value!!.sessionId).isEqualTo("s")
            assertThat(repository.answer(question, answer)).isNotNull()
            withTimeout(10_000) { while (shadow.allNotifications.isNotEmpty()) delay(10) }
            assertThat(shadow.allNotifications).isEmpty()
        } finally {
            job.cancelAndJoin()
            database.close()
        }
    }
}
