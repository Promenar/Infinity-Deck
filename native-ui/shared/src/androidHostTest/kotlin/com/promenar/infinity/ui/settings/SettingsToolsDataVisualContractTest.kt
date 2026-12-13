package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.jupiter.api.Test

class SettingsToolsDataVisualContractTest {
    private val nativeUiRoot = findNativeUiRoot()
    @Test
    fun `工具与数据深层页统一使用设置骨架`() {
        listOf(
            "SkillsScreen.kt",
            "TokenUsageScreen.kt",
            "BackupSettingsScreen.kt",
            "LocalModelsScreen.kt",
        ).forEach { fileName ->
            val source = source(fileName)

            assertThat(source).contains("InfinitySettingsPageLayout(")
            assertThat(source).doesNotContain("InfinityPageLayout(")
            assertThat(source).doesNotContain("Scaffold(")
            assertThat(source).doesNotContain("TopAppBar(")
        }
    }

    @Test
    fun `数据和孤立配置页使用小号分组标题`() {
        listOf(
            "TokenUsageScreen.kt",
            "BackupSettingsScreen.kt",
        ).forEach { fileName ->
            assertThat(source(fileName)).contains("InfinitySettingsSection(")
        }
        val models = source("LocalModelsScreen.kt")
        assertThat(models).contains("SettingsSectionHeader(")
        assertThat(models).contains("InfinitySettingsGroup(")
        assertThat(models).doesNotContain("local_models_active_slots")
        assertThat(models).doesNotContain("local_models_engine_status")
    }

    private fun source(fileName: String): String =
        resolveSharedSource(nativeUiRoot, "ui/settings/$fileName").readText()
}
