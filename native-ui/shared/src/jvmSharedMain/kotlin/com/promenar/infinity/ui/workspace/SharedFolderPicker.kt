package com.promenar.infinity.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.mount_picker_root
import com.promenar.infinity.resources.workspace_picker_create
import com.promenar.infinity.resources.workspace_picker_folder_name
import com.promenar.infinity.resources.workspace_picker_new_folder
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.theme.InfinitySpacing
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * 选择器打开时所在的页面：[initialPath] 位于某个存储卷内时直接进入该目录，否则进入首个存储卷的根目录；
 * 没有可用存储卷时停在存储卷列表。
 */
internal fun initialSharedFolderPage(roots: List<File>, initialPath: String?): WorkspacePickerPage {
    val target = initialPath?.trim()?.takeIf(String::isNotEmpty)?.let { File(it).absoluteFile.toPath().normalize() }
    if (target != null) {
        roots.firstOrNull { target.startsWith(it.absoluteFile.toPath().normalize()) }?.let { volume ->
            return WorkspacePickerPage.Shared(volume, target.toFile())
        }
    }
    return roots.firstOrNull()?.let { WorkspacePickerPage.Shared(it, it) } ?: WorkspacePickerPage.Home
}

/**
 * 只有一个存储卷时不显示存储卷列表：从卷根返回或点首段面包屑直接离开选择器（返回 null）。
 * 其它导航原样进行。
 */
internal fun sharedFolderNavigation(next: WorkspacePickerPage, volumeCount: Int): WorkspacePickerPage? =
    if (next == WorkspacePickerPage.Home && volumeCount <= 1) null else next

/**
 * 选定一个本地目录，不登记工作区：
 * - 桌面端直接调用系统原生目录选择器 [LocalPlatformUiActions.pickDirectory]；
 * - Android 端逐级浏览共享存储卷，复用主工作区选择器的页面、面包屑与新建文件夹。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun SharedFolderPicker(
    initialPath: String?,
    onPicked: (String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalPlatformCapabilities.current.isDesktop) {
        DesktopNativeDirectoryPicker(
            initialPath = initialPath,
            onPicked = onPicked,
            onExit = onExit,
            modifier = modifier,
        )
        return
    }

    val host = LocalWorkspacePickerHost.current ?: rememberDefaultWorkspacePickerHost() ?: return
    val scope = rememberCoroutineScope()
    val roots = remember(host) { host.sharedRoots() }
    var page by remember { mutableStateOf(initialSharedFolderPage(roots, initialPath)) }
    var folders by remember { mutableStateOf<List<WorkspacePickerFolder>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<WorkspaceFolderNameError?>(null) }

    val navigate: (WorkspacePickerPage) -> Unit = { next ->
        val target = sharedFolderNavigation(next, roots.size)
        if (target == null) onExit() else {
            page = target
            error = null
        }
    }

    LaunchedEffect(page, reload) {
        folders = emptyList()
        loadError = null
        val current = page as? WorkspacePickerPage.Shared ?: return@LaunchedEffect
        loading = true
        try {
            folders = host.listShared(current.path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            loadError = failure.message ?: failure.javaClass.simpleName
        } finally {
            loading = false
        }
    }

    BackHandler(enabled = !busy) {
        if (page == WorkspacePickerPage.Home) onExit() else navigate(page.parent())
    }
    WorkspacePickerContent(
        state = WorkspacePickerUiState(
            page = page,
            sharedSupported = host.sharedSupported,
            sharedPermission = host.hasSharedPermission(),
            sharedRoots = roots,
            folders = folders,
            loading = loading,
            loadError = loadError,
            busy = busy,
            error = error,
            sharedOnly = true,
        ),
        modifier = modifier,
        onNavigate = navigate,
        onCreate = {
            createError = null
            creating = true
        },
        onUseFolder = { (page as? WorkspacePickerPage.Shared)?.let { onPicked(it.path.path) } },
        onRetry = { reload++ },
        rootTitle = stringResource(Res.string.mount_picker_root),
        onExitRoot = onExit,
    )

    if (creating) {
        val activeCreateError = createError
        val createErrorText = if (activeCreateError != null) folderNameErrorText(activeCreateError, project = false) else null
        WorkspaceNameDialog(
            title = stringResource(Res.string.workspace_picker_new_folder),
            label = stringResource(Res.string.workspace_picker_folder_name),
            confirmLabel = stringResource(Res.string.workspace_picker_create),
            error = createErrorText,
            busy = busy,
            onValueChange = { createError = null },
            onDismiss = { creating = false },
            onConfirm = { name ->
                val current = page as? WorkspacePickerPage.Shared ?: return@WorkspaceNameDialog
                busy = true
                scope.launch {
                    try {
                        when (val result = host.createSharedFolder(current.path, name)) {
                            is WorkspaceCreateFolderResult.Created -> {
                                creating = false
                                page = current.copy(path = result.folder.path)
                            }
                            is WorkspaceCreateFolderResult.Rejected -> createError = result.error
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        creating = false
                        error = failure.message ?: failure.javaClass.simpleName
                    } finally {
                        busy = false
                    }
                }
            },
        )
    }
}

@Composable
private fun DesktopNativeDirectoryPicker(
    initialPath: String?,
    onPicked: (String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiActions = LocalPlatformUiActions.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnExit by rememberUpdatedState(onExit)
    LaunchedEffect(uiActions, initialPath) {
        val picked = withContext(Dispatchers.IO) {
            uiActions.pickDirectory(initialPath)
        }
        if (!picked.isNullOrBlank()) {
            currentOnPicked(picked)
        } else {
            currentOnExit()
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(InfinitySpacing.XLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        InfinityLoadingIndicator()
        InfinityPillButton(
            text = stringResource(Res.string.common_btn_cancel),
            onClick = onExit,
        )
    }
}
