package com.promenar.infinity.data.local.inference

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.promenar.infinity.InfinityApplication
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ModelStorageManager(private val context: Context) {
    private val storage: LocalModelStorage =
        (context.applicationContext as? InfinityApplication)?.localModelStorage
            ?: LocalModelStorage(File(context.filesDir, "models"))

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
            require(!metadata.isProjector && !GgufParser.isProjectorFileName(filename)) {
                "视觉编码器（mmproj）请通过专用导入入口添加"
            }
            currentCoroutineContext().ensureActive()
            val file = storage.commitImportedFile(temp, filename)
            storage.notifyChanged()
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

    suspend fun importProjector(uri: Uri): Result<StoredProjector> = withContext(Dispatchers.IO) {
        try {
            val filename = resolveFileName(uri) ?: "encoder.gguf"
            storage.importProjectorStream(filename) {
                requireNotNull(context.contentResolver.openInputStream(uri)) { "无法打开视觉编码器" }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        }
    }

    fun listProjectorsSnapshot(): List<StoredProjector> = storage.listProjectorsSnapshot()

    suspend fun listProjectors(): List<StoredProjector> = storage.listProjectors()

    suspend fun deleteProjector(filePath: String): Result<Unit> = storage.deleteProjector(filePath)

    fun resolveProjectorForModel(
        modelFileName: String,
        explicitFileName: String?,
        recommendedFileName: String? = null,
    ): StoredProjector? = storage.resolveProjectorForModel(modelFileName, explicitFileName, recommendedFileName)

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
