package com.promenar.infinity.data.sync.realtime.transport

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

const val DIAL_TIMEOUT_MS = 3_000
const val TLS_HANDSHAKE_TIMEOUT_MS = 5_000
const val IDLE_PING_INTERVAL_MS = 15_000
const val DEAD_LINK_TIMEOUT_MS = 45_000
const val PAIRING_WINDOW_MS = 120_000L

object LanAddressPolicy {
    private val excludedPrefixes = listOf(
        "utun", "tun", "tap", "tailscale", "wg", "ppp", "awdl", "llw", "bridge", "docker", "veth",
        "lo", "p2p", "rmnet", "ccmni",
    )
    private val interfaceNamePattern = Regex("[A-Za-z0-9._-]{1,64}")

    fun isExcludedInterfaceName(name: String): Boolean =
        excludedPrefixes.any { name.startsWith(it, ignoreCase = true) }

    fun isFakeIpRange(address: InetAddress): Boolean {
        val bytes = address.address
        return bytes.size == 4 && bytes[0] == 198.toByte() && bytes[1].toInt() in 18..19
    }

    fun isEligibleLocalAddress(
        address: InetAddress,
        interfaceName: String,
        isUp: Boolean,
        isLoopback: Boolean,
        isPointToPoint: Boolean,
        isVirtual: Boolean,
        supportsMulticast: Boolean,
        prefixLength: Int,
    ): Boolean {
        if (!isUp || isLoopback || isPointToPoint || isVirtual || !supportsMulticast ||
            isExcludedInterfaceName(interfaceName)
        ) return false
        return when (address) {
            is Inet4Address -> prefixLength in 1..32 && isUsableIpv4(address)
            is Inet6Address -> prefixLength in 1..128 && address.isLinkLocalAddress &&
                address.scopedInterface?.name == interfaceName
            else -> false
        }
    }

    fun isPeerOnLink(local: LanPath, peer: NumericEndpoint): Boolean {
        val remote = unscopedAddress(peer.addressBytes)
        return when {
            local.localAddress is Inet4Address && remote is Inet4Address -> {
                val prefix = local.prefixLength
                if (prefix !in 1..32 || !isUsableIpv4(local.localAddress) || !isUsableIpv4(remote)) return false
                val mask = -1 shl (32 - prefix)
                val localNetwork = ipv4Number(local.localAddress) and mask
                val peerNumber = ipv4Number(remote)
                val peerHost = peerNumber and mask.inv()
                peerNumber and mask == localNetwork && (prefix >= 31 || peerHost != 0 && peerHost != mask.inv())
            }
            local.localAddress is Inet6Address && remote is Inet6Address ->
                local.isIpv6LinkLocal && local.localAddress.isLinkLocalAddress && remote.isLinkLocalAddress &&
                    peer.scopeInterfaceName == local.interfaceName &&
                    (local.localAddress.scopedInterface?.name == local.interfaceName ||
                        local.interfaceIndex > 0 && local.localAddress.scopeId == local.interfaceIndex)
            else -> false
        }
    }

    fun parseNumericEndpoint(host: String, port: Int, scopeInterfaceName: String? = null): NumericEndpoint? {
        if (port !in 1..65_535 || host.length !in 1..112) return null
        val address = host.substringBefore('%')
        val zone = if ('%' in host) host.substringAfter('%') else null
        if (zone != null && scopeInterfaceName != null && zone != scopeInterfaceName) return null
        val scope = zone ?: scopeInterfaceName
        if (scope != null && !interfaceNamePattern.matches(scope)) return null
        if (':' !in address) return if (scope == null) parseIpv4(address)?.let { NumericEndpoint(it, port) } else null
        return parseIpv6(address)?.let { NumericEndpoint(it, port, scope) }
    }

    /** 两个连接标识同时存在时，比较同一发起方向的两条链路。 */
    fun shouldKeepLocalDial(
        localId: DeviceId,
        remoteId: DeviceId,
        localConnectionId: ByteArray? = null,
        remoteConnectionId: ByteArray? = null,
    ): Boolean = localId != remoteId && if (localConnectionId != null && remoteConnectionId != null) {
        compareUnsignedBytes(localConnectionId, remoteConnectionId) < 0
    } else {
        localId < remoteId
    }

    fun reconnectDelayMillis(attempt: Int, randomUnit: Double): Long {
        require(attempt >= 0 && randomUnit in 0.0..1.0) { "退避参数无效" }
        val upper = (1_000L shl attempt.coerceAtMost(6)).coerceAtMost(60_000L)
        return (upper * (0.5 + randomUnit * 0.5)).toLong()
    }

    private fun isUsableIpv4(address: Inet4Address): Boolean =
        !address.isAnyLocalAddress && !address.isLoopbackAddress && !address.isLinkLocalAddress &&
            !address.isMulticastAddress && !isFakeIpRange(address) && ipv4Number(address) != -1

    private fun ipv4Number(address: Inet4Address): Int =
        address.address.fold(0) { value, octet -> (value shl 8) or (octet.toInt() and 0xff) }

    private fun parseIpv4(host: String): ByteArray? {
        val groups = host.split('.')
        if (groups.size != 4) return null
        val bytes = ByteArray(4)
        for ((index, group) in groups.withIndex()) {
            if (group.length !in 1..3 || group.any { it !in '0'..'9' } ||
                group.length > 1 && group[0] == '0'
            ) return null
            val value = group.toInt()
            if (value > 255) return null
            bytes[index] = value.toByte()
        }
        return bytes
    }

    private fun parseIpv6(host: String): ByteArray? {
        val normalized = if ('.' in host) {
            val ipv4 = parseIpv4(host.substringAfterLast(':')) ?: return null
            val first = ((ipv4[0].toInt() and 0xff) shl 8) or (ipv4[1].toInt() and 0xff)
            val second = ((ipv4[2].toInt() and 0xff) shl 8) or (ipv4[3].toInt() and 0xff)
            host.substringBeforeLast(':') + ":" + first.toString(16) + ":" + second.toString(16)
        } else host
        val compressed = "::" in normalized
        val left = ipv6Groups(normalized.substringBefore("::")) ?: return null
        val right = ipv6Groups(normalized.substringAfter("::", "")) ?: return null
        val count = left.size + right.size
        if (compressed && count >= 8 || !compressed && count != 8) return null
        val groups = left + List(8 - count) { 0 } + right
        return ByteArray(16) { index ->
            (groups[index / 2] shr (if (index % 2 == 0) 8 else 0)).toByte()
        }
    }

    private fun ipv6Groups(part: String): List<Int>? {
        if (part.isEmpty()) return emptyList()
        return part.split(':').map { group ->
            if (group.length !in 1..4 || group.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
                return null
            }
            group.toInt(16)
        }
    }
}

internal fun unscopedAddress(bytes: ByteArray): InetAddress =
    if (bytes.size == 16) Inet6Address.getByAddress(null, bytes, null as NetworkInterface?)
    else InetAddress.getByAddress(bytes)

internal fun compareUnsignedBytes(first: ByteArray, second: ByteArray): Int {
    for (index in 0 until minOf(first.size, second.size)) {
        val difference = (first[index].toInt() and 0xff) - (second[index].toInt() and 0xff)
        if (difference != 0) return difference
    }
    return first.size.compareTo(second.size)
}

/** LinkProperties 可能返回无网卡作用域的链路本地地址。 */
internal fun scopeLocalAddress(address: InetAddress, network: NetworkInterface): InetAddress =
    if (address is Inet6Address && address.isLinkLocalAddress) {
        Inet6Address.getByAddress(null, address.address, network)
    } else address
