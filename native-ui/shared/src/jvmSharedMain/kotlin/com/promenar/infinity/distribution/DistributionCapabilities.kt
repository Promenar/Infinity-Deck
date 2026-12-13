package com.promenar.infinity.distribution

/** 发行能力只描述制品是否支持该功能；实际授权状态由后续业务另行检查。 */
object DistributionCapabilities {
    val channel: String get() = AppBuildInfo.distribution
    val allFilesAccessAvailable: Boolean get() = AppBuildInfo.allFilesAccessAvailable

    /** 精确闹钟调度定时任务（侧载版）；Play 版只有非精确调度，最短 15 分钟。 */
    val exactAlarmAvailable: Boolean get() = AppBuildInfo.exactAlarmAvailable

    /** 后台任务与触发轮次可由命令前台服务保活（侧载版）；Play 版只在应用可见时保证运行。 */
    val backgroundKeepAliveAvailable: Boolean get() = channel == "sideload"

    /** 内置 Linux 用户空间只随侧载渠道发行，设备 ABI 由运行时进一步检查。 */
    val linuxRuntimeAvailable: Boolean get() = channel == "sideload"

    internal fun diagnosticFields(): Map<String, Any> = mapOf(
        "distribution" to channel,
        "allFilesAccessAvailable" to allFilesAccessAvailable,
        "versionName" to AppBuildInfo.versionName,
        "versionCode" to AppBuildInfo.versionCode,
    )
}
