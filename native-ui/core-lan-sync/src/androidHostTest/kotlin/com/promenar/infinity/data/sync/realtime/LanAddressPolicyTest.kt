package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import java.net.Inet6Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LanAddressPolicyTest {
    @Test
    fun `排除隧道接口与 Fake IP 的整个前缀`() {
        listOf("UTUN3", "tun0", "tap0", "tailscale0", "wg3", "ppp0", "awdl0", "llw0",
            "bridge0", "docker0", "veth1", "lo0", "p2p0", "rmnet_data0", "ccmni0").forEach {
            assertTrue(it, LanAddressPolicy.isExcludedInterfaceName(it))
        }
        listOf("198.18.0.0", "198.19.255.255").forEach {
            assertTrue(LanAddressPolicy.isFakeIpRange(address(it)))
            assertFalse(eligible(it))
        }
        assertFalse(LanAddressPolicy.isFakeIpRange(address("198.17.255.255")))
        assertFalse(LanAddressPolicy.isFakeIpRange(address("198.20.0.0")))
        listOf("0.0.0.0", "127.0.0.1", "169.254.4.1", "224.0.0.1", "255.255.255.255", "2001:db8::1")
            .forEach { assertFalse(it, eligible(it)) }
        assertFalse(eligible("192.168.2.1", pointToPoint = true))
        assertFalse(eligible("192.168.2.1", loopback = true))
        assertFalse(eligible("192.168.2.1", multicast = false))
        assertFalse(eligible("192.168.2.1", prefixLength = 0))
        assertTrue(eligible("192.168.2.1"))
    }

    @Test
    fun `前缀与 IPv6 接口作用域共同限定对端地址`() {
        val local = LanPath(7, "en0", address("192.168.4.170"), 26, 1, true, false)
        assertTrue(LanAddressPolicy.isPeerOnLink(local, endpoint("192.168.4.129")))
        assertFalse(LanAddressPolicy.isPeerOnLink(local, endpoint("192.168.4.192")))
        assertFalse(LanAddressPolicy.isPeerOnLink(local, endpoint("192.168.4.191")))
        assertFalse(LanAddressPolicy.isPeerOnLink(local, endpoint("198.18.0.5")))
        assertTrue(LanAddressPolicy.isPeerOnLink(local.copy(prefixLength = 32), endpoint("192.168.4.170")))
        val v6 = local.copy(
            localAddress = Inet6Address.getByAddress(null, address("fe80::ef").address, 7),
            prefixLength = 64,
            isIpv6LinkLocal = true,
        )
        assertTrue(LanAddressPolicy.isPeerOnLink(v6, endpoint("fe80::1%en0")))
        assertFalse(LanAddressPolicy.isPeerOnLink(v6, endpoint("fe80::1%en1")))
        assertFalse(LanAddressPolicy.isPeerOnLink(v6, endpoint("fe80::1")))
        assertFalse(LanAddressPolicy.isPeerOnLink(v6, endpoint("ff02::1%en0")))
        assertFalse(LanAddressPolicy.isPeerOnLink(v6, endpoint("::1%en0")))
    }

    @Test
    fun `数值地址严格解析且按地址内容比较`() {
        for (host in listOf("localhost", "1.2.3", "1.2.03.4", "1.2.3.256", "0x7f000001", " 1.2.3.4",
            "2001:::1", "2001::1::2", "fe80::1%en0%en1", "fe80::1:", "1.2.3.4%en0", "1:2:3:4:5:6:7:8::")) {
            assertNull(host, LanAddressPolicy.parseNumericEndpoint(host, 443))
        }
        assertNull(LanAddressPolicy.parseNumericEndpoint("192.168.1.1", 0))
        assertEquals(endpoint("2001:db8::a"), endpoint("2001:0db8:0:0:0:0:0:A"))
        val bytes = address("192.168.42.3").address
        val value = NumericEndpoint(bytes, 443)
        bytes.fill(0)
        value.addressBytes.fill(0)
        assertEquals(endpoint("192.168.42.3"), value)
        assertEquals(endpoint("192.168.42.3").hashCode(), value.hashCode())
        assertFalse(value.toInetSocketAddress().isUnresolved)
    }

    @Test
    fun `并发拨号与同方向重复链路采用无符号字典序`() {
        val small = DeviceId("0".repeat(64))
        val large = DeviceId("f".repeat(64))
        assertTrue(LanAddressPolicy.shouldKeepLocalDial(small, large))
        assertFalse(LanAddressPolicy.shouldKeepLocalDial(large, small))
        val first = byteArrayOf(0x7f)
        val second = byteArrayOf(0x80.toByte())
        assertTrue(LanAddressPolicy.shouldKeepLocalDial(large, small, first, second))
        assertFalse(LanAddressPolicy.shouldKeepLocalDial(small, large, second, first))
        assertFalse(LanAddressPolicy.shouldKeepLocalDial(small, small))
    }

    @Test
    fun `退避先封顶再施加抖动`() {
        listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L, 60_000L)
            .forEachIndexed { attempt, upper ->
                assertEquals(upper, LanAddressPolicy.reconnectDelayMillis(attempt, 1.0))
                assertEquals(upper / 2, LanAddressPolicy.reconnectDelayMillis(attempt, 0.0))
                assertEquals(upper * 3 / 4, LanAddressPolicy.reconnectDelayMillis(attempt, 0.5))
            }
        assertEquals(60_000L, LanAddressPolicy.reconnectDelayMillis(Int.MAX_VALUE, 1.0))
        assertThrows(IllegalArgumentException::class.java) { LanAddressPolicy.reconnectDelayMillis(-1, 1.0) }
        assertThrows(IllegalArgumentException::class.java) { LanAddressPolicy.reconnectDelayMillis(0, Double.NaN) }
    }

    @Test
    fun `业务版本按 Lamport 设备标识与写入序号排序`() {
        val first = DeviceId("0".repeat(64))
        val second = DeviceId("a".repeat(64))
        assertThrows(IllegalArgumentException::class.java) { DeviceId("A".repeat(64)) }
        assertTrue(LamportVersion(1, second, Long.MAX_VALUE) < LamportVersion(2, first, 0))
        assertTrue(LamportVersion(2, first, Long.MAX_VALUE) < LamportVersion(2, second, 0))
        assertTrue(LamportVersion(2, second, 0) < LamportVersion(2, second, 1))
        assertEquals((1..11).toList(), SyncDomain.entries.map { it.code })
        assertEquals((0..6).toList(), PeerTrustState.entries.map { it.code })
        assertEquals(listOf(1, 2), SyncLane.entries.map { it.code })
    }

    private fun eligible(
        host: String,
        loopback: Boolean = false,
        pointToPoint: Boolean = false,
        multicast: Boolean = true,
        prefixLength: Int = 24,
    ) = LanAddressPolicy.isEligibleLocalAddress(
        address(host), "en0", true, loopback, pointToPoint, false, multicast, prefixLength,
    )

    private fun address(host: String): InetAddress = endpoint(host).toInetAddress()
    private fun endpoint(host: String) = checkNotNull(LanAddressPolicy.parseNumericEndpoint(host, 443))
}
