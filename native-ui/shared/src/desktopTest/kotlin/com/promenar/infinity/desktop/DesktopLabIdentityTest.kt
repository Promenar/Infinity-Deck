package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DesktopLabIdentityTest {
    @Test
    fun `实验包的三个默认目录与常规应用隔离`() {
        val paths = DesktopAppPaths.default()
        for (directory in listOf(paths.dataDir, paths.logsDir, paths.cachesDir)) {
            assertThat(directory.name).isEqualTo("Infinity Deck Lab")
        }
        assertThat(paths.databaseFile.toPath().startsWith(paths.dataDir.toPath())).isTrue()
    }
}
