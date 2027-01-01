package com.promenar.infinity.ui.runtime

import androidx.compose.runtime.*
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 只在打开或重新聚焦时读取本机接口，不发外网请求。 */
@Composable
internal actual fun runtimePlatformNetwork(active: Boolean): RuntimeNetworkState {
    val access by produceState("暂无观测", active) {
        if (active) value = withContext(Dispatchers.IO) {
            runCatching {
                val usable = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().any { nic ->
                    nic.isUp && !nic.isLoopback && nic.inetAddresses.toList().any {
                        !it.isLinkLocalAddress && !it.isLoopbackAddress
                    }
                }
                if (usable) "接口可用" else "未连接"
            }.getOrDefault("暂无观测")
        }
    }
    return RuntimeNetworkState(listOf("本机网络" to access, "系统代理" to "未观测", "内置网络服务" to "此端不提供"))
}
