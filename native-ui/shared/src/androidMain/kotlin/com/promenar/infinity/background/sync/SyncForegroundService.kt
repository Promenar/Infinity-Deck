package com.promenar.infinity.background.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.SyncUiSnapshot
import kotlinx.coroutines.*

class SyncForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val controller get() = (application as InfinityApplication).crossDeviceSyncController
    private val notifications get() = getSystemService(NotificationManager::class.java)
    private var operation: String? = null
    private var observer: Job? = null
    private var powerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(EXTRA_OPERATION)
        if (intent?.action == ACTION_CANCEL && id != null) {
            controller.stop(id, SyncError.CANCELLED)
            if (operation == null) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val snapshot = controller.state.value
        if (intent?.action != ACTION_START || id == null || snapshot.operationId != id || !snapshot.canCancel) {
            if (operation == null) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        operation = id
        val promoted = runCatching {
            notifications.createNotificationChannel(NotificationChannel(CHANNEL, "跨设备同步", NotificationManager.IMPORTANCE_LOW))
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(snapshot, id), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        }.isSuccess
        if (!promoted) {
            controller.stop(id, SyncError.SERVICE)
            stopUnconditionally()
            return START_NOT_STICKY
        }
        observer?.cancel()
        observer = scope.launch {
            controller.state.collect { current ->
                if (current.operationId != id || !current.canCancel) {
                    stopUnconditionally()
                } else {
                    keepCpuAwake(current.session is SyncSessionState.Transfer || current.session is SyncSessionState.Validating)
                    runCatching { notifications.notify(NOTIFICATION_ID, notification(current, id)) }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        operation?.let { controller.stop(it, SyncError.TIMEOUT) }
        stopUnconditionally()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        operation?.let { controller.stop(it, SyncError.CANCELLED) }
        stopUnconditionally()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        operation?.let { controller.stop(it, SyncError.CANCELLED) }
        keepCpuAwake(false)
        scope.cancel()
        super.onDestroy()
    }

    private fun stopUnconditionally() {
        operation = null
        observer?.cancel()
        keepCpuAwake(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun keepCpuAwake(active: Boolean) {
        if (!active) {
            powerJob?.cancel()
            powerJob = null
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
            return
        }
        if (powerJob != null) return
        val lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "InfinityDeck:CrossDeviceSync")
        lock.setReferenceCounted(false)
        wakeLock = lock
        powerJob = scope.launch {
            while (isActive) {
                lock.acquire(10 * 60_000L)
                delay(8 * 60_000L)
            }
        }
    }

    private fun notification(snapshot: SyncUiSnapshot, id: String): Notification {
        val cancel = PendingIntent.getService(
            this, id.hashCode(), command(this, ACTION_CANCEL, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val progress = (snapshot.session as? SyncSessionState.Transfer)?.progress
        val text = when (snapshot.session) {
            is SyncSessionState.QrReady -> "等待设备扫码"
            is SyncSessionState.Pairing -> "等待接收设备确认"
            is SyncSessionState.Transfer -> "正在传输同步数据"
            is SyncSessionState.Validating -> "正在校验同步数据"
            SyncSessionState.Preparing -> "正在准备同步包"
            else -> "正在连接同步设备"
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("跨设备同步")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setProgress(100, progress?.let { (100 * it.confirmedBytes / it.totalBytes).toInt() } ?: 0, progress == null)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "取消同步", cancel)
            .build()
    }

    companion object {
        private const val ACTION_START = "com.promenar.infinity.sync.START"
        private const val ACTION_CANCEL = "com.promenar.infinity.sync.CANCEL"
        private const val EXTRA_OPERATION = "operation_id"
        private const val CHANNEL = "cross_device_sync_v1"
        private const val NOTIFICATION_ID = 8431

        internal fun start(context: Context, id: String) {
            ContextCompat.startForegroundService(context, command(context, ACTION_START, id))
        }

        private fun command(context: Context, action: String, id: String): Intent =
            Intent(context, SyncForegroundService::class.java).setAction(action).putExtra(EXTRA_OPERATION, id)
    }
}
