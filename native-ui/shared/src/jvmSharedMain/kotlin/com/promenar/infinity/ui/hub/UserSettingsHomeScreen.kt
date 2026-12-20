package com.promenar.infinity.ui.hub

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformLocaleController
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.recording.resources.Res as RecordingRes
import com.promenar.infinity.recording.resources.recording_settings
import com.promenar.infinity.recording.resources.recording_settings_summary
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_recording_settings_summary
import com.promenar.infinity.resources.devmode_already_enabled
import com.promenar.infinity.resources.devmode_entry_desc
import com.promenar.infinity.resources.devmode_entry_title
import com.promenar.infinity.resources.devmode_section
import com.promenar.infinity.resources.devmode_taps_remaining
import com.promenar.infinity.resources.devmode_unlocked
import com.promenar.infinity.resources.ic_github_mark
import com.promenar.infinity.resources.keychain_settings_entry_count
import com.promenar.infinity.resources.keychain_settings_entry_count_zero
import com.promenar.infinity.resources.keychain_title
import com.promenar.infinity.resources.ltm_title
import com.promenar.infinity.resources.pet_settings_desc
import com.promenar.infinity.resources.pet_settings_title
import com.promenar.infinity.resources.settings_about_commit
import com.promenar.infinity.resources.settings_about_infinity
import com.promenar.infinity.resources.settings_about_version
import com.promenar.infinity.resources.settings_appearance
import com.promenar.infinity.resources.settings_appearance_desc
import com.promenar.infinity.resources.settings_backup
import com.promenar.infinity.resources.settings_backup_desc
import com.promenar.infinity.resources.settings_batch1_home_token_summary
import com.promenar.infinity.resources.settings_btn_cancel
import com.promenar.infinity.resources.settings_btn_save
import com.promenar.infinity.resources.settings_cross_device_sync
import com.promenar.infinity.resources.settings_cross_device_sync_desc
import com.promenar.infinity.resources.settings_default_models
import com.promenar.infinity.resources.settings_diagnostics_export
import com.promenar.infinity.resources.settings_edit_name
import com.promenar.infinity.resources.settings_error_avatar
import com.promenar.infinity.resources.settings_execution_budget
import com.promenar.infinity.resources.settings_ia_budget_desc
import com.promenar.infinity.resources.settings_ia_builtin_tools_desc
import com.promenar.infinity.resources.settings_ia_builtin_tools_title
import com.promenar.infinity.resources.settings_ia_comfyui
import com.promenar.infinity.resources.settings_ia_comfyui_subtitle
import com.promenar.infinity.resources.settings_ia_debug_desc
import com.promenar.infinity.resources.settings_ia_debug_title
import com.promenar.infinity.resources.settings_ia_default_models_desc
import com.promenar.infinity.resources.settings_ia_kb_settings_desc
import com.promenar.infinity.resources.settings_ia_kb_settings_title
import com.promenar.infinity.resources.settings_ia_kg_desc
import com.promenar.infinity.resources.settings_ia_kg_title
import com.promenar.infinity.resources.settings_ia_ltm_desc
import com.promenar.infinity.resources.settings_ia_mcp_count
import com.promenar.infinity.resources.settings_ia_mcp_empty
import com.promenar.infinity.resources.settings_ia_mcp_title
import com.promenar.infinity.resources.settings_ia_section_agent_runtime
import com.promenar.infinity.resources.settings_ia_section_data
import com.promenar.infinity.resources.settings_ia_section_environment
import com.promenar.infinity.resources.settings_ia_section_knowledge
import com.promenar.infinity.resources.settings_ia_section_models
import com.promenar.infinity.resources.settings_ia_skills_desc
import com.promenar.infinity.resources.settings_ia_skills_title
import com.promenar.infinity.resources.settings_language
import com.promenar.infinity.resources.settings_language_en
import com.promenar.infinity.resources.settings_language_zh
import com.promenar.infinity.resources.settings_local_models
import com.promenar.infinity.resources.settings_local_models_desc
import com.promenar.infinity.resources.settings_profile_change_avatar
import com.promenar.infinity.resources.settings_profile_menu
import com.promenar.infinity.resources.settings_profile_set_avatar
import com.promenar.infinity.resources.settings_profile_show_avatar
import com.promenar.infinity.resources.settings_profile_show_brand
import com.promenar.infinity.resources.settings_provider_management
import com.promenar.infinity.resources.settings_section_about
import com.promenar.infinity.resources.settings_section_general
import com.promenar.infinity.resources.settings_status_loading
import com.promenar.infinity.resources.settings_title
import com.promenar.infinity.resources.settings_token_usage
import com.promenar.infinity.resources.settings_update_available
import com.promenar.infinity.resources.settings_update_check
import com.promenar.infinity.resources.settings_update_checking
import com.promenar.infinity.resources.settings_update_failed
import com.promenar.infinity.resources.settings_update_latest
import com.promenar.infinity.resources.settings_website_open
import com.promenar.infinity.resources.settings_website_url
import com.promenar.infinity.resources.startup_issues_export_failed
import com.promenar.infinity.resources.startup_issues_exported
import com.promenar.infinity.resources.ux2_project_repository_url
import com.promenar.infinity.resources.ux2_settings_channel_play
import com.promenar.infinity.resources.ux2_settings_channel_sideload
import com.promenar.infinity.resources.ux2_settings_github_open
import com.promenar.infinity.resources.ux2_settings_version_copied
import com.promenar.infinity.resources.ux2_settings_version_copy_action
import com.promenar.infinity.resources.ux2_settings_version_copy_text
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import com.promenar.infinity.ui.avatar.avatarFileFromImageUri
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.chat.LedMorphWordmark
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPopoverAlign
import com.promenar.infinity.ui.common.InfinityPopoverAnchor
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalSettingsMasterSidebarCompact
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.developer.DeveloperModeStore
import com.promenar.infinity.ui.developer.DeveloperUnlockCounter
import com.promenar.infinity.ui.developer.DeveloperUnlockResult
import com.promenar.infinity.ui.settings.UserProfileSettingsViewModel
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.utils.PlatformMonotonicClock
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

enum class UserSettingsErrorCode { AVATAR_IMPORT_FAILED }

/**
 * 跨平台设置首页：直连共享 [UserProfileSettingsViewModel]、[DeveloperModeStore]、
 * [LocalPlatformLocaleController] 与 [LocalPlatformUiActions]，并按 [LocalPlatformCapabilities]
 * 门控仅移动端可用的条目。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserSettingsHomeScreen(
    profileViewModel: UserProfileSettingsViewModel,
    developerModeStore: DeveloperModeStore,
    onNavigateToSecondary: (String) -> Unit,
    selectedRoute: String? = null,
    mcpServerCount: Int? = null,
    keychainCount: Int? = null,
    sshHostCount: Int? = null,
    localInferenceSubtitle: String? = null,
    onCheckUpdate: (suspend (String) -> AppUpdateUiState)? = null,
    onExportDiagnostics: (() -> Unit)? = null,
    onLanguageChanged: ((String) -> Unit)? = null,
    onNotify: ((String) -> Unit)? = null,
    environmentSectionSlot: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val capabilities = LocalPlatformCapabilities.current
    val uiActions = LocalPlatformUiActions.current
    val localeController = LocalPlatformLocaleController.current
    val noticeController = LocalInfinityNoticeController.current
    val coroutineScope = rememberCoroutineScope()

    val userName by profileViewModel.userName.collectAsState()
    val userAvatar by profileViewModel.userAvatar.collectAsState()
    val profilePrefersBrand by profileViewModel.profilePrefersBrand.collectAsState()
    val developerModeEnabled by developerModeStore.enabled.collectAsState()
    val rawLanguageTag by localeController.languageTag.collectAsState()
    val language = remember(rawLanguageTag) {
        val tag = if (rawLanguageTag == "system") localeController.currentLocale().toLanguageTag() else rawLanguageTag
        if (tag.startsWith("en", ignoreCase = true)) "en" else "zh"
    }

    var avatarError by remember { mutableStateOf<UserSettingsErrorCode?>(null) }
    val avatarCropCacheDir = remember { File(System.getProperty("java.io.tmpdir"), "infinity-deck-avatar-cache") }
    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = { croppedUri ->
            coroutineScope.launch {
                val file = avatarFileFromImageUri(croppedUri)
                val imported = if (file != null && file.isFile) {
                    runCatching {
                        profileViewModel.importAvatar("image/jpeg") { file.inputStream() }
                    }.getOrDefault(false)
                } else {
                    false
                }
                // 仅清理裁切器自有缓存目录内的临时文件，避免误删用户原图。
                AvatarCropFiles.deleteFileIfOwned(avatarCropCacheDir, file)
                avatarError = if (imported) null else UserSettingsErrorCode.AVATAR_IMPORT_FAILED
            }
        },
        onFailure = { avatarError = UserSettingsErrorCode.AVATAR_IMPORT_FAILED },
    )

    val exportedMessage = stringResource(Res.string.startup_issues_exported)
    val exportFailedMessage = stringResource(Res.string.startup_issues_export_failed)
    fun notifyExport(message: String, severity: InfinityNoticeSeverity) {
        if (noticeController != null) {
            noticeController.show(severity = severity, message = message)
        } else {
            onNotify?.invoke(message)
        }
    }
    val defaultExportDiagnostics: () -> Unit = {
        coroutineScope.launch {
            try {
                val destination = withContext(Dispatchers.IO) {
                    uiActions.saveFile(suggestedName = "infinity-diagnostics.ndjson", mimeType = "application/x-ndjson")
                } ?: return@launch
                withContext(Dispatchers.IO) {
                    File(destination).outputStream().use { AppDiagnostics.export(it, "") }
                }
                notifyExport(exportedMessage, InfinityNoticeSeverity.SUCCESS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notifyExport(exportFailedMessage, InfinityNoticeSeverity.ERROR)
            }
        }
    }

    val state = remember(
        userName,
        userAvatar,
        profilePrefersBrand,
        avatarError,
        selectedRoute,
        language,
        mcpServerCount,
        keychainCount,
        sshHostCount,
        developerModeEnabled,
        capabilities.supportsLocalGgufInference,
        localInferenceSubtitle,
    ) {
        UserSettingsHomeScreenState(
            userName = userName,
            selectedRoute = selectedRoute,
            userAvatar = userAvatar,
            profilePrefersBrand = profilePrefersBrand,
            error = avatarError,
            localInferenceAvailable = AppBuildInfo.localInferenceAvailable && capabilities.supportsLocalGgufInference,
            localInferenceSubtitle = localInferenceSubtitle,
            language = language,
            mcpServerCount = mcpServerCount,
            keychainCount = keychainCount,
            sshHostCount = sshHostCount,
            developerModeEnabled = developerModeEnabled,
        )
    }

    UserSettingsHomeScreenRoute(
        state = state,
        developerModeStore = developerModeStore,
        onNavigateToSecondary = onNavigateToSecondary,
        onChangeAvatar = { avatarCropLauncher.launch() },
        onSaveUserName = profileViewModel::updateUserName,
        onToggleProfileDisplay = { profileViewModel.setProfilePrefersBrand(!profilePrefersBrand) },
        onSelectLanguage = { lang ->
            localeController.applyLanguage(lang)
            onLanguageChanged?.invoke(lang)
        },
        onRetryError = {
            avatarError = null
            avatarCropLauncher.launch()
        },
        onExportDiagnostics = onExportDiagnostics ?: defaultExportDiagnostics,
        onCheckUpdate = onCheckUpdate,
        onOpenExternalUrl = { url -> uiActions.openExternalUrl(url) },
        onNotify = onNotify ?: { msg ->
            noticeController?.show(InfinityNoticeSeverity.INFO, msg)
            Unit
        },
        environmentSectionSlot = environmentSectionSlot,
    )
}

/** 设置首页路由与覆盖层编排：由跨平台入口与 Android 兼容入口共用。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserSettingsHomeScreenRoute(
    state: UserSettingsHomeScreenState,
    developerModeStore: DeveloperModeStore,
    onNavigateToSecondary: (String) -> Unit,
    onChangeAvatar: () -> Unit,
    onSaveUserName: (String) -> Unit,
    onToggleProfileDisplay: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onRetryError: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onCheckUpdate: (suspend (String) -> AppUpdateUiState)? = null,
    onOpenExternalUrl: (String) -> Unit,
    onCopyVersion: ((label: String, text: String) -> Unit)? = null,
    onNotify: (String) -> Unit = {},
    environmentSectionSlot: (@Composable ColumnScope.() -> Unit)? = null,
) {
    var showNameEditor by remember { mutableStateOf(false) }
    var showProfileMenu by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(state.userName) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val aboutAnchor = rememberInfinityPopoverAnchor()

    val repositoryUrl = stringResource(Res.string.ux2_project_repository_url)
    val actions = UserSettingsHomeScreenActions(
        onChangeAvatar = onChangeAvatar,
        onEditName = {
            editingName = state.userName
            showNameEditor = true
        },
        onToggleProfileDisplay = onToggleProfileDisplay,
        onSelectLanguage = onSelectLanguage,
        onNavigateToSecondary = onNavigateToSecondary,
        onAboutClick = { if (!aboutAnchor.consumeRecentDismiss()) showAbout = true },
        onOpenGithub = { onOpenExternalUrl(repositoryUrl) },
        onRetryError = onRetryError,
        onExportDiagnostics = onExportDiagnostics,
    )

    val settingsOverlayOpen = showProfileMenu || showNameEditor || showLanguageMenu || showAbout
    CompositionLocalProvider(
        LocalMotionPaused provides (settingsOverlayOpen || LocalMotionPaused.current),
    ) {
        UserSettingsHomeScreenContent(
            state = state,
            actions = actions,
            aboutAnchor = aboutAnchor,
            onProfileMenuExpandedChange = { showProfileMenu = it },
            onLanguageMenuExpandedChange = { showLanguageMenu = it },
            environmentSectionSlot = environmentSectionSlot,
        )
    }

    if (showAbout) {
        val websiteUrl = stringResource(Res.string.settings_website_url)
        val updateScope = rememberCoroutineScope()
        var updateState by remember { mutableStateOf<AppUpdateUiState>(AppUpdateUiState.Idle) }
        val versionInfo = remember { AppVersionInfo.current() }
        AboutInfinitySheet(
            onOpenGithub = actions.onOpenGithub,
            onOpenWebsite = { onOpenExternalUrl(websiteUrl) },
            updateState = updateState,
            showUpdateCheck = versionInfo.isSideload && onCheckUpdate != null,
            onUpdateClick = {
                val checker = onCheckUpdate ?: return@AboutInfinitySheet
                when (val current = updateState) {
                    AppUpdateUiState.Checking -> Unit
                    is AppUpdateUiState.Available -> onOpenExternalUrl(current.pageUrl)
                    else -> {
                        updateState = AppUpdateUiState.Checking
                        updateScope.launch {
                            updateState = runCatching { checker(versionInfo.versionName) }
                                .getOrDefault(AppUpdateUiState.Failed)
                        }
                    }
                }
            },
            onDismiss = { showAbout = false },
            popover = InfinityPopoverSpec(aboutAnchor, align = InfinityPopoverAlign.Auto),
            versionInfo = versionInfo,
            onVersionTap = rememberDeveloperUnlockTap(developerModeStore, onNotify),
            onCopyVersion = onCopyVersion,
        )
    }

    if (showNameEditor) {
        NameEditDialog(
            currentName = editingName,
            onDismiss = { showNameEditor = false },
            onSave = {
                onSaveUserName(it)
                showNameEditor = false
            },
        )
    }
}

internal data class UserSettingsHomeScreenState(
    val userName: String = "",
    /** 宽屏双列时右列正在显示的根页面，对应条目高亮；单列为 null。 */
    val selectedRoute: String? = null,
    val userAvatar: String? = null,
    /** 已设头像时仍选择在顶部显示品牌标识。 */
    val profilePrefersBrand: Boolean = false,
    val localInferenceAvailable: Boolean = false,
    val localInferenceSubtitle: String? = null,
    val error: UserSettingsErrorCode? = null,
    /** 偏好中保存的界面语言（"zh" / "en"），语言行按它显示，不读系统区域。 */
    val language: String = "zh",
    val mcpServerCount: Int? = null,
    val keychainCount: Int? = null,
    val sshHostCount: Int? = null,
    /** 版本号连点解锁后为 true，“关于”前多出开发者分组。 */
    val developerModeEnabled: Boolean = false,
) {
    /** 没有头像时总显示品牌标识；有头像时按用户的选择。 */
    val profileShowsBrand: Boolean get() = userAvatar == null || profilePrefersBrand
}

internal data class UserSettingsHomeScreenActions(
    val onChangeAvatar: () -> Unit = {},
    val onEditName: () -> Unit = {},
    val onToggleProfileDisplay: () -> Unit = {},
    val onOpenProfileMenu: () -> Unit = {},
    val onShowLanguageDialog: () -> Unit = {},
    val onSelectLanguage: (String) -> Unit = {},
    val onNavigateToSecondary: (String) -> Unit = {},
    val onAboutClick: () -> Unit = {},
    val onOpenGithub: () -> Unit = {},
    val onRetryError: () -> Unit = {},
    val onExportDiagnostics: () -> Unit = {},
)

/** 各平台“执行环境与连接”分组默认条目：Android 呈现完整移动运行时条目，桌面端仅保留 SSH 与后台任务。 */
@Composable
internal expect fun ColumnScope.DefaultUserSettingsEnvironmentRows(
    sshHostCount: Int?,
    onOpen: (String) -> Unit,
    selectedRoute: String?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserSettingsHomeScreenContent(
    state: UserSettingsHomeScreenState,
    actions: UserSettingsHomeScreenActions,
    /** “关于”行的位置：宽窗口下关于面板贴着该行弹出。 */
    aboutAnchor: InfinityPopoverAnchor? = null,
    /** 个人资料快捷菜单展开状态回调，供外层在菜单开启时暂停背景动效。 */
    onProfileMenuExpandedChange: (Boolean) -> Unit = {},
    /** 界面语言下拉菜单展开状态回调，供外层在菜单开启时暂停背景动效。 */
    onLanguageMenuExpandedChange: (Boolean) -> Unit = {},
    /** 执行环境与连接分组插槽：由平台宿主流入实时连接状态，未传入时回退至平台默认条目。 */
    environmentSectionSlot: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val capabilities = LocalPlatformCapabilities.current
    val compactSidebar = LocalSettingsMasterSidebarCompact.current
    var profileMenuOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    fun setProfileMenuOpen(open: Boolean) {
        profileMenuOpen = open
        onProfileMenuExpandedChange(open)
    }
    fun setLanguageMenuOpen(open: Boolean) {
        languageMenuOpen = open
        onLanguageMenuExpandedChange(open)
    }
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_title),
        modifier = Modifier.testTag(UiTags.SETTINGS_ROOT),
        horizontalContentPadding = 0.dp,
        header = { InfinityTabHeader(title = stringResource(Res.string.settings_title)) },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag(UiTags.SETTINGS_APP_LIST),
            contentPadding = contentPadding,
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(
                        start = InfinitySpacing.ScreenHorizontal,
                        top = if (compactSidebar) 0.dp else InfinitySpacing.Small,
                        end = InfinitySpacing.ScreenHorizontal,
                        bottom = if (compactSidebar) InfinitySpacing.Small else InfinitySpacing.SectionGap,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .infinityMenuHost(active = profileMenuOpen),
                        contentAlignment = Alignment.Center,
                    ) {
                        UserProfileHeader(
                            userName = state.userName,
                            avatarUri = state.userAvatar,
                            showsBrand = state.profileShowsBrand,
                            onOpenMenu = {
                                setProfileMenuOpen(true)
                                actions.onOpenProfileMenu()
                            },
                        )
                        ProfileActionsDropdownMenu(
                            expanded = profileMenuOpen,
                            hasAvatar = state.userAvatar != null,
                            showsBrand = state.profileShowsBrand,
                            onToggleDisplay = {
                                setProfileMenuOpen(false)
                                actions.onToggleProfileDisplay()
                            },
                            onSetAvatar = {
                                setProfileMenuOpen(false)
                                actions.onChangeAvatar()
                            },
                            onEditName = {
                                setProfileMenuOpen(false)
                                actions.onEditName()
                            },
                            onDismissRequest = { setProfileMenuOpen(false) },
                        )
                    }
                    state.error?.let { error ->
                        Text(
                            text = stringResource(
                                when (error) {
                                    UserSettingsErrorCode.AVATAR_IMPORT_FAILED -> Res.string.settings_error_avatar
                                },
                            ),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = InfinitySpacing.Small),
                        )
                        InfinityRetryButton(
                            onClick = actions.onRetryError,
                            modifier = Modifier.padding(vertical = InfinitySpacing.XSmall),
                        )
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_section_general),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    val languageLabel = stringResource(
                        if (state.language == "en") Res.string.settings_language_en else Res.string.settings_language_zh,
                    )
                    LanguageSettingDropdownRow(
                        currentLanguage = state.language,
                        valueLabel = languageLabel,
                        expanded = languageMenuOpen,
                        onOpen = {
                            setLanguageMenuOpen(true)
                            actions.onShowLanguageDialog()
                        },
                        onSelect = { lang ->
                            setLanguageMenuOpen(false)
                            actions.onSelectLanguage(lang)
                        },
                        onDismiss = { setLanguageMenuOpen(false) },
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(Res.string.settings_appearance),
                        subtitle = stringResource(Res.string.settings_appearance_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.THEME_CONFIG) },
                        selected = state.selectedRoute == NavDestinations.THEME_CONFIG,
                    )
                    if (capabilities.supportsDesktopPet) {
                        UserSettingsNavigationItem(
                            icon = Icons.Rounded.Pets,
                            title = stringResource(Res.string.pet_settings_title),
                            subtitle = stringResource(Res.string.pet_settings_desc),
                            onClick = { actions.onNavigateToSecondary(NavDestinations.PET_SETTINGS) },
                            selected = state.selectedRoute == NavDestinations.PET_SETTINGS,
                        )
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_ia_section_models),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Storage,
                        title = stringResource(Res.string.settings_provider_management),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.PROVIDER_LIST) },
                        selected = state.selectedRoute == NavDestinations.PROVIDER_LIST,
                        modifier = Modifier.testTag(UiTags.SETTINGS_PROVIDER_ENTRY),
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.SmartToy,
                        title = stringResource(Res.string.settings_default_models),
                        subtitle = stringResource(Res.string.settings_ia_default_models_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.DEFAULT_MODELS) },
                        selected = state.selectedRoute == NavDestinations.DEFAULT_MODELS,
                        modifier = Modifier.testTag(UiTags.SETTINGS_DEFAULT_MODELS_ENTRY),
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Hub,
                        title = stringResource(Res.string.settings_ia_comfyui),
                        subtitle = stringResource(Res.string.settings_ia_comfyui_subtitle),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.COMFY_HUB) },
                        selected = state.selectedRoute == NavDestinations.COMFY_HUB,
                        modifier = Modifier.testTag(UiTags.SETTINGS_COMFY_ENTRY),
                    )
                    if (state.localInferenceAvailable && (!capabilities.isDesktop || capabilities.supportsLocalGgufInference)) {
                        Box(modifier = Modifier.testTag(UiTags.SETTINGS_LOCAL_INFERENCE_ENTRY)) {
                            UserSettingsNavigationItem(
                                icon = Icons.Rounded.Memory,
                                title = stringResource(Res.string.settings_local_models),
                                subtitle = state.localInferenceSubtitle ?: stringResource(Res.string.settings_local_models_desc),
                                onClick = { actions.onNavigateToSecondary(NavDestinations.LOCAL_MODELS) },
                                selected = state.selectedRoute == NavDestinations.LOCAL_MODELS,
                                compactTrailing = state.localInferenceSubtitle
                                    ?.let { text ->
                                        when {
                                            "，" in text -> text.substringAfter("，").trim()
                                            ", " in text -> text.substringAfter(", ").trim()
                                            else -> text.trim()
                                        }
                                    }
                                    ?.takeIf(String::isNotBlank),
                            )
                        }
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_ia_section_agent_runtime),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Loop,
                        title = stringResource(Res.string.settings_execution_budget),
                        subtitle = stringResource(Res.string.settings_ia_budget_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.AGENT_BUDGET) },
                        selected = state.selectedRoute == NavDestinations.AGENT_BUDGET,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Build,
                        title = stringResource(Res.string.settings_ia_builtin_tools_title),
                        subtitle = stringResource(Res.string.settings_ia_builtin_tools_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.BUILTIN_TOOLS) },
                        selected = state.selectedRoute == NavDestinations.BUILTIN_TOOLS,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(Res.string.settings_ia_skills_title),
                        subtitle = stringResource(Res.string.settings_ia_skills_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.SKILLS_CONFIG) },
                        selected = state.selectedRoute == NavDestinations.SKILLS_CONFIG,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Hub,
                        title = stringResource(Res.string.settings_ia_mcp_title),
                        subtitle = when (val count = state.mcpServerCount) {
                            null, 0 -> stringResource(Res.string.settings_ia_mcp_empty)
                            else -> pluralStringResource(Res.plurals.settings_ia_mcp_count, count, count)
                        },
                        onClick = { actions.onNavigateToSecondary(NavDestinations.MCP_SERVERS) },
                        selected = state.selectedRoute == NavDestinations.MCP_SERVERS,
                        compactTrailing = state.mcpServerCount?.takeIf { it > 0 }?.toString(),
                    )
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_ia_section_knowledge),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Mic,
                        title = stringResource(RecordingRes.string.recording_settings),
                        subtitle = stringResource(
                            if (capabilities.isDesktop) Res.string.desktop_recording_settings_summary
                            else RecordingRes.string.recording_settings_summary,
                        ),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.RECORDING_SETTINGS) },
                        selected = state.selectedRoute == NavDestinations.RECORDING_SETTINGS,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Psychology,
                        title = stringResource(Res.string.settings_ia_kb_settings_title),
                        subtitle = stringResource(Res.string.settings_ia_kb_settings_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.RAG_GLOBAL_CONFIG) },
                        selected = state.selectedRoute == NavDestinations.RAG_GLOBAL_CONFIG,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.AccountTree,
                        title = stringResource(Res.string.settings_ia_kg_title),
                        subtitle = stringResource(Res.string.settings_ia_kg_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.RAG_ADVANCED_KG) },
                        selected = state.selectedRoute == NavDestinations.RAG_ADVANCED_KG,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Bookmarks,
                        title = stringResource(Res.string.ltm_title),
                        subtitle = stringResource(Res.string.settings_ia_ltm_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.LONG_TERM_MEMORY) },
                        selected = state.selectedRoute == NavDestinations.LONG_TERM_MEMORY,
                    )
                    // 检索调试只在开发者模式下出现在设置目录。
                    if (state.developerModeEnabled) {
                        UserSettingsNavigationItem(
                            icon = Icons.Rounded.Tune,
                            title = stringResource(Res.string.settings_ia_debug_title),
                            subtitle = stringResource(Res.string.settings_ia_debug_desc),
                            onClick = { actions.onNavigateToSecondary(NavDestinations.RAG_DEBUG) },
                            selected = state.selectedRoute == NavDestinations.RAG_DEBUG,
                        )
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_ia_section_environment),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    if (environmentSectionSlot != null) {
                        environmentSectionSlot()
                    } else {
                        DefaultUserSettingsEnvironmentRows(
                            sshHostCount = state.sshHostCount,
                            onOpen = actions.onNavigateToSecondary,
                            selectedRoute = state.selectedRoute,
                        )
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_ia_section_data),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Key,
                        title = stringResource(Res.string.keychain_title),
                        subtitle = when (val count = state.keychainCount) {
                            null -> stringResource(Res.string.settings_status_loading)
                            0 -> stringResource(Res.string.keychain_settings_entry_count_zero)
                            else -> pluralStringResource(Res.plurals.keychain_settings_entry_count, count, count)
                        },
                        onClick = { actions.onNavigateToSecondary(NavDestinations.KEYCHAIN) },
                        selected = state.selectedRoute == NavDestinations.KEYCHAIN,
                        modifier = Modifier.testTag("settings_keychain"),
                        compactTrailing = state.keychainCount?.takeIf { it > 0 }?.toString(),
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Toll,
                        title = stringResource(Res.string.settings_token_usage),
                        subtitle = stringResource(Res.string.settings_batch1_home_token_summary),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.TOKEN_USAGE) },
                        selected = state.selectedRoute == NavDestinations.TOKEN_USAGE,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.QrCode2,
                        title = stringResource(Res.string.settings_cross_device_sync),
                        subtitle = stringResource(Res.string.settings_cross_device_sync_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.CROSS_DEVICE_SYNC) },
                        selected = state.selectedRoute == NavDestinations.CROSS_DEVICE_SYNC,
                        modifier = Modifier.testTag("settings_cross_device_sync"),
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Backup,
                        title = stringResource(Res.string.settings_backup),
                        subtitle = stringResource(Res.string.settings_backup_desc),
                        onClick = { actions.onNavigateToSecondary(NavDestinations.BACKUP_SETTINGS) },
                        selected = state.selectedRoute == NavDestinations.BACKUP_SETTINGS,
                    )
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(Res.string.settings_diagnostics_export),
                        onClick = actions.onExportDiagnostics,
                    )
                }
            }

            if (state.developerModeEnabled) {
                item {
                    InfinitySettingsSection(
                        title = stringResource(Res.string.devmode_section),
                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                    ) {
                        UserSettingsNavigationItem(
                            icon = Icons.Rounded.DeveloperMode,
                            title = stringResource(Res.string.devmode_entry_title),
                            subtitle = stringResource(Res.string.devmode_entry_desc),
                            onClick = { actions.onNavigateToSecondary(NavDestinations.DEVELOPER) },
                            selected = state.selectedRoute == NavDestinations.DEVELOPER,
                            modifier = Modifier.testTag("settings_developer"),
                        )
                    }
                }
            }

            item {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_section_about),
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                ) {
                    UserSettingsNavigationItem(
                        icon = Icons.Rounded.Info,
                        title = stringResource(Res.string.settings_about_infinity),
                        subtitle = appVersionLine(AppVersionInfo.current()),
                        onClick = actions.onAboutClick,
                        modifier = if (aboutAnchor != null) Modifier.infinityPopoverAnchor(aboutAnchor) else Modifier,
                        compactTrailing = AppVersionInfo.current().versionName,
                    )
                }
            }

            item {
                GitHubProjectFooter(onOpen = actions.onOpenGithub)
                Spacer(modifier = Modifier.size(InfinitySpacing.Small))
            }
        }
    }
}

@Composable
internal fun UserSettingsNavigationItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    compactTrailing: String? = null,
) {
    if (LocalSettingsMasterSidebarCompact.current) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (selected) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                .semantics { if (selected) this.selected = true }
                .infinityPointerHand(true)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!compactTrailing.isNullOrBlank()) {
                Text(
                    text = compactTrailing,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 88.dp),
                )
            }
        }
        return
    }
    InfinitySettingsItem(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = if (selected) modifier.background(MaterialTheme.colorScheme.secondaryContainer) else modifier,
        showChevron = true,
        selected = selected.takeIf { it },
    )
}

/**
 * 设置页顶部的个人区：没有头像或用户选择品牌时显示灯珠变形字标，否则显示头像与名字。
 * 两种形态都只有一个点按目标，点它弹出个人资料面板，在面板里切换显示、换头像或改名。
 * 两种形态同占 [ProfileHeaderHeight]，切换时下面的列表不跳；名字两行或大字号让名片更高时，高度变化走动画。
 */
@Composable
private fun UserProfileHeader(
    userName: String,
    avatarUri: String?,
    showsBrand: Boolean,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ProfileHeaderHeight)
            .animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)),
        contentAlignment = Alignment.Center,
    ) {
        if (showsBrand) {
            ProfileBrandMark(onClick = onOpenMenu)
        } else {
            UserProfileCard(userName, avatarUri, onClick = onOpenMenu)
        }
    }
}

/** 个人区高度：与首次引导的灯珠字标同高，头像名片在其中垂直居中。 */
private val ProfileHeaderHeight = 170.dp

/** 与首次引导同一个灯珠变形字标，灯珠数不缩减；点按打开个人资料面板。字标没有容器，按下时整体变暗。 */
@Composable
private fun ProfileBrandMark(onClick: () -> Unit) {
    val menuLabel = stringResource(Res.string.settings_profile_menu)
    val press = remember { MutableInteractionSource() }
    LedMorphWordmark(
        modifier = Modifier
            .fillMaxWidth()
            .height(ProfileHeaderHeight)
            .testTag(UiTags.SETTINGS_PROFILE_BRAND)
            .semantics { contentDescription = menuLabel }
            .dimOnPress(press)
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClickLabel = menuLabel, onClick = onClick),
        centerFraction = 0.5f,
    )
}

/** 头像与名字居中，整体是一个点按目标，点按打开个人资料面板；与品牌字标一样按下整体变暗。 */
@Composable
private fun UserProfileCard(
    userName: String,
    avatarUri: String?,
    onClick: () -> Unit,
) {
    val menuLabel = stringResource(Res.string.settings_profile_menu)
    val press = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .testTag(UiTags.SETTINGS_PROFILE_CARD)
            .dimOnPress(press)
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClickLabel = menuLabel, onClick = onClick)
            .padding(InfinitySpacing.Small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .testTag(UiTags.SETTINGS_USER_AVATAR),
            contentAlignment = Alignment.Center,
        ) {
            if (avatarUri != null) {
                AsyncImage(
                    model = avatarUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    text = userName.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Spacer(modifier = Modifier.height(InfinitySpacing.Small))
        Text(
            text = userName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(UiTags.SETTINGS_USER_NAME),
        )
    }
}

private fun desktopChannelLabel(): String {
    val osName = System.getProperty("os.name").orEmpty()
    return if (osName.contains("mac", ignoreCase = true)) "macOS" else "Desktop"
}

/** 渠道显示名：按真实构建渠道输出侧载版、Play 版、macOS / Desktop 或原始渠道标识。 */
@Composable
private fun channelLabel(info: AppVersionInfo): String = when (info.channel) {
    AppVersionInfo.CHANNEL_SIDELOAD -> stringResource(Res.string.ux2_settings_channel_sideload)
    AppVersionInfo.CHANNEL_PLAY -> stringResource(Res.string.ux2_settings_channel_play)
    AppVersionInfo.CHANNEL_DESKTOP -> desktopChannelLabel()
    else -> info.channel.takeIf { it.isNotBlank() }
        ?: if (AppBuildInfo.isDesktop) desktopChannelLabel() else stringResource(Res.string.ux2_settings_channel_play)
}

/** “关于”行副标题与关于面板里的版本一行：“版本名（versionCode）· 渠道”。 */
@Composable
internal fun appVersionLine(info: AppVersionInfo): String =
    appVersionLine(info, stringResource(Res.string.settings_about_version), channelLabel(info))

/**
 * 设置首页底部：居中一个 GitHub 标志按钮打开项目主页。标志 20dp、次要文字色，触控区 48dp，带内容描述。
 * 版本号在“关于”行副标题里，复制版本信息在关于面板里。
 */
@Composable
internal fun GitHubProjectFooter(onOpen: () -> Unit) {
    val githubLabel = stringResource(Res.string.ux2_settings_github_open)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(InfinitySpacing.MinimumTouchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = githubLabel, onClick = onOpen)
                .semantics { contentDescription = githubLabel }
                .testTag("settings_github_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_github_mark),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 关于面板：版本一行（版本名、versionCode、渠道）与提交短 SHA，下面依次是“复制版本信息”、“检查更新”（仅侧载渠道）、
 * “官网”和“在 GitHub 上查看”。检查更新只查询 GitHub 上标为 Latest 的发行版，有新版时点按打开发行页，不下载安装包。
 */
@Composable
internal fun AboutInfinitySheet(
    onOpenGithub: () -> Unit,
    onOpenWebsite: () -> Unit = {},
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    onUpdateClick: () -> Unit = {},
    onDismiss: () -> Unit,
    popover: InfinityPopoverSpec? = null,
    versionInfo: AppVersionInfo = AppVersionInfo.current(),
    /** 点版本号一行：连点开启开发者模式。 */
    onVersionTap: () -> Unit = {},
    showUpdateCheck: Boolean = versionInfo.isSideload,
    onCopyVersion: ((label: String, text: String) -> Unit)? = null,
) {
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    val channel = channelLabel(versionInfo)
    val copyText = appVersionCopyText(versionInfo, stringResource(Res.string.ux2_settings_version_copy_text), channel)
    val copyLabel = stringResource(Res.string.ux2_settings_version_copy_action)
    val copiedMessage = stringResource(Res.string.ux2_settings_version_copied)
    InfinityBottomSheet(
        show = true,
        scrollContent = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.settings_about_infinity),
        popover = popover,
    ) {
        InfinityScrollingLine(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(interactionSource = null, indication = null, onClick = onVersionTap)
                .testTag("settings_about_version"),
        ) {
            Text(
                text = appVersionLine(versionInfo),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinityScrollingLine(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = InfinitySpacing.XSmall, bottom = InfinitySpacing.Small),
        ) {
            Text(
                text = stringResource(Res.string.settings_about_commit, versionInfo.commitOrUnknown),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            icon = Icons.Rounded.ContentCopy,
            title = copyLabel,
            onClick = {
                if (onCopyVersion != null) {
                    onCopyVersion(copyLabel, copyText)
                } else {
                    uiActions.copyToClipboard(copyText)
                    noticeController?.show(InfinityNoticeSeverity.INFO, copiedMessage)
                }
            },
            modifier = Modifier.testTag("settings_about_copy_version"),
        )
        if (showUpdateCheck) {
            InfinitySettingsItem(
                horizontalPadding = 0.dp,
                icon = Icons.Rounded.SystemUpdate,
                title = when (updateState) {
                    AppUpdateUiState.Idle -> stringResource(Res.string.settings_update_check)
                    AppUpdateUiState.Checking -> stringResource(Res.string.settings_update_checking)
                    AppUpdateUiState.UpToDate -> stringResource(Res.string.settings_update_latest)
                    is AppUpdateUiState.Available -> stringResource(Res.string.settings_update_available, updateState.version)
                    AppUpdateUiState.Failed -> stringResource(Res.string.settings_update_failed)
                },
                titleColor = if (updateState is AppUpdateUiState.Available) MaterialTheme.colorScheme.primary else null,
                enabled = updateState != AppUpdateUiState.Checking,
                onClick = onUpdateClick,
                modifier = Modifier.testTag("settings_about_update"),
            )
        }
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            icon = Icons.Rounded.Language,
            title = stringResource(Res.string.settings_website_open),
            onClick = {
                onDismiss()
                onOpenWebsite()
            },
            modifier = Modifier.testTag("settings_about_website"),
        )
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            title = stringResource(Res.string.ux2_settings_github_open),
            onClick = {
                onDismiss()
                onOpenGithub()
            },
            modifier = Modifier.testTag("settings_about_github"),
        )
    }
}

/** 关于面板“检查更新”一行的状态。 */
sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data object UpToDate : AppUpdateUiState
    data class Available(val version: String, val pageUrl: String) : AppUpdateUiState
    data object Failed : AppUpdateUiState
}

/** 版本号连点：按 [DeveloperUnlockCounter] 的结果通过 [onNotify] 提示，满次数时打开开发者模式。 */
@Composable
private fun rememberDeveloperUnlockTap(
    store: DeveloperModeStore,
    onNotify: (String) -> Unit,
): () -> Unit {
    val counter = remember { DeveloperUnlockCounter() }
    val currentOnNotify by rememberUpdatedState(onNotify)
    val unlockedMessage = stringResource(Res.string.devmode_unlocked)
    val alreadyEnabledMessage = stringResource(Res.string.devmode_already_enabled)
    val remainingOne = pluralStringResource(Res.plurals.devmode_taps_remaining, 1, 1)
    val remainingTwo = pluralStringResource(Res.plurals.devmode_taps_remaining, 2, 2)
    return remember(store, unlockedMessage, alreadyEnabledMessage, remainingOne, remainingTwo) {
        {
            val message = when (val result = counter.tap(PlatformMonotonicClock.elapsedRealtimeMs(), store.enabled.value)) {
                DeveloperUnlockResult.Silent -> null
                is DeveloperUnlockResult.Remaining -> when (result.taps) {
                    1 -> remainingOne
                    else -> remainingTwo
                }
                DeveloperUnlockResult.Unlocked -> {
                    store.setEnabled(true)
                    unlockedMessage
                }
                DeveloperUnlockResult.AlreadyEnabled -> alreadyEnabledMessage
            }
            if (message != null) {
                currentOnNotify(message)
            }
        }
    }
}

@Composable
private fun NameEditDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }

    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_edit_name),
        message = "",
        confirmText = stringResource(Res.string.settings_btn_save),
        cancelText = stringResource(Res.string.settings_btn_cancel),
        onConfirm = { onSave(name) },
        onCancel = onDismiss,
        content = {
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                singleLine = true,
            )
        },
    )
}

/** 界面语言触发行：行尾紧贴展开 [LanguageDropdownMenu]，桌面紧凑侧栏保持 36dp 行高。 */
@Composable
private fun LanguageSettingDropdownRow(
    currentLanguage: String,
    valueLabel: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(Res.string.settings_language)
    if (LocalSettingsMasterSidebarCompact.current) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .infinityMenuHost(active = expanded)
                .semantics { stateDescription = valueLabel }
                .infinityPointerHand(true)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 88.dp)) {
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                LanguageDropdownMenu(
                    expanded = expanded,
                    currentLanguage = currentLanguage,
                    onSelect = onSelect,
                    onDismissRequest = onDismiss,
                )
            }
        }
        return
    }
    InfinitySettingsItem(
        icon = Icons.Rounded.Language,
        title = title,
        onClick = onOpen,
        modifier = Modifier
            .semantics { stateDescription = valueLabel }
            .infinityMenuHost(active = expanded),
        trailingContent = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                LanguageDropdownMenu(
                    expanded = expanded,
                    currentLanguage = currentLanguage,
                    onSelect = onSelect,
                    onDismissRequest = onDismiss,
                )
            }
        },
    )
}

/** 界面语言轻量下拉选单（中文 / English），紧贴语言设置行尾展开。 */
@Composable
internal fun LanguageDropdownMenu(
    expanded: Boolean,
    currentLanguage: String,
    onSelect: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        alignToAnchorEnd = true,
    ) {
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.settings_language_zh),
                    maxLines = 1,
                    softWrap = false,
                )
            },
            selected = currentLanguage == "zh",
            onClick = { onSelect("zh") },
            modifier = Modifier.testTag("settings_language_zh"),
        )
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.settings_language_en),
                    maxLines = 1,
                    softWrap = false,
                )
            },
            selected = currentLanguage == "en",
            onClick = { onSelect("en") },
            modifier = Modifier.testTag("settings_language_en"),
        )
    }
}

/** 点个人区展开的轻量快捷菜单：有头像时可在头像与品牌标识间切换，另可换头像、改名字。 */
@Composable
private fun ProfileActionsDropdownMenu(
    expanded: Boolean,
    hasAvatar: Boolean,
    showsBrand: Boolean,
    onToggleDisplay: () -> Unit,
    onSetAvatar: () -> Unit,
    onEditName: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        alignToAnchorEnd = true,
    ) {
        if (hasAvatar) {
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = if (showsBrand) Icons.Rounded.Person else Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            if (showsBrand) Res.string.settings_profile_show_avatar
                            else Res.string.settings_profile_show_brand,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                onClick = onToggleDisplay,
                modifier = Modifier.testTag(UiTags.SETTINGS_PROFILE_DISPLAY_TOGGLE),
            )
        }
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (hasAvatar) Res.string.settings_profile_change_avatar
                        else Res.string.settings_profile_set_avatar,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            },
            onClick = onSetAvatar,
        )
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.settings_edit_name),
                    maxLines = 1,
                    softWrap = false,
                )
            },
            onClick = onEditName,
        )
    }
}
