package com.promenar.infinity.utils

/** 桌面默认后端：宿主未安装后端时生效，只向标准错误流输出最小错误摘要。 */
actual object PlatformDefaultLogBackend : InfinityLogBackend {
    private const val TAG = "InfinityLogger"

    actual override fun diagnostic(event: String, fields: Map<String, Any?>) = Unit

    actual override fun log(message: String) = Unit

    actual override fun logError(tag: String, throwable: Throwable) {
        System.err.println("[$TAG] ERROR ${MinimalLogSummary.of(tag, throwable)}")
    }
}
