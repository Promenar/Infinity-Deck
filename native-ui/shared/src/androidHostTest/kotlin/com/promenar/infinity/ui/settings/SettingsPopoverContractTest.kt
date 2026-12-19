package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/** 设置页的短单选在宽窗口贴着所在行弹出；编辑表单与组合选择仍为居中对话框。 */
class SettingsPopoverContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relativePath").readText()

    @Test
    fun `短单选面板带锚点并在点外部关闭后不被同一次点按重新打开`() {
        mapOf(
            "settings/ProviderFormScreen.kt" to "anchor",
            "settings/ProviderApiSourceSection.kt" to "anchor",
            "rag/KnowledgeModelPicker.kt" to "anchor",
        ).forEach { (file, anchor) ->
            val text = source(file)
            assertWithMessage(file).that(text).contains("infinityPopoverAnchor($anchor)")
            assertWithMessage(file).that(text).contains("$anchor.consumeRecentDismiss()")
            assertWithMessage(file).that(text).contains("InfinityPopoverSpec($anchor")
        }
    }

    @Test
    fun `模型编辑页为页内全屏且类型为页内胶囊组不再弹出层`() {
        // 编辑器是页内全屏页，9 项固定类型用两行均衡胶囊全可见排布，能力用可视化胶囊摘要行加多选面板，均不需要弹出层锚点。
        val editor = source("settings/ModelEditorScreen.kt")
        assertWithMessage("ModelEditorScreen").that(editor).contains("InfinitySettingsPageLayout(")
        assertWithMessage("ModelEditorScreen").that(editor).contains("FlowRow(")
        assertWithMessage("ModelEditorScreen").that(editor).contains("model_editor_type_picker")
        assertWithMessage("ModelEditorScreen").that(editor).contains("InfinityMultiChoiceSheet(")
        assertWithMessage("ModelEditorScreen").that(editor).contains("InfinityDropdownMenu(")
        assertWithMessage("ModelEditorScreen").that(editor).doesNotContain("InfinitySingleChoiceSheet(")
        assertWithMessage("ModelEditorScreen").that(editor).doesNotContain("InfinityPopoverSpec(")
    }

    @Test
    fun `全站闭合单选枚举收敛至行尾贴合下拉选单且杜绝越级底部弹层`() {
        listOf(
            "settings/ThemeScreen.kt",
            "hub/UserSettingsHomeScreen.kt",
            "hub/AgentEditSections.kt",
            "hub/AgentMemoryPolicySection.kt",
            "settings/LocalModelsScreen.kt",
            "settings/SkillsScreen.kt",
            "rag/RetrievalSettingControls.kt",
            "settings/ProviderFormScreen.kt",
            "settings/ModelReasoningSettings.kt",
            "settings/ModelEditorScreen.kt",
            "chat/SessionSettingsSheet.kt",
            "chat/SessionScopeSection.kt",
            "sync/RealtimeLanSyncComponents.kt",
            "production/ProductionShotPlanning.kt",
            "production/ProductionShotContentEditor.kt",
        ).forEach { file ->
            val text = source(file)
            assertWithMessage(file).that(text).contains("InfinityDropdownMenu(")
            assertWithMessage(file).that(text).contains("alignToAnchorEnd = true")
            assertWithMessage(file).that(text).contains("InfinityMenuItem(")
            assertWithMessage(file).that(text).contains("infinityMenuHost(")
            assertWithMessage(file).that(text).contains("Icons.Rounded.ExpandMore")
            assertWithMessage(file).that(text).doesNotContain("InfinitySingleChoiceSheet(")
        }
        assertWithMessage("InfinityChoiceSheet").that(source("common/InfinityChoiceSheet.kt")).doesNotContain("fun <T> InfinitySingleChoiceSheet(")
        assertWithMessage("MemoryScopeControls").that(source("common/MemoryScopeControls.kt")).doesNotContain("fun ScopePickerSheet(")
        assertWithMessage("ThemeScreen").that(source("settings/ThemeScreen.kt")).doesNotContain("InfinityBottomSheet(")
        assertWithMessage("ThemeScreen").that(source("settings/ThemeScreen.kt")).doesNotContain("chat_scroll_settings_footer")
        assertWithMessage("UserSettingsHomeScreen").that(source("hub/UserSettingsHomeScreen.kt")).doesNotContain("LanguageSelectorSheet(")
        assertWithMessage("UserSettingsHomeScreen").that(source("hub/UserSettingsHomeScreen.kt")).doesNotContain("ProfileMenuSheet(")
        assertWithMessage("SkillsScreen").that(source("settings/SkillsScreen.kt")).doesNotContain("InfinityBottomSheet(")
        assertWithMessage("RetrievalSettingControls").that(source("rag/RetrievalSettingControls.kt")).doesNotContain("InfinityBottomSheet(")
        assertWithMessage("SessionSettingsSheet").that(source("chat/SessionSettingsSheet.kt")).doesNotContain("InfinityBottomSheet(")
        assertWithMessage("RealtimeLanSyncComponents").that(source("sync/RealtimeLanSyncComponents.kt")).doesNotContain("showRecordingSyncModeSheet")
        assertWithMessage("ModelReasoningSettings").that(source("settings/ModelReasoningSettings.kt")).contains("InfinityMultiChoiceSheet(")
    }

    @Test
    fun `组合选择与编辑表单不改为弹出层`() {
        listOf("hub/AgentMemoryPolicySection.kt", "settings/SshSettingsScreen.kt", "settings/BackupSettingsScreen.kt")
            .forEach { file -> assertWithMessage(file).that(source(file)).doesNotContain("InfinityPopoverSpec(") }
    }
}
