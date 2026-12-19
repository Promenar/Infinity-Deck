package com.promenar.infinity.utils

import android.util.Log

/** Android 默认后端：宿主未安装后端时生效；JVM 宿主测试环境回退到标准错误流。 */
actual object PlatformDefaultLogBackend : InfinityLogBackend {
    private const val TAG = "InfinityLogger"
    private val isAndroid = System.getProperty("java.vendor") == "The Android Project"

    actual override fun diagnostic(event: String, fields: Map<String, Any?>) = Unit

    actual override fun log(message: String) = Unit

    actual override fun logError(tag: String, throwable: Throwable) {
        val summary = MinimalLogSummary.of(tag, throwable)
        if (isAndroid) Log.e(TAG, summary) else System.err.println("[$TAG] ERROR $summary")
    }
}
