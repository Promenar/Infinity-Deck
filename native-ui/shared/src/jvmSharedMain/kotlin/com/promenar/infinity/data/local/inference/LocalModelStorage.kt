package com.promenar.infinity.data.local.inference

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * 跨端 GGUF 模型目录存储：支持单文件与标准 llama.cpp 多分片（`<stem>-00001-of-0000N.gguf`）自动归并、
 * 原子导入、元数据头缓存与整组连带删除。
 */
class LocalModelStorage(
    val modelsDir: File,
    private val overridesReader: () -> Map<String, LocalModelOverride> = { emptyMap() },
    private val mmprojFileNameProvider: (String) -> String? = { null },
) {
    private val _changeVersion = MutableStateFlow(0L)
    /** 本机模型目录发生导入、删除或下载落盘后的递增版本，供导航侧栏与提供商列表实时刷新统计。 */
    val changeVersion: StateFlow<Long> = _changeVersion.asStateFlow()

    private val inventoryLock = Any()
    private var inventoryCache: ModelInventory? = null

    fun notifyChanged() {
        synchronized(inventoryLock) { inventoryCache = null }
        _changeVersion.update { it + 1L }
    }

    companion object {
        private val importCommit = Any()
        private val shardPattern = Regex("^(.+)-(\\d{5})-of-(\\d{5})\\.gguf$", RegexOption.IGNORE_CASE)

        private data class CacheKey(val path: String, val size: Long, val modified: java.nio.file.attribute.FileTime, val key: String?)
        private val parsedCache = ConcurrentHashMap<CacheKey, GgufMetadata>()
        private val quantizationSuffix = Regex("[-_.](?:UD[-_.])?(?:IQ|Q|TQ)[0-9][A-Z0-9_]*$|[-_.](?:BF16|F16|F32|MXFP4|NVFP4)$", RegexOption.IGNORE_CASE)

        private fun metadata(file: File): GgufMetadata? {
            val attrs = runCatching {
                Files.readAttributes(file.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java)
            }.getOrNull() ?: return null
            if (!attrs.isRegularFile) return null
            val key = CacheKey(file.absolutePath, attrs.size(), attrs.lastModifiedTime(), attrs.fileKey()?.toString())
            return parsedCache[key] ?: runCatching { GgufParser.parse(file.absolutePath) }.getOrNull()
                ?.also { parsedCache[key] = it }
        }

        internal fun isValidProjectorPath(path: String?): Boolean {
            val file = path?.takeIf(String::isNotBlank)?.let(::File) ?: return false
            return file.extension.equals("gguf", ignoreCase = true) &&
                metadata(file)?.let { it.isProjector || GgufParser.isProjectorFileName(file.name) } == true
        }
    }

    private data class ShardMatch(val stem: String, val index: Int, val total: Int)

    private fun parseShard(fileName: String): ShardMatch? {
        val match = shardPattern.matchEntire(fileName) ?: return null
        val index = match.groupValues[2].toIntOrNull() ?: return null
        val total = match.groupValues[3].toIntOrNull() ?: return null
        if (index !in 1..total || total < 2) return null
        return ShardMatch(match.groupValues[1], index, total)
    }

    fun ensureDirectory(): File = modelsDir.also { it.mkdirs() }

    suspend fun listModels(): List<StoredModel> = withContext(Dispatchers.IO) {
        listModelsSnapshot()
    }

    /** 同步读取本机 GGUF 清单，自动归并多分片模型并缓存已解析的 GGUF 元数据头。 */
    fun listModelsSnapshot(): List<StoredModel> = listModelsSnapshot(overridesReader(), mmprojFileNameProvider)

    fun listModelsSnapshot(
        overrides: Map<String, LocalModelOverride>,
        recommendedProjectorLookup: (String) -> String? = { null },
    ): List<StoredModel> {
        val inventory = inventorySnapshot()
        return inventory.models.map { model ->
            val projector = resolveProjector(
                model.fileName, overrides[model.fileName]?.mmprojFileName,
                recommendedProjectorLookup(model.fileName), inventory.projectors,
            )
            model.copy(
                mmprojPath = projector?.filePath,
                mmprojFileName = projector?.fileName,
                mmprojSizeBytes = projector?.sizeBytes ?: 0L,
            )
        }
    }

    private data class ModelFileStamp(val name: String, val size: Long, val modified: java.nio.file.attribute.FileTime, val key: String?)
    private data class ModelInventory(
        val rootModified: java.nio.file.attribute.FileTime?,
        val rootKey: String?,
        val stamps: List<ModelFileStamp>,
        val models: List<StoredModel>,
        val projectors: List<StoredProjector>,
    )

    private fun inventorySnapshot(): ModelInventory = synchronized(inventoryLock) {
        val rootAttributes = runCatching {
            Files.readAttributes(modelsDir.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java)
        }.getOrNull()
        val rootModified = rootAttributes?.lastModifiedTime()
        val rootKey = rootAttributes?.fileKey()?.toString()
        fun fileStamp(file: File): ModelFileStamp? {
            val attrs = runCatching {
                Files.readAttributes(file.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS)
            }.getOrNull() ?: return null
            if (attrs.isSymbolicLink) {
                val target = runCatching {
                    Files.readAttributes(file.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java)
                }.getOrNull() ?: return null
                if (!target.isRegularFile) return null
                return ModelFileStamp(file.name, target.size(), target.lastModifiedTime(), "${attrs.fileKey()}:${target.fileKey()}")
            }
            if (!attrs.isRegularFile) return null
            return ModelFileStamp(file.name, attrs.size(), attrs.lastModifiedTime(), attrs.fileKey()?.toString())
        }
        val cached = inventoryCache
        if (cached != null && rootModified != null && cached.rootKey == rootKey && rootModified == cached.rootModified &&
            cached.stamps.all { fileStamp(File(modelsDir, it.name)) == it }) return@synchronized cached
        val listed = modelsDir.listFiles()?.filter { it.extension.equals("gguf", ignoreCase = true) }
        val stamps = listed.orEmpty().mapNotNull(::fileStamp).sortedBy { it.name }
        val candidates = stamps.map { File(modelsDir, it.name) }
        val files = candidates.filterNot(::isProjector)
        val projectors = candidates.filter(::isInsideModelsDir).mapNotNull { file ->
            val meta = metadata(file) ?: return@mapNotNull null
            if (!meta.isProjector && !GgufParser.isProjectorFileName(file.name)) return@mapNotNull null
            buildStoredProjector(file, meta)
        }.sortedByDescending { it.addedAt }

        val shardedGroups = linkedMapOf<String, MutableList<Pair<File, ShardMatch>>>()
        val standalone = mutableListOf<File>()
        files.forEach { file ->
            val shard = parseShard(file.name)
            if (shard != null) {
                shardedGroups.getOrPut(shard.stem.lowercase()) { mutableListOf() }.add(file to shard)
            } else {
                standalone.add(file)
            }
        }

        val models = mutableListOf<StoredModel>()
        standalone.forEach { file ->
            models.add(buildStoredModel(primaryFile = file, shards = listOf(file)))
        }
        shardedGroups.values.forEach { entries ->
            val ordered = entries.sortedBy { it.second.index }.map { it.first }
            val primary = ordered.first()
            models.add(buildStoredModel(primaryFile = primary, shards = ordered))
        }
        ModelInventory(rootModified, rootKey, stamps, models.sortedByDescending { it.addedAt }, projectors)
            .also { inventoryCache = it.takeIf { listed != null && listed.size == stamps.size } }
    }

    private fun isProjector(file: File): Boolean =
        GgufParser.isProjectorFileName(file.name) || metadata(file)?.isProjector == true

    private fun isInsideModelsDir(file: File): Boolean = runCatching {
        !Files.isSymbolicLink(file.toPath()) && file.canonicalFile.parentFile == modelsDir.canonicalFile
    }.getOrDefault(false)

    fun listProjectorsSnapshot(): List<StoredProjector> = inventorySnapshot().projectors.toList()

    suspend fun listProjectors(): List<StoredProjector> = withContext(Dispatchers.IO) {
        listProjectorsSnapshot()
    }

    fun resolveProjectorForModel(
        modelFileName: String,
        explicitFileName: String?,
        recommendedFileName: String? = null,
    ): StoredProjector? = resolveProjector(modelFileName, explicitFileName, recommendedFileName, listProjectorsSnapshot())

    private fun resolveProjector(
        modelFileName: String,
        explicitFileName: String?,
        recommendedFileName: String?,
        projectors: List<StoredProjector>,
    ): StoredProjector? {
        if (explicitFileName == LocalModelOverride.MMPROJ_DISABLED) return null
        for (name in listOfNotNull(explicitFileName, recommendedFileName)) {
            projectors.firstOrNull { it.fileName == name }?.let { return it }
            projectors.singleOrNull { it.fileName.equals(name, ignoreCase = true) }?.let { return it }
        }
        val modelStem = parseShard(modelFileName)?.stem ?: modelFileName.substringBeforeLast('.')
        val stem = modelStem.replace(quantizationSuffix, "").lowercase()
        // 仅匹配完整模型名，量化后缀可不同。多个候选时保留显式选择权。
        return projectors.filter { projector ->
            val name = projector.fileName.substringBeforeLast('.').lowercase()
            val index = name.indexOf("mmproj")
            if (index < 0) return@filter false
            if (index > 0 && name[index - 1] !in "-_.") return@filter false
            val suffixStart = index + "mmproj".length
            if (suffixStart < name.length && name[suffixStart] !in "-_.") return@filter false
            val prefix = name.substring(0, index).trimEnd('-', '_', '.')
            val suffix = name.substring(suffixStart).trimStart('-', '_', '.')
            prefix.replace(quantizationSuffix, "") == stem ||
                (prefix.isEmpty() && suffix.replace(quantizationSuffix, "") == stem)
        }.singleOrNull()
    }

    suspend fun importProjectorFile(sourceFile: File): Result<StoredProjector> =
        importProjectorStream(sourceFile.name) { FileInputStream(sourceFile) }

    internal suspend fun importProjectorStream(
        fileName: String,
        openSource: () -> InputStream,
    ): Result<StoredProjector> = withContext(Dispatchers.IO) {
        var staged: File? = null
        try {
            val cleanName = fileName.substringAfterLast('/').substringAfterLast(92.toChar())
            val invalid = "所选文件不是有效的视觉编码器（mmproj）GGUF"
            require(cleanName.endsWith(".gguf", ignoreCase = true) && cleanName.length <= 180) { invalid }
            ensureDirectory()
            val temp = File.createTempFile("import-", ".part", modelsDir)
            staged = temp
            openSource().use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            val meta = runCatching { GgufParser.parse(temp.absolutePath) }.getOrNull()
            require(meta != null && (meta.isProjector || GgufParser.isProjectorFileName(cleanName))) { invalid }
            currentCoroutineContext().ensureActive()
            val committed = commitImportedFile(temp, cleanName)
            notifyChanged()
            Result.success(buildStoredProjector(committed, metadata(committed) ?: meta))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        } finally {
            staged?.delete()
        }
    }

    suspend fun deleteProjector(filePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            synchronized(importCommit) {
                require(isInsideModelsDir(file) && isValidProjectorPath(file.path)) {
                    "所选文件不是本机模型目录中的有效视觉编码器"
                }
                check(file.delete()) { "无法删除视觉编码器：${file.name}" }
            }
            notifyChanged()
        }
    }

    internal fun commitImportedFile(temp: File, cleanName: String): File = synchronized(importCommit) {
        Files.move(temp.toPath(), resolveUniqueDestination(cleanName).toPath()).toFile()
    }

    private fun buildStoredProjector(file: File, meta: GgufMetadata) = StoredProjector(
        fileName = file.name,
        filePath = file.absolutePath,
        sizeBytes = file.length(),
        addedAt = file.lastModified(),
        quantization = meta.quantization,
        projectorType = meta.projectorType,
        hasVisionEncoder = meta.hasVisionEncoder,
    )

    /** 导入一个或多个本地 GGUF 文件（支持一次选中多分片组），以临时文件落盘并 fsync 后原子移入模型目录。 */
    suspend fun importFiles(sourceFiles: List<File>): Result<StoredModel> = withContext(Dispatchers.IO) {
        val validSources = sourceFiles.filter { it.isFile }
        if (validSources.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("未选择有效的 GGUF 模型文件"))
        }
        val stagedPairs = mutableListOf<Pair<File, String>>()
        try {
            ensureDirectory()
            val shardMatches = validSources.map { it to parseShard(it.name) }
            val isSplitImport = validSources.size > 1 && shardMatches.all { it.second != null } &&
                shardMatches.mapNotNull { it.second?.stem?.lowercase() }.distinct().size == 1

            val orderedSources = if (isSplitImport) {
                shardMatches.sortedBy { it.second!!.index }.map { it.first }
            } else {
                listOf(validSources.first())
            }

            orderedSources.forEach { source ->
                val cleanName = source.name.substringAfterLast('/').substringAfterLast('\\')
                require(cleanName.endsWith(".gguf", ignoreCase = true) && cleanName.length <= 180) {
                    "仅支持导入 .gguf 格式模型文件"
                }
                val temp = File.createTempFile("import-", ".part", modelsDir)
                stagedPairs.add(temp to cleanName)
                FileInputStream(source).use { input ->
                    FileOutputStream(temp).use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                        output.fd.sync()
                    }
                }
            }

            // 首片严格校验 GGUF 头，其余分片也检查投影器分类。
            stagedPairs.forEachIndexed { index, (temp, cleanName) ->
                val meta = if (index == 0) GgufParser.parse(temp.absolutePath) else metadata(temp)
                require(meta?.isProjector != true && !GgufParser.isProjectorFileName(cleanName)) {
                    "视觉编码器（mmproj）请通过专用导入入口添加"
                }
            }
            currentCoroutineContext().ensureActive()

            val committedFiles = synchronized(importCommit) {
                if (isSplitImport) {
                    val originalStem = parseShard(stagedPairs.first().second)!!.stem
                    val total = parseShard(stagedPairs.first().second)!!.total
                    val uniqueStem = resolveUniqueShardStem(originalStem, total)
                    stagedPairs.mapIndexed { idx, (temp, originalName) ->
                        val shard = parseShard(originalName)!!
                        val destName = "%s-%05d-of-%05d.gguf".format(uniqueStem, shard.index, shard.total)
                        val dest = File(modelsDir, destName)
                        Files.move(temp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING).toFile()
                    }
                } else {
                    val (temp, cleanName) = stagedPairs.first()
                    val dest = resolveUniqueDestination(cleanName)
                    listOf(Files.move(temp.toPath(), dest.toPath()).toFile())
                }
            }
            stagedPairs.clear()
            notifyChanged()
            Result.success(buildStoredModel(primaryFile = committedFiles.first(), shards = committedFiles))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        } finally {
            stagedPairs.forEach { (temp, _) -> temp.delete() }
        }
    }

    /** 删除指定模型；若为多分片 GGUF，则一并删除同组全部分片文件。 */
    suspend fun deleteModel(filePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val target = File(filePath)
            require(!isProjector(target)) { "视觉编码器（mmproj）请通过专用删除入口移除" }
            val matched = listModelsSnapshot().firstOrNull { model ->
                model.filePath == filePath || filePath in model.shardPaths
            }
            val filesToDelete = matched?.shardPaths?.map(::File)?.takeIf { it.isNotEmpty() } ?: listOf(target)
            var deletedAny = false
            var failedPath: String? = null
            filesToDelete.forEach { file ->
                if (file.exists()) {
                    if (file.delete()) deletedAny = true else failedPath = file.absolutePath
                }
            }
            if (failedPath != null) {
                Result.failure(IllegalStateException("无法删除模型文件：$failedPath"))
            } else if (deletedAny) {
                notifyChanged()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("模型文件不存在：$filePath"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getModelSize(filePath: String): Long =
        listModelsSnapshot().firstOrNull { it.filePath == filePath }?.sizeBytes ?: File(filePath).length()

    fun isImporting(fileName: String): Boolean =
        fileName.endsWith(".tmp") || fileName.endsWith(".part")

    fun getAvailableStorageBytes(): Long = ensureDirectory().usableSpace

    internal fun resolveUniqueDestination(fileName: String): File {
        var candidate = File(modelsDir, fileName)
        if (!candidate.exists()) return candidate
        val baseName = fileName.substringBeforeLast(".")
        val ext = fileName.substringAfterLast(".")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(modelsDir, "${baseName}_$counter.$ext")
            counter++
        }
        return candidate
    }

    private fun resolveUniqueShardStem(stem: String, total: Int): String {
        fun conflicts(candidateStem: String): Boolean =
            (1..total).any { index -> File(modelsDir, "%s-%05d-of-%05d.gguf".format(candidateStem, index, total)).exists() }

        if (!conflicts(stem)) return stem
        var counter = 1
        while (conflicts("${stem}_$counter")) counter++
        return "${stem}_$counter"
    }

    private fun buildStoredModel(primaryFile: File, shards: List<File>): StoredModel {
        val totalSize = shards.sumOf(File::length)
        val latestModified = shards.maxOf(File::lastModified)
        val meta = metadata(primaryFile)
        val shardPaths = shards.map(File::getAbsolutePath)
        return if (meta != null) {
            StoredModel(
                id = "model_${primaryFile.nameWithoutExtension}",
                fileName = primaryFile.name,
                filePath = primaryFile.absolutePath,
                sizeBytes = totalSize,
                format = "GGUF",
                addedAt = latestModified,
                architecture = meta.architecture,
                quantization = meta.quantization,
                contextLength = meta.contextLength,
                embeddingLength = meta.embeddingLength,
                parameterCount = meta.parameterCount,
                modelName = meta.modelName,
                poolingType = meta.poolingType,
                shardCount = shards.size,
                shardPaths = shardPaths,
            )
        } else {
            StoredModel(
                id = "model_${primaryFile.nameWithoutExtension}",
                fileName = primaryFile.name,
                filePath = primaryFile.absolutePath,
                sizeBytes = totalSize,
                format = "Unknown",
                addedAt = latestModified,
                shardCount = shards.size,
                shardPaths = shardPaths,
            )
        }
    }
}
