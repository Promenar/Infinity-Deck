package com.promenar.infinity.data.local.inference

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

class ModelDownloadIntegrityException(message: String) : IOException(message)

/**
 * 跨端断点续传与 SHA-256 / GGUF 文件头校验下载器。
 *
 * 默认使用直连 [OkHttpClient]；主应用可在启动阶段通过 [registerDefaultClientDecorator] 注册可选内置代理钩子，
 * 独立录音应用或单元测试也可通过 [clientProvider] 注入自定义客户端工厂（惰性求值并跨独立下载句柄共享连接池）。
 */
class ModelDownloader(
    private val modelsDir: File,
    private val clientProvider: () -> OkHttpClient = { createDefaultModelDownloadClient() },
) {
    constructor(
        modelsDir: File,
        client: OkHttpClient,
    ) : this(
        modelsDir = modelsDir,
        clientProvider = { client },
    )

    private val client: OkHttpClient by lazy(clientProvider)

    companion object {
        @Volatile
        private var defaultClientDecorator: ((OkHttpClient.Builder) -> Unit)? = null

        /** 注册或清除全局默认下载客户端修饰钩子（例如 Infinity Deck 的按需内置代理路由）。 */
        fun registerDefaultClientDecorator(decorator: ((OkHttpClient.Builder) -> Unit)?) {
            defaultClientDecorator = decorator
        }

        fun resetDefaultClientDecorator() {
            defaultClientDecorator = null
        }

        fun createDefaultModelDownloadClient(): OkHttpClient =
            createModelDownloadClient(defaultClientDecorator)

        fun createModelDownloadClient(
            clientDecorator: ((OkHttpClient.Builder) -> Unit)? = defaultClientDecorator,
        ): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .apply { clientDecorator?.invoke(this) }
            .build()
    }

    data class DownloadState(
        val url: String,
        val fileName: String,
        val totalBytes: Long = -1,
        val downloadedBytes: Long = 0,
        val isDownloading: Boolean = false,
        val isComplete: Boolean = false,
        val error: String? = null,
    )

    @Volatile private var cancelled = false
    @Volatile private var call: Call? = null

    fun cancel() {
        cancelled = true
        call?.cancel()
    }

    /** 每个安装任务独立持有取消状态，同时复用连接池与客户端配置。 */
    fun forIndependentDownload(): ModelDownloader = ModelDownloader(modelsDir, client)

    suspend fun download(
        url: String,
        fileName: String,
        expectedSha256: String? = null,
        expectedBytes: Long? = null,
        onProgress: (Float) -> Unit = {},
    ): Result<StoredModel> = downloadWithFallback(listOf(url), fileName, expectedSha256, expectedBytes, onProgress)

    suspend fun downloadWithFallback(
        urls: List<String>,
        fileName: String,
        expectedSha256: String? = null,
        expectedBytes: Long? = null,
        onProgress: (Float) -> Unit = {},
    ): Result<StoredModel> = withContext(Dispatchers.IO) {
        if (!fileName.endsWith(".gguf", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("模型须为 GGUF 文件"))
        }
        if (urls.isEmpty()) return@withContext Result.failure(IllegalArgumentException("模型下载地址为空"))
        cancelled = false
        var failure: Throwable = IOException("模型下载失败")
        for (url in urls.distinct()) {
            currentCoroutineContext().ensureActive()
            if (cancelled) return@withContext Result.failure(CancellationException("下载已取消"))
            val result = downloadFileInternal(
                url, fileName, modelsDir, expectedSha256, expectedBytes,
                validate = { GgufParser.parse(it.absolutePath) },
                onProgress = { done, total -> if (total > 0) onProgress(done.toFloat() / total) },
            )
            val error = result.exceptionOrNull()
            if (error == null) return@withContext result.map(::buildStoredModel)
            if (cancelled) return@withContext Result.failure(CancellationException("下载已取消"))
            if (error !is IOException) return@withContext Result.failure(error)
            if (error is ModelDownloadIntegrityException && File(modelsDir, "$fileName.part").exists()) {
                return@withContext Result.failure(error)
            }
            failure = error
        }
        Result.failure(failure)
    }

    /** 普通文件下载与 GGUF 共用断点续传；取消和网络中断保留 part。 */
    suspend fun downloadFile(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String? = null,
        expectedBytes: Long? = null,
        validate: (File) -> Unit = {},
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        cancelled = false
        downloadFileInternal(url, fileName, directory, expectedSha256, expectedBytes, validate, onProgress)
    }

    private suspend fun downloadFileInternal(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String?,
        expectedBytes: Long?,
        validate: (File) -> Unit,
        onProgress: (Long, Long) -> Unit,
    ): Result<File> {
        var tempFile: File? = null
        return try {
            require(
                fileName.isNotBlank() && fileName == File(fileName).name &&
                    fileName !in setOf(".", "..") && '\\' !in fileName && '\u0000' !in fileName,
            )
            if (!directory.isDirectory) directory.mkdirs()
            check(directory.isDirectory) { "无法创建模型下载目录" }
            val destination = File(directory, fileName)
            val partial = File(directory, "$fileName.part")
            tempFile = partial
            suspend fun checkActive() {
                currentCoroutineContext().ensureActive()
                if (cancelled) throw CancellationException("下载已取消")
            }
            suspend fun verify(file: File) {
                checkActive()
                if (expectedBytes != null && file.length() != expectedBytes) {
                    throw ModelDownloadIntegrityException("模型文件长度不符")
                }
                if (expectedSha256 != null) {
                    val digest = MessageDigest.getInstance("SHA-256")
                    file.inputStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            checkActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                        }
                    }
                    if (digest.digest().joinToString("") { "%02x".format(it) } != expectedSha256) {
                        throw ModelDownloadIntegrityException("模型文件摘要不符")
                    }
                }
                try {
                    validate(file)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    throw ModelDownloadIntegrityException("模型文件格式无效")
                }
            }
            if (destination.exists()) {
                val valid = try {
                    verify(destination)
                    true
                } catch (e: ModelDownloadIntegrityException) {
                    if (!destination.delete()) throw e
                    false
                }
                if (valid) return Result.success(destination)
            }
            if (expectedBytes != null && partial.length() > expectedBytes && !partial.delete()) {
                throw ModelDownloadIntegrityException("无法清除超出预期大小的模型文件")
            }
            var start = partial.length()
            if (expectedBytes == null || start != expectedBytes) {
                checkActive()
                val request = Request.Builder().url(url).apply {
                    if (start > 0) header("Range", "bytes=$start-")
                }.build()
                val requestCall = client.newCall(request)
                call = requestCall
                checkActive()
                requestCall.execute().use { response ->
                    if (response.code != 200 && response.code != 206) {
                        throw IOException("下载响应异常：${response.code}")
                    }
                    val body = response.body ?: throw IOException("下载响应为空")
                    if (response.code == 206) {
                        val range = Regex("bytes (\\d+)-(\\d+)/(\\d+)").matchEntire(response.header("Content-Range").orEmpty())
                            ?: throw IOException("下载范围响应无效")
                        if (range.groupValues[1].toLong() != start ||
                            expectedBytes != null && range.groupValues[3].toLong() != expectedBytes
                        ) {
                            throw IOException("下载范围不匹配")
                        }
                    } else start = 0
                    val total = expectedBytes ?: (body.contentLength().takeIf { it >= 0 }?.plus(start) ?: -1L)
                    onProgress(start, total)
                    body.byteStream().use { input ->
                        FileOutputStream(partial, start > 0).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var done = start
                            try {
                                while (true) {
                                    checkActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    if (expectedBytes != null && count > expectedBytes - done) {
                                        throw ModelDownloadIntegrityException("模型文件超出预期大小")
                                    }
                                    output.write(buffer, 0, count)
                                    done += count
                                    onProgress(done, total)
                                }
                            } finally {
                                output.fd.sync()
                            }
                        }
                    }
                }
            }
            verify(partial)
            checkActive()
            Files.move(partial.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Result.success(destination)
        } catch (e: Exception) {
            if (e is ModelDownloadIntegrityException) tempFile?.delete()
            Result.failure(if (cancelled) CancellationException("下载已取消") else e)
        } finally {
            call = null
        }
    }

    fun cleanupPartial(fileName: String) {
        require(fileName == File(fileName).name)
        File(modelsDir, "$fileName.part").delete()
    }

    private fun buildStoredModel(file: File): StoredModel {
        return try {
            val meta = GgufParser.parse(file.absolutePath)
            StoredModel(
                id = "model_${file.nameWithoutExtension}",
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                format = "GGUF",
                addedAt = file.lastModified(),
                architecture = meta.architecture,
                quantization = meta.quantization,
                contextLength = meta.contextLength,
                embeddingLength = meta.embeddingLength,
                parameterCount = meta.parameterCount,
                modelName = meta.modelName,
                poolingType = meta.poolingType,
            )
        } catch (_: Exception) {
            StoredModel(
                id = "model_${file.nameWithoutExtension}",
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                format = "GGUF",
                addedAt = file.lastModified(),
            )
        }
    }
}
