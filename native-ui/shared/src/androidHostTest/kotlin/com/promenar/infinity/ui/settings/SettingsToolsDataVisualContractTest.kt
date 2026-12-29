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
    fun `数据页与本地模型列表使用行序，懒列表保留独立分组与行`() {
        listOf(
            "TokenUsageScreen.kt",
            "BackupSettingsScreen.kt",
        ).forEach { fileName ->
            assertThat(source(fileName)).contains("InfinitySettingsSection(")
        }
        val models = source("LocalModelsScreen.kt")
        assertThat(models).contains("InfinitySequenceHeader(")
        assertThat(models).contains("InfinitySequenceBody {")
        assertThat(models).contains("InfinitySettingsSection(")
        assertThat(models).doesNotContain("local_models_active_slots")
        assertThat(models).doesNotContain("local_models_engine_status")
    }

    @Test
    fun `本地模型页接入空闲自动卸载紧贴下拉并移除冗余灰字`() {
        val screen = source("LocalModelsScreen.kt")
        assertThat(screen).contains("idleUnloadTimeout: LocalIdleUnloadTimeout = LocalIdleUnloadTimeout.defaultFor(isDesktopSurface)")
        assertThat(screen).contains("onIdleUnloadTimeoutChange: (LocalIdleUnloadTimeout) -> Unit = {}")
        assertThat(screen).contains("Icons.Rounded.TimerOff")
        assertThat(screen).contains("Icons.Rounded.ExpandMore")
        assertThat(screen).contains("Icons.Rounded.AllInclusive")
        assertThat(screen).contains("Icons.Rounded.Schedule")
        assertThat(screen).contains("InfinityDropdownMenu(")
        assertThat(screen).contains("alignToAnchorEnd = true")
        assertThat(screen).contains("InfinityMenuDivider()")
        assertThat(screen).contains("infinityMenuHost(active = idleMenuOpen)")
        assertThat(screen).contains("local_models_idle_unload_picker")
        assertThat(screen).contains("local_models_idle_unload_\${option.minutes}")
        assertThat(screen).contains("local_models_idle_unload_title")
        assertThat(screen).contains("local_models_idle_unload_subtitle_resident")
        assertThat(screen).contains("local_models_idle_unload_subtitle_timed")
        assertThat(screen).contains("local_models_idle_unload_never_short")
        assertThat(screen).contains("local_models_idle_unload_recommended")
        listOf(
            "local_models_engine_on_demand_footer",
            "local_models_desktop_installed_footer",
            "local_models_section_installed_footer",
            "local_models_desktop_recommended_footer",
            "local_models_section_recommended_footer",
            "local_models_projector_shared_hint",
        ).forEach { removed ->
            assertThat(screen).doesNotContain(removed)
        }

        listOf("LocalModelsScreenAndroid.kt", "LocalModelsDesktopEntry.kt").forEach { entry ->
            val entrySource = source(entry)
            assertThat(entrySource).contains("viewModel.idleUnloadTimeout.collectAsState()")
            assertThat(entrySource).contains("idleUnloadTimeout = idleUnloadTimeout")
            assertThat(entrySource).contains("onIdleUnloadTimeoutChange = viewModel::setIdleUnloadTimeout")
        }
    }

    @Test
    fun `设置与工具页清理冗余灰字且桌面沙箱接入双语资源`() {
        mapOf(
            "ui/settings/ThemeScreen.kt" to listOf("touch_lock_setting_footer"),
            "ui/settings/MotionStyleSettings.kt" to listOf("motion_theater_footer"),
            "recording/RecordingSettings.kt" to listOf("recording_archive_footer", "recording_local_model_selector_footer"),
            "recording/RecordingContent.kt" to listOf("recording_dialog_recognize_audio", "recording_start_description"),
            "recording/RecordingAsrControls.kt" to listOf("recording_refine_active_off"),
            "ui/settings/DefaultModelsScreen.kt" to listOf("settings_default_media_footer", "settings_model_timeout_footer"),
            "ui/settings/ModelEditorScreen.kt" to listOf("model_editor_media_preset_footer", "model_editor_specs_footer_merged"),
            "ui/settings/ModelReasoningSettings.kt" to listOf(
                "model_reasoning_footer_none",
                "model_reasoning_footer_toggle",
                "model_reasoning_footer_levels",
            ),
            "ui/settings/ProviderListScreen.kt" to listOf("provider_local_section_footer"),
            "ui/settings/ProviderApiSourceSection.kt" to listOf("provider_api_source_footer"),
            "ui/settings/PetSettingsScreen.kt" to listOf(
                "pet_settings_perch_footer",
                "pet_settings_packages_footer",
                "pet_settings_association_footer",
            ),
            "ui/settings/ProxySettingsScreen.kt" to listOf("proxy_nodes_fallback_footer", "proxy_advanced_banner_desc"),
            "ui/settings/SshSettingsScreen.kt" to listOf("ssh_idle_footer"),
            "ui/settings/TermuxSettingsScreen.kt" to listOf("termux_key_copy_description", "termux_files_description"),
            "ui/linux/settings/LinuxRunModeSettings.kt" to listOf("linux_run_mode_default_note"),
            "ui/settings/TokenUsageScreen.kt" to listOf("token_by_provider_footer", "token_by_model_footer"),
        ).forEach { (path, removedKeys) ->
            val content = resolveSharedSource(nativeUiRoot, path).readText()
            removedKeys.forEach { key -> assertThat(content).doesNotContain(key) }
        }

        val defaultModels = source("DefaultModelsScreen.kt")
        assertThat(defaultModels).contains("default_model_quick_description")

        val desktopSandbox = source("DesktopSandboxAndKeepAliveUi.kt")
        assertThat(desktopSandbox).contains("Res.string.desktop_sandbox_empty_dirs")
        assertThat(desktopSandbox).contains("Res.string.desktop_sandbox_rw_badge")
        assertThat(desktopSandbox).contains("Res.string.desktop_sandbox_policy_note")
        assertThat(desktopSandbox).doesNotContain("暂未添加自定义目录")
        assertThat(desktopSandbox).doesNotContain("沙箱读写直通")
        assertThat(desktopSandbox).doesNotContain("只读命令默认走只读沙箱")
    }

    @Test
    fun `录音设置与工作台完成云端模型选择器及视觉宪法收口`() {
        val recordingSettings = resolveSharedSource(nativeUiRoot, "recording/RecordingSettings.kt").readText()
        assertThat(recordingSettings).contains("RecordingCloudModelPickerSheet(")
        assertThat(recordingSettings).contains("ModelSelectionFollowDefaultRow(")
        assertThat(recordingSettings).contains("ModelSelectionListItem(")
        assertThat(recordingSettings).contains("InfinityDropdownMenu(")
        assertThat(recordingSettings).contains("alignToAnchorEnd = true")
        assertThat(recordingSettings).doesNotContain("recording_archive_section_meta")
        assertThat(recordingSettings).doesNotContain("RecordingArchiveRadioMark")
        assertThat(recordingSettings).doesNotContain("RecordingModeSheetContent")

        val recordingContent = resolveSharedSource(nativeUiRoot, "recording/RecordingContent.kt").readText()
        assertThat(recordingContent).contains("data class RecordingOverflowAction")
        assertThat(recordingContent).contains("recording_cleanup_settings_entry")
        assertThat(recordingContent).contains("recording_dialog_apply")
        assertThat(recordingContent).contains("recording_recognize_rewrite_toggle")
        assertThat(recordingContent).doesNotContain("\"actions\" ->")
        assertThat(recordingContent).doesNotContain("\"transcript-actions\" ->")
        assertThat(recordingContent).doesNotContain("\"language\" ->")

        val desktopStudio = resolveSharedSource(nativeUiRoot, "recording/RecordingDesktopStudio.kt").readText()
        assertThat(desktopStudio).contains("Icons.Rounded.Settings")
        assertThat(desktopStudio).doesNotContain("Icons.Rounded.Tune")
    }

    private fun source(fileName: String): String =
        resolveSharedSource(nativeUiRoot, "ui/settings/$fileName").readText()
}
