package com.promenar.infinity.data.backup

import com.promenar.infinity.data.story.catalog.STORY_PORTRAIT_EXTENSION
import com.promenar.infinity.data.story.catalog.StoryPortraitPaths
import com.promenar.infinity.data.story.catalog.StorySceneManifest
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 立绘分区只携带匿名文件名，原设备路径仅在本机快照阶段使用。 */
internal object PortraitBackupFiles {
    const val PREFIX = "portraits/"
    private const val REFERENCE_PREFIX = "portrait:"
    private val sceneTables = setOf("story_scene_assets", "session_scene_assets")
    private val columns = mapOf(
        "character_cards" to "raw_extensions_json", "session_participants" to "character_snapshot_json",
        "story_scene_assets" to "manifest_json", "session_scene_assets" to "manifest_json",
    )

    data class Capture<T>(
        val payload: DatabaseBackupPayload,
        val files: Map<String, T>,
        val skipped: List<BackupSkippedItem>,
    )

    data class RestorePlan(val payload: DatabaseBackupPayload, val files: Map<String, BackupBlob>)

    fun requireName(name: String) {
        if (!StoryPortraitPaths.isManagedName(name)) throw BackupValidationException("立绘文件标识或扩展名无效")
    }

    fun validateSize(name: String, size: Long) {
        requireName(name)
        if (size !in 1L..StoryPortraitPaths.limitForExtension(name.substringAfterLast('.')).toLong()) {
            throw BackupValidationException("立绘单项大小超出限制", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
    }

    fun validateSizes(sizes: Map<String, Long>) {
        if (sizes.size > BackupPackageLimits.MAX_ENTRIES) capacity()
        sizes.forEach(::validateSize)
        if (sizes.values.sum() > BackupPackageLimits.MAX_TOTAL_BYTES) capacity()
    }

    fun snapshotTo(
        payload: DatabaseBackupPayload, root: Path?, directory: Path,
    ): Capture<BackupStreams.CopiedBlob> = capture(payload, root, BackupPackageLimits.MAX_TOTAL_BYTES, BackupPackageLimits.MAX_ENTRIES) { path, size, _ ->
        BackupStreams.stableCopyWithDigest(path, Files.createTempFile(directory, "portrait-", ".bin"), size)
    }

    fun snapshot(
        payload: DatabaseBackupPayload,
        root: Path?,
        memoryBudget: Long,
        entryBudget: Int,
        readStable: (Path, Long, String) -> Pair<ByteArray, String>,
    ): Capture<ByteArray> {
        val allocated = mutableListOf<ByteArray>()
        try {
            return capture(payload, root, memoryBudget, entryBudget) { path, size, name ->
                readStable(path, size, name).first.also(allocated::add)
            }
        } catch (error: Throwable) {
            allocated.forEach { it.fill(0) }
            throw error
        }
    }

    private fun <T> capture(
        payload: DatabaseBackupPayload, root: Path?, byteBudget: Long, entryBudget: Int,
        copy: (Path, Long, String) -> T,
    ): Capture<T> {
        val managed = root?.let { StoryPortraitPaths(it.toFile()) }
        val files = linkedMapOf<String, T>()
        val anonymousIds = mutableMapOf<String, String>()
        val byPath = mutableMapOf<Path, String>()
        val byReference = mutableMapOf<String, String?>()
        val skipped = mutableListOf<BackupSkippedItem>()
        var remaining = byteBudget
        fun capturePath(raw: String): String? {
            if (raw in byReference) return byReference[raw]
            val directory = managed ?: throw BackupValidationException("立绘备份目录未配置")
            val path = directory.candidate(raw)?.takeIf { Files.exists(it, NOFOLLOW_LINKS) }
            val reference = if (path == null) {
                skipped += BackupSkippedItem(BackupLayer.CORE, "剧场立绘", BackupSkippedItem.REASON_PORTRAIT_DANGLING)
                null
            } else byPath.getOrPut(path) {
                FileRestoreJournal.rejectSymlinkAncestors(path)
                if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw BackupValidationException("立绘源文件不是普通文件")
                val size = Files.size(path)
                val name = portableName(anonymousIds, path.fileName.toString())
                validateSize(name, size)
                if (size > remaining || files.size >= entryBudget) capacity()
                files[name] = copy(path, size, name)
                remaining -= size
                REFERENCE_PREFIX + name
            }
            byReference[raw] = reference
            return reference
        }

        visitRows(payload) { row, table -> rewriteRow(row, table, ::capturePath) }
        return Capture(rewrite(payload) { byReference[it] }, files, skipped)
    }

    fun planRestore(
        payload: DatabaseBackupPayload, files: Map<String, BackupBlob>, root: Path?, portableReferences: Boolean,
    ): RestorePlan {
        validateSizes(files.mapValues { it.value.size })
        if (!portableReferences && files.isEmpty()) return RestorePlan(withoutLegacyPortraitFields(payload), emptyMap())
        val destination = root?.let { StoryPortraitPaths(it.toFile()).root() }
        if (destination == null && files.isNotEmpty()) throw BackupValidationException("立绘恢复目录未配置")
        val localIds = mutableMapOf<String, String>()
        val names = files.keys.associateWith { portableName(localIds, it) }
        val paths = mutableMapOf<String, String>()
        fun resolve(raw: String): String {
            if (!raw.startsWith(REFERENCE_PREFIX)) throw BackupValidationException("立绘缺少便携文件引用")
            val id = raw.removePrefix(REFERENCE_PREFIX)
            requireName(id)
            val name = names[id] ?: throw BackupValidationException("立绘引用缺少文件")
            return paths.getOrPut(raw) { checkNotNull(destination).resolve(name).toString() }
        }

        visitRows(payload) { row, table -> rewriteRow(row, table, ::resolve) }
        if (paths.keys.mapTo(hashSetOf()) { it.removePrefix(REFERENCE_PREFIX) } != files.keys) {
            throw BackupValidationException("立绘分区含有无引用文件")
        }
        return RestorePlan(rewrite(payload) { paths.getValue(it) }, files.mapKeys { names.getValue(it.key) })
    }

    fun retainedFiles(
        payload: DatabaseBackupPayload, imported: Map<String, BackupBlob>, root: Path, directory: Path,
    ): Map<String, BackupBlob> {
        val files = imported.toMutableMap()
        val managed = StoryPortraitPaths(root.toFile())
        var remaining = BackupPackageLimits.MAX_TOTAL_BYTES - files.values.sumOf { it.size }
        referencedFiles(payload, managed).forEach { path ->
            val name = path.fileName.toString()
            if (name in files) return@forEach
            val size = Files.size(path)
            validateSize(name, size)
            if (size > remaining || files.size >= BackupPackageLimits.MAX_ENTRIES) capacity()
            files[name] = BackupStreams.stableCopy(path, Files.createTempFile(directory, "retained-portrait-", ".bin"), size)
            remaining -= size
        }
        return files
    }

    fun referencedFiles(payload: DatabaseBackupPayload, root: Path?): Set<Path> =
        if (root == null) emptySet() else referencedFiles(payload, StoryPortraitPaths(root.toFile()))

    private fun referencedFiles(payload: DatabaseBackupPayload, managed: StoryPortraitPaths): Set<Path> = buildSet {
        visitRows(payload) { row, table ->
            collectReferencedFiles(table, row, managed, this)
        }
    }

    fun collectReferencedFiles(
        table: String, row: JsonObject, managed: StoryPortraitPaths, files: MutableSet<Path>,
    ) {
        if (table !in columns) return
        rewriteRow(row, table) { raw ->
            managed.candidate(raw)?.takeIf { Files.isRegularFile(it, NOFOLLOW_LINKS) }?.let(files::add)
            raw
        }
    }

    private fun portableName(translatedIds: MutableMap<String, String>, name: String): String {
        // 同一视频与海报共享 UUID，备份与恢复各重新分配一组设备无关的名称。
        val id = translatedIds.getOrPut(name.substringBeforeLast('.')) { UUID.randomUUID().toString() }
        return "$id.${name.substringAfterLast('.')}"
    }

    private fun visitRows(payload: DatabaseBackupPayload, visit: (JsonObject, String) -> Unit) =
        columns.keys.forEach { table -> payload.tables[table].orEmpty().forEach { visit(it, table) } }

    private fun rewrite(payload: DatabaseBackupPayload, mapPath: (String) -> String?): DatabaseBackupPayload =
        payload.copy(tables = payload.tables + columns.keys.filter { it in payload.tables }.associateWith { table ->
            BackupDatabaseRows.map(payload.tables[table].orEmpty()) { rewriteRow(it, table, mapPath) }
        })

    private fun withoutLegacyPortraitFields(payload: DatabaseBackupPayload): DatabaseBackupPayload = payload.copy(
        tables = payload.tables + columns.filterKeys { it in payload.tables }.mapValues { (table, column) ->
            BackupDatabaseRows.map(payload.tables.getValue(table)) { row ->
                val original = jsonColumn(row, column) ?: return@map row
                val next = if (table in sceneTables) original - setOf("default", "views")
                else if (table == "character_cards") original - STORY_PORTRAIT_EXTENSION
                else original - setOf("portraitManifest", "roomPortraitOverride", "roomPortraitOverrideManifest", "roomPortraitOverrideLabel")
                replaceColumn(row, column, original, next)
            }
        },
    )

    private fun jsonColumn(row: JsonObject, column: String): JsonObject? {
        val text = BackupLayerPolicy.string(row, column) ?: return null
        return runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
    }

    private fun replaceColumn(
        row: JsonObject, column: String, original: JsonObject, next: Map<String, JsonElement>,
    ): JsonObject = if (next == original) row else JsonObject(row + (column to JsonPrimitive(JsonObject(next).toString())))

    private fun rewriteRow(row: JsonObject, table: String, mapPath: (String) -> String?): JsonObject {
        val column = columns.getValue(table)
        val original = jsonColumn(row, column) ?: if (table in sceneTables) {
            throw BackupValidationException("场景图片清单无效")
        } else return row
        if (table in sceneTables) {
            try {
                storySnapshotJson.decodeFromString<StorySceneManifest>(original.toString())
            } catch (error: IllegalArgumentException) {
                throw BackupValidationException("场景图片清单无效", error)
            }
            return replaceColumn(row, column, original, rewriteManifest(original, mapPath))
        }
        val next = original.toMutableMap()
        if (table == "character_cards") {
            val manifest = original[STORY_PORTRAIT_EXTENSION] as? JsonObject ?: return row
            next[STORY_PORTRAIT_EXTENSION] = rewriteManifest(manifest, mapPath)
        } else {
            val manifest = original["portraitManifest"] as? JsonObject
            if (manifest != null) next["portraitManifest"] = rewriteManifest(manifest, mapPath)
            val overrideManifest = original["roomPortraitOverrideManifest"] as? JsonObject
            if (overrideManifest != null) next["roomPortraitOverrideManifest"] = rewriteManifest(overrideManifest, mapPath)
            val override = original["roomPortraitOverride"] as? JsonObject
            if (override != null) {
                val asset = rewriteAsset(override, mapPath)
                next["roomPortraitOverride"] = asset ?: JsonNull
            }
            val pack = next["roomPortraitOverrideManifest"] as? JsonObject
            val hasPack = pack?.get("default") is JsonObject ||
                (pack?.get("expressions") as? JsonObject)?.isNotEmpty() == true
            if (!hasPack && next["roomPortraitOverride"] !is JsonObject) {
                if ("roomPortraitOverrideManifest" in original) next["roomPortraitOverrideManifest"] = JsonNull
                next.remove("roomPortraitOverrideLabel")
            }
        }
        return replaceColumn(row, column, original, next)
    }

    private fun rewriteManifest(manifest: JsonObject, mapPath: (String) -> String?): JsonObject {
        val next = manifest.toMutableMap()
        val default = manifest["default"] as? JsonObject
        if (default != null) next["default"] = rewriteAsset(default, mapPath) ?: JsonNull
        val expressions = manifest["expressions"] as? JsonObject
        if (expressions != null) next["expressions"] = JsonObject(expressions.mapNotNull { (mood, value) ->
            val asset = value as? JsonObject ?: return@mapNotNull null
            rewriteAsset(asset, mapPath)?.let { mood to it }
        }.toMap())
        val views = manifest["views"] as? JsonArray
        if (views != null) next["views"] = JsonArray(views.mapNotNull { value ->
            val slot = value as? JsonObject ?: return@mapNotNull null
            val asset = slot["asset"] as? JsonObject ?: return@mapNotNull null
            rewriteAsset(asset, mapPath)?.let { JsonObject(slot + ("asset" to it)) }
        })
        return JsonObject(next)
    }

    private fun rewriteAsset(asset: JsonObject, mapPath: (String) -> String?): JsonObject? {
        val path = BackupLayerPolicy.string(asset, "path")?.takeIf(String::isNotBlank)?.let(mapPath) ?: return null
        val poster = BackupLayerPolicy.string(asset, "posterPath")?.takeIf(String::isNotBlank)?.let(mapPath)
        val resolved = asset.toMutableMap()
        resolved["path"] = JsonPrimitive(path)
        if ("posterPath" in asset) resolved["posterPath"] = poster?.let(::JsonPrimitive) ?: JsonNull
        return JsonObject(resolved)
    }

    private fun capacity(): Nothing = throw BackupValidationException(
        "立绘分区超过容量限制", reason = BackupFailureReason.CAPACITY_EXCEEDED,
    )
}
