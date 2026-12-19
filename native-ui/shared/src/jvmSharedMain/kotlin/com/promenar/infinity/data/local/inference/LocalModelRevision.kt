package com.promenar.infinity.data.local.inference

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.data.model.catalog.LOCAL_LLAMA_ENGINE_BUILD
import com.promenar.infinity.data.model.catalog.LocalModelDefaults
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.ModelWorkload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal object RecordingModelPackage {
    const val quantization = "Q4_K_M"
    const val displayName = "Qwen3.5-2B"
    const val revision = "f6d5376be1edb4d416d56da11e5397a961aca8ae"
    const val sha256 = "aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223"
    const val bytes = 1280835840L
    const val filename = "Qwen3.5-2B-Q4_K_M-f6d5376.gguf"
    const val url = "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/$revision/Qwen3.5-2B-Q4_K_M.gguf"
    const val LEGACY_QWEN3_06B_FILENAME = "Qwen3-0.6B-Q8_0-23749fe.gguf"

    // 目录尚未初始化时兼容旧调用者，正常安装优先使用运行时目录。
    val recommendation = LocalModelRecommendation(
        id = "qwen3.5-2b-q4_k_m",
        displayName = displayName,
        family = "qwen",
        purposes = listOf(LocalModelPurpose.RECORDING_ORGANIZE, LocalModelPurpose.CHAT),
        tier = LocalModelTier.BALANCED,
        minRamGb = 8,
        minEngineBuild = LOCAL_LLAMA_ENGINE_BUILD,
        quantization = quantization,
        format = "GGUF",
        filename = filename,
        revision = revision,
        bytes = bytes,
        sha256 = sha256,
        license = "Apache-2.0",
        url = url,
        fallbackUrls = listOf(url.replace("https://huggingface.co/", "https://hf-mirror.com/")),
        defaults = LocalModelDefaults(
            ModelWorkload.GENERATIVE_TEXT, "reasoning", 32768, 4096,
            listOf("chat", "reasoning", "toolcalling"), 1050, 1400, 384,
        ),
    )

    val legacyRecommendation = recommendation.copy(
        id = "qwen3-0.6b-q8_0",
        displayName = "Qwen3-0.6B",
        tier = LocalModelTier.LIGHT,
        minRamGb = 6,
        quantization = "Q8_0",
        filename = LEGACY_QWEN3_06B_FILENAME,
        revision = "23749fefcc72300e3a2ad315e1317431b06b590a",
        bytes = 639446688L,
        sha256 = "9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031",
        url = "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/23749fefcc72300e3a2ad315e1317431b06b590a/Qwen3-0.6B-Q8_0.gguf",
        fallbackUrls = emptyList(),
        defaults = recommendation.defaults.copy(
            recordingBatchCharBudget = 420,
            recordingOverviewCharBudget = 640,
            recordingMaxOutputTokens = 208,
        ),
    )
}

internal data class LocalModelRevision(val path: String, val sha256: String)

internal class LocalModelRevisionStore(private val modelsDir: File, private val preferences: KeyValueStore) {

    fun read(): LocalModelRevision? {
        val name = preferences.getString("name", null)?.takeIf { File(it).name == it } ?: return null
        val digest = preferences.getString("sha256", null) ?: return null
        return LocalModelRevision(File(modelsDir, name).absolutePath, digest)
    }

    suspend fun pin(path: String): LocalModelRevision = withContext(Dispatchers.IO) {
        val file = File(path).canonicalFile
        require(file.parentFile == modelsDir.canonicalFile && file.isFile)
        require(file.extension.equals("gguf", ignoreCase = true))
        GgufParser.parse(file.absolutePath)
        val digest = Sha256Utils.hashFile(file)
        check(preferences.edit().putString("name", file.name).putString("sha256", digest).commit())
        requireNotNull(read())
    }

    suspend fun unpin() = withContext(Dispatchers.IO) { check(preferences.edit().clear().commit()) }

    suspend fun verify(revision: LocalModelRevision): Boolean = withContext(Dispatchers.IO) {
        val file = File(revision.path)
        file.isFile && file.canonicalFile.parentFile == modelsDir.canonicalFile &&
            Sha256Utils.hashFile(file) == revision.sha256
    }
}
