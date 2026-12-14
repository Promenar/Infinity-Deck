package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.domain.ENTITY_META
import com.promenar.infinity.data.sync.realtime.domain.LEGACY_SESSION_ROOT_COLUMN
import com.promenar.infinity.data.sync.realtime.domain.LEGACY_SESSION_ROOT_PROPERTY
import com.promenar.infinity.data.sync.realtime.domain.parseSyncJson
import com.promenar.infinity.data.sync.realtime.store.MAX_SYNC_PAYLOAD_BYTES
import com.promenar.infinity.data.sync.realtime.store.readSyncBlob
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** 启动时只撤销可证实来自旧版同步且从未在本机认领的根引用。 */
internal class LegacyRealtimeSessionRootRepair(
    private val database: InfinityDatabase,
    private val workspaceParents: List<Path>,
    private val localDeviceId: () -> DeviceId?,
    private val extraSessionDirectories: Map<String, Path> = emptyMap(),
    private val recordDiagnostic: (String, Map<String, Any?>) -> Unit = AppDiagnostics::record,
) {
    suspend fun recover() = withContext(Dispatchers.IO) {
        val repaired = database.runInDatabaseTransaction {
            val candidates = candidates()
            if (candidates.isEmpty()) return@runInDatabaseTransaction 0
            val device = try {
                localDeviceId()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            } ?: return@runInDatabaseTransaction 0
            val journal = database.workspaceMutationDao().getUnfinished()
            val files = database.fileEntryDao()
            val sessions = database.sessionDao()
            val sync = database.realtimeSyncDao()
            val workspaces = database.workspaceDao()
            var count = 0
            for ((session, root) in candidates) {
                if (files.hasAnyStateForRootReference(root) ||
                    files.countOtherSessionsForRoot(root, session) != 0 ||
                    sync.workspaceBinding(session) != null ||
                    workspaces.getByLocation("branch_shared", root) != null ||
                    !hasRemoteRootEvidence(session, root, device) ||
                    journal.any { it.mayReference(session, root) } ||
                    !noLocalDirectory(session, root)
                ) continue
                count += sessions.clearUnclaimedWorkspaceRoot(session, root)
            }
            count
        }
        repeat(repaired) {
            recordDiagnostic("realtime_sync.event", mapOf(
                "action" to "清除旧版同步私有根引用", "outcome" to "成功",
            ))
        }
    }

    private suspend fun candidates(): List<Pair<String, String>> = database.withReadSql(
        "SELECT id, workspace_root_uuid FROM sessions WHERE workspace_root_uuid IS NOT NULL AND workspace_path IS NULL",
        emptyArray(),
    ) { rows ->
        buildList { while (rows.step()) add(rows.getString(0) to rows.getString(1)) }
    }

    private suspend fun hasRemoteRootEvidence(session: String, root: String, device: DeviceId): Boolean {
        val evidence = database.withReadSql(
            """SELECT rowid, record_key, writer_id, length(payload) FROM sync_records
                WHERE lane = ? AND domain = ? AND entity_id = ? AND writer_id != ? AND record_key IN (?, ?)""".trimIndent(),
            arrayOf(SyncLane.DATA.code, SyncDomain.SESSION.code, session, device.value, LEGACY_SESSION_ROOT_COLUMN, ENTITY_META),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    if (runCatching { DeviceId(rows.getString(2)) }.isSuccess) {
                        add(RootEvidence(rows.getLong(0), rows.getString(1), rows.getInt(3)))
                    }
                }
            }
        }
        return evidence.any { row ->
            if (row.size !in 1..MAX_SYNC_PAYLOAD_BYTES) return@any false
            val bytes = try {
                database.readSyncBlob("sync_records", row.rowId, row.size, MAX_SYNC_PAYLOAD_BYTES)
            } catch (_: IOException) {
                return@any false
            }
            val payload = runCatching { parseSyncJson(bytes) }.getOrNull()
            val claimed = if (row.key == ENTITY_META) {
                val meta = payload as? JsonObject ?: return@any false
                if (meta.containsKey("id") && meta["id"] != JsonPrimitive(session)) return@any false
                if ((meta["agentId"] as? JsonPrimitive)?.isString != true ||
                    (meta["createdAt"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull == null
                ) return@any false
                meta[LEGACY_SESSION_ROOT_PROPERTY]
            } else payload
            claimed == JsonPrimitive(root)
        }
    }

    private fun WorkspaceMutationEntity.mayReference(session: String, root: String): Boolean {
        if (workspaceRootUuid == root || Sha256Utils.hash(payload) != payloadDigest) return true
        val payload = (WorkspaceMutationPayloadCodec.decode(payloadVersion, this.payload)
            as? WorkspaceMutationPayloadResult.Valid)?.payload ?: return true
        return payload.databaseTargetUuid == session || payload.databaseTargetUuid == root
    }

    private fun noLocalDirectory(session: String, root: String): Boolean {
        if (!session.safePathSegment() || !root.safePathSegment() || workspaceParents.isEmpty()) return false
        val names = setOf(session, Sha256Utils.hash(session), root, Sha256Utils.hash(root))
        val parentsAbsent = workspaceParents.all { parent ->
            val appDirectory = parent.parent ?: return@all false
            names.all candidate@{ name ->
                val path = try {
                    parent.resolve(name)
                } catch (_: InvalidPathException) {
                    return@candidate false
                }
                isDefinitelyAbsent(path, appDirectory)
            }
        }
        return parentsAbsent && (extraSessionDirectories[session]?.let { path ->
            val appDirectory = path.parent ?: return@let false
            isDefinitelyAbsent(path, appDirectory)
        } ?: true)
    }

    private fun String.safePathSegment() =
        isNotBlank() && this != "." && this != ".." && none { it == '/' || it == '\\' || it == '\u0000' }

    private fun isDefinitelyAbsent(path: Path, appDirectory: Path): Boolean {
        if (!path.isAbsolute || path.normalize() != path) return false
        var current = path.root
        try {
            // 只把逐级核验后的 ENOENT 当作不存在。符号链接、非目录父级和访问错误都保留原引用。
            for (component in path) {
                current = current.resolve(component)
                if (!Files.readAttributes(current, BasicFileAttributes::class.java, NOFOLLOW_LINKS).isDirectory) return false
            }
        } catch (_: NoSuchFileException) {
            // 应用沙箱本身也不可达时，无法确认工作区目录确实不存在。
            return current != appDirectory && current.startsWith(appDirectory)
        } catch (_: IOException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        return false
    }

    private data class RootEvidence(val rowId: Long, val key: String, val size: Int)
}
