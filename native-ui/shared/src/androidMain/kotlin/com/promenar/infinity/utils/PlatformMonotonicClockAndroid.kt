package com.promenar.infinity.utils

actual object PlatformMonotonicClock {
    actual fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()
}
