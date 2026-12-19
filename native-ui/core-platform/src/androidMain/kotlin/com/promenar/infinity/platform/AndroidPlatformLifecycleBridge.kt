package com.promenar.infinity.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 在主线程创建及关闭，观察应用进程生命周期而不是单个页面。
 *
 * [notificationChannelId] 与 [notificationChannelName] 默认沿用 Infinity Deck 已发布的本地通知渠道；
 * 独立应用应传入自己的渠道，避免在系统通知设置中显示他人品牌名。
 */
class AndroidPlatformLifecycleBridge(
    context: Context,
    private val notificationChannelId: String = DEFAULT_NOTIFICATION_CHANNEL_ID,
    private val notificationChannelName: String = DEFAULT_NOTIFICATION_CHANNEL_NAME,
) : PlatformLifecycleBridge, AutoCloseable {
    init {
        require(notificationChannelId.isNotBlank() && notificationChannelName.isNotBlank()) { "通知渠道不能为空" }
    }

    private val context = context.safeApplicationContext()
    private val lifecycle = ProcessLifecycleOwner.get().lifecycle
    private val foreground = MutableStateFlow(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    override val isForeground = foreground.asStateFlow()
    private val observer = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) { foreground.value = true }
        override fun onStop(owner: LifecycleOwner) { foreground.value = false }
    }
    init { lifecycle.addObserver(observer) }
    override fun close() { lifecycle.removeObserver(observer); foreground.value = false }
    override fun postLocalNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        val channel = notificationChannelId
        manager.createNotificationChannel(NotificationChannel(channel, notificationChannelName, NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(ids.incrementAndGet(), Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body)).setAutoCancel(true).build())
    }
    companion object {
        const val DEFAULT_NOTIFICATION_CHANNEL_ID = "infinity_platform"
        const val DEFAULT_NOTIFICATION_CHANNEL_NAME = "Infinity Deck"
        private val ids = AtomicInteger()
    }
}
