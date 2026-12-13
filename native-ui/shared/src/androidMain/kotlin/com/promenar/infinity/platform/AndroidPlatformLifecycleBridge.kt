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

/** 在主线程创建及关闭，观察应用进程生命周期而不是单个页面。 */
class AndroidPlatformLifecycleBridge(context: Context) : PlatformLifecycleBridge, AutoCloseable {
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
        val channel = "infinity_platform"
        manager.createNotificationChannel(NotificationChannel(channel, "Infinity Deck", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(ids.incrementAndGet(), Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body)).setAutoCancel(true).build())
    }
    companion object { private val ids = AtomicInteger() }
}
