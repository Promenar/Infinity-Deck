@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isKnowledgeBaseSource
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.IExternalFolderManager
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_storage_browse_local
import com.promenar.infinity.resources.desktop_storage_local_disk
import com.promenar.infinity.resources.agent_panels_mount_add
import com.promenar.infinity.resources.agent_reach_mount_command_visible
import com.promenar.infinity.resources.agent_reach_mount_files_only
import com.promenar.infinity.resources.knowledge_mount_add
import com.promenar.infinity.resources.knowledge_mount_add_desc
import com.promenar.infinity.resources.knowledge_mount_add_mounted
import com.promenar.infinity.resources.knowledge_mount_add_unavailable
import com.promenar.infinity.resources.library_mounts_attach_desc
import com.promenar.infinity.resources.library_mounts_attach_hint
import com.promenar.infinity.resources.library_mounts_attach_section
import com.promenar.infinity.resources.library_mounts_attach_sftp_desc
import com.promenar.infinity.resources.library_mounts_empty_hint
import com.promenar.infinity.resources.library_mounts_remove_references
import com.promenar.infinity.resources.library_mounts_title
import com.promenar.infinity.resources.library_remote_archivable
import com.promenar.infinity.resources.library_remote_readonly
import com.promenar.infinity.resources.mount_add_real_path
import com.promenar.infinity.resources.mount_add_real_path_desc
import com.promenar.infinity.resources.mount_add_saf
import com.promenar.infinity.resources.mount_add_saf_desc
import com.promenar.infinity.resources.mount_alias
import com.promenar.infinity.resources.mount_alias_hint
import com.promenar.infinity.resources.mount_browse
import com.promenar.infinity.resources.mount_confirm
import com.promenar.infinity.resources.mount_count
import com.promenar.infinity.resources.mount_directory_empty
import com.promenar.infinity.resources.mount_empty
import com.promenar.infinity.resources.mount_form_section_target
import com.promenar.infinity.resources.mount_form_title
import com.promenar.infinity.resources.mount_grant_access
import com.promenar.infinity.resources.mount_import_to_kb
import com.promenar.infinity.resources.mount_imported
import com.promenar.infinity.resources.mount_load_error
import com.promenar.infinity.resources.mount_manual_path
import com.promenar.infinity.resources.mount_more_actions
import com.promenar.infinity.resources.mount_open_external
import com.promenar.infinity.resources.mount_open_failed
import com.promenar.infinity.resources.mount_open_limit
import com.promenar.infinity.resources.mount_operation_error
import com.promenar.infinity.resources.mount_path
import com.promenar.infinity.resources.mount_path_hint
import com.promenar.infinity.resources.mount_permission_missing
import com.promenar.infinity.resources.mount_pick_real_path_desc
import com.promenar.infinity.resources.mount_pick_saf_desc
import com.promenar.infinity.resources.mount_preview_binary
import com.promenar.infinity.resources.mount_preview_failed
import com.promenar.infinity.resources.mount_preview_too_large
import com.promenar.infinity.resources.mount_real_path_command_note
import com.promenar.infinity.resources.mount_real_path_help
import com.promenar.infinity.resources.mount_reauthorize
import com.promenar.infinity.resources.mount_refresh
import com.promenar.infinity.resources.mount_reimport_to_kb
import com.promenar.infinity.resources.mount_remove
import com.promenar.infinity.resources.mount_remove_message
import com.promenar.infinity.resources.mount_remove_title
import com.promenar.infinity.resources.mount_saf_command_note
import com.promenar.infinity.resources.mount_section_mounted
import com.promenar.infinity.resources.mount_select_folder
import com.promenar.infinity.resources.mount_sftp_chip_ro
import com.promenar.infinity.resources.mount_sftp_chip_rw
import com.promenar.infinity.resources.mount_sftp_files_and_archive_only
import com.promenar.infinity.resources.mount_snapshot_info
import com.promenar.infinity.resources.mount_source_changed
import com.promenar.infinity.resources.mount_source_real_path
import com.promenar.infinity.resources.mount_source_saf
import com.promenar.infinity.resources.mount_source_sftp
import com.promenar.infinity.resources.mount_system_limits
import com.promenar.infinity.resources.mount_title
import com.promenar.infinity.resources.mount_unavailable
import com.promenar.infinity.resources.run_mode_folder_real_path_only
import com.promenar.infinity.resources.run_mode_folder_saf_hidden
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.resources.workspace_picker_shared_volume
import com.promenar.infinity.ui.common.FolderBreadcrumbsBar
import com.promenar.infinity.ui.common.FolderCrumb
import com.promenar.infinity.ui.common.FolderEntriesList
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityIdentifierText
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNavigationHeader
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ReportInfinityNoticeTopOffset
import com.promenar.infinity.ui.common.bettboxListGroup
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.workspace.KnowledgeReadOnlyTag
import com.promenar.infinity.ui.workspace.KnowledgeReadWriteTag
import com.promenar.infinity.ui.workspace.SharedFolderPicker
import java.net.URLDecoder
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 外部文件夹面板的平台能力桥接：Android 承接 SAF / 全部文件权限 / FileProvider，桌面端承接原生目录选择与系统打开。 */
internal interface ExternalFoldersPlatformHost {
    val linuxSession: Boolean
    val knowledgeMount: KnowledgeMountOption?
    val openAccessSettings: (() -> Unit)?
    val supportsNativeDirectoryPicker: Boolean
    fun hasRealPathPermission(): Boolean
    fun launchSafTreePicker(formPick: Boolean, requestedMountId: String?)
    fun pickNativeDirectory(initialPath: String?): String?
    suspend fun mountKnowledge()
    suspend fun openExternalFile(
        name: String,
        externalOpenTitle: String,
        read: suspend (maxBytes: Long) -> ByteArray,
    )

    @Composable
    fun ObserveResume(onResume: () -> Unit)
}

@Composable
internal expect fun rememberExternalFoldersPlatformHost(
    sessionId: String?,
    mounts: List<ExternalMount>,
    primaryVolumeLabel: String,
    onSafReauthorize: (mountId: String, treeUri: String, flags: Int) -> Unit,
    onSafFormPicked: (treeUri: String, flags: Int, picked: PickedMountFolder) -> Unit,
    onSafPickFailed: () -> Unit,
    onSafPickerActiveChanged: (Boolean) -> Unit,
): ExternalFoldersPlatformHost

/** 挂载状态按当前会话隔离；管理、添加与浏览在同一个全高面板内逐页切换。 */
@Composable
internal fun ExternalFoldersPanel(
    sessionId: String?,
    workspaceRootUuid: String?,
    manager: IExternalFolderManager,
    onReindex: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    // true 时入口行不自带分组面，由调用方放进共享分组。
    grouped: Boolean = false,
    managerOnly: Boolean = false,
    onManagerDismiss: () -> Unit = {},
) {
    key(sessionId) {
        ExternalFoldersPanelContent(sessionId, workspaceRootUuid, manager, onReindex, modifier, grouped, managerOnly, onManagerDismiss)
    }
}

@Composable
private fun ExternalFoldersPanelContent(
    sessionId: String?,
    workspaceRootUuid: String?,
    manager: IExternalFolderManager,
    onReindex: ((String) -> Unit)?,
    modifier: Modifier,
    grouped: Boolean,
    managerOnly: Boolean,
    onManagerDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val capabilities = LocalPlatformCapabilities.current
    val sessionKey = sessionId.orEmpty()
    var mounts by remember { mutableStateOf<List<ExternalMount>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<StringResource?>(null) }
    val localNotice = LocalInfinityNoticeController.current
    LaunchedEffect(notice, localNotice) {
        val active = notice ?: return@LaunchedEffect
        val host = localNotice ?: return@LaunchedEffect
        host.show(
            severity = if (active == Res.string.mount_imported) InfinityNoticeSeverity.SUCCESS else InfinityNoticeSeverity.ERROR,
            message = getString(active),
        )
        notice = null
    }
    var managerOpen by rememberSaveable { mutableStateOf(managerOnly) }
    var formSource by rememberSaveable { mutableStateOf<ExternalMountSource?>(null) }
    var alias by rememberSaveable { mutableStateOf("") }
    var sourcePath by rememberSaveable { mutableStateOf("") }
    var manualPath by rememberSaveable { mutableStateOf(false) }
    var pickingFolder by rememberSaveable { mutableStateOf(false) }
    // 表单里选定的系统授权文件夹：授权在点“挂载文件夹”时才持久保存，中途离开不留下授权。
    var pickedTreeUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedTreeFlags by rememberSaveable { mutableStateOf(0) }
    var pickedTreeName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedTreeLocation by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerActive by rememberSaveable { mutableStateOf(false) }
    var browseMountId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeMountId by rememberSaveable { mutableStateOf<String?>(null) }
    var realPathPermission by remember { mutableStateOf(capabilities.isDesktop) }

    val perform: (suspend () -> Unit) -> Unit = { action ->
        if (!busy) {
            busy = true
            notice = null
            scope.launch {
                try {
                    action()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    notice = Res.string.mount_operation_error
                } finally {
                    busy = false
                }
            }
        }
    }

    val primaryVolumeLabel = stringResource(
        if (LocalPlatformCapabilities.current.isDesktop) Res.string.desktop_storage_local_disk
        else Res.string.workspace_picker_shared_volume,
    )
    // 别名仍是自动生成的默认值时改用选定目录名。
    val adoptFolderAlias: (String?) -> Unit = { folderName ->
        if (folderName != null && isGeneratedMountAlias(alias)) {
            mountAliasFromFolderName(folderName, mounts.map { it.alias })?.let { alias = it }
        }
    }

    val platformHost = rememberExternalFoldersPlatformHost(
        sessionId = sessionId,
        mounts = mounts,
        primaryVolumeLabel = primaryVolumeLabel,
        onSafReauthorize = { requestedMountId, treeUri, flags ->
            perform {
                manager.reauthorize(requestedMountId, treeUri, flags)
                formSource = null
                managerOpen = true
            }
        },
        onSafFormPicked = { treeUri, flags, picked ->
            if (formSource == ExternalMountSource.Saf) {
                pickedTreeUri = treeUri
                pickedTreeFlags = flags
                pickedTreeName = picked.name
                pickedTreeLocation = picked.location
                adoptFolderAlias(picked.name)
            }
        },
        onSafPickFailed = {
            notice = Res.string.mount_operation_error
        },
        onSafPickerActiveChanged = { active ->
            pickerActive = active
        },
    )

    val linuxSession = platformHost.linuxSession
    val sources = availableExternalMountSources(
        AppBuildInfo.allFilesAccessAvailable,
        DistributionCapabilities.allFilesAccessAvailable,
        linuxSession = linuxSession,
    ).let { raw ->
        if (capabilities.isDesktop) raw.filter { it == ExternalMountSource.RealPath } else raw
    }

    val refresh: () -> Unit = {
        scope.launch {
            if (AppBuildInfo.allFilesAccessAvailable && DistributionCapabilities.allFilesAccessAvailable) {
                realPathPermission = platformHost.hasRealPathPermission()
            }
            try {
                manager.refresh(sessionKey)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice = Res.string.mount_load_error
            }
        }
    }
    val currentRefresh by rememberUpdatedState(refresh)
    platformHost.ObserveResume { currentRefresh() }

    // 会话面板额外列出资料页的外部文件夹，供本会话引用同一授权；资料页挂载面板自身不列。
    val libraryScope = ExternalMountPaths.isLibraryScope(sessionKey)
    var libraryMounts by remember { mutableStateOf<List<ExternalMount>>(emptyList()) }
    LaunchedEffect(manager, sessionKey) {
        if (libraryScope || sessionKey.isBlank()) return@LaunchedEffect
        try {
            manager.observeMounts(ExternalMountPaths.LIBRARY_SCOPE).collect { libraryMounts = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            libraryMounts = emptyList()
        }
    }
    LaunchedEffect(manager, sessionKey) {
        currentRefresh()
        try {
            manager.observeMounts(sessionKey).collect {
                mounts = visibleExternalMounts(it, sessionId)
                loading = false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loading = false
            notice = Res.string.mount_load_error
        }
    }

    val openAccessSettings = platformHost.openAccessSettings

    if (!managerOnly) ListItem(
        modifier = modifier
            .fillMaxWidth()
            .let { if (grouped) it else it.bettboxListGroup() }
            .testTag("external_folders_entry")
            .clickable(role = Role.Button) { managerOpen = true },
        headlineContent = { Text(stringResource(Res.string.mount_title)) },
        supportingContent = {
            val activeNotice = notice
            val label = activeNotice ?: if (mounts.isEmpty()) Res.string.mount_empty else Res.string.mount_count
            Text(
                text = if (label == Res.string.mount_count) stringResource(label, mounts.size) else stringResource(label),
                color = if (activeNotice != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        trailingContent = {
            if (loading) InfinityCircularProgressIndicator(modifier = Modifier.size(24.dp))
            else Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        },
    )

    if (managerOpen) {
        val browseMount = mounts.firstOrNull { it.id == browseMountId }
        val page = when {
            formSource == ExternalMountSource.RealPath && pickingFolder && ExternalMountSource.RealPath in sources ->
                ExternalMountPage.PickFolder
            formSource != null && formSource in sources -> ExternalMountPage.Form(formSource!!)
            browseMount != null -> ExternalMountPage.Browse(browseMount.id)
            else -> ExternalMountPage.Manager
        }
        val backToManager: () -> Unit = {
            formSource = null
            pickingFolder = false
            browseMountId = null
            notice = null
        }
        InfinityBottomSheet(
            show = true,
            onDismiss = {
                managerOpen = false
                backToManager()
                onManagerDismiss()
            },
            height = InfinitySheetHeight.Large,
            dismissEnabled = !(busy || pickerActive),
            // 面板内有可滚动列表与输入框，关闭拖动避免与内容滚动争抢。
            dragGesturesEnabled = false,
        ) {
            val sheetNotice = remember { InfinityNoticeController() }
            LaunchedEffect(notice, sheetNotice) {
                val active = notice ?: return@LaunchedEffect
                sheetNotice.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = getString(active),
                )
                notice = null
            }
            BackHandler(enabled = page is ExternalMountPage.Form) {
                if (!busy && !pickerActive) backToManager()
            }
            CompositionLocalProvider(LocalInfinityNoticeController provides sheetNotice) {
                ReportInfinityNoticeTopOffset(8.dp)
                Box(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = page,
                        transitionSpec = { hierarchicalTransition { it.depth } },
                        label = "external_mount_page",
                    ) { current ->
                        when (current) {
                            ExternalMountPage.Manager -> ExternalMountManagerContent(
                                mounts = mounts,
                                sources = sources,
                                loading = loading,
                                busy = busy || pickerActive,
                                notice = null,
                                onRefresh = refresh,
                                onAdd = { source ->
                                    alias = nextGeneratedMountAlias(mounts.map { it.alias })
                                    sourcePath = ""
                                    manualPath = false
                                    pickedTreeUri = null
                                    pickedTreeName = null
                                    pickedTreeLocation = null
                                    notice = null
                                    formSource = source
                                },
                                onBrowse = { notice = null; browseMountId = it.id },
                                onReauthorize = {
                                    notice = null
                                    platformHost.launchSafTreePicker(formPick = false, requestedMountId = it.id)
                                },
                                onRemove = { removeMountId = it.id },
                                onGrantRealPath = openAccessSettings,
                                linuxSession = linuxSession,
                                libraryScope = libraryScope,
                                libraryChoices = libraryMountChoices(libraryMounts, mounts, linuxSession),
                                onAttachLibrary = { library -> perform { manager.attachLibraryMount(sessionKey, library.id) } },
                                knowledgeMount = platformHost.knowledgeMount.takeUnless { libraryScope },
                                onMountKnowledge = {
                                    if (sessionKey.isNotBlank()) perform {
                                        platformHost.mountKnowledge()
                                    }
                                },
                            )
                            is ExternalMountPage.Form -> ExternalMountFormContent(
                                source = current.source,
                                alias = alias,
                                sourcePath = sourcePath,
                                pickedFolder = if (current.source == ExternalMountSource.Saf) {
                                    pickedTreeUri?.let { uri ->
                                        val decodedLast = runCatching {
                                            URLDecoder.decode(uri.substringAfterLast('/').replace("+", "%2B"), Charsets.UTF_8.name())
                                        }.getOrNull()
                                        PickedMountFolder(pickedTreeName ?: safTreeFallbackName(decodedLast) ?: uri, pickedTreeLocation)
                                    }
                                } else pickedRealPathFolder(sourcePath),
                                manualPath = manualPath,
                                hasCurrentSession = !sessionId.isNullOrBlank(),
                                realPathPermission = realPathPermission,
                                busy = busy || pickerActive,
                                notice = null,
                                onAliasChanged = { alias = it },
                                onPathChanged = { sourcePath = it },
                                onShowManualPath = { manualPath = true },
                                onPickFolder = {
                                    notice = null
                                    if (current.source == ExternalMountSource.Saf) {
                                        platformHost.launchSafTreePicker(formPick = true, requestedMountId = null)
                                    } else if (platformHost.supportsNativeDirectoryPicker) {
                                        val picked = platformHost.pickNativeDirectory(sourcePath.takeIf(String::isNotBlank))
                                        if (!picked.isNullOrBlank()) {
                                            sourcePath = picked
                                            adoptFolderAlias(pickedRealPathFolder(picked)?.name)
                                        }
                                    } else {
                                        pickingFolder = true
                                    }
                                },
                                onGrantAccess = openAccessSettings,
                                onBack = backToManager,
                                onConfirm = {
                                    val treeUri = pickedTreeUri
                                    if (current.source == ExternalMountSource.Saf) {
                                        if (treeUri != null) perform {
                                            manager.addSaf(
                                                alias = alias.trim(),
                                                sessionId = requireNotNull(sessionId?.takeIf(String::isNotBlank)),
                                                treeUri = treeUri,
                                                grantFlags = pickedTreeFlags,
                                            )
                                            pickedTreeUri = null
                                            formSource = null
                                        }
                                    } else if (AppBuildInfo.allFilesAccessAvailable && DistributionCapabilities.allFilesAccessAvailable) {
                                        perform {
                                            manager.addRealPath(
                                                alias = alias.trim(),
                                                sessionId = requireNotNull(sessionId?.takeIf(String::isNotBlank)),
                                                source = sourcePath.trim(),
                                            )
                                            formSource = null
                                        }
                                    }
                                },
                            )
                            ExternalMountPage.PickFolder -> SharedFolderPicker(
                                initialPath = sourcePath,
                                onPicked = { path ->
                                    sourcePath = path
                                    adoptFolderAlias(pickedRealPathFolder(path)?.name)
                                    pickingFolder = false
                                },
                                onExit = { pickingFolder = false },
                            )
                            is ExternalMountPage.Browse -> {
                                val targetMount = mounts.firstOrNull { it.id == current.mountId }
                                if (targetMount != null) {
                                    ExternalMountBrowserPage(
                                        mount = targetMount,
                                        sessionId = sessionKey,
                                        workspaceRootUuid = workspaceRootUuid,
                                        manager = manager,
                                        platformHost = platformHost,
                                        onReindex = onReindex,
                                        onExit = backToManager,
                                    )
                                }
                            }
                        }
                    }
                    InfinityNoticeHost(
                        controller = sheetNotice,
                        backdrop = null,
                        respectStatusBarInset = false,
                    )
                }
            }
        }
    }

    // 移除资料页外部文件夹前查出引用同一来源的会话数，提示这些引用会保留。
    var removeReferences by remember { mutableStateOf(0) }
    LaunchedEffect(removeMountId, libraryScope) {
        val mountId = removeMountId
        removeReferences = 0
        if (!libraryScope || mountId == null) return@LaunchedEffect
        removeReferences = try {
            manager.libraryMountReferences(mountId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            0
        }
    }
    val pendingRemoveMountId = removeMountId
    if (pendingRemoveMountId != null) {
        val removeMessage = stringResource(Res.string.mount_remove_message)
        val referencesNote = if (removeReferences > 0) {
            pluralStringResource(Res.plurals.library_mounts_remove_references, removeReferences, removeReferences)
        } else null
        val dismissRemove: () -> Unit = { if (!busy) removeMountId = null }
        InfinityConfirmDialog(
            title = stringResource(Res.string.mount_remove_title),
            message = listOfNotNull(removeMessage, referencesNote).joinToString("\n\n"),
            confirmText = stringResource(Res.string.mount_remove),
            onConfirm = {
                perform {
                    manager.remove(pendingRemoveMountId)
                    removeMountId = null
                }
            },
            onCancel = dismissRemove,
            onDismissRequest = dismissRemove,
            isDestructive = true,
        )
    }
}

/** 外部文件夹面板内的页面；挂载管理为根，表单和浏览比它深一层，表单内选目录再深一层。 */
private sealed interface ExternalMountPage {
    data object Manager : ExternalMountPage
    data class Form(val source: ExternalMountSource) : ExternalMountPage
    /** 存储路径表单内浏览存储选目录，比表单再深一层。 */
    data object PickFolder : ExternalMountPage
    data class Browse(val mountId: String) : ExternalMountPage

    val depth: Int get() = when (this) {
        Manager -> 0
        PickFolder -> 2
        else -> 1
    }
}

/** 挂载管理首页：已挂载与添加方式，刷新放在页头。 */
@Composable
internal fun ExternalMountManagerContent(
    mounts: List<ExternalMount>,
    sources: List<ExternalMountSource>,
    loading: Boolean,
    busy: Boolean,
    notice: StringResource?,
    onRefresh: () -> Unit,
    onAdd: (ExternalMountSource) -> Unit,
    onBrowse: (ExternalMount) -> Unit,
    onReauthorize: (ExternalMount) -> Unit,
    onRemove: (ExternalMount) -> Unit,
    onGrantRealPath: (() -> Unit)?,
    modifier: Modifier = Modifier,
    linuxSession: Boolean = false,
    /** 资料页作用域：标题与说明改为资料页的外部文件夹，不随会话删除。 */
    libraryScope: Boolean = false,
    /** 本会话尚未引用的资料页外部文件夹。 */
    libraryChoices: List<ExternalMount> = emptyList(),
    onAttachLibrary: (ExternalMount) -> Unit = {},
    /** 为空时不显示“挂载知识库”入口（无会话或无法取得预览）。 */
    knowledgeMount: KnowledgeMountOption? = null,
    onMountKnowledge: () -> Unit = {},
) = Column(modifier.fillMaxSize()) {
    InfinityNavigationHeader(
        title = stringResource(if (libraryScope) Res.string.library_mounts_title else Res.string.mount_title),
        titleStyle = MaterialTheme.typography.titleLarge,
        actions = {
            MountRefreshAction(refreshing = loading || busy, onRefresh = onRefresh)
        },
    )
    MountNoticeBanner(notice)
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = InfinitySpacing.Small)
            .testTag("external_mounts_list"),
    ) {
        InfinitySettingsSection(
            title = stringResource(Res.string.mount_section_mounted),
            footer = if (libraryScope) stringResource(Res.string.library_mounts_empty_hint) else null,
        ) {
            Column(Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))) {
                if (mounts.isEmpty()) {
                    InfinitySettingsRowLayout(
                        title = stringResource(if (loading) Res.string.shared_loading else Res.string.mount_empty),
                        titleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = Icons.Rounded.FolderOff,
                    )
                } else {
                    for (mount in mounts) {
                        key(mount.id) { ExternalMountRow(mount, busy, onBrowse, onReauthorize, onRemove, onGrantRealPath, linuxSession, libraryScope) }
                    }
                }
            }
        }
        if (libraryChoices.isNotEmpty()) {
            InfinitySettingsSection(
                title = stringResource(Res.string.library_mounts_attach_section),
                footer = stringResource(Res.string.library_mounts_attach_hint),
            ) {
                for (library in libraryChoices) {
                    key(library.id) {
                        val sftpSpec = remember(library.sourceType, library.sourceId) {
                            if (library.isSftpRemoteSource) SftpRemoteMountSpec.decode(library.sourceId) else null
                        }
                        val attachSubtitle = if (sftpSpec != null) {
                            val modeLabel = stringResource(
                                if (library.readOnly) Res.string.library_remote_readonly else Res.string.library_remote_archivable,
                            )
                            stringResource(Res.string.library_mounts_attach_sftp_desc, sftpSpec.hostAlias, modeLabel)
                        } else {
                            stringResource(Res.string.library_mounts_attach_desc)
                        }
                        InfinitySettingsItem(
                            title = library.alias,
                            subtitle = attachSubtitle,
                            onClick = { onAttachLibrary(library) },
                            enabled = !busy && library.unavailableReason == null,
                            leadingContent = {
                                Icon(
                                    if (sftpSpec != null) Icons.Rounded.Cloud else Icons.AutoMirrored.Rounded.LibraryBooks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            modifier = Modifier.testTag("external_mount_attach_library_${library.id}"),
                        )
                    }
                }
            }
        }
        InfinitySettingsSection(
            title = stringResource(Res.string.agent_panels_mount_add),
            footer = if (linuxSession) stringResource(Res.string.run_mode_folder_real_path_only) else null,
        ) {
            for (source in sources) {
                val saf = source == ExternalMountSource.Saf
                InfinitySettingsItem(
                    title = stringResource(if (saf) Res.string.mount_add_saf else Res.string.mount_add_real_path),
                    subtitle = stringResource(if (saf) Res.string.mount_add_saf_desc else Res.string.mount_add_real_path_desc),
                    onClick = { onAdd(source) },
                    enabled = !busy,
                    showChevron = true,
                    leadingContent = {
                        val isDesktop = LocalPlatformCapabilities.current.isDesktop
                        Icon(
                            when {
                                saf -> Icons.Rounded.CreateNewFolder
                                isDesktop -> Icons.Rounded.Storage
                                else -> Icons.Rounded.SdStorage
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    modifier = Modifier.testTag("external_mount_add_" + source.name.lowercase()),
                )
            }
            if (knowledgeMount != null) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.knowledge_mount_add),
                    subtitle = when (knowledgeMount) {
                        is KnowledgeMountOption.Available -> stringResource(Res.string.knowledge_mount_add_desc, knowledgeMount.paths.joinToString("、"))
                        KnowledgeMountOption.Mounted -> stringResource(Res.string.knowledge_mount_add_mounted)
                        KnowledgeMountOption.Unavailable -> stringResource(Res.string.knowledge_mount_add_unavailable)
                    },
                    onClick = onMountKnowledge,
                    enabled = !busy && knowledgeMount is KnowledgeMountOption.Available,
                    leadingContent = {
                        Icon(Icons.AutoMirrored.Rounded.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.testTag(KNOWLEDGE_MOUNT_ADD_TAG),
                )
            }
        }
    }
}

@Composable
private fun MountRefreshAction(refreshing: Boolean, onRefresh: () -> Unit) {
    Box(Modifier.size(InfinitySpacing.MinimumTouchTarget), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = refreshing,
            transitionSpec = { InfinityMotion.fadeThrough() },
            label = "mount_refresh_action",
        ) { active ->
            if (active) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                InfinityIconButton(
                    onClick = onRefresh,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.mount_refresh),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ExternalMountRow(
    mount: ExternalMount,
    busy: Boolean,
    onBrowse: (ExternalMount) -> Unit,
    onReauthorize: (ExternalMount) -> Unit,
    onRemove: (ExternalMount) -> Unit,
    onGrantRealPath: (() -> Unit)?,
    linuxSession: Boolean = false,
    /** 资料页挂载不属于任何会话：显示来源位置，不显示 /mnt 别名与命令可见性。 */
    libraryScope: Boolean = false,
) {
    var menuOpen by remember(mount.id) { mutableStateOf(false) }
    val unavailable = mount.unavailableReason != null
    val unavailableLabel = stringResource(Res.string.mount_unavailable)
    val knowledgeBase = mount.isKnowledgeBaseSource
    val sftpRemote = mount.isSftpRemoteSource
    val sftpSpec = remember(mount.sourceType, mount.sourceId) {
        if (sftpRemote) SftpRemoteMountSpec.decode(mount.sourceId) else null
    }
    val readOnlyKnowledge = knowledgeBase && (mount.readOnly || mount.sourceType == ExternalMountPaths.KNOWLEDGE_BASE_SOURCE)
    val sourceLabel = stringResource(
        when {
            sftpRemote -> Res.string.mount_source_sftp
            mount.sourceType == "real_path" -> Res.string.mount_source_real_path
            else -> Res.string.mount_source_saf
        },
    )
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val primaryVolumeLabel = stringResource(
        if (isDesktop) Res.string.desktop_storage_local_disk
        else Res.string.workspace_picker_shared_volume,
    )
    val meta = if (libraryScope) listOfNotNull(
        mountSourceLocationLabel(mount.sourceType, mount.sourceId, primaryVolumeLabel),
        sourceLabel,
    ) else if (sftpRemote) listOfNotNull(
        if (isDesktop) sftpSpec?.rootPath else "/mnt/" + mount.alias + "/",
        sftpSpec?.hostAlias,
        stringResource(Res.string.mount_sftp_files_and_archive_only),
    ) else listOfNotNull(
        if (isDesktop && mount.sourceType == "real_path") mount.sourceId else "/mnt/" + mount.alias,
        sourceLabel.takeUnless { knowledgeBase },
        stringResource(
            when {
                linuxSession && mount.sourceType == "saf_tree" -> Res.string.run_mode_folder_saf_hidden
                mount.commandAccessible -> Res.string.agent_reach_mount_command_visible
                else -> Res.string.agent_reach_mount_files_only
            },
        ),
    )
    val sftpChipText = if (sftpRemote) {
        stringResource(if (mount.readOnly) Res.string.mount_sftp_chip_ro else Res.string.mount_sftp_chip_rw)
    } else null
    val typography = MaterialTheme.typography
    // 同组所有挂载行（普通/知识库/SFTP/不可用）统一为单行副标与一致行高，消除芯片竖向堆叠导致的参差。
    val mountRowMinHeight = with(LocalDensity.current) {
        val subtitleLineHeight = maxOf(
            typography.bodySmall.lineHeight.toDp(),
            typography.labelSmall.lineHeight.toDp() + 4.dp,
        )
        maxOf(
            InfinitySpacing.RowTwoLineHeight,
            InfinitySpacing.RowTwoLineVertical * 2 +
                typography.bodyLarge.lineHeight.toDp() +
                InfinitySpacing.RowTwoLineGap +
                subtitleLineHeight,
        )
    }
    InfinitySettingsItem(
        title = mount.alias,
        subtitle = unavailableLabel.takeIf { unavailable },
        subtitleSegments = meta.takeUnless { unavailable || knowledgeBase || sftpRemote },
        subtitleContent = when {
            !unavailable && knowledgeBase -> ({
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    if (readOnlyKnowledge) KnowledgeReadOnlyTag() else KnowledgeReadWriteTag()
                    Spacer(Modifier.width(6.dp))
                    InfinityMetaLine(
                        segments = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            })
            !unavailable && sftpRemote && sftpChipText != null -> ({
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    ProductionStatusChip(
                        text = sftpChipText,
                        tone = if (mount.readOnly) ProductionTone.NEUTRAL else ProductionTone.INFO,
                    )
                    Spacer(Modifier.width(6.dp))
                    InfinityMetaLine(
                        segments = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            })
            else -> null
        },
        // 不可用的挂载点按后直接给出重新授权或移除等操作。
        onClick = { if (unavailable) menuOpen = true else onBrowse(mount) },
        enabled = !busy,
        modifier = Modifier
            .heightIn(min = mountRowMinHeight)
            .semantics { if (unavailable) stateDescription = unavailableLabel },
        leadingContent = {
            Icon(
                when {
                    unavailable -> Icons.Rounded.ErrorOutline
                    sftpRemote -> Icons.Rounded.Cloud
                    else -> Icons.Rounded.Folder
                },
                contentDescription = null,
                tint = if (unavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unavailable && knowledgeBase) {
                    if (readOnlyKnowledge) KnowledgeReadOnlyTag() else KnowledgeReadWriteTag()
                }
                Box {
                    InfinityIconButton(
                        onClick = { menuOpen = true },
                        enabled = !busy,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        contentDescription = stringResource(Res.string.mount_more_actions, mount.alias),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null)
                    }
                    InfinityDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.mount_browse)) },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                            enabled = !unavailable,
                            onClick = { menuOpen = false; onBrowse(mount) },
                        )
                        if (mount.sourceType == "saf_tree") InfinityMenuItem(
                            text = { Text(stringResource(Res.string.mount_reauthorize)) },
                            leadingIcon = { Icon(Icons.Rounded.Key, null) },
                            onClick = { menuOpen = false; onReauthorize(mount) },
                        )
                        if (mount.sourceType == "real_path" && onGrantRealPath != null) InfinityMenuItem(
                            text = { Text(stringResource(Res.string.mount_grant_access)) },
                            leadingIcon = { Icon(Icons.Rounded.Key, null) },
                            onClick = { menuOpen = false; onGrantRealPath() },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.mount_remove), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.LinkOff, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onRemove(mount) },
                        )
                    }
                }
            }
        },
    )
}

/** “挂载知识库”入口的三种状态：可挂载（列出挂载路径）、已全部挂载、当前会话不允许。 */
internal sealed interface KnowledgeMountOption {
    data class Available(val paths: List<String>) : KnowledgeMountOption
    data object Mounted : KnowledgeMountOption
    data object Unavailable : KnowledgeMountOption
}

internal const val KNOWLEDGE_MOUNT_ADD_TAG = "external_mount_add_knowledge"

/**
 * 添加挂载：别名与文件夹，主操作固定在底部。挂载只属于当前会话且可读写。
 * 存储路径在应用内或系统目录选择器选定，也可展开手动输入；文件夹授权在系统选择器中选定，点“挂载文件夹”时才保存授权。
 */
@Composable
internal fun ExternalMountFormContent(
    source: ExternalMountSource,
    alias: String,
    sourcePath: String,
    pickedFolder: PickedMountFolder?,
    manualPath: Boolean,
    hasCurrentSession: Boolean,
    realPathPermission: Boolean,
    busy: Boolean,
    notice: StringResource?,
    onAliasChanged: (String) -> Unit,
    onPathChanged: (String) -> Unit,
    onShowManualPath: () -> Unit,
    onPickFolder: () -> Unit,
    onGrantAccess: (() -> Unit)?,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier.fillMaxSize()) {
    val isSaf = source == ExternalMountSource.Saf
    InfinityNavigationHeader(
        title = stringResource(Res.string.mount_form_title),
        titleStyle = MaterialTheme.typography.titleLarge,
        onBack = onBack.takeUnless { busy },
        depth = 1,
        supporting = {
            InfinityHeaderTitle(
                text = stringResource(if (isSaf) Res.string.mount_source_saf else Res.string.mount_source_real_path),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                heading = false,
            )
        },
    )
    MountNoticeBanner(notice)
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = InfinitySpacing.Small),
    ) {
        val footerText = if (isSaf) {
            stringResource(Res.string.mount_saf_command_note) + "\n" + stringResource(Res.string.mount_system_limits)
        } else {
            stringResource(Res.string.mount_real_path_command_note) + "\n" + stringResource(Res.string.mount_real_path_help)
        }
        InfinitySettingsSection(
            title = stringResource(Res.string.mount_form_section_target),
            footer = footerText,
        ) {
            Column(
                Modifier.padding(start = InfinitySpacing.Large, end = InfinitySpacing.Large, top = InfinitySpacing.Large),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                InfinityTextField(
                    value = alias,
                    onValueChange = onAliasChanged,
                    label = { Text(stringResource(Res.string.mount_alias)) },
                    supportingText = { Text(stringResource(Res.string.mount_alias_hint)) },
                    singleLine = true,
                    enabled = !busy,
                    textStyle = InfinityTypography.bodyLarge.forInput(),
                    modifier = Modifier.fillMaxWidth().testTag("external_mount_alias"),
                )
            }
            val pickEnabled = !busy && (isSaf || realPathPermission)
            InfinitySettingsItem(
                // 目录名与路径都只在分隔符处换行；路径末段是要确认的目录，放宽行数让它不被省略。
                title = pickedFolder?.name?.breakableIdentifier() ?: stringResource(Res.string.mount_select_folder),
                subtitle = pickedFolder?.location
                    ?: stringResource(
                        when {
                            isSaf -> Res.string.mount_pick_saf_desc
                            LocalPlatformCapabilities.current.isDesktop -> Res.string.desktop_storage_browse_local
                            else -> Res.string.mount_pick_real_path_desc
                        },
                    ),
                subtitleIsIdentifier = pickedFolder?.location != null,
                subtitleMaxLines = 6, // wrap-check: allow T4-外部目录授权完整路径确认
                onClick = onPickFolder,
                enabled = pickEnabled,
                showChevron = true,
                leadingContent = {
                    Icon(
                        if (pickedFolder == null) Icons.Rounded.CreateNewFolder else Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                modifier = Modifier.testTag("external_mount_pick_folder"),
            )
            if (!isSaf) {
                if (manualPath) {
                    InfinityTextField(
                        value = sourcePath,
                        onValueChange = onPathChanged,
                        label = { Text(stringResource(Res.string.mount_path)) },
                        supportingText = { Text(stringResource(Res.string.mount_path_hint)) },
                        enabled = !busy,
                        textStyle = InfinityTypography.bodyLarge.forInput(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.Large)
                            .padding(bottom = InfinitySpacing.Small)
                            .testTag("external_mount_real_path"),
                    )
                } else {
                    InfinityPillButton(
                        text = stringResource(Res.string.mount_manual_path),
                        onClick = onShowManualPath,
                        enabled = !busy,
                        icon = Icons.Rounded.Edit,
                        modifier = Modifier
                            .padding(horizontal = InfinitySpacing.Large)
                            .testTag("external_mount_manual_path"),
                    )
                }
            }
            if (!isSaf && !realPathPermission) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.mount_permission_missing),
                    titleColor = MaterialTheme.colorScheme.error,
                    subtitle = if (onGrantAccess != null) stringResource(Res.string.mount_grant_access) else null,
                    onClick = { onGrantAccess?.invoke() },
                    enabled = onGrantAccess != null,
                    showChevron = onGrantAccess != null,
                    leadingContent = { Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error) },
                )
            }
        }
    }
    AnimatedVisibility(visible = busy, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
        InfinityLinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Small))
    }
    InfinityButton(
        text = stringResource(Res.string.mount_confirm),
        onClick = onConfirm,
        variant = InfinityButtonVariant.Primary,
        size = InfinityButtonSize.Standard,
        enabled = hasCurrentSession && !busy && alias.isNotBlank() &&
            (if (isSaf) pickedFolder != null else realPathPermission && sourcePath.isNotBlank()),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = InfinitySpacing.Small)
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .testTag("external_mount_confirm"),
    )
}

@Composable
private fun ExternalMountScopeOption(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    InfinitySettingsItem(
        title = label,
        onClick = onClick,
        enabled = enabled,
        role = Role.RadioButton,
        selected = selected,
        leadingContent = { RadioButton(selected = selected, onClick = null, enabled = enabled) },
    )
}

/** 挂载目录的只读浏览：页头逐级返回，根目录返回挂载管理；文件页可加入资料或用其它应用打开。 */
@Composable
private fun ExternalMountBrowserPage(
    mount: ExternalMount,
    sessionId: String,
    workspaceRootUuid: String?,
    manager: IExternalFolderManager,
    platformHost: ExternalFoldersPlatformHost,
    onReindex: ((String) -> Unit)?,
    onExit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val rootPath = "/mnt/" + mount.alias
    val externalOpenTitle = stringResource(Res.string.mount_open_external)
    var path by rememberSaveable(mount.id) { mutableStateOf(rootPath) }
    var entries by remember(mount.id) { mutableStateOf<List<ExternalFolderEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var selectedFile by remember(mount.id) { mutableStateOf<ExternalFolderEntry?>(null) }
    var preview by remember { mutableStateOf<ExternalTextPreview>(ExternalTextPreview.Loading) }
    var sourceChanged by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<StringResource?>(null) }
    val localNotice = LocalInfinityNoticeController.current
    LaunchedEffect(notice, localNotice) {
        val active = notice ?: return@LaunchedEffect
        val host = localNotice ?: return@LaunchedEffect
        host.show(
            severity = if (active == Res.string.mount_imported) InfinityNoticeSeverity.SUCCESS else InfinityNoticeSeverity.ERROR,
            message = getString(active),
        )
        notice = null
    }
    // 图片、视频、音频按 `/mnt/<别名>/…` 虚拟路径在会话内查看或播放，其它文件保留文本预览。
    val openMedia = rememberWorkspaceMediaOpener(sessionId.takeIf(String::isNotBlank), mount.id)

    LaunchedEffect(manager, sessionId, path, reload, mount.unavailableReason) {
        entries = emptyList()
        loading = true
        loadError = false
        try {
            if (mount.unavailableReason != null) {
                loadError = true
            } else {
                entries = manager.list(sessionId, path).sortedWith(
                    compareByDescending<ExternalFolderEntry> { it.isDirectory }.thenBy { it.name.lowercase() },
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }

    LaunchedEffect(manager, sessionId, selectedFile?.path, reload) {
        val entry = selectedFile ?: return@LaunchedEffect
        notice = null
        sourceChanged = false
        preview = ExternalTextPreview.Loading
        try {
            sourceChanged = manager.snapshotChanged(sessionId, entry.path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 快照状态失败不阻断独立的文件预览。
        }
        preview = if (entry.size > EXTERNAL_TEXT_PREVIEW_BYTES) {
            ExternalTextPreview.TooLarge
        } else {
            try {
                val bytes = manager.read(sessionId, entry.path, EXTERNAL_TEXT_PREVIEW_BYTES.toLong())
                withContext(Dispatchers.Default) {
                    decodeExternalTextPreview(bytes, EXTERNAL_TEXT_PREVIEW_BYTES)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ExternalTextPreview.Failed
            }
        }
    }

    val parentPath = parentExternalFolderPath(rootPath, path)
    BackHandler {
        when {
            busy -> Unit
            selectedFile != null -> { selectedFile = null; notice = null }
            parentPath != null -> path = parentPath
            else -> onExit()
        }
    }
    AnimatedContent(
        targetState = selectedFile,
        contentKey = { it?.path ?: "" },
        transitionSpec = { hierarchicalTransition { if (it != null) 1 else 0 } },
        label = "external_mount_browser",
    ) { entry ->
        if (entry == null) Column(Modifier.fillMaxSize()) {
            val segments = path.removePrefix(rootPath).split('/').filter(String::isNotEmpty)
            val crumbs = segments.mapIndexed { index, name ->
                FolderCrumb(rootPath + "/" + segments.take(index + 1).joinToString("/"), name)
            }
            FolderBreadcrumbsBar(
                folderStack = crumbs,
                rootTitle = mount.alias,
                onNavigateBack = { parentPath?.let { path = it } },
                onNavigateToCrumb = { index -> path = if (index <= 0) rootPath else crumbs[index - 1].id },
                backButtonTag = "external_mount_back",
                onExitRoot = onExit,
                titleStyle = MaterialTheme.typography.titleLarge,
                actions = {
                    InfinityIconButton(
                        onClick = { reload++ },
                        enabled = !loading,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        contentDescription = stringResource(Res.string.mount_refresh),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                    }
                },
            )
            if (mount.unavailableReason != null) MountNoticeBanner(Res.string.mount_unavailable)
            FolderEntriesList(
                path = path,
                depth = crumbs.size,
                entries = entries,
                loading = loading,
                error = if (loadError) stringResource(Res.string.mount_load_error) else null,
                emptyText = stringResource(Res.string.mount_directory_empty),
                onEntryClick = { file ->
                    when {
                        file.isDirectory -> path = file.path
                        openMedia != null && isPreviewableMediaName(file.name) -> openMedia(file.path)
                        else -> selectedFile = file
                    }
                },
                onRetry = { reload++ },
                listTag = "external_mount_browser",
                modifier = Modifier.weight(1f, fill = false),
            )
        } else Column(Modifier.fillMaxSize()) {
            InfinityNavigationHeader(
                title = entry.name,
                titleStyle = MaterialTheme.typography.titleLarge,
                onBack = ({ selectedFile = null; notice = null }).takeUnless { busy },
                backButtonTag = "external_mount_file_back",
                depth = 1,
                supporting = {
                    val fileSizeText = formatPlatformShortFileSize(entry.size)
                    val displayLocale = rememberAppDisplayLocale()
                    InfinityMetaLine(
                        segments = buildList {
                            add(fileSizeText)
                            if (entry.lastModified > 0L) add(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, displayLocale)
                                    .format(Date(entry.lastModified)),
                            )
                        },
                        style = InfinityTypography.bodySmall,
                    )
                },
            )
            InfinityIdentifierText(
                entry.path,
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (sourceChanged) MountNoticeBanner(Res.string.mount_source_changed, error = false)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = InfinitySpacing.Medium),
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                InfinityButton(
                    text = stringResource(if (sourceChanged) Res.string.mount_reimport_to_kb else Res.string.mount_import_to_kb),
                    onClick = click@{
                        val rootUuid = workspaceRootUuid ?: return@click
                        busy = true
                        notice = null
                        scope.launch {
                            try {
                                val fileUuid = manager.importSnapshot(sessionId, rootUuid, entry.path)
                                onReindex?.invoke(fileUuid)
                                sourceChanged = false
                                notice = Res.string.mount_imported
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                notice = Res.string.mount_operation_error
                            } finally {
                                busy = false
                            }
                        }
                    },
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Standard,
                    enabled = !busy && workspaceRootUuid != null && mount.unavailableReason == null,
                    modifier = Modifier.weight(1f).heightIn(min = InfinitySpacing.MinimumTouchTarget),
                )
                InfinityButton(
                    text = externalOpenTitle,
                    onClick = {
                        if (entry.size > EXTERNAL_OPEN_BYTES) {
                            notice = Res.string.mount_open_limit
                        } else {
                            busy = true
                            notice = null
                            scope.launch {
                                try {
                                    platformHost.openExternalFile(entry.name, externalOpenTitle) { maxBytes ->
                                        manager.read(sessionId, entry.path, maxBytes)
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    notice = Res.string.mount_open_failed
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Standard,
                    enabled = !busy && mount.unavailableReason == null,
                    modifier = Modifier.weight(1f).heightIn(min = InfinitySpacing.MinimumTouchTarget),
                )
            }
            AnimatedVisibility(visible = busy, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                InfinityLinearProgressIndicator(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small))
            }
            if (localNotice == null) {
                MountNoticeBanner(notice, error = notice != Res.string.mount_imported)
            }
            FileTextPreviewPanel(
                preview = preview,
                failedText = stringResource(Res.string.mount_preview_failed),
                binaryText = stringResource(Res.string.mount_preview_binary),
                tooLargeText = stringResource(Res.string.mount_preview_too_large),
                modifier = Modifier.weight(1f).padding(top = InfinitySpacing.Medium),
            )
            Text(
                stringResource(Res.string.mount_snapshot_info),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal).padding(top = InfinitySpacing.FooterTop),
            )
        }
    }
}

/** 面板顶部的提示条：出现与消失时纵向展开收起，读屏按礼貌级别播报。 */
@Composable
private fun MountNoticeBanner(resource: StringResource?, error: Boolean = true) {
    val lastResource = remember { arrayOfNulls<StringResource>(1) }
    if (resource != null) lastResource[0] = resource
    AnimatedVisibility(visible = resource != null, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
        // 收起动画期间提示已清空，沿用最后一次的文案避免文字先消失。
        val shown = lastResource[0] ?: return@AnimatedVisibility
        Text(
            text = stringResource(shown),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = InfinitySpacing.XSmall)
                .clip(InfinityShapeTokens.Medium)
                .background(
                    if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                )
                .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            style = InfinityTypography.bodySmall,
        )
    }
}

private const val EXTERNAL_TEXT_PREVIEW_BYTES = 256 * 1024
internal const val EXTERNAL_OPEN_BYTES = 8L * 1024 * 1024
internal const val EXTERNAL_PREVIEW_RETENTION_MS = 24L * 60 * 60 * 1000
