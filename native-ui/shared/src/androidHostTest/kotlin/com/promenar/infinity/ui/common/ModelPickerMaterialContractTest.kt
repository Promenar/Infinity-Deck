package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * 锁定全站统一模型选择表面与提供商模型管理行的视觉合同：
 *
 * 模型选择器必须使用共享三行定高行（38dp 品牌方格 + 名称 + 等宽 ID·提供商 + ModelCapabilityBadges 图标能力行）、
 * secondaryContainer tonal 选中态、稳定 key、selected 语义与固定勾选尾标；
 * 剧场模型选择器与资料库模型选择器共同消费 [ModelSelectionListItem]；
 * 禁止 InfinityGlassCard、硬编码能力色以及旧 UI 专用 ModelItem / ModelCapability。
 */
class ModelPickerMaterialContractTest {

    private val projectRoot = File(System.getProperty("user.dir") ?: ".").let { root ->
        if (root.resolve("src/androidMain").isDirectory) root else root.resolve("shared")
    }

    private fun commonSourceFile(name: String): File = projectRoot.resolve(
        "src/androidMain/kotlin/com/promenar/infinity/ui/common/$name.kt",
    )

    private fun commonSource(name: String): String = commonSourceFile(name).readText()

    private fun chatSource(name: String): String = projectRoot.resolve(
        "src/androidMain/kotlin/com/promenar/infinity/ui/chat/$name.kt",
    ).readText()

    private fun source(relativePath: String): String = projectRoot.resolve(
        "src/androidMain/kotlin/com/promenar/infinity/$relativePath.kt",
    ).readText()

    // ------------------------------------------------------------------
    // 共享 ModelSelectionListItem
    // ------------------------------------------------------------------

    @Test
    fun `ModelSelectionListItem source exists`() {
        assertThat(commonSourceFile("ModelSelectionListItem").exists()).isTrue()
    }

    @Test
    fun `selection list item renders provider-style fixed 3-line row with brand tile and capability badges`() {
        val source = commonSource("ModelSelectionListItem")

        assertThat(source).contains("fun ModelSelectionListItem(")
        assertThat(source).contains("ModelBrandTile(")
        assertThat(source).contains("ModelCapabilityBadges(")
        assertThat(source).contains("InfinityMonospace")
        assertThat(source).contains("MaterialTheme.typography.titleSmall")
        assertThat(source).contains("MaterialTheme.typography.bodySmall")
        assertThat(source).contains("MaterialTheme.colorScheme")
        assertThat(source).doesNotContain("InfinityGlassCard(")
    }

    @Test
    fun `selection list item uses secondaryContainer tonal highlight for selected state`() {
        val source = commonSource("ModelSelectionListItem")

        assertThat(source).contains("secondaryContainer")
    }

    @Test
    fun `selection list item exposes selected semantics and check trailing icon`() {
        val source = commonSource("ModelSelectionListItem")

        assertThat(source).contains("semantics")
        assertThat(source).contains("selected")
        assertThat(source).contains("Icons.Rounded.Check")
    }

    @Test
    fun `grouped selection rows bind selectable semantics on the same outer node as caller modifier`() {
        val source = commonSource("ModelSelectionListItem")

        // 分组模式下调用方通过 modifier 传入的 testTag 必须与 selectable/selected 位于同一语义节点，
        // 避免外层 Column 吞掉 testTag 而内层 Row 持有 OnClick，导致 E2E 与无障碍无法点击该节点。
        val groupedBlocks = Regex(
            """Column\s*\(\s*modifier\s*=\s*modifier[\s\S]*?\.bettboxListGroupItem\(groupIndex,\s*groupSize\)[\s\S]*?\)\s*\{""",
        ).findAll(source).map { it.value }.toList()

        assertThat(groupedBlocks).hasSize(2)
        groupedBlocks.forEach { header ->
            assertThat(header).contains(".then(selectionModifier)")
        }
    }

    @Test
    fun `selection list item uses BettboxListGroup dividers and capability icon badges`() {
        val source = commonSource("ModelSelectionListItem")

        assertThat(source).contains("bettboxListGroupItem(")
        assertThat(source).contains("InfinityGroupDivider(")
        assertThat(source).contains("SelectionCapabilityIconSpecs")
    }

    @Test
    fun `theater model picker consumes shared ModelSelectionListItem`() {
        val theaterUi = source("ui/story/TheaterUiPrimitives")

        assertThat(theaterUi).contains("ModelSelectionListItem(")
        assertThat(theaterUi).contains("ModelSelectionFollowDefaultRow(")
    }

    @Test
    fun `selection list item rejects hard-coded capability colors`() {
        val source = commonSource("ModelSelectionListItem")

        assertThat(source).doesNotContain("capabilityColors")
        assertThat(source).doesNotContain("capabilityColorMap")
        assertThat(source).doesNotContain("Color(0x")
    }

    // ------------------------------------------------------------------
    // ModelPicker 消费共享行
    // ------------------------------------------------------------------

    @Test
    fun `ModelPicker renders shared selection row with stable lazy key`() {
        val source = commonSource("ModelPicker")

        assertThat(source).contains("ModelSelectionListItem(")
        assertThat(source).contains("itemsIndexed(")
        assertThat(source).contains("key =")
        assertThat(source).doesNotContain("InfinityGlassCard(")
    }

    @Test
    fun `ModelPicker no longer declares legacy UI ModelItem or ModelCapability`() {
        val source = commonSource("ModelPicker")

        assertThat(source).doesNotContain("data class ModelItem")
        assertThat(source).doesNotContain("enum class ModelCapability")
        assertThat(source).doesNotContain("capabilityColors")
    }

    // ------------------------------------------------------------------
    // SessionSettingsSheet 消费共享行
    // ------------------------------------------------------------------

    @Test
    fun `SessionSettingsSheet consumes shared selection row without legacy model item`() {
        val source = chatSource("SessionSettingsSheet")

        assertThat(source).contains("ModelSelectionListItem(")
        assertThat(source).contains("key =")
        assertThat(source).doesNotContain("ModelItem(")
        assertThat(source).doesNotContain("capabilityColorMap")
    }

    @Test
    fun `all current model picker producers use the frozen projection without legacy UI types`() {
        val producerSources = listOf(
            source("ui/hub/AgentHubScreen"),
            source("ui/hub/UserSettingsHomeScreen"),
            source("ui/rag/KnowledgeModelPicker"),
            source("ui/rag/RagViewModel"),
        )

        producerSources.forEach { source ->
            assertThat(source).doesNotContain("ModelItem(")
            assertThat(source).doesNotContain("ui.common.ModelItem")
            assertThat(source).doesNotContain("ui.common.ModelCapability")
        }
    }
}
