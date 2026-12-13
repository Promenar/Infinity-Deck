package com.promenar.infinity.ui.workspace

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.storage.RealPathMountSupport
import com.promenar.infinity.data.workspace.CreateFolderResult
import com.promenar.infinity.data.workspace.LinuxHomeAvailability
import com.promenar.infinity.data.workspace.WorkspaceFolder
import com.promenar.infinity.domain.model.SessionRunMode
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
internal actual fun rememberDefaultWorkspacePickerHost(): WorkspacePickerHost? {
    val context = LocalContext.current
    val app = context.applicationContext as? InfinityApplication
    return remember(context, app) {
        app?.let { AndroidWorkspacePickerHost(context, it) }
    }
}

@Composable
internal actual fun WorkspacePickerPermissionResumeEffect(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnResume by rememberUpdatedState(onResume)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) latestOnResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private class AndroidWorkspacePickerHost(
    private val context: Context,
    private val app: InfinityApplication,
) : WorkspacePickerHost {
    private val browser get() = app.workspaceDirectoryBrowser

    override val registeredWorkspaces: Flow<List<WorkspaceEntity>> =
        runCatching { app.database.workspaceDao().observeAll() }.getOrElse { flowOf(emptyList()) }

    override val sharedSupported: Boolean
        get() = browser.sharedSupported

    override fun hasSharedPermission(): Boolean = browser.hasSharedPermission()

    override fun sharedRoots(): List<File> = browser.sharedRoots()

    override suspend fun linuxHomeAvailability(): WorkspaceLinuxHomeAvailability =
        browser.linuxHomeAvailability().toShared()

    override suspend fun linuxRoots(): List<WorkspacePickerFolder> =
        browser.linuxRoots().map(WorkspaceFolder::toShared)

    override suspend fun listLinux(directory: String): List<WorkspacePickerFolder> =
        browser.listLinux(directory).map(WorkspaceFolder::toShared)

    override suspend fun createLinuxFolder(parent: String, rawName: String): WorkspaceCreateFolderResult =
        browser.createLinuxFolder(parent, rawName).toShared()

    override suspend fun registerLinux(directory: String, displayName: String?): WorkspaceEntity =
        browser.registerLinux(directory, displayName)

    override suspend fun listProjects(): List<WorkspacePickerFolder> =
        browser.listProjects().map(WorkspaceFolder::toShared)

    override suspend fun createProject(rawName: String): WorkspaceCreateFolderResult =
        browser.createProject(rawName).toShared()

    override suspend fun registerProject(name: String): WorkspaceEntity =
        browser.registerProject(name)

    override suspend fun listShared(directory: File): List<WorkspacePickerFolder> =
        browser.listShared(directory).map(WorkspaceFolder::toShared)

    override suspend fun createSharedFolder(parent: File, rawName: String): WorkspaceCreateFolderResult =
        browser.createSharedFolder(parent, rawName).toShared()

    override suspend fun registerShared(directory: File): WorkspaceEntity =
        browser.registerShared(directory)

    override fun requestSharedPermission(fallbackError: String): String? = try {
        RealPathMountSupport.permissionIntent(context)?.let(context::startActivity)
        null
    } catch (_: Exception) {
        fallbackError
    }
}

private fun WorkspaceFolder.toShared(): WorkspacePickerFolder = WorkspacePickerFolder(name = name, path = path)

private fun LinuxHomeAvailability.toShared(): WorkspaceLinuxHomeAvailability = when (this) {
    LinuxHomeAvailability.UNSUPPORTED -> WorkspaceLinuxHomeAvailability.UNSUPPORTED
    LinuxHomeAvailability.NOT_READY -> WorkspaceLinuxHomeAvailability.NOT_READY
    LinuxHomeAvailability.READY -> WorkspaceLinuxHomeAvailability.READY
}

private fun CreateFolderResult.toShared(): WorkspaceCreateFolderResult = when (this) {
    is CreateFolderResult.Created -> WorkspaceCreateFolderResult.Created(folder.toShared())
    is CreateFolderResult.Rejected -> WorkspaceCreateFolderResult.Rejected(error.toShared())
}

/** Android 兼容重载：仅传入 S3 `List<WorkspaceFolder>`（`folders` 必填，与主构造函数零歧义）。 */
@JvmName("WorkspacePickerUiStateWithFolders")
fun WorkspacePickerUiState(
    folders: List<WorkspaceFolder>,
    page: WorkspacePickerPage = WorkspacePickerPage.Home,
    registered: List<WorkspaceEntity> = emptyList(),
    currentWorkspaceId: String? = null,
    showPrivate: Boolean = false,
    privateTitle: String? = null,
    sharedSupported: Boolean = false,
    sharedPermission: Boolean = false,
    sharedRoots: List<File> = emptyList(),
    loading: Boolean = false,
    loadError: String? = null,
    selectedProject: String? = null,
    busy: Boolean = false,
    error: String? = null,
    linuxHome: WorkspaceLinuxHomeAvailability = WorkspaceLinuxHomeAvailability.UNSUPPORTED,
    runMode: SessionRunMode? = null,
    sharedOnly: Boolean = false,
    switchLocked: Boolean = false,
): WorkspacePickerUiState = WorkspacePickerUiState(
    page = page,
    registered = registered,
    currentWorkspaceId = currentWorkspaceId,
    showPrivate = showPrivate,
    privateTitle = privateTitle,
    sharedSupported = sharedSupported,
    sharedPermission = sharedPermission,
    sharedRoots = sharedRoots,
    folders = folders.map(WorkspaceFolder::toShared),
    loading = loading,
    loadError = loadError,
    selectedProject = selectedProject,
    busy = busy,
    error = error,
    linuxHome = linuxHome,
    runMode = runMode,
    sharedOnly = sharedOnly,
    switchLocked = switchLocked,
)

/** Android 兼容重载：仅传入 S3 `LinuxHomeAvailability`（`linuxHome` 必填，与主构造函数零歧义）。 */
@JvmName("WorkspacePickerUiStateWithLinuxHome")
fun WorkspacePickerUiState(
    linuxHome: LinuxHomeAvailability,
    page: WorkspacePickerPage = WorkspacePickerPage.Home,
    registered: List<WorkspaceEntity> = emptyList(),
    currentWorkspaceId: String? = null,
    showPrivate: Boolean = false,
    privateTitle: String? = null,
    sharedSupported: Boolean = false,
    sharedPermission: Boolean = false,
    sharedRoots: List<File> = emptyList(),
    folders: List<WorkspacePickerFolder> = emptyList(),
    loading: Boolean = false,
    loadError: String? = null,
    selectedProject: String? = null,
    busy: Boolean = false,
    error: String? = null,
    runMode: SessionRunMode? = null,
    sharedOnly: Boolean = false,
    switchLocked: Boolean = false,
): WorkspacePickerUiState = WorkspacePickerUiState(
    page = page,
    registered = registered,
    currentWorkspaceId = currentWorkspaceId,
    showPrivate = showPrivate,
    privateTitle = privateTitle,
    sharedSupported = sharedSupported,
    sharedPermission = sharedPermission,
    sharedRoots = sharedRoots,
    folders = folders,
    loading = loading,
    loadError = loadError,
    selectedProject = selectedProject,
    busy = busy,
    error = error,
    linuxHome = linuxHome.toShared(),
    runMode = runMode,
    sharedOnly = sharedOnly,
    switchLocked = switchLocked,
)

/** Android 兼容重载：同时传入 S3 `List<WorkspaceFolder>` 与 `LinuxHomeAvailability`（两参必填，零歧义）。 */
@JvmName("WorkspacePickerUiStateWithFoldersAndLinuxHome")
fun WorkspacePickerUiState(
    folders: List<WorkspaceFolder>,
    linuxHome: LinuxHomeAvailability,
    page: WorkspacePickerPage = WorkspacePickerPage.Home,
    registered: List<WorkspaceEntity> = emptyList(),
    currentWorkspaceId: String? = null,
    showPrivate: Boolean = false,
    privateTitle: String? = null,
    sharedSupported: Boolean = false,
    sharedPermission: Boolean = false,
    sharedRoots: List<File> = emptyList(),
    loading: Boolean = false,
    loadError: String? = null,
    selectedProject: String? = null,
    busy: Boolean = false,
    error: String? = null,
    runMode: SessionRunMode? = null,
    sharedOnly: Boolean = false,
    switchLocked: Boolean = false,
): WorkspacePickerUiState = WorkspacePickerUiState(
    page = page,
    registered = registered,
    currentWorkspaceId = currentWorkspaceId,
    showPrivate = showPrivate,
    privateTitle = privateTitle,
    sharedSupported = sharedSupported,
    sharedPermission = sharedPermission,
    sharedRoots = sharedRoots,
    folders = folders.map(WorkspaceFolder::toShared),
    loading = loading,
    loadError = loadError,
    selectedProject = selectedProject,
    busy = busy,
    error = error,
    linuxHome = linuxHome.toShared(),
    runMode = runMode,
    sharedOnly = sharedOnly,
    switchLocked = switchLocked,
)
