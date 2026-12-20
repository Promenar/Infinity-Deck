package com.promenar.infinity.data.sync

import com.promenar.infinity.data.sync.protocol.SyncEndpoint
import com.promenar.infinity.data.sync.protocol.SyncEndpointType
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncQrPayloadTest {
    @Test fun `紧凑二维码 URI 往返一致且拒绝畸形变体`() {
        val token = ByteArray(16) { it.toByte() }
        val endpoint = SyncEndpoint(SyncEndpointType.LAN, "127.0.0.1", 63456)
        SyncQrPayload.create(ByteArray(32), token, listOf(endpoint)).use { qr ->
            val uri = qr.encode()
            SyncQrPayload.decode(uri).use {
                assertEquals(qr.sessionId, it.sessionId)
                assertArrayEquals(token, it.pairingToken)
                assertEquals(listOf(endpoint), it.endpoints)
                assertFalse(it.toString().contains(uri))
            }
            listOf(uri + "a".repeat(4096), uri.dropLast(1) + "!", uri.replace("/v1/", "/v2/")).forEach {
                assertThrows(SyncException::class.java) { SyncQrPayload.decode(it) }
            }
        }
    }
}
