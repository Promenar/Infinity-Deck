package com.promenar.infinity.data.files

import android.content.Context
import android.net.Uri
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.data.workspace.LinuxHomeAvailability
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.data.workspace.LinuxHomeWorkspaceSource
import com.promenar.infinity.domain.files.ExplorerSearch
import com.promenar.infinity.domain.files.FileLocationsSource
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileOperations
import com.promenar.infinity.domain.files.PinnedFolderStore
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.recording.hasRecordingSessions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** 文件服务可独立注入，生产环境通过 create 组合现有应用服务。 */
class DefaultFileManagerServices(
    override val locations: FileLocationsSource,
    override val operations: FileOperations,
    override val pins: PinnedFolderStore,
    override val explorerSearch: ExplorerSearch? = null,
) : FileManagerServices {
    companion object {
        fun create(app: InfinityApplication, isSessionBusy: suspend (String) -> Boolean): DefaultFileManagerServices =
            create(app, isSessionBusy, null)

        fun create(
            app: InfinityApplication,
            isSessionBusy: suspend (String) -> Boolean,
            remotePreviewCache: RemotePreviewCache?,
            remoteHostIdentity: suspend (ExternalMount) -> String? = { null },
        ): DefaultFileManagerServices {
            val sessions = app.database.sessionDao().observeAll()
            val home = LinuxHomeWorkspaceSource(app.linux.runtime)
            val ready = app.linux.runtime.state.map { state ->
                withContext(Dispatchers.IO) { state is LinuxRuntimeState.Ready && home.availability() == LinuxHomeAvailability.READY }
            }.distinctUntilChanged()
            val workspaceGit by lazy { WorkspaceGitInspector(app) }
            val locations = DefaultFileLocationsSource(
                sessions = sessions,
                workspaces = app.database.workspaceDao().observeAll(),
                linuxReady = ready,
                mounts = app.externalFolderManager::observeMounts,
                resolveSession = app.sessionWorkspaceResolver::resolve,
                resolveWorkspace = app.sessionWorkspaceResolver::resolveWorkspace,
                mountAvailable = { mount ->
                    if (mount.sourceType != "saf_tree") true else {
                        val grant = app.contentResolver.persistedUriPermissions.firstOrNull { it.uri == Uri.parse(mount.sourceId) }
                        grant?.isReadPermission == true && grant.isWritePermission
                    }
                },
                gitStatus = { app.gitStatusCache.status(it) },
                workspaceGitStatus = { workspaceGit.status(it) },
                invalidateGitStatus = app.gitStatusCache::invalidateAll,
                cachedGitStatus = { app.gitStatusCache.cachedStatus(it) },
                cachedWorkspaceGitStatus = { workspaceGit.cachedStatus(it) },
                titles = LocationTitles(app.getString(R.string.file_manager_location_library),
                    app.getString(R.string.file_manager_location_sessions), app.getString(R.string.file_manager_location_linux),
                    app.getString(R.string.explorer_nav_skills)),
                agentWorkspaceIds = app.database.agentDao().observeAll().map { agents -> agents.mapNotNull { it.defaultWorkspaceId } },
                resolveSessionDirectory = app::sessionPrivateDirectoryForDisplay,
                userSkillsPath = { app.userSkillsResourceRoot().path },
                projectsRootPath = { runCatching { app.sessionWorkspaceResolver.projectsRoot.canonicalPath }.getOrDefault(app.sessionWorkspaceResolver.projectsRoot.path) },
            )
            val backends = app.fileManagerBackends
            val guard = FileMutationGuard(app.sessionExecutionGate, isSessionBusy)
            val operations = DefaultFileOperations(app, backends::resolve, { app.database.sessionDao().getAll() },
                app.workspaceRepository, app.database.vectorizationTaskDao(), app.pendingDocumentIndexCoordinator, guard,
                pendingTargets = app.pendingDocumentIndexCoordinator::snapshot, database = app.database,
                liveTasks = { app.vectorizationQueueState.value.queue },
                onFilesDeleted = { ids ->
                    // 录音生成的资料文档与录音同 id；本机没有对应录音时不创建录音控制器。
                    if (hasRecordingSessions(app, ids)) app.recordings.deleteForDocuments(ids)
                }, remotePreviewCache = remotePreviewCache, remoteHostIdentity = remoteHostIdentity,
                hasPrivateFiles = { session ->
                    val rootId = requireNotNull(session.workspaceRootUuid) { "会话私有根未登记" }
                    try {
                        (app.workspaceRepository as com.promenar.infinity.data.repository.WorkspaceRepository)
                            .privateDiskChildren(rootId, "/").isNotEmpty()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: java.io.IOException) {
                        false
                    } catch (_: com.promenar.infinity.domain.storage.ExternalFolderException) {
                        false
                    } catch (_: com.promenar.infinity.data.repository.WorkspaceLifecycleException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }, roomWrites = app.fileOperationRepository)
            val pins = DefaultPinnedFolderStore(
                PreferencesPinPersistence(app.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)),
                locations.observePinnableLocationIds(),
            )
            return DefaultFileManagerServices(locations, operations, pins, DefaultExplorerSearch(operations))
        }
    }
}
