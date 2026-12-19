package com.promenar.infinity.data.local.inference

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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
class LocalModelStorage(val modelsDir: File) {
    private val _changeVersion = MutableStateFlow(0L)
    /** 本机模型目录发生导入、删除或下载落盘后的递增版本，供导航侧栏与提供商列表实时刷新统计。 */
    val changeVersion: StateFlow<Long> = _changeVersion.asStateFlow()

    fun notifyChanged() {
        _changeVersion.update { it + 1L }
    }

    private companion object {
        val importCommit = Any()
        val shardPattern = Regex("^(.+)-(\\d{5})-of-(\\d{5})\\.gguf$", RegexOption.IGNORE_CASE)

        private data class CacheKey(val path: String, val size: Long, val modified: Long)
        private val parsedCache = ConcurrentHashMap<CacheKey, GgufMetadata?>()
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
    fun listModelsSnapshot(): List<StoredModel> {
        if (!modelsDir.isDirectory) return emptyList()
        val files = modelsDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("gguf", ignoreCase = true) }
            .orEmpty()
        if (files.isEmpty()) return emptyList()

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
        return models.sortedByDescending { it.addedAt }
    }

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

            // 仅校验首片（或单文件）的 GGUF 魔数与头元数据，防止导入损坏文件。
            GgufParser.parse(stagedPairs.first().first.absolutePath)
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
        val key = CacheKey(primaryFile.absolutePath, primaryFile.length(), primaryFile.lastModified())
        val meta = parsedCache.getOrPut(key) {
            runCatching { GgufParser.parse(primaryFile.absolutePath) }.getOrNull()
        }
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
