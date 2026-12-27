package com.promenar.infinity.ui.library

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.workspace.WorkspaceDeleteSummary
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.fullDisplayPath
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_storage_unlink_message
import com.promenar.infinity.resources.fm_cancel
import com.promenar.infinity.resources.fm_rename_confirm
import com.promenar.infinity.resources.library_location_action_delete_workspace
import com.promenar.infinity.resources.library_location_action_details
import com.promenar.infinity.resources.library_location_action_remove_list
import com.promenar.infinity.resources.library_location_action_rename
import com.promenar.infinity.resources.library_location_action_rename_workspace
import com.promenar.infinity.resources.library_location_action_unpin
import com.promenar.infinity.resources.library_workspace_delete_confirm
import com.promenar.infinity.resources.library_workspace_delete_message_empty
import com.promenar.infinity.resources.library_workspace_delete_message_files
import com.promenar.infinity.resources.library_workspace_delete_title
import com.promenar.infinity.resources.library_workspace_unlink_confirm
import com.promenar.infinity.resources.library_workspace_unlink_message
import com.promenar.infinity.resources.library_workspace_unlink_title
import com.promenar.infinity.resources.sftp_mount_action_edit
import com.promenar.infinity.resources.sftp_mount_action_toggle_ro
import com.promenar.infinity.resources.sftp_mount_action_toggle_rw
import com.promenar.infinity.resources.sftp_mount_unlink_message
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.files.FileDetailsDialog
import com.promenar.infinity.ui.files.FileNameDialog
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.files.locationQuickDetailsRows
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * 资源管理器方案 A（Finder 语义范式）位置归类结果：
 * - [knowledgeDocs]：本地空间首位「知识库」（`kb`）；
 * - [projects]：本地空间「项目空间」（应用内项目、删除会话保留目录、分支 worktree）；
 * - [sessions]：本地空间「会话空间」（`sessions` 汇总入口）；
 * - [deviceStorage]：本地空间「本机存储」（手机共享目录与外部挂载）；
 * - [linux]：环境与远程「Linux」（`linux:home` 入口，顶栏原生支持 `~ | /` 切换）；
 * - [skills]：环境与远程「技能库」（`skills:user`）；
 * - [remoteSftpMounts]：环境与远程「远程主机」（所有 SFTP 挂载点）。
 */
internal data class CategorizedLibraryLocations(
    val knowledgeDocs: FileLocation?,
    val projects: List<FileLocation> = emptyList(),
    val sessions: FileLocation? = null,
    val retainedSessions: List<FileLocation> = emptyList(),
    val deviceStorage: List<FileLocation> = emptyList(),
    val linux: FileLocation? = null,
    val skills: FileLocation? = null,
    val remoteSftpMounts: List<FileLocation> = emptyList(),
) {
    val retainedSessionCount: Int get() = retainedSessions.size

    /** 本地空间有序列表（不含知识库与按单入口聚合的归档工作区）。 */
    val localSpaceItems: List<FileLocation>
        get() = projects + listOfNotNull(sessions) + deviceStorage

    /** 环境与远程有序列表（Linux → 技能库 → 远程主机）。 */
    val environmentAndRemoteItems: List<FileLocation>
        get() = listOfNotNull(linux, skills) + remoteSftpMounts

    /** 兼容属性：本地空间与环境条目汇总。 */
    val localWorkspacesAndFiles: List<FileLocation>
        get() = localSpaceItems + retainedSessions + listOfNotNull(linux, skills)
}

/**
 * 按方案 A（Finder 语义范式）对所有位置归类：
 * - 本地空间：知识库 → 项目空间（应用项目 / 分支 worktree / 保留目录）→ 会话空间 → 本机存储（共享目录 / 外部挂载）；
 * - 环境与远程：Linux（~ | /）→ 技能库 → 远程主机（SFTP）。
 */
internal fun categorizeLibraryLocations(locations: List<FileLocation>): CategorizedLibraryLocations {
    var knowledgeDocs: FileLocation? = null
    val appProjects = mutableListOf<FileLocation>()
    val retained = mutableListOf<FileLocation>()
    var sessions: FileLocation? = null
    val sharedStorage = mutableListOf<FileLocation>()
    val externalMounts = mutableListOf<FileLocation>()
    var linux: FileLocation? = null
    var skills: FileLocation? = null
    val remoteSftp = mutableListOf<FileLocation>()

    locations.forEach { location ->
        when (location.storageKind) {
            FileLocationStorageKind.BUILTIN -> {
                if (location.kind == FileLocationKind.KNOWLEDGE_BASE) {
                    knowledgeDocs = location
                } else {
                    sessions = location
                }
            }
            FileLocationStorageKind.APP_PROJECT,
            FileLocationStorageKind.BRANCH_WORKTREE,
            -> appProjects += location
            FileLocationStorageKind.RETAINED_SESSION -> retained += location
            FileLocationStorageKind.SHARED_STORAGE -> sharedStorage += location
            FileLocationStorageKind.EXTERNAL_MOUNT -> externalMounts += location
            FileLocationStorageKind.LINUX_HOME -> if (linux == null) linux = location
            FileLocationStorageKind.USER_SKILLS -> if (skills == null) skills = location
            FileLocationStorageKind.SFTP_REMOTE -> remoteSftp += location
        }
    }
    return CategorizedLibraryLocations(
        knowledgeDocs = knowledgeDocs,
        projects = appProjects,
        sessions = sessions,
        retainedSessions = retained,
        deviceStorage = sharedStorage + externalMounts,
        linux = linux,
        skills = skills,
        remoteSftpMounts = remoteSftp,
    )
}

internal sealed interface LibraryLocationDialog {
    data class RenameWorkspace(val workspaceId: String, val currentName: String) : LibraryLocationDialog
    data class DeleteWorkspace(val summary: WorkspaceDeleteSummary, val onRemoved: () -> Unit) : LibraryLocationDialog
    data class RemoveMount(
        val mountId: String,
        val title: String,
        val displayPath: String?,
        val isRemote: Boolean = false,
        val onRemoved: () -> Unit,
    ) : LibraryLocationDialog
    data class Details(val title: String, val location: FileLocation, val relativePath: String = "/") : LibraryLocationDialog
}

/** 资料页位置与快捷固定管理控制器：长按列表行与进入目录右上角菜单共用。 */
@Stable
internal class LibraryLocationActions(
    private val viewModel: LibraryViewModel,
    private val navigator: LibraryNavigator,
    private val scope: CoroutineScope,
    private val onEditSftpMount: (mountId: String) -> Unit = {},
) {
    var dialog by mutableStateOf<LibraryLocationDialog?>(null)
        private set

    fun dismiss() {
        dialog = null
    }

    fun openDetails(location: FileLocation, title: String = location.title, relativePath: String = "/") {
        dialog = LibraryLocationDialog.Details(title = title, location = location, relativePath = relativePath)
    }

    fun openRenameWorkspace(workspaceId: String, currentName: String) {
        dialog = LibraryLocationDialog.RenameWorkspace(workspaceId, currentName)
    }

    fun editSftpMount(mountId: String) {
        onEditSftpMount(mountId)
    }

    fun toggleSftpReadOnly(mountId: String, currentlyReadOnly: Boolean) {
        viewModel.setSftpMountReadOnly(mountId, !currentlyReadOnly)
    }

    fun requestRemoveLocation(location: FileLocation) {
        val afterRemoved: () -> Unit = { leaveDeletedLocation(location.id) }
        val workspaceId = location.workspaceId
        if (workspaceId != null) {
            scope.launch {
                val summary = viewModel.inspectWorkspaceDelete(workspaceId) ?: return@launch
                if (summary.referenceSessions > 0 || summary.referenceAgents > 0) {
                    viewModel.deleteWorkspace(workspaceId, deleteProjectFiles = false)
                } else {
                    dialog = LibraryLocationDialog.DeleteWorkspace(summary, afterRemoved)
                }
            }
            return
        }
        val mountId = location.mountId ?: return
        dialog = LibraryLocationDialog.RemoveMount(
            mountId = mountId,
            title = location.title,
            displayPath = location.displayPath,
            isRemote = location.storageKind == FileLocationStorageKind.SFTP_REMOTE,
            onRemoved = afterRemoved,
        )
    }

    fun unpin(ref: FileRef) {
        viewModel.unpinFolder(ref)
    }

    fun confirmRename(workspaceId: String, newName: String) {
        dialog = null
        viewModel.renameWorkspace(workspaceId, newName)
    }

    fun confirmDeleteWorkspace(summary: WorkspaceDeleteSummary, onRemoved: () -> Unit) {
        dialog = null
        val deleteFiles = summary.kind == WorkspaceEntity.KIND_PROJECT
        viewModel.deleteWorkspace(summary.workspaceId, deleteProjectFiles = deleteFiles, onRemoved = onRemoved)
    }

    fun confirmRemoveMount(mountId: String, onRemoved: () -> Unit) {
        dialog = null
        viewModel.removeExternalMount(mountId, onRemoved = onRemoved)
    }

    private fun leaveDeletedLocation(locationId: String) {
        val current = navigator.stack.lastOrNull()?.let(LibraryPageKeys::parse)
        if (current is LibraryPage.Browse && current.ref.locationId == locationId) {
            if (!navigator.back()) navigator.openRoot(LibraryPageKeys.OVERVIEW)
        }
    }
}

@Composable
internal fun rememberLibraryLocationActions(
    viewModel: LibraryViewModel,
    navigator: LibraryNavigator,
    onEditSftpMount: (mountId: String) -> Unit = {},
): LibraryLocationActions {
    val scope = rememberCoroutineScope()
    return remember(viewModel, navigator, scope, onEditSftpMount) {
        LibraryLocationActions(viewModel, navigator, scope, onEditSftpMount)
    }
}

/** 一级位置或已固定项的长按菜单内容（复用全站 L3 黑曜石 InfinityDropdownMenu）。 */
@Composable
internal fun ColumnScope.LibraryLocationContextMenuItems(
    entryTitle: String,
    location: FileLocation?,
    pinRef: FileRef?,
    actions: LibraryLocationActions,
    dismiss: () -> Unit,
) {
    InfinityMenuHeader(entryTitle)
    if (pinRef != null) {
        InfinityMenuItem(
            text = { Text(stringResource(Res.string.library_location_action_unpin)) },
            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                dismiss()
                actions.unpin(pinRef)
            },
        )
        if (location != null) {
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.library_location_action_details)) },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = {
                    dismiss()
                    actions.openDetails(location, title = entryTitle, relativePath = pinRef.path)
                },
            )
        }
        return
    }
    val target = location ?: return
    val workspaceId = target.workspaceId
    val sftpMountId = target.mountId?.takeIf { target.storageKind == FileLocationStorageKind.SFTP_REMOTE }
    if (sftpMountId != null) {
        InfinityMenuItem(
            text = { Text(stringResource(Res.string.sftp_mount_action_edit)) },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                dismiss()
                actions.editSftpMount(sftpMountId)
            },
        )
        InfinityMenuItem(
            text = {
                Text(
                    stringResource(
                        if (target.remoteReadOnly) Res.string.sftp_mount_action_toggle_rw else Res.string.sftp_mount_action_toggle_ro,
                    ),
                )
            },
            leadingIcon = {
                Icon(
                    if (target.remoteReadOnly) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                dismiss()
                actions.toggleSftpReadOnly(sftpMountId, target.remoteReadOnly)
            },
        )
    }
    if (workspaceId != null) {
        InfinityMenuItem(
            text = { Text(stringResource(Res.string.library_location_action_rename)) },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                dismiss()
                actions.openRenameWorkspace(workspaceId, target.title)
            },
        )
    }
    InfinityMenuItem(
        text = { Text(stringResource(Res.string.library_location_action_details)) },
        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp)) },
        onClick = {
            dismiss()
            actions.openDetails(target)
        },
    )
    val removable = workspaceId != null || target.mountId != null
    if (removable) {
        val deletesFiles = target.storageKind == FileLocationStorageKind.APP_PROJECT ||
            target.storageKind == FileLocationStorageKind.RETAINED_SESSION
        InfinityMenuDivider()
        InfinityMenuItem(
            text = {
                Text(
                    stringResource(
                        if (deletesFiles) Res.string.library_location_action_delete_workspace
                        else Res.string.library_location_action_remove_list,
                    ),
                )
            },
            leadingIcon = {
                Icon(
                    if (deletesFiles) Icons.Rounded.DeleteOutline else Icons.Rounded.LinkOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            destructive = true,
            onClick = {
                dismiss()
                actions.requestRemoveLocation(target)
            },
        )
    }
}

/** 渲染工作区重命名、一步确认删除/移出与完整路径详情对话框。 */
@Composable
internal fun LibraryLocationActionDialogHost(actions: LibraryLocationActions) {
    when (val active = actions.dialog) {
        null -> Unit
        is LibraryLocationDialog.RenameWorkspace -> FileNameDialog(
            title = stringResource(Res.string.library_location_action_rename_workspace),
            initial = active.currentName,
            selectBaseName = false,
            confirmText = stringResource(Res.string.fm_rename_confirm),
            onDismiss = actions::dismiss,
            onConfirm = { newName ->
                if (newName != active.currentName) actions.confirmRename(active.workspaceId, newName)
                else actions.dismiss()
            },
        )

        is LibraryLocationDialog.DeleteWorkspace -> {
            val summary = active.summary
            val deletesFiles = summary.kind == WorkspaceEntity.KIND_PROJECT
            val title = stringResource(
                if (deletesFiles) Res.string.library_workspace_delete_title else Res.string.library_workspace_unlink_title,
            )
            val message = if (deletesFiles) {
                if (summary.fileCount > 0) {
                    stringResource(
                        Res.string.library_workspace_delete_message_files,
                        summary.displayName,
                        summary.fileCount,
                        formatFileSize(summary.totalBytes),
                    )
                } else {
                    stringResource(Res.string.library_workspace_delete_message_empty, summary.displayName)
                }
            } else {
                stringResource(
                    if (LocalPlatformCapabilities.current.isDesktop) Res.string.desktop_storage_unlink_message
                    else Res.string.library_workspace_unlink_message,
                    summary.displayName,
                )
            }
            val displayPath = summary.displayPath.takeIf { it.isNotBlank() }
            val pathContent: (@Composable () -> Unit)? = if (displayPath != null) {
                { LocationPathChip(displayPath) }
            } else {
                null
            }
            InfinityConfirmDialog(
                title = title,
                message = message,
                confirmText = stringResource(
                    if (deletesFiles) Res.string.library_workspace_delete_confirm else Res.string.library_workspace_unlink_confirm,
                ),
                cancelText = stringResource(Res.string.fm_cancel),
                isDestructive = true,
                icon = if (deletesFiles) Icons.Rounded.WarningAmber else Icons.Rounded.LinkOff,
                onConfirm = { actions.confirmDeleteWorkspace(summary, active.onRemoved) },
                onCancel = actions::dismiss,
                content = pathContent,
            )
        }

        is LibraryLocationDialog.RemoveMount -> {
            val displayPath = active.displayPath?.takeIf { it.isNotBlank() }
            val pathContent: (@Composable () -> Unit)? = if (displayPath != null) {
                { LocationPathChip(displayPath) }
            } else {
                null
            }
            InfinityConfirmDialog(
                title = stringResource(Res.string.library_workspace_unlink_title),
                message = stringResource(
                    when {
                        active.isRemote -> Res.string.sftp_mount_unlink_message
                        LocalPlatformCapabilities.current.isDesktop -> Res.string.desktop_storage_unlink_message
                        else -> Res.string.library_workspace_unlink_message
                    },
                    active.title,
                ),
                confirmText = stringResource(Res.string.library_workspace_unlink_confirm),
                cancelText = stringResource(Res.string.fm_cancel),
                isDestructive = true,
                icon = Icons.Rounded.LinkOff,
                onConfirm = { actions.confirmRemoveMount(active.mountId, active.onRemoved) },
                onCancel = actions::dismiss,
                content = pathContent,
            )
        }

        is LibraryLocationDialog.Details -> FileDetailsDialog(
            title = active.title,
            detailRows = locationQuickDetailsRows(active.location, active.relativePath),
            copyPath = active.location.fullDisplayPath(active.relativePath),
            onDismiss = actions::dismiss,
        )
    }
}

@Composable
internal fun LocationPathChip(path: String) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        color = if (dark) LocalDeckSurfaces.current.dialogChip else MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = InfinityShapeTokens.Medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        InfinityScrollingLine(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            alignEnd = true,
        ) {
            Text(
                text = path,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
