package com.promenar.infinity.utils

actual object PlatformMonotonicClock {
    actual fun elapsedRealtimeMs(): Long = System.nanoTime() / 1_000_000L
}
