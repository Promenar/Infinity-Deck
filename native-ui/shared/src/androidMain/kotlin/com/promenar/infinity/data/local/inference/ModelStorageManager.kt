package com.promenar.infinity.data.local.inference

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ModelStorageManager(private val context: Context) {
    private companion object {
        val importCommit = Any()
    }

    private val storage: LocalModelStorage
        get() = LocalModelStorage(File(context.filesDir, "models"))

    val modelsDir: File
        get() = storage.ensureDirectory()

    suspend fun importModel(uri: Uri): Result<StoredModel> = withContext(Dispatchers.IO) {
        var staged: File? = null
        try {
            val filename = resolveFileName(uri)?.substringAfterLast('/')?.substringAfterLast(92.toChar()) ?: "model.gguf"
            require(filename.endsWith(".gguf", ignoreCase = true) && filename.length <= 180)
            val temp = File.createTempFile("import-", ".part", modelsDir)
            staged = temp
            val source = requireNotNull(context.contentResolver.openInputStream(uri)) { "无法打开模型" }
            source.use { input ->
                FileOutputStream(temp).use { output ->
                    input.copyTo(output, 65536)
                    output.fd.sync()
                }
            }
            val metadata = GgufParser.parse(temp.absolutePath)
            currentCoroutineContext().ensureActive()
            val file = synchronized(importCommit) {
                val destination = storage.resolveUniqueDestination(filename)
                Files.move(temp.toPath(), destination.toPath()).toFile()
            }
            val model = StoredModel(
                id = "model_${file.nameWithoutExtension}",
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                format = "GGUF",
                addedAt = file.lastModified(),
                architecture = metadata.architecture,
                quantization = metadata.quantization,
                contextLength = metadata.contextLength,
                embeddingLength = metadata.embeddingLength,
                parameterCount = metadata.parameterCount,
                modelName = metadata.modelName,
                poolingType = metadata.poolingType,
            )
            Result.success(model)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        } finally {
            staged?.delete()
        }
    }

    suspend fun listModels(): List<StoredModel> = storage.listModels()

    /** 同步读取本机 GGUF 清单，按文件大小与修改时间缓存已解析的 GGUF 头避免重复解析。 */
    internal fun listModelsSnapshot(): List<StoredModel> = storage.listModelsSnapshot()

    suspend fun deleteModel(filePath: String): Result<Unit> = storage.deleteModel(filePath)

    fun getModelSize(filePath: String): Long = storage.getModelSize(filePath)

    fun isImporting(fileName: String): Boolean = storage.isImporting(fileName)

    fun getAvailableStorageBytes(): Long = storage.getAvailableStorageBytes()

    private fun resolveFileName(uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx)
            }
        }
        return name ?: uri.lastPathSegment
    }
}
