package com.promenar.infinity.data.canvas

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** 元数据为发布点，源码在元数据发布前写入；同一应用统一使用一个实例。 */
class FileCanvasStore(
    private val root: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxVersions: Int = 10,
    private val maxSourceBytes: Int = 1_048_576,
    private val workspaceFiles: CanvasWorkspaceFiles? = null,
) : CanvasStore {
    init {
        require(maxVersions > 0)
        require(maxSourceBytes > 0)
    }

    private val sessionLocks = ConcurrentHashMap<String, Mutex>()
    private val states = ConcurrentHashMap<String, MutableStateFlow<List<CanvasMetadata>>>()
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private data class PreviewKey(val sessionId: String, val id: String, val version: Int)
    private val previews = LinkedHashMap<PreviewKey, CanvasPreviewSnapshot>(16, 0.75f, true)
    private var previewChars = 0

    override fun observe(sessionId: String): Flow<List<CanvasMetadata>> = flow {
        emitAll(locked(sessionId) { load(sessionId) })
    }

    override suspend fun list(sessionId: String): List<CanvasMetadata> =
        locked(sessionId) { load(sessionId).value.map { presentMetadata(sessionId, it) } }

    override fun cachedMetadata(sessionId: String): List<CanvasMetadata>? = states[sessionId]?.value

    override suspend fun create(
        sessionId: String,
        title: String,
        html: String,
        createdByMessageId: String,
    ): CanvasDocument = locked(sessionId) {
        ensureActive(sessionId)
        validateTitle(title)
        invalidIf(createdByMessageId.isBlank(), "创建画布需要有效的消息 ID。")
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
        validateSource(html)
        val state = load(sessionId)
        val now = System.currentTimeMillis()
        val metadata = CanvasMetadata(UUID.randomUUID().toString(), title.trim(), now, now, 1, createdByMessageId, listOf(1))
        val dir = canvasDirectory(sessionId, metadata.id)
        try {
            publish(dir, metadata, html)
        } catch (failure: Exception) {
            dir.deleteRecursively()
            throw failure
        }
        state.value = sorted(state.value + metadata)
        presentDocument(sessionId, writeToWorkspace(sessionId, CanvasDocument(metadata, html, 1)))
    }

    override suspend fun update(
        sessionId: String,
        id: String,
        html: String?,
        patches: List<CanvasPatch>?,
        expectedVersion: Int?,
    ): CanvasDocument = locked(sessionId) {
        ensureActive(sessionId)
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
        validateId(id)
        invalidIf((html == null) == (patches == null), "html 与 patches 必须且只能提供其中一种。")
        invalidIf(expectedVersion != null && expectedVersion < 1, "expected_version 必须是正整数。")
        val state = load(sessionId)
        val synced = syncLocked(sessionId, id) ?: throw CanvasException("NOT_FOUND", "本会话中不存在该画布。")
        val current = synced.metadata
        if (current.kind == CanvasKind.PROTOTYPE) throw CanvasException("IS_PROTOTYPE", "原型请使用原型更新方式。")
        if (expectedVersion != null && current.currentVersion != expectedVersion) {
            throw CanvasException("VERSION_CONFLICT", "画布当前为第 ${current.currentVersion} 版，与 expected_version 不一致。")
        }
        invalidIf(current.currentVersion == Int.MAX_VALUE, "画布版本号已达到上限。")
        val nextHtml = html ?: applyPatches(synced.html, patches!!)
        validateSource(nextHtml)
        val nextVersion = current.currentVersion + 1
        val metadata = current.copy(
            updatedAt = maxOf(current.updatedAt, System.currentTimeMillis()),
            currentVersion = nextVersion,
            workspaceSync = CanvasWorkspaceSync.NOT_WRITTEN,
            versions = (current.versions + nextVersion).takeLast(maxVersions),
            versionSources = current.versionSources.filterKeys { it in (current.versions + nextVersion).takeLast(maxVersions) } + (nextVersion to CanvasVersionSource.CANVAS),
        )
        val dir = canvasDirectory(sessionId, id)
        publish(dir, metadata, nextHtml)
        replaceMetadata(sessionId, state, metadata)
        // 清理失败不撤销已发布版本；下次更新会再次回收不在版本清单里的源码。
        dir.listFiles().orEmpty().filter { file ->
            file.extension == "html" && file.nameWithoutExtension.toIntOrNull() !in metadata.versions
        }.forEach { it.delete() }
        presentDocument(sessionId, writeToWorkspace(sessionId, CanvasDocument(metadata, nextHtml, nextVersion)))
    }

    override suspend fun read(sessionId: String, id: String, version: Int?): CanvasDocument? = locked(sessionId) {
        validateId(id)
        invalidIf(version != null && version < 1, "version 必须是正整数。")
        val metadata = load(sessionId).value.find { it.id == id } ?: return@locked null
        val selected = version ?: metadata.currentVersion
        if (selected !in metadata.versions) return@locked null
        val dir = canvasDirectory(sessionId, id)
        if (metadata.kind == CanvasKind.PROTOTYPE) return@locked readPrototype(dir, metadata, selected)
        val source = child(dir, "$selected.html")
        if (!source.isFile) return@locked null
        CanvasDocument(presentMetadata(sessionId, metadata), readSource(dir, selected), selected)
    }

    override suspend fun readPreviewHtml(sessionId: String, id: String, version: Int?): CanvasPreviewSnapshot? = locked(sessionId) {
        validateId(id)
        invalidIf(version != null && version < 1, "version 必须是正整数。")
        val loaded = cachedMetadata(sessionId)?.find { it.id == id }
        cachedPreview(sessionId, id, version, loaded)?.let { snapshot ->
            return@locked snapshot.copy(metadata = presentMetadata(sessionId, loaded ?: snapshot.metadata))
        }

        // 冷启动只恢复目标画布的元数据，避免触发会话完整索引的多屏校验。
        val metadata = loaded ?: run {
            if (tombstone(sessionId).exists()) return@locked null
            readMetadata(canvasDirectory(sessionId, id)) ?: return@locked null
        }
        val selected = version ?: metadata.currentVersion
        if (selected !in metadata.versions) return@locked null
        val dir = canvasDirectory(sessionId, id)
        val html = when (metadata.kind) {
            CanvasKind.PAGE -> {
                if (!child(dir, "$selected.html").isFile) return@locked null
                readSource(dir, selected)
            }
            CanvasKind.PROTOTYPE -> readPrototypePreview(child(dir, selected.toString()))
        }
        val snapshot = CanvasPreviewSnapshot(metadata, html, selected, canvasContentSha256(html))
        cachePreview(PreviewKey(sessionId, id, selected), snapshot)
        snapshot.copy(metadata = presentMetadata(sessionId, metadata))
    }

    private fun cachedPreview(
        sessionId: String, id: String, version: Int?, metadata: CanvasMetadata?,
    ): CanvasPreviewSnapshot? = synchronized(previews) {
        val selected = version ?: metadata?.currentVersion
        if (metadata != null && selected != null && selected !in metadata.versions) return@synchronized null
        val key = if (selected != null) PreviewKey(sessionId, id, selected) else {
            previews.entries.firstOrNull { (key, snapshot) ->
                key.sessionId == sessionId && key.id == id && snapshot.version == snapshot.metadata.currentVersion
            }?.key ?: return@synchronized null
        }
        previews[key]?.takeIf { snapshot ->
            metadata == null || (snapshot.metadata.updatedAt == metadata.updatedAt &&
                snapshot.metadata.currentVersion == metadata.currentVersion)
        }
    }

    private fun cachePreview(key: PreviewKey, snapshot: CanvasPreviewSnapshot) = synchronized(previews) {
        if (snapshot.html.length > MAX_PREVIEW_CHARS) return@synchronized
        previewChars += snapshot.html.length - (previews.put(key, snapshot)?.html?.length ?: 0)
        val oldest = previews.values.iterator()
        while (previews.size > MAX_PREVIEW_ENTRIES || previewChars > MAX_PREVIEW_CHARS) {
            previewChars -= oldest.next().html.length
            oldest.remove()
        }
    }

    private fun invalidatePreviews(sessionId: String, id: String? = null) = synchronized(previews) {
        val entries = previews.entries.iterator()
        while (entries.hasNext()) {
            val (key, snapshot) = entries.next()
            if (key.sessionId == sessionId && (id == null || key.id == id)) {
                previewChars -= snapshot.html.length
                entries.remove()
            }
        }
    }

    override suspend fun syncFromWorkspace(sessionId: String, id: String): CanvasDocument? = locked(sessionId) {
        validateId(id)
        syncLocked(sessionId, id)?.let { presentDocument(sessionId, it) }
    }

    private suspend fun presentMetadata(sessionId: String, metadata: CanvasMetadata): CanvasMetadata {
        val path = metadata.workspacePath ?: return metadata
        val destination = metadata.workspaceDestination ?: return metadata
        val presented = workspaceFiles?.defaultPath(sessionId, path, destination) ?: return metadata
        return metadata.copy(workspacePath = presented)
    }

    private suspend fun presentDocument(sessionId: String, document: CanvasDocument): CanvasDocument =
        document.copy(metadata = presentMetadata(sessionId, document.metadata))

    override suspend fun createPrototype(sessionId: String, title: String, screens: List<CanvasScreenSource>, createdByMessageId: String): CanvasDocument = locked(sessionId) {
        ensureActive(sessionId)
        validateTitle(title)
        invalidIf(createdByMessageId.isBlank(), "创建原型需要有效的消息 ID。")
        validateScreens(screens)
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
        val state = load(sessionId)
        val now = System.currentTimeMillis()
        val metadata = CanvasMetadata(UUID.randomUUID().toString(), title.trim(), now, now, 1, createdByMessageId, listOf(1), kind = CanvasKind.PROTOTYPE, screens = screens.map { CanvasScreen(it.id, it.title) })
        val dir = canvasDirectory(sessionId, metadata.id)
        try { publishPrototype(dir, metadata, screens) } catch (failure: Exception) { dir.deleteRecursively(); throw failure }
        state.value = sorted(state.value + metadata)
        CanvasDocument(metadata, screens.first().html, 1, screens)
    }

    override suspend fun updatePrototype(sessionId: String, id: String, update: PrototypeUpdate, expectedVersion: Int?): CanvasDocument = locked(sessionId) {
        ensureActive(sessionId)
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
        validateId(id)
        invalidIf(expectedVersion != null && expectedVersion < 1, "expected_version 必须是正整数。")
        val state = load(sessionId)
        val current = state.value.find { it.id == id } ?: throw CanvasException("NOT_FOUND", "本会话中不存在该画布。")
        if (current.kind != CanvasKind.PROTOTYPE) throw CanvasException("NOT_PROTOTYPE", "页面请使用页面更新方式。")
        if (expectedVersion != null && expectedVersion != current.currentVersion) throw CanvasException("VERSION_CONFLICT", "原型版本与 expected_version 不一致。")
        invalidIf(current.currentVersion == Int.MAX_VALUE, "画布版本号已达到上限。")
        val dir = canvasDirectory(sessionId, id)
        val existing = readPrototype(dir, current, current.currentVersion).screens
        val screens = when (update) {
            is PrototypeUpdate.ReplaceAll -> update.screens
            is PrototypeUpdate.EditScreen -> {
                invalidIf(update.html != null && update.patches != null, "html 与 patches 不能同时提供。")
                invalidIf(update.html == null && update.patches == null && update.title == null, "请提供 html、patches 或 screen_title。")
                invalidIf(existing.none { it.id == update.screenId }, "找不到指定屏幕 ID。")
                existing.map { screen -> if (screen.id != update.screenId) screen else screen.copy(
                    title = update.title ?: screen.title,
                    html = update.html ?: update.patches?.let { applyPatches(screen.html, it) } ?: screen.html,
                ) }
            }
        }
        validateScreens(screens)
        val next = current.currentVersion + 1
        val versions = (current.versions + next).takeLast(maxVersions)
        val metadata = current.copy(updatedAt = maxOf(current.updatedAt, System.currentTimeMillis()), currentVersion = next,
            versions = versions, screens = screens.map { CanvasScreen(it.id, it.title) },
            versionSources = current.versionSources.filterKeys { it in versions } + (next to CanvasVersionSource.CANVAS))
        publishPrototype(dir, metadata, screens)
        replaceMetadata(sessionId, state, metadata)
        dir.listFiles().orEmpty().filter { it.isDirectory && it.name.toIntOrNull()?.let { v -> v !in versions } == true }.forEach { it.deleteRecursively() }
        CanvasDocument(metadata, screens.first().html, next, screens)
    }

    private fun validateScreens(screens: List<CanvasScreenSource>) {
        invalidIf(screens.size !in 1..12, "原型需要 1 到 12 屏。")
        invalidIf(screens.any { !CanvasScreenLinks.ID_PATTERN.matches(it.id) || it.title.isBlank() || it.title.length > 40 }, "屏幕 ID 或标题无效。")
        invalidIf(screens.map { it.id }.distinct().size != screens.size, "屏幕 ID 不能重复。")
        screens.forEach { validateSource(it.html) }
        if (screens.sumOf { it.html.toByteArray(Charsets.UTF_8).size.toLong() } > 4L * 1024 * 1024) throw CanvasException("SOURCE_TOO_LARGE", "原型全部屏幕源码合计不能超过 4 MiB。")
    }

    private fun publishPrototype(dir: File, metadata: CanvasMetadata, screens: List<CanvasScreenSource>) {
        validateScreens(screens)
        ensureDirectory(dir)
        val versionDir = child(dir, metadata.currentVersion.toString())
        var published = false
        try {
            ensureDirectory(versionDir)
            screens.forEach { writeAtomic(child(versionDir, "${it.id}.html"), it.html.toByteArray(Charsets.UTF_8)) }
            writeAtomic(child(versionDir, "screens.json"), json.encodeToString(screens.map { CanvasScreen(it.id, it.title) }).toByteArray(Charsets.UTF_8))
            writeAtomic(child(dir, "metadata.json"), metadataBytes(metadata, null))
            published = true
        } finally { if (!published) versionDir.deleteRecursively() }
    }

    private fun readPrototype(dir: File, metadata: CanvasMetadata, version: Int): CanvasDocument {
        val versionDir = child(dir, version.toString())
        val screens = readScreenManifest(versionDir).map {
            CanvasScreenSource(it.id, it.title, prototypeSource(versionDir, it).readText(Charsets.UTF_8))
        }
        validateScreens(screens)
        return CanvasDocument(metadata, screens.first().html, version, screens)
    }

    private fun readScreenManifest(versionDir: File): List<CanvasScreen> {
        val manifest = child(versionDir, "screens.json")
        if (!manifest.isFile || manifest.length() > MAX_METADATA_BYTES) throw CanvasException("STORAGE_ERROR", "原型屏幕清单缺失或损坏。")
        return json.decodeFromString(manifest.readText(Charsets.UTF_8))
    }

    private fun prototypeSource(versionDir: File, screen: CanvasScreen): File {
        if (!CanvasScreenLinks.ID_PATTERN.matches(screen.id)) throw CanvasException("STORAGE_ERROR", "原型屏幕 ID 无效。")
        val file = child(versionDir, "${screen.id}.html")
        if (!file.isFile || file.length() > maxSourceBytes) throw CanvasException("STORAGE_ERROR", "原型源码缺失或超限。")
        return file
    }

    private fun readPrototypePreview(versionDir: File): String {
        val screens = try {
            readScreenManifest(versionDir)
        } catch (_: SerializationException) {
            throw CanvasException("STORAGE_ERROR", "原型屏幕清单损坏。")
        }
        if (screens.size !in 1..12) throw CanvasException("STORAGE_ERROR", "原型屏幕清单数量无效。")
        val first = screens.first()
        if (first.title.isBlank() || first.title.length > 40) throw CanvasException("STORAGE_ERROR", "原型首屏标题无效。")
        val bytes = prototypeSource(versionDir, first).readBytes()
        if (bytes.size > maxSourceBytes) throw CanvasException("STORAGE_ERROR", "原型首屏源码超限。")
        return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    }

    override suspend fun deleteSession(sessionId: String) = locked(sessionId) {
        val dir = sessionDirectory(sessionId)
        val marker = tombstone(sessionId)
        if (!marker.exists()) writeAtomic(marker, byteArrayOf(1))
        invalidatePreviews(sessionId)
        states.getOrPut(sessionId) { MutableStateFlow(emptyList()) }.value = emptyList()
        if (dir.exists() && !dir.deleteRecursively()) throw CanvasException("STORAGE_ERROR", "会话画布已停用，但文件清理失败，请重试删除。")
        Unit
    }

    override suspend fun copySession(sourceSessionId: String, targetSessionId: String, messageIdMap: Map<String, String>) = locked(sourceSessionId, targetSessionId) {
        ensureActive(targetSessionId)
        val target = sessionDirectory(targetSessionId)
        if (target.exists() || sourceSessionId == targetSessionId) {
            throw CanvasException("SESSION_EXISTS", "目标会话已有画布目录，不能覆盖。")
        }
        val source = load(sourceSessionId).value.filter { it.createdByMessageId in messageIdMap }
        invalidIf(source.any { messageIdMap.getValue(it.createdByMessageId).isBlank() }, "分支消息映射不能使用空消息 ID。")
        val staging = child(root, ".${target.name}.tmp-${UUID.randomUUID()}")
        val copied = mutableListOf<CanvasMetadata>()
        try {
            ensureDirectory(staging)
            source.forEach { metadata ->
                val sourceDir = canvasDirectory(sourceSessionId, metadata.id)
                val prototype = if (metadata.kind == CanvasKind.PROTOTYPE) readPrototype(sourceDir, metadata, metadata.currentVersion) else null
                val html = prototype?.html ?: readSource(sourceDir, metadata.currentVersion)
                val remapped = metadata.copy(
                    createdByMessageId = messageIdMap.getValue(metadata.createdByMessageId),
                    versions = listOf(metadata.currentVersion),
                    versionSources = metadata.versionSources.filterKeys { it == metadata.currentVersion },
                    // 分支可能与源会话共用自选工作区，路径在首次写出时重新分配，避免两份画布指向同一文件。
                    workspacePath = null,
                    workspaceSync = CanvasWorkspaceSync.NOT_WRITTEN,
                    workspaceDestination = null,
                )
                if (prototype != null) publishPrototype(child(staging, metadata.id), remapped, prototype.screens)
                else publish(child(staging, metadata.id), remapped, html, workspaceHash = null)
                copied += remapped
            }
            Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
        invalidatePreviews(targetSessionId)
        states.getOrPut(targetSessionId) { MutableStateFlow(emptyList()) }.value = sorted(copied)
    }

    private suspend fun syncLocked(sessionId: String, id: String): CanvasDocument? {
        var current = load(sessionId).value.find { it.id == id } ?: return null
        val dir = canvasDirectory(sessionId, id)
        if (current.kind == CanvasKind.PROTOTYPE) return readPrototype(dir, current, current.currentVersion)
        var document = CanvasDocument(current, readSource(dir, current.currentVersion), current.currentVersion)
        val files = workspaceFiles ?: return document
        val hash = workspaceHash(dir)
        if (current.workspaceDestination == null) {
            try {
                val destination = if (current.workspacePath != null && hash != null) files.legacyDestination(sessionId, current.workspacePath!!, hash)
                    else files.defaultDestination(sessionId)
                destination?.let {
                    current = current.copy(workspaceDestination = it)
                    document = setSync(sessionId, document.copy(metadata = current), current.workspaceSync, hash)
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                return setSync(sessionId, document, CanvasWorkspaceSync.FAILED, hash)
            }
        }
        if (current.workspacePath == null) return writeToWorkspace(sessionId, document)
        if (hash == null) return writeToWorkspace(sessionId, document)
        try {
            val bytes = files.read(sessionId, current.workspacePath!!, maxSourceBytes, current.workspaceDestination)
                ?: return setSync(sessionId, document, CanvasWorkspaceSync.MISSING, hash)
            val actualHash = canvasSha256(bytes)
            if (actualHash == canvasSha256(document.html.toByteArray(Charsets.UTF_8))) {
                return if (current.workspaceSync == CanvasWorkspaceSync.SYNCED && hash == actualHash) document
                    else setSync(sessionId, document, CanvasWorkspaceSync.SYNCED, actualHash)
            }
            if (actualHash != hash) {
                invalidIf(current.currentVersion == Int.MAX_VALUE, "画布版本号已达到上限。")
                val html = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
                validateSource(html)
                val next = current.currentVersion + 1
                val versions = (current.versions + next).takeLast(maxVersions)
                val metadata = current.copy(
                    updatedAt = maxOf(current.updatedAt, System.currentTimeMillis()), currentVersion = next,
                    versions = versions, workspaceSync = CanvasWorkspaceSync.SYNCED,
                    versionSources = current.versionSources.filterKeys { it in versions } + (next to CanvasVersionSource.WORKSPACE),
                )
                publish(dir, metadata, html, actualHash)
                replaceMetadata(sessionId, load(sessionId), metadata)
                cleanupVersions(dir, metadata)
                return CanvasDocument(metadata, html, next)
            }
            return if (current.workspaceSync in setOf(CanvasWorkspaceSync.FAILED, CanvasWorkspaceSync.NOT_WRITTEN)) writeToWorkspace(sessionId, document)
                else setSync(sessionId, document, CanvasWorkspaceSync.SYNCED, hash)
        } catch (failure: Exception) {
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            return setSync(sessionId, document, CanvasWorkspaceSync.FAILED, hash)
        }
    }

    private suspend fun writeToWorkspace(sessionId: String, document: CanvasDocument): CanvasDocument {
        val files = workspaceFiles ?: return document
        var current = document
        val dir = canvasDirectory(sessionId, document.metadata.id)
        val previousHash = workspaceHash(dir)
        try {
            if (current.metadata.workspaceDestination == null) {
                val destination = if (current.metadata.workspacePath != null && previousHash != null) files.legacyDestination(sessionId, current.metadata.workspacePath!!, previousHash)
                    else files.defaultDestination(sessionId)
                destination?.let {
                    current = current.copy(metadata = current.metadata.copy(workspaceDestination = it))
                    current = setSync(sessionId, current, current.metadata.workspaceSync, previousHash)
                }
            }
            if (current.metadata.workspacePath == null) {
                val base = current.metadata.title.replace(Regex("[^\\p{IsHan}\\p{L}\\p{N}-]+"), "-")
                    .trim('-').codePoints().limit(48).toArray().let { String(it, 0, it.size) }.trimEnd('-').ifEmpty { "canvas" }
                val occupied = load(sessionId).value.mapNotNull { it.workspacePath }.toSet()
                var suffix = 1
                var path: String
                do {
                    path = files.defaultPath(sessionId, "canvas/$base${if (suffix == 1) "" else "-$suffix"}.html", current.metadata.workspaceDestination)
                    suffix++
                } while (path in occupied || files.exists(sessionId, path, current.metadata.workspaceDestination))
                current = current.copy(metadata = current.metadata.copy(workspacePath = path))
                current = setSync(sessionId, current, CanvasWorkspaceSync.NOT_WRITTEN, previousHash)
            }
            val path = current.metadata.workspacePath!!
            // 仅覆盖最后一次已同步的内容；文件工具的并发修改交给下一次同步导入。
            val bytes = files.read(sessionId, path, maxSourceBytes, current.metadata.workspaceDestination)
            val expectedHash = bytes?.let(::canvasSha256)
            val sourceHash = canvasSha256(current.html.toByteArray(Charsets.UTF_8))
            // 允许恢复文件已落盘、私有哈希尚未确认的中断窗口，避免导入自身写出的内容。
            if (expectedHash == sourceHash) return setSync(sessionId, current, CanvasWorkspaceSync.SYNCED, sourceHash)
            if (expectedHash != null && expectedHash != previousHash) throw CanvasException("WORKSPACE_CONFLICT", "画布工作区文件已变化。")
            files.write(sessionId, path, current.html, expectedHash, current.metadata.workspaceDestination)
            return setSync(sessionId, current, CanvasWorkspaceSync.SYNCED, canvasSha256(current.html.toByteArray(Charsets.UTF_8)))
        } catch (failure: Exception) {
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            return setSync(sessionId, current, CanvasWorkspaceSync.FAILED, previousHash)
        }
    }

    private fun setSync(sessionId: String, document: CanvasDocument, sync: CanvasWorkspaceSync, hash: String?): CanvasDocument {
        val metadata = document.metadata.copy(workspaceSync = sync)
        writeAtomic(child(canvasDirectory(sessionId, metadata.id), "metadata.json"), metadataBytes(metadata, hash))
        replaceMetadata(sessionId, load(sessionId), metadata)
        return document.copy(metadata = metadata)
    }

    private fun replaceMetadata(sessionId: String, state: MutableStateFlow<List<CanvasMetadata>>, metadata: CanvasMetadata) {
        invalidatePreviews(sessionId, metadata.id)
        state.value = sorted(state.value.map { if (it.id == metadata.id) metadata else it })
    }

    private fun workspaceHash(dir: File): String? {
        val file = child(dir, "metadata.json")
        if (!file.isFile) return null
        return json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonObject["workspaceHash"]
            ?.takeUnless { it == JsonNull }?.jsonPrimitive?.content
    }

    private fun metadataBytes(metadata: CanvasMetadata, hash: String?): ByteArray = buildJsonObject {
        json.parseToJsonElement(json.encodeToString(metadata)).jsonObject.forEach { (key, value) -> put(key, value) }
        put("workspaceHash", hash?.let(::JsonPrimitive) ?: JsonNull)
    }.toString().toByteArray(Charsets.UTF_8).also {
        invalidIf(it.size > MAX_METADATA_BYTES, "画布元数据超过 64 KiB 上限。")
    }

    private fun cleanupVersions(dir: File, metadata: CanvasMetadata) {
        dir.listFiles().orEmpty().filter { it.extension == "html" && it.nameWithoutExtension.toIntOrNull() !in metadata.versions }.forEach { it.delete() }
    }

    private fun load(sessionId: String): MutableStateFlow<List<CanvasMetadata>> {
        val dir = sessionDirectory(sessionId)
        if (tombstone(sessionId).exists()) {
            return states.getOrPut(sessionId) { MutableStateFlow(emptyList()) }.also { it.value = emptyList() }
        }
        return states.getOrPut(sessionId) {
            val restored = dir.listFiles().orEmpty().mapNotNull { entry ->
                try {
                    val metadata = readMetadata(entry) ?: return@mapNotNull null
                    if (metadata.kind == CanvasKind.PROTOTYPE) {
                        val restored = readPrototype(entry, metadata, metadata.currentVersion)
                        if (restored.screens.map { CanvasScreen(it.id, it.title) } != metadata.screens) return@mapNotNull null
                    } else {
                        if (Files.isSymbolicLink(File(entry, "${metadata.currentVersion}.html").toPath())) return@mapNotNull null
                        if (!child(entry, "${metadata.currentVersion}.html").isFile) return@mapNotNull null
                    }
                    metadata
                } catch (_: SerializationException) {
                    null
                } catch (_: IOException) {
                    null
                } catch (_: CanvasException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            MutableStateFlow(sorted(restored))
        }
    }

    private fun readMetadata(dir: File): CanvasMetadata? {
        if (!ID_PATTERN.matches(dir.name) || !dir.isDirectory || Files.isSymbolicLink(dir.toPath())) return null
        if (Files.isSymbolicLink(File(dir, "metadata.json").toPath())) return null
        val file = child(dir, "metadata.json")
        if (!file.isFile || file.length() > MAX_METADATA_BYTES) return null
        val metadata = try {
            json.decodeFromString<CanvasMetadata>(file.readText(Charsets.UTF_8))
        } catch (_: SerializationException) {
            return null
        }
        return metadata.takeIf { it.id == dir.name && validMetadata(it) }
    }

    private fun validMetadata(metadata: CanvasMetadata): Boolean = metadata.title.isNotBlank() &&
        metadata.title.length <= MAX_TITLE_CHARS && metadata.createdByMessageId.isNotBlank() &&
        metadata.createdAt >= 0 && metadata.updatedAt >= metadata.createdAt && metadata.currentVersion > 0 &&
        metadata.versions.isNotEmpty() && metadata.versions.all { it > 0 } &&
        metadata.versions == metadata.versions.distinct().sorted() && metadata.versions.last() == metadata.currentVersion &&
        (metadata.workspacePath == null || validCanvasWorkspacePath(metadata.workspacePath)) &&
        metadata.versionSources.keys.all { it in metadata.versions }

    private fun publish(dir: File, metadata: CanvasMetadata, html: String, workspaceHash: String? = workspaceHash(dir)) {
        validateSource(html)
        val metadataBytes = metadataBytes(metadata, workspaceHash)
        invalidIf(metadataBytes.size > MAX_METADATA_BYTES, "画布元数据超过 64 KiB 上限。")
        ensureDirectory(dir)
        val source = child(dir, "${metadata.currentVersion}.html")
        var published = false
        try {
            writeAtomic(source, html.toByteArray(Charsets.UTF_8))
            writeAtomic(child(dir, "metadata.json"), metadataBytes)
            published = true
        } finally {
            if (!published) source.delete()
        }
    }

    private fun writeAtomic(target: File, bytes: ByteArray) {
        ensureDirectory(target.parentFile!!)
        val temp = child(target.parentFile!!, "${target.name}.tmp-${UUID.randomUUID()}")
        try {
            FileOutputStream(temp).use { stream -> stream.write(bytes); stream.fd.sync() }
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    private fun readSource(dir: File, version: Int): String {
        val source = child(dir, "$version.html")
        if (!source.isFile) throw CanvasException("NOT_FOUND", "画布源码文件不存在。")
        if (source.length() > maxSourceBytes) throw CanvasException("SOURCE_TOO_LARGE", "HTML 源码超过 $maxSourceBytes 字节上限。")
        return source.readText(Charsets.UTF_8).also(::validateSource)
    }

    private fun applyPatches(original: String, patches: List<CanvasPatch>): String {
        invalidIf(patches.isEmpty(), "patches 至少需要一条补丁。")
        var updated = original
        patches.forEachIndexed { index, patch ->
            invalidIf(patch.find.isEmpty(), "第 ${index + 1} 条补丁的 find 不能为空。")
            val position = updated.indexOf(patch.find)
            if (position < 0 || updated.indexOf(patch.find, position + 1) >= 0) {
                throw CanvasException("PATCH_NOT_UNIQUE", "第 ${index + 1} 条补丁的 find ${if (position < 0) "未找到" else "出现多次"}，需要唯一匹配。")
            }
            updated = updated.replaceRange(position, position + patch.find.length, patch.replace)
            validateSource(updated)
        }
        return updated
    }

    private fun sessionDirectory(sessionId: String): File {
        invalidIf(sessionId.isBlank(), "sessionId 不能为空。")
        return child(root, canvasContentSha256(sessionId))
    }

    private fun canvasDirectory(sessionId: String, id: String): File {
        validateId(id)
        return child(sessionDirectory(sessionId), id)
    }

    private fun tombstone(sessionId: String): File = child(child(root, ".deleted"), "${sessionDirectory(sessionId).name}.tombstone")

    private fun ensureActive(sessionId: String) {
        if (tombstone(sessionId).exists()) throw CanvasException("SESSION_DELETED", "会话已删除，不能再写入画布。")
    }

    private fun child(parent: File, name: String): File = File(parent, name).also {
        if (Files.isSymbolicLink(it.toPath()) || it.canonicalFile.parentFile != parent.canonicalFile) {
            throw CanvasException("STORAGE_ERROR", "画布存储路径不安全。")
        }
    }

    private fun ensureDirectory(dir: File) {
        if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) throw CanvasException("STORAGE_ERROR", "无法创建画布存储目录。")
    }

    private fun validateId(id: String) = invalidIf(!ID_PATTERN.matches(id), "canvas_id 格式无效，请使用 canvas_create 或 canvas_list 返回的 ID。")
    private fun validateTitle(title: String) = invalidIf(title.isBlank() || title.length > MAX_TITLE_CHARS, "标题需要 1 到 $MAX_TITLE_CHARS 个字符。")
    private fun validateSource(html: String) {
        if (html.toByteArray(Charsets.UTF_8).size > maxSourceBytes) throw CanvasException("SOURCE_TOO_LARGE", "HTML 源码超过 $maxSourceBytes 字节上限。")
    }
    private fun invalidIf(invalid: Boolean, message: String) { if (invalid) throw CanvasException("INVALID_ARGUMENTS", message) }
    private fun sorted(items: List<CanvasMetadata>) = items.sortedWith(compareByDescending<CanvasMetadata> { it.updatedAt }.thenBy { it.id })

    private suspend fun <T> locked(
        sessionId: String,
        otherSessionId: String = sessionId,
        block: suspend () -> T,
    ): T = withContext(NonCancellable) {
        withContext(ioDispatcher) {
            invalidIf(sessionId.isBlank() || otherSessionId.isBlank(), "sessionId 不能为空。")
            val first = sessionLocks.computeIfAbsent(minOf(sessionId, otherSessionId)) { Mutex() }
            try {
                first.withLock {
                    if (sessionId == otherSessionId) block() else {
                        val second = sessionLocks.computeIfAbsent(maxOf(sessionId, otherSessionId)) { Mutex() }
                        second.withLock { block() }
                    }
                }
            } catch (_: IOException) {
                throw CanvasException("STORAGE_ERROR", "画布文件读写失败，请重试。")
            }
        }
    }

    private companion object {
        const val MAX_TITLE_CHARS = 120
        const val MAX_METADATA_BYTES = 65_536
        const val MAX_PREVIEW_ENTRIES = 24
        const val MAX_PREVIEW_CHARS = 6_000_000
        val ID_PATTERN = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }
}
