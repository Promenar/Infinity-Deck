package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DesktopWorkbenchIdentityTest {
    @Test
    fun `正式版沿用原有数据日志与缓存目录`() {
        val paths = DesktopAppPaths.default()
        for (directory in listOf(paths.dataDir, paths.logsDir, paths.cachesDir)) {
            assertThat(directory.name).isEqualTo("Infinity Deck")
        }
        assertThat(paths.databaseFile.toPath().startsWith(paths.dataDir.toPath())).isTrue()
    }
}
