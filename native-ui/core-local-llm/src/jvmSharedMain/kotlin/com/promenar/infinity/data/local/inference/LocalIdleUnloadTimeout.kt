package com.promenar.infinity.data.local.inference

enum class LocalIdleUnloadTimeout(val minutes: Int) {
    MINUTES_5(5),
    MINUTES_15(15),
    MINUTES_30(30),
    MINUTES_60(60),
    NEVER(0);

    val timeoutMillis: Long? get() = if (minutes > 0) minutes * 60_000L else null

    companion object {
        val DEFAULT_DESKTOP: LocalIdleUnloadTimeout = MINUTES_15
        val DEFAULT_ANDROID: LocalIdleUnloadTimeout = MINUTES_5

        fun defaultFor(isDesktop: Boolean): LocalIdleUnloadTimeout = if (isDesktop) DEFAULT_DESKTOP else DEFAULT_ANDROID

        fun fromStoredMinutes(minutes: Int, default: LocalIdleUnloadTimeout): LocalIdleUnloadTimeout =
            entries.firstOrNull { it.minutes == minutes } ?: default
    }
}
