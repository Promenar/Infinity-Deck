package com.promenar.infinity.data.sync.realtime.cas

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.domain.*
import com.promenar.infinity.data.sync.realtime.store.SyncCasObjectEntity
import com.promenar.infinity.data.sync.realtime.store.SyncCasRefEntity
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.recording.RECORDING_MAX_OBJECT_BYTES
import com.promenar.infinity.recording.parseRecordingCasSessionId
import java.io.IOException
import java.io.InputStream
import java.nio.channels.Channels
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SecureDirectoryStream
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

const val DEFAULT_MAX_OBJECT_BYTES = 8L * 1024L * 1024L
internal const val RECORDING_AUDIO_RELATIVE_PATH = "audio.m4a"

internal fun maxObjectBytesForOwner(
    ownerId: String,
    defaultMaxObjectBytes: Long = DEFAULT_MAX_OBJECT_BYTES,
    recordingMaxObjectBytes: Long = RECORDING_MAX_OBJECT_BYTES,
): Long = if (parseRecordingCasSessionId(ownerId) != null) {
    maxOf(defaultMaxObjectBytes, recordingMaxObjectBytes)
} else {
    defaultMaxObjectBytes
}

internal fun validateOwnerRelativePath(ownerId: String, relativePath: String) {
    CasPathPolicy.validateOwner(ownerId)
    CasPathPolicy.validateRelativePath(relativePath)
    if (parseRecordingCasSessionId(ownerId) != null) {
        require(relativePath == RECORDING_AUDIO_RELATIVE_PATH) { "录音同步小对象仅允许 audio.m4a" }
    }
}

enum class CasObjectState(val code: Int) { MISSING(0), TRANSFERRING(1), INSTALLED(2), OVERSIZED(3) }

data class CasObjectStatus(val sha256: String, val byteSize: Long, val state: CasObjectState)

class CasObjectTooLargeException(val maxObjectBytes: Long) : IOException("小对象超过允许体积")

object CasPathPolicy {
    fun validateRelativePath(relativePath: String) {
        require(portablePath(relativePath) && !WorkspaceInternalPaths.containsReservedPath(relativePath)) {
            "小对象相对路径无效或位于保留目录"
        }
    }

    internal fun validateOwner(ownerId: String) {
        require(ownerId.isNotBlank() && ownerId.length <= 1024 && ownerId != "." && ".." !in ownerId &&
            ownerId.none { it == '/' || it == '\\' || it == '\u0000' }) { "小对象所有者标识无效" }
    }
}

private val sha256Pattern = Regex("[0-9a-f]{64}")

private fun requireHash(sha256: String) = require(sha256Pattern.matches(sha256)) { "小对象的摘要格式无效" }

private data class Manifest(val sha256: String, val byteSize: Long, val mimeType: String?, val modifiedAtMs: Long) {
    fun payload() = buildJsonObject {
        put("sha256", sha256)
        put("byteSize", byteSize)
        put("mimeType", mimeType)
        put("modifiedAtMs", modifiedAtMs)
    }

    fun ref(owner: String, path: String) = SyncCasRefEntity(SyncDomain.CAS_MANIFEST.code, owner, path, sha256, byteSize)
}

private fun Mutation.manifest(): Manifest {
    val obj = json().objectValue()
    obj.requireKeys("sha256", "byteSize", "mimeType", "modifiedAtMs")
    val sha256 = obj["sha256"].requiredText()
    val bytes = obj["byteSize"].integerValue()
    requireHash(sha256)
    require(bytes >= 0) { "小对象的体积不能为负数" }
    return Manifest(sha256, bytes, obj["mimeType"].textValue(), obj["modifiedAtMs"].integerValue())
}

class CasManifestDomainApplier(
    private val maxObjectBytes: Long = DEFAULT_MAX_OBJECT_BYTES,
    private val recordingMaxObjectBytes: Long = RECORDING_MAX_OBJECT_BYTES,
) : DomainApplier {
    override val domain = SyncDomain.CAS_MANIFEST

    init {
        require(maxObjectBytes >= 0 && recordingMaxObjectBytes >= 0) { "小对象体积上限无效" }
    }

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        validateOwnerRelativePath(mutation.entityId, mutation.recordKey)
        if (mutation.deletedAtMs == null) mutation.manifest()
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val dao = tx.database.realtimeSyncDao()
        if (mutation.deletedAtMs != null) {
            dao.deleteCasRef(domain.code, mutation.entityId, mutation.recordKey)
        } else {
            val manifest = mutation.manifest()
            val previous = dao.casObject(manifest.sha256)
            checkSize(previous, manifest.byteSize)
            val limit = maxObjectBytesForOwner(mutation.entityId, maxObjectBytes, recordingMaxObjectBytes)
            when {
                manifest.byteSize > limit -> dao.putCasObject(
                    SyncCasObjectEntity(manifest.sha256, manifest.byteSize, CasObjectState.OVERSIZED.code),
                )
                previous == null || previous.state == CasObjectState.OVERSIZED.code -> dao.putCasObject(
                    SyncCasObjectEntity(manifest.sha256, manifest.byteSize, CasObjectState.MISSING.code),
                )
            }
            dao.putCasRef(manifest.ref(mutation.entityId, mutation.recordKey))
        }
        return MergeResult.MERGED
    }
}

private fun checkSize(previous: SyncCasObjectEntity?, size: Long) {
    if (previous != null && previous.byteSize != size) throw IOException("相同小对象摘要对应的体积不一致")
}

class SmallObjectStore(
    private val database: InfinityDatabase,
    private val casRoot: Path,
    private val ownerRootResolver: (ownerId: String) -> Path?,
    val maxObjectBytes: Long = DEFAULT_MAX_OBJECT_BYTES,
    val recordingMaxObjectBytes: Long = RECORDING_MAX_OBJECT_BYTES,
    private val allowRecordingAudioPull: () -> Boolean = { true },
    private val onRecordingMaterialized: (suspend (sessionId: String) -> Unit)? = null,
) {
    private val mutex = Mutex()
    private val dao = database.realtimeSyncDao()

    val maxTransferObjectBytes: Long
        get() = maxOf(maxObjectBytes, recordingMaxObjectBytes)

    init {
        require(maxObjectBytes >= 0 && recordingMaxObjectBytes >= 0) { "小对象体积上限无效" }
    }

    fun resolveSafeTarget(ownerRoot: Path, relativePath: String): Path {
        CasPathPolicy.validateRelativePath(relativePath)
        if (Files.isSymbolicLink(ownerRoot)) throw IOException("小对象根目录为符号链接")
        val realRoot = ownerRoot.toRealPath()
        if (!Files.isDirectory(realRoot, NOFOLLOW_LINKS)) throw IOException("小对象根目录不存在")
        var current = realRoot
        var realParent = realRoot
        val segments = relativePath.split('/')
        for ((index, segment) in segments.withIndex()) {
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) throw IOException("小对象路径包含符号链接")
            if (index != segments.lastIndex && Files.exists(current, NOFOLLOW_LINKS)) {
                if (!Files.isDirectory(current, NOFOLLOW_LINKS)) throw IOException("小对象父路径不是目录")
                realParent = current.toRealPath()
            }
        }
        if (!current.normalize().startsWith(realRoot) || !realParent.startsWith(realRoot)) {
            throw IOException("小对象路径超出工作区")
        }
        return current
    }

    suspend fun ingestLocalFile(ownerId: String, relativePath: String, sourceFile: Path, mimeType: String? = null): Mutation =
        withContext(Dispatchers.IO) {
            validateOwnerRelativePath(ownerId, relativePath)
            ownerRootResolver(ownerId)?.let { root ->
                resolveSafeTarget(root, relativePath)
                val supplied = sourceFile.toAbsolutePath().normalize()
                val owner = root.toAbsolutePath().normalize()
                if (supplied.startsWith(owner)) resolveSafeTarget(root, owner.relativize(supplied).toString())
            }
            if (!Files.isRegularFile(sourceFile, NOFOLLOW_LINKS) || Files.isSymbolicLink(sourceFile)) {
                throw IOException("小对象源须为普通文件")
            }
            val source = sourceFile.toRealPath()
            val size = Files.size(source)
            val ownerLimit = maxObjectBytesForOwner(ownerId, maxObjectBytes, recordingMaxObjectBytes)
            validateSize(size, ownerLimit)
            val modified = Files.getLastModifiedTime(source, NOFOLLOW_LINKS).toMillis()
            mutex.withLock {
                withTemporaryFile { tmp ->
                    val actual = Files.newInputStream(source, NOFOLLOW_LINKS).use { copyAndHash(it, tmp, size, ownerLimit) }
                    if (Files.size(source) != size || Files.getLastModifiedTime(source, NOFOLLOW_LINKS).toMillis() != modified) {
                        throw IOException("小对象源文件在读取期间发生变化")
                    }
                    val manifest = Manifest(actual, size, mimeType, modified)
                    installVerified(tmp, actual, size, manifest.ref(ownerId, relativePath))
                    // 正式版本由操作日志分配。
                    newMutation(DeviceId("0".repeat(64)), SyncDomain.CAS_MANIFEST, ownerId, relativePath, manifest.payload())
                }
            }
        }

    suspend fun installIncomingObject(sha256: String, expectedByteSize: Long, source: InputStream) = withContext(Dispatchers.IO) {
        requireHash(sha256)
        val limit = effectiveLimitForObject(sha256)
        validateSize(expectedByteSize, limit)
        val materializedRecordings = mutableSetOf<String>()
        mutex.withLock {
            withTemporaryFile { tmp ->
                if (copyAndHash(source, tmp, expectedByteSize, limit) != sha256) throw IOException("小对象 SHA-256 校验失败")
                installVerified(tmp, sha256, expectedByteSize)
            }
            materializedRecordings += materializeObject(sha256)
        }
        for (sessionId in materializedRecordings) {
            onRecordingMaterialized?.invoke(sessionId)
        }
    }

    /** 内容先于清单到达时也能补齐工作区文件。 */
    suspend fun materializeInstalledRefs() = withContext(Dispatchers.IO) {
        val materializedRecordings = mutableSetOf<String>()
        mutex.withLock {
            val installed = database.withReadSql(
                """SELECT DISTINCT o.sha256 FROM sync_cas_objects o JOIN sync_cas_refs r ON r.sha256 = o.sha256
                   WHERE o.state = ? AND o.byte_size <= ? ORDER BY o.sha256""",
                arrayOf(CasObjectState.INSTALLED.code, maxTransferObjectBytes),
            ) { rows -> buildList { while (rows.step()) add(rows.getString(0)) } }
            for (sha in installed) materializedRecordings += materializeObject(sha)
        }
        for (sessionId in materializedRecordings) {
            onRecordingMaterialized?.invoke(sessionId)
        }
    }

    suspend fun openObject(sha256: String): InputStream? = withContext(Dispatchers.IO) {
        requireHash(sha256)
        val row = dao.casObject(sha256)
        val limit = effectiveLimitForObject(sha256)
        if (row == null || row.state != CasObjectState.INSTALLED.code || row.byteSize > limit) return@withContext null
        val path = objectPath(sha256)
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.size(path) != row.byteSize) return@withContext null
        Files.newInputStream(path, NOFOLLOW_LINKS)
    }

    suspend fun listMissingObjects(): List<SyncCasObjectEntity> {
        val pullRecordingAudio = allowRecordingAudioPull()
        return dao.missingCasObjects().filter { obj ->
            val refs = dao.casRefsForObject(obj.sha256)
            if (refs.isEmpty()) {
                obj.byteSize <= maxObjectBytes
            } else {
                refs.any { ref ->
                    val isRecording = parseRecordingCasSessionId(ref.ownerId) != null
                    if (isRecording && !pullRecordingAudio) return@any false
                    obj.byteSize <= maxObjectBytesForOwner(ref.ownerId, maxObjectBytes, recordingMaxObjectBytes)
                }
            }
        }
    }

    suspend fun queryRefStatus(ownerId: String, relativePath: String): CasObjectState? =
        queryRefObjectStatus(ownerId, relativePath)?.state

    suspend fun queryRefObjectStatus(ownerId: String, relativePath: String): CasObjectStatus? {
        validateOwnerRelativePath(ownerId, relativePath)
        val limit = maxObjectBytesForOwner(ownerId, maxObjectBytes, recordingMaxObjectBytes)
        return database.withReadSql(
            """SELECT r.sha256, r.byte_size, o.state FROM sync_cas_refs r LEFT JOIN sync_cas_objects o ON o.sha256 = r.sha256
               WHERE r.domain = ? AND r.owner_id = ? AND r.relative_path = ?""",
            arrayOf(SyncDomain.CAS_MANIFEST.code, ownerId, relativePath),
        ) { rows ->
            if (!rows.step()) null else {
                val size = rows.getLong(1)
                val state = if (size > limit) CasObjectState.OVERSIZED
                    else CasObjectState.entries.firstOrNull { it.code == rows.getInt(2) } ?: CasObjectState.MISSING
                CasObjectStatus(rows.getString(0), size, state)
            }
        }
    }

    private suspend fun effectiveLimitForObject(sha256: String): Long =
        dao.casRefsForObject(sha256)
            .maxOfOrNull { maxObjectBytesForOwner(it.ownerId, maxObjectBytes, recordingMaxObjectBytes) }
            ?: maxObjectBytes

    private fun validateSize(size: Long, limit: Long = maxObjectBytes) {
        if (size < 0) throw IOException("小对象的体积不能为负数")
        if (size > limit) throw CasObjectTooLargeException(limit)
    }

    private suspend fun <T> withTemporaryFile(block: suspend (Path) -> T): T {
        val dir = privateDirectory("tmp")
        val path = Files.createTempFile(dir, "object-", ".tmp")
        try {
            return block(path)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    private suspend fun copyAndHash(source: InputStream, temp: Path, expected: Long, limit: Long = maxObjectBytes): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        Files.newOutputStream(temp, WRITE, NOFOLLOW_LINKS).use { output ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val requested = minOf(buf.size.toLong(), expected - count + if (expected == Long.MAX_VALUE) 0 else 1)
                val read = if (requested == 0L) {
                    if (source.read() < 0) -1 else throw IOException("小对象读取体积超过声明值")
                } else source.read(buf, 0, requested.toInt())
                if (read < 0) break
                if (read == 0) throw IOException("小对象输入流未返回有效数据")
                if (read.toLong() > expected - count) {
                    if (expected == limit) throw CasObjectTooLargeException(limit)
                    throw IOException("小对象读取体积超过声明值")
                }
                count += read
                digest.update(buf, 0, read)
                output.write(buf, 0, read)
            }
        }
        if (count != expected) throw IOException("小对象输入流已截断")
        return digestHex(digest.digest())
    }

    private suspend fun installVerified(tmp: Path, sha: String, size: Long, ref: SyncCasRefEntity? = null) =
        database.runInDatabaseTransaction {
            checkSize(dao.casObject(sha), size)
            val destination = privateDirectory("objects/${sha.take(2)}").resolve(sha)
            if (Files.isSymbolicLink(destination)) throw IOException("小对象库目标为符号链接")
            Files.move(tmp, destination, ATOMIC_MOVE, REPLACE_EXISTING)
            dao.putCasObject(SyncCasObjectEntity(sha, size, CasObjectState.INSTALLED.code))
            if (ref != null) dao.putCasRef(ref)
        }

    private suspend fun materializeObject(sha: String): Set<String> {
        val source = objectPath(sha)
        if (!Files.isRegularFile(source, NOFOLLOW_LINKS)) throw IOException("小对象库缺少已安装文件")
        val materializedRecordings = mutableSetOf<String>()
        for (ref in dao.casRefsForObject(sha)) {
            if (ref.domain != SyncDomain.CAS_MANIFEST.code) continue
            val recordingSessionId = parseRecordingCasSessionId(ref.ownerId)
            if (recordingSessionId != null && !allowRecordingAudioPull()) continue
            val limit = maxObjectBytesForOwner(ref.ownerId, maxObjectBytes, recordingMaxObjectBytes)
            if (ref.byteSize > limit) continue
            validateOwnerRelativePath(ref.ownerId, ref.relativePath)
            val root = ownerRootResolver(ref.ownerId) ?: continue
            val target = resolveSafeTarget(root, ref.relativePath)
            val canonicalRoot = root.toRealPath()
            createSafeDirectories(canonicalRoot, target.parent)
            var wrote = false
            database.runInDatabaseTransaction {
                // 避免旧对象在清单更新后覆盖当前引用。
                if (ref !in dao.casRefs(ref.domain, ref.ownerId)) return@runInDatabaseTransaction
                val checked = resolveSafeTarget(root, ref.relativePath)
                if (checked != target) throw IOException("小对象工作区在安装期间发生变化")
                if (Files.isRegularFile(target, NOFOLLOW_LINKS) && Files.size(target) == ref.byteSize &&
                    Files.isSameFile(source, target)) return@runInDatabaseTransaction
                materializeFile(canonicalRoot, root, ref.relativePath, source, target)
                wrote = true
            }
            if (wrote && recordingSessionId != null) materializedRecordings += recordingSessionId
        }
        return materializedRecordings
    }

    private fun materializeFile(realRoot: Path, root: Path, relative: String, source: Path, target: Path) {
        Files.newDirectoryStream(realRoot).use { stream ->
            if (stream is SecureDirectoryStream<Path>) {
                materializeSecure(stream, realRoot.relativize(target), 0, source)
                return
            }
        }
        // 平台文件系统缺少目录描述符接口时，在私有目录内同时复核路径和父目录身份。
        val fileKey = Files.readAttributes(target.parent, BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey()
        val temp = Files.createTempFile(target.parent, ".sync-", ".tmp")
        try {
            Files.newInputStream(source, NOFOLLOW_LINKS).use { input ->
                Files.newOutputStream(temp, WRITE, NOFOLLOW_LINKS).use { output -> input.copyTo(output) }
            }
            if (resolveSafeTarget(root, relative) != target ||
                Files.readAttributes(target.parent, BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey() != fileKey) {
                throw IOException("小对象目标目录在安装期间发生变化")
            }
            Files.move(temp, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun materializeSecure(directory: SecureDirectoryStream<Path>, relative: Path, index: Int, source: Path) {
        val name = relative.getName(index)
        if (index + 1 < relative.nameCount) {
            directory.newDirectoryStream(name, NOFOLLOW_LINKS).use { materializeSecure(it, relative, index + 1, source) }
            return
        }
        val temp = name.resolveSibling(".sync-${UUID.randomUUID()}.tmp")
        directory.newByteChannel(temp, setOf(CREATE_NEW, WRITE, NOFOLLOW_LINKS)).use { channel ->
            try {
                Files.newInputStream(source, NOFOLLOW_LINKS).use { it.copyTo(Channels.newOutputStream(channel)) }
                val attrs = try {
                    directory.getFileAttributeView(name, BasicFileAttributeView::class.java, NOFOLLOW_LINKS).readAttributes()
                } catch (_: java.nio.file.NoSuchFileException) {
                    null
                }
                if (attrs?.isSymbolicLink == true) throw IOException("小对象目标为符号链接")
                directory.move(temp, directory, name)
            } finally {
                try {
                    directory.deleteFile(temp)
                } catch (_: java.nio.file.NoSuchFileException) {
                    // 已原子替换目标。
                }
            }
        }
    }

    private fun objectPath(sha: String): Path = resolveSafeTarget(casRoot, "objects/${sha.take(2)}/$sha")

    private fun privateDirectory(relative: String): Path {
        Files.createDirectories(casRoot)
        val path = resolveSafeTarget(casRoot, relative)
        createSafeDirectories(casRoot.toRealPath(), path)
        return path
    }

    private fun createSafeDirectories(realRoot: Path, path: Path) {
        var directory = realRoot
        for (name in realRoot.relativize(path)) {
            directory = directory.resolve(name)
            try {
                Files.createDirectory(directory)
            } catch (_: FileAlreadyExistsException) {
                // 下一步验证既有节点。
            }
            if (!Files.isDirectory(directory, NOFOLLOW_LINKS) || Files.isSymbolicLink(directory) ||
                !directory.toRealPath().startsWith(realRoot)) throw IOException("小对象目录不安全")
        }
    }
}
