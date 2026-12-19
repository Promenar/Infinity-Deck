package com.promenar.infinity.ui.theme

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class ComposeMaterialBaselineContractTest {
    private fun repositoryRoot(): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        return generateSequence(userDir) { it.parentFile }
            .first { it.resolve("native-ui/app/build.gradle.kts").isFile }
    }

    @Test
    fun `app 与 e2e 使用同一稳定 Material3 基线`() {
        val root = repositoryRoot()
        val catalog = root.resolve("native-ui/gradle/libs.versions.toml").readText()
        val app = root.resolve("native-ui/app/build.gradle.kts").readText()
        val e2e = root.resolve("native-ui/mainactivity-e2e/build.gradle.kts").readText()

        assertThat(catalog).contains("composeBom = \"2026.06.00\"")
        assertThat(catalog).contains("androidx-compose-bom = { module = \"androidx.compose:compose-bom\", version.ref = \"composeBom\" }")
        assertThat(app).contains("platform(libs.androidx.compose.bom)")
        assertThat(e2e).contains("platform(libs.androidx.compose.bom)")
        assertThat(catalog).doesNotContain("2026.05.00")
        assertThat(app).doesNotContain("compose-bom:2026.05.00")
        assertThat(e2e).doesNotContain("compose-bom:2026.05.00")
        assertThat(catalog).doesNotContain("1.5.0-alpha")
        assertThat(app).doesNotContain("1.5.0-alpha")
        assertThat(e2e).doesNotContain("1.5.0-alpha")
    }
}
