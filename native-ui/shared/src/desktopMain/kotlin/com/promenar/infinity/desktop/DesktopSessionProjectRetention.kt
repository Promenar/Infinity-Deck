package com.promenar.infinity.desktop

import com.promenar.infinity.data.backup.DesktopRestoreFileOps
import com.promenar.infinity.data.backup.FileRestoreJournal
import com.promenar.infinity.data.files.ResourceFileOperations
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.session.SessionDeletionTarget
import com.promenar.infinity.data.session.verifyPlatformSessionWorkspaceIdentity
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.PrivateWorkspaceFileRetention
import com.promenar.infinity.data.workspace.RetainedSessionWorkspace
import com.promenar.infinity.domain.files.FileRef
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 复制到专用暂存目录，Room 提交项目登记后才发布物理目录。 */
internal class DesktopSessionProjectRetention(
    private val database: InfinityDatabase,
    private val projectsRoot: File,
) {
    private val operations = ResourceFileOperations(database)

    @Serializable
    private data class Receipt(
        val stage: String,
        val stageIdentity: String,
        val projectId: String? = null,
        val projectName: String? = null,
        val projectIdentity: String? = null,
    )

    suspend fun prepare(target: SessionDeletionTarget, title: String): RetainedSessionWorkspace? {
        verifyPlatformSessionWorkspaceIdentity(target.physicalRoot, target.rootIdentity)
        val projects = DesktopWorkspaceAccess.root(Files.createDirectories(projectsRoot.toPath()).toString()).toPath()
        val stageName = PREFIX + UUID.randomUUID()
        DesktopRestoreFileOps.createTransactionRoot(projects, stageName)
        val stage = projects.resolve(stageName)
        val preparing = Receipt(stageName, PersistentFileIdentity.read(stage))
        val scope = FileRef("session:${target.sessionId}", "/")
        val operation = operations.begin(TYPE, scope, scope, target.sessionId, Json.encodeToString(preparing))
        try {
            val copy = PrivateWorkspaceFileRetention(stage.toFile(), database.workspaceDao()).prepare(target.physicalRoot, title)
            if (copy == null) {
                finish(operation, preparing, committed = false)
                return null
            }
            val directory = Files.newDirectoryStream(stage).use { it.single() }
            val staged = preparing.copy(
                projectId = copy.workspaceId, projectName = directory.fileName.toString(),
                projectIdentity = PersistentFileIdentity.read(directory),
            )
            operations.phase(operation, "prepared", Json.encodeToString(staged))
            return RetainedSessionWorkspace(
                workspaceId = copy.workspaceId,
                displayName = copy.displayName,
                rollback = {
                    if (!operations.isCommitted(operation)) finish(operation, staged, committed = false)
                },
                register = {
                    check(Files.notExists(projects.resolve(checkNotNull(staged.projectName)), NOFOLLOW_LINKS)) { "保留目录目标已存在" }
                    copy.register()
                    operations.phase(operation, "committed")
                },
                afterCommit = { if (operations.isCommitted(operation)) finish(operation, staged, committed = true) },
            )
        } catch (failure: Throwable) {
            runCatching { finish(operation, preparing, committed = false) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    suspend fun recover(sessionId: String? = null) {
        val pending = database.withReadSql(
            "SELECT operation_id, phase, payload_json FROM resource_file_ops WHERE op_type = ? AND (? IS NULL OR session_id = ?)",
            arrayOf<Any?>(TYPE, sessionId, sessionId),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    add(Triple(rows.getString(0), rows.getString(1), Json.decodeFromString<Receipt>(rows.getString(2))))
                }
            }
        }
        for ((operation, phase, receipt) in pending) {
            check(phase == "prepared" || phase == "committed") { "项目晋升日志阶段无效" }
            finish(operation, receipt, committed = phase == "committed")
        }
    }

    private suspend fun finish(operation: String, receipt: Receipt, committed: Boolean) {
        check(receipt.stage.startsWith(PREFIX))
        UUID.fromString(receipt.stage.removePrefix(PREFIX))
        val projects = DesktopWorkspaceAccess.root(projectsRoot.path).toPath()
        val stage = projects.resolve(receipt.stage)
        if (committed) {
            val registered = database.workspaceDao().getById(checkNotNull(receipt.projectId))
            val name = checkNotNull(receipt.projectName)
            check(registered != null && registered.kind == WorkspaceEntity.KIND_PROJECT && registered.location == name &&
                name.startsWith("session-") && WorkspaceEntity.isValidLocation(WorkspaceEntity.KIND_PROJECT, name)) {
                "项目晋升日志与已登记项目不一致"
            }
            val identity = checkNotNull(receipt.projectIdentity)
            val destination = projects.resolve(name)
            if (Files.notExists(destination, NOFOLLOW_LINKS)) {
                verifyPlatformSessionWorkspaceIdentity(stage, receipt.stageIdentity)
                verifyPlatformSessionWorkspaceIdentity(stage.resolve(name), identity)
                Files.move(stage.resolve(name), destination)
                FileRestoreJournal.syncDirectory(stage)
                FileRestoreJournal.syncDirectory(projects)
            }
            verifyPlatformSessionWorkspaceIdentity(destination, identity)
            check(Files.notExists(stage.resolve(name), NOFOLLOW_LINKS)) { "项目晋升同时保留源和目标" }
        }
        if (!Files.notExists(stage, NOFOLLOW_LINKS)) {
            verifyPlatformSessionWorkspaceIdentity(stage, receipt.stageIdentity)
            DesktopRestoreFileOps.deleteTree(projects, receipt.stage, receipt.stageIdentity, marker = null,
                expectedInventory = if (committed) emptySet() else null)
        }
        operations.finish(operation)
    }

    private companion object {
        const val TYPE = "desktop_session_project_retention"
        const val PREFIX = ".infinity_session_project_"
    }
}
