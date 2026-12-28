package com.promenar.infinity.ui.library

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.storage.RemoteTransferDirection.*
import com.promenar.infinity.domain.storage.TransferTraffic
import org.junit.jupiter.api.Test

class TransferTrafficTest {
    @Test fun `续传只累计检查点新确认的字节且缓存归下行`() {
        var second = 100L
        val traffic = TransferTraffic { second }
        val up = traffic.track(UPLOAD, 900)
        val down = traffic.track(DOWNLOAD, 50)
        val cache = traffic.track(PREVIEW_CACHE, 0)
        assertThat(traffic.snapshot()).isEmpty()
        up(1_000)
        up(1_000)
        up(980)
        up(1_050)
        down(85)
        cache(10)
        second++
        val point = traffic.snapshot().single()
        assertThat(point.up).isEqualTo(150)
        assertThat(point.down).isEqualTo(45)
        assertThat(point.second).isEqualTo(100)
    }

    @Test fun `慢速空档不沿用旧读数且窗口只保留六十秒`() {
        var now = 7L
        val traffic = TransferTraffic { now }
        val up = traffic.track(UPLOAD, 42)
        up(42)
        now++
        assertThat(traffic.snapshot()).isEmpty()
        up(49)
        now += 3
        assertThat(traffic.snapshot().map { it.up }).containsExactly(7L,0L,0L).inOrder()
        now += 57
        assertThat(traffic.snapshot()).hasSize(60)
        now++
        assertThat(traffic.snapshot()).isEmpty()
        up(52)
        now++
        assertThat(traffic.snapshot().single().up).isEqualTo(3)
        repeat(91) { i -> up(53L+i); now++ }
        assertThat(traffic.snapshot()).hasSize(60)
        assertThat(traffic.snapshot().sumOf { it.up }).isEqualTo(60)
    }
}
