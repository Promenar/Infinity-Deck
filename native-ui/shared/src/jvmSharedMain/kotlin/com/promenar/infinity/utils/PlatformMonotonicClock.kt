package com.promenar.infinity.utils

expect object PlatformMonotonicClock {
    fun elapsedRealtimeMs(): Long
}
