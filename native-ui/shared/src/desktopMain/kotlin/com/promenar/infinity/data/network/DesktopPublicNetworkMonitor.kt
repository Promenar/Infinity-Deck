package com.promenar.infinity.data.network

import java.net.NetworkInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class DesktopPublicNetworkMonitor(scope: CoroutineScope) {
    val status: StateFlow<PublicNetworkStatus> = flow {
        while (true) {
            val usable = runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().any { nic ->
                    nic.isUp && !nic.isLoopback && nic.inetAddresses.toList().any {
                        !it.isLinkLocalAddress && !it.isLoopbackAddress
                    }
                }
            }.getOrDefault(false)
            // 接口可用仅表明本机接入网络，公网是否可达由实际请求验证。
            emit(if (usable) PublicNetworkStatus.LIMITED else PublicNetworkStatus.OFFLINE)
            delay(3_000)
        }
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.WhileSubscribed(), PublicNetworkStatus.OFFLINE)
}
