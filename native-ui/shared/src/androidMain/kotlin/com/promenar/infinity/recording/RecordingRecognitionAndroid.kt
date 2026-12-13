package com.promenar.infinity.recording

import android.content.Context
import android.os.PowerManager

internal suspend fun <T> withRecordingRecognitionWakeLock(context: Context, action: suspend () -> T): T {
    val lock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${context.packageName}:recording-recognize")
    lock.acquire(30 * 60 * 1000L)
    try { return action() } finally { if (lock.isHeld) lock.release() }
}
