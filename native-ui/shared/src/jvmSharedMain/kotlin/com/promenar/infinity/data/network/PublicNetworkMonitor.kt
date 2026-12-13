package com.promenar.infinity.data.network


/** 手机当前网络能否访问互联网；模型选择器的“公网”指示灯据此显示。 */
enum class PublicNetworkStatus {
    /** 系统已确认可以访问互联网。 */
    CONNECTED,
    /** 连着网络，但系统未确认能访问互联网（如需网页认证）。 */
    LIMITED,
    /** 没有可用网络。 */
    OFFLINE,
}

/** 由默认网络的能力推出公网状态；[capabilities] 为 null 表示没有默认网络。 */
internal fun publicNetworkStatusOf(capabilities: NetworkCapabilitiesView?): PublicNetworkStatus = when {
    capabilities == null || !capabilities.internet -> PublicNetworkStatus.OFFLINE
    capabilities.validated && !capabilities.captivePortal -> PublicNetworkStatus.CONNECTED
    else -> PublicNetworkStatus.LIMITED
}

/** [NetworkCapabilities] 中与公网判断相关的部分，便于在 JVM 单元测试中构造。 */
internal data class NetworkCapabilitiesView(
    val internet: Boolean,
    val validated: Boolean,
    val captivePortal: Boolean,
)
