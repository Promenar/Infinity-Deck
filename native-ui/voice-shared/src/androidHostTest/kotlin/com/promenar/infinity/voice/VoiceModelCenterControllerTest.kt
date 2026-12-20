package com.promenar.infinity.voice

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.model.catalog.LocalModelDefaults
import com.promenar.infinity.data.model.catalog.LocalModelProjectorSpec
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.RecordingAsrDownload
import com.promenar.infinity.recording.RecordingAsrFile
import com.promenar.infinity.recording.RecordingAsrModelManager
import com.promenar.infinity.recording.RecordingAsrPackage
import com.promenar.infinity.recording.RecordingRefineDownload
import com.promenar.infinity.recording.RecordingRefineModelManager
import com.promenar.infinity.recording.RecordingRefinePackage
import com.promenar.infinity.recording.RecordingSpeakerDownload
import com.promenar.infinity.recording.RecordingSpeakerModelManager
import com.promenar.infinity.recording.RecordingSpeakerPackage
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.ai.createVoiceLocalModelStorage
import com.promenar.infinity.voice.models.VoiceModelCardId
import com.promenar.infinity.voice.models.VoiceModelCenterController
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class VoiceModelCenterControllerTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `聚合 4 张离线模型卡片状态、严格过滤 RECORDING_ORGANIZE、下载零 mmproj 请求并精确统计总磁盘占用`() {
        runBlocking {
            val asrRoot = tempDir.resolve("asr-models").toFile().apply { mkdirs() }
            val speakerRoot = tempDir.resolve("speaker-models").toFile().apply { mkdirs() }
            val modelsDir = tempDir.resolve("llm-models").toFile().apply { mkdirs() }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

            // 构造轻量级测试包规格，便于在磁盘真实落盘校验字节统计与删除清理
            val asrSpec = RecordingAsrPackage(
                version = "x-asr-test-v1",
                archiveRoot = "x-asr-test-v1",
                url = "https://example.invalid/x-asr.tar.bz2",
                bytes = 1024L,
                sha256 = "0".repeat(64),
                files = listOf(
                    RecordingAsrFile("encoder.int8.onnx", 1200L, "1".repeat(64)),
                    RecordingAsrFile("tokens.txt", 32L, "2".repeat(64)),
                ),
                vocab = RecordingAsrFile("bpe.vocab", 48L, "3".repeat(64)),
            )
            val refineSpec = RecordingRefinePackage(
                version = "sense-voice-test-v1",
                baseUrl = "https://example.invalid/sensevoice/",
                files = listOf(
                    RecordingAsrFile("model.int8.onnx", 2048L, "4".repeat(64)),
                    RecordingAsrFile("tokens.txt", 64L, "5".repeat(64)),
                ),
            )
            val speakerSpec = RecordingSpeakerPackage(
                segmentation = RecordingAsrFile("segmentation.onnx", 512L, "6".repeat(64)),
                segmentationUrl = "https://example.invalid/seg.onnx",
                segmentationArchiveFallbackUrl = "https://example.invalid/seg.tar.bz2",
                segmentationArchiveEntry = "seg/model.onnx",
                segmentationArchiveBytes = 600L,
                segmentationArchiveSha256 = "7".repeat(64),
                embedding = RecordingAsrFile("campplus.onnx", 1536L, "8".repeat(64)),
                embeddingUrl = "https://example.invalid/emb.onnx",
                embeddingFallbackUrl = "https://example.invalid/emb-fallback.onnx",
            )

            // 预先安装 X-ASR 与 Speaker 模型到磁盘，SenseVoice 保持未安装
            val asrVersionBytes = installAsrOnDisk(asrRoot, asrSpec)
            installSpeakerOnDisk(speakerRoot, speakerSpec)

            val ggufLightBytes = buildMinimalGgufBytes(3072)
            val ggufBalancedBytes = buildMinimalGgufBytes(6144)
            val recLight = makeRecommendation(
                id = "gemma4-light",
                displayName = "Gemma 4 E2B Light",
                fileName = "Gemma-4-E2B-Q4_K_M.gguf",
                bytes = ggufLightBytes.size.toLong(),
                sha256 = Sha256Utils.hash(ggufLightBytes),
                tier = LocalModelTier.LIGHT,
                purposes = listOf(LocalModelPurpose.RECORDING_ORGANIZE, LocalModelPurpose.CHAT),
                withProjector = true,
            )
            val recBalanced = makeRecommendation(
                id = "qwen3-balanced",
                displayName = "Qwen3 4B Balanced",
                fileName = "Qwen3-4B-Q4_K_M.gguf",
                bytes = ggufBalancedBytes.size.toLong(),
                sha256 = Sha256Utils.hash(ggufBalancedBytes),
                tier = LocalModelTier.BALANCED,
                purposes = listOf(LocalModelPurpose.RECORDING_ORGANIZE),
                withProjector = true,
            )
            val recChatOnly = makeRecommendation(
                id = "chat-only-8b",
                displayName = "Chat Only 8B",
                fileName = "ChatOnly-8B-Q4_K_M.gguf",
                bytes = 8192L,
                sha256 = "c".repeat(64),
                tier = LocalModelTier.BALANCED,
                purposes = listOf(LocalModelPurpose.CHAT),
                withProjector = true,
            )
            val recEmbeddingOnly = makeRecommendation(
                id = "bge-embed",
                displayName = "BGE Embedding",
                fileName = "bge-m3-embed.gguf",
                bytes = 1024L,
                sha256 = "e".repeat(64),
                tier = LocalModelTier.LIGHT,
                purposes = listOf(LocalModelPurpose.EMBEDDING),
                withProjector = false,
            )
            val allCatalog = listOf(recLight, recBalanced, recChatOnly, recEmbeddingOnly)

            val requestedUrls = Collections.synchronizedList(mutableListOf<String>())
            val mockDownloadHttp = OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    val url = chain.request().url.toString()
                    requestedUrls += url
                    val bodyBytes = when {
                        url.endsWith(recLight.filename) -> ggufLightBytes
                        url.endsWith(recBalanced.filename) -> ggufBalancedBytes
                        else -> error("意外请求了未授权或 mmproj URL：$url")
                    }
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(bodyBytes.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                })
                .build()

            val downloader = ModelDownloader(modelsDir, mockDownloadHttp)
            val llmInstaller = RecordingModelInstaller(
                modelsDir = modelsDir,
                preferences = InMemoryKeyValueStore(),
                downloader = downloader,
                scope = scope,
                recommendations = { allCatalog },
            )
            val storage = createVoiceLocalModelStorage(modelsDir)
            val selector = VoiceLocalModelSelector(
                storage = storage,
                preferences = InMemoryKeyValueStore(),
                recommendationsProvider = { allCatalog },
            )
            val asrManager = RecordingAsrModelManager(
                root = asrRoot,
                scope = scope,
                download = NoopAsrDownload,
                asset = { "".byteInputStream() },
                spec = asrSpec,
            )
            val refineManager = RecordingRefineModelManager(
                root = asrRoot,
                scope = scope,
                download = NoopRefineDownload,
                spec = refineSpec,
            )
            val speakerManager = RecordingSpeakerModelManager(
                root = speakerRoot,
                scope = scope,
                download = NoopSpeakerDownload,
                spec = speakerSpec,
            )

            val controller = VoiceModelCenterController(
                asrRootDir = asrRoot,
                speakerRootDir = speakerRoot,
                asrManager = asrManager,
                refineManager = refineManager,
                speakerManager = speakerManager,
                llmInstaller = llmInstaller,
                localModelStorage = storage,
                localModelSelector = selector,
                scope = scope,
            )

            try {
                controller.refresh()
                val initial = controller.state.value
                assertThat(initial.cards).hasSize(4)
                assertThat(initial.realtimeAsr.assetState).isEqualTo(RecordingModelAssetState.Installed)
                assertThat(initial.offlineRefine.assetState).isEqualTo(RecordingModelAssetState.Missing)
                assertThat(initial.speakerDiarization.assetState).isEqualTo(RecordingModelAssetState.Installed)
                assertThat(initial.localSummaryLlm.assetState).isEqualTo(RecordingModelAssetState.Missing)

                // 候选列表必须仅含 RECORDING_ORGANIZE 两个推荐项（剔除 CHAT-only 与 EMBEDDING），且 expectedBytes 不含 mmproj！
                assertThat(initial.localLlmCandidates.map { it.id })
                    .containsExactly("gemma4-light", "qwen3-balanced")
                assertThat(initial.localLlmCandidates.first { it.id == "gemma4-light" }.expectedBytes)
                    .isEqualTo(ggufLightBytes.size.toLong())

                val expectedInitialBytes = (asrSpec.installedBytes + asrVersionBytes) + speakerSpec.installedBytes
                assertThat(initial.totalInstalledBytes).isEqualTo(expectedInitialBytes)

                // 尝试下载非 RECORDING_ORGANIZE 模型必须立即拒绝
                assertThrows<IllegalArgumentException> {
                    controller.download(VoiceModelCardId.LOCAL_SUMMARY_LLM, recommendationId = "chat-only-8b")
                }

                // 触发下载 gemma4-light：必须只请求主 GGUF URL，零 mmproj 下载请求！
                controller.download(VoiceModelCardId.LOCAL_SUMMARY_LLM, recommendationId = "gemma4-light")
                withTimeout(5_000) {
                    while (!File(modelsDir, recLight.filename).isFile) {
                        delay(20)
                    }
                    delay(50)
                }
                controller.refresh()

                assertThat(requestedUrls).containsExactly(recLight.url)
                assertThat(requestedUrls.none { "mmproj" in it }).isTrue()
                assertThat(modelsDir.listFiles().orEmpty().none { "mmproj" in it.name }).isTrue()

                // 再下载第二个推荐模型并切换默认选中项
                controller.download(VoiceModelCardId.LOCAL_SUMMARY_LLM, recommendationId = "qwen3-balanced")
                withTimeout(5_000) {
                    while (!File(modelsDir, recBalanced.filename).isFile) {
                        delay(20)
                    }
                    delay(50)
                }
                controller.selectDefaultLocalLlm(recBalanced.filename)
                val afterBothLlm = controller.state.value
                assertThat(afterBothLlm.localSummaryLlm.isInstalled).isTrue()
                assertThat(afterBothLlm.selectedLocalLlmFileName).isEqualTo(recBalanced.filename)
                assertThat(afterBothLlm.totalInstalledBytes).isEqualTo(
                    expectedInitialBytes + ggufLightBytes.size + ggufBalancedBytes.size,
                )

                // 删除一个本地摘要 GGUF 与说话人模型后，磁盘文件清空且总存储字节立即准确扣减
                assertThat(controller.delete(VoiceModelCardId.LOCAL_SUMMARY_LLM, recLight.filename).isSuccess).isTrue()
                assertThat(controller.delete(VoiceModelCardId.SPEAKER_DIARIZATION).isSuccess).isTrue()

                val afterDelete = controller.state.value
                assertThat(afterDelete.speakerDiarization.assetState).isEqualTo(RecordingModelAssetState.Missing)
                assertThat(afterDelete.speakerDiarization.installedBytes).isEqualTo(0L)
                assertThat(afterDelete.totalInstalledBytes).isEqualTo(
                    (asrSpec.installedBytes + asrVersionBytes) + ggufBalancedBytes.size,
                )
            } finally {
                controller.close()
                scope.cancel()
            }
        }
    }

    private fun installAsrOnDisk(asrRoot: File, spec: RecordingAsrPackage): Long {
        val dir = File(asrRoot, spec.version).apply { mkdirs() }
        for (file in spec.files + spec.vocab) {
            File(dir, file.name).writeBytes(ByteArray(file.bytes.toInt()) { 1 })
        }
        val versionBytes = spec.version.encodeToByteArray()
        File(dir, "version").writeBytes(versionBytes)
        return versionBytes.size.toLong()
    }

    private fun installSpeakerOnDisk(speakerRoot: File, spec: RecordingSpeakerPackage) {
        speakerRoot.mkdirs()
        File(speakerRoot, spec.segmentation.name).writeBytes(ByteArray(spec.segmentation.bytes.toInt()) { 2 })
        File(speakerRoot, spec.embedding.name).writeBytes(ByteArray(spec.embedding.bytes.toInt()) { 3 })
    }

    private fun buildMinimalGgufBytes(totalBytes: Int): ByteArray {
        val bytes = ByteArray(totalBytes)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("GGUF".encodeToByteArray())
            putInt(3)
            putLong(0L)
            putLong(0L)
        }
        return bytes
    }

    private fun makeRecommendation(
        id: String,
        displayName: String,
        fileName: String,
        bytes: Long,
        sha256: String,
        tier: LocalModelTier,
        purposes: List<LocalModelPurpose>,
        withProjector: Boolean,
    ) = LocalModelRecommendation(
        id = id,
        displayName = displayName,
        family = "qwen3",
        purposes = purposes,
        tier = tier,
        minRamGb = 4,
        minEngineBuild = 1,
        quantization = "Q4_K_M",
        format = "GGUF",
        filename = fileName,
        revision = "v1",
        bytes = bytes,
        sha256 = sha256,
        license = "Apache-2.0",
        url = "https://huggingface.co/example/models/resolve/main/$fileName",
        fallbackUrls = emptyList(),
        defaults = LocalModelDefaults(
            workload = ModelWorkload.GENERATIVE_TEXT,
            type = "llm",
            contextTokens = 8192,
            outputTokens = 512,
            capabilities = listOf("text"),
        ),
        mmproj = if (withProjector) {
            LocalModelProjectorSpec(
                filename = "${id}-mmproj-f16.gguf",
                quantization = "F16",
                bytes = 99_999L,
                sha256 = "f".repeat(64),
                url = "https://huggingface.co/example/models/resolve/main/${id}-mmproj-f16.gguf",
                fallbackUrls = emptyList(),
            )
        } else {
            null
        },
    )

    private object NoopAsrDownload : RecordingAsrDownload {
        override suspend fun download(spec: RecordingAsrPackage, directory: File, progress: (Long, Long) -> Unit): File =
            throw UnsupportedOperationException()
        override fun cancel() = Unit
    }

    private object NoopRefineDownload : RecordingRefineDownload {
        override suspend fun downloadFile(
            url: String,
            fileName: String,
            directory: File,
            expectedSha256: String,
            expectedBytes: Long,
            progress: (Long, Long) -> Unit,
        ): File = throw UnsupportedOperationException()
        override fun cancel() = Unit
    }

    private object NoopSpeakerDownload : RecordingSpeakerDownload {
        override suspend fun downloadFile(
            url: String,
            fileName: String,
            directory: File,
            expectedSha256: String,
            expectedBytes: Long,
            progress: (Long, Long) -> Unit,
        ): File = throw UnsupportedOperationException()
        override fun cancel() = Unit
    }
}
