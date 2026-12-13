package com.promenar.infinity.data.tailnet

/** 内置 Tailscale 所处阶段。 */
enum class TailnetPhase {
    /** 安装包未包含 libnxtailnet.so（构建时以 -Pinfinity.tailnet=false 跳过）。 */
    UNAVAILABLE,
    DISABLED,
    STOPPED,
    STARTING,
    NEEDS_LOGIN,
    RUNNING,
    FAILED,
}

/** 失败原因码；界面与 tailnet_status 按码给出说明。 */
object TailnetFailure {
    const val LAUNCH_FAILED = "launch_failed"
    const val START_FAILED = "start_failed"
    const val EXITED = "exited"
}

data class TailnetState(
    val phase: TailnetPhase,
    val summary: TailnetStatusSummary? = null,
    val peers: List<TailnetPeer> = emptyList(),
    val failure: String? = null,
)
