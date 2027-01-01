package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PluginBindingTest {
    private val old = PluginEntry("sheets", "com.promenar.infinity.plugin.sheets", 1, "1.0", 31,
        emptyList(), 1, 1, "a".repeat(64), "b".repeat(64), 1024, "sheets.apk", null)
    private val next = old.copy(versionCode = 2, versionName = "2.0", sha256 = "c".repeat(64))

    @Test fun `同版本重新安装或替换后需要重新授权`() {
        val binding = PluginBinding(old, true, 11, 12)
        assertThat(binding.active(old, 1, 11, 12)).isEqualTo(old)
        assertThat(binding.active(old, 1, 13, 13)).isNull()
        assertThat(binding.active(old, 1, 11, 14)).isNull()
    }

    @Test fun `目录更新保留旧版授权直到系统替换安装`() {
        assertThat(PluginBinding(old, true).active(next, 1)).isEqualTo(old)
        assertThat(PluginBinding(old, true).active(next, 2)).isNull()
        assertThat(PluginBinding(old, true).active(next, null)).isNull()
    }

    @Test fun `未启用下架异签及降级均不可用`() {
        val binding = PluginBinding(next, true)
        assertThat(binding.active(null, 2)).isNull()
        assertThat(binding.active(old, 2)).isNull()
        assertThat(binding.active(next.copy(certSha256 = "0".repeat(64)), 2)).isNull()
        assertThat(binding.active(next.copy(sha256 = "0".repeat(64)), 2)).isNull()
        assertThat(PluginBinding(next, false).active(next, 2)).isNull()
    }
}
