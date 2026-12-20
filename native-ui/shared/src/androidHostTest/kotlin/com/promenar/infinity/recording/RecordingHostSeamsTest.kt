package com.promenar.infinity.recording

import android.content.Intent
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.inference.ModelDownloadIntegrityException
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.DefaultRecordingAtomicFiles
import com.promenar.infinity.recording.contracts.NoOpRecordingLogger
import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingAtomicFiles
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioDescriptor
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import com.promenar.infinity.recording.contracts.RecordingBinaryDownloadGateway
import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingDigest
import com.promenar.infinity.recording.contracts.RecordingExportSink
import com.promenar.infinity.recording.contracts.RecordingLibraryEntry
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingLogger
import com.promenar.infinity.recording.contracts.RecordingModelAssetLease
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.recording.contracts.RecordingModelDownloadPort
import com.promenar.infinity.recording.contracts.RecordingModelIntegrityException
import com.promenar.infinity.recording.contracts.RecordingModelKeys
import com.promenar.infinity.recording.contracts.RecordingRecommendedModelCatalog
import com.promenar.infinity.recording.contracts.RecordingRecommendedModelEntry
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.contracts.RecordingTextRequest
import com.promenar.infinity.recording.contracts.RecordingTextResult
import com.promenar.infinity.recording.contracts.RecordingTextTask
import com.promenar.infinity.recording.contracts.StaleRecordingTextResultException
import com.promenar.infinity.recording.host.InfinityRecordingBinaryDownloadGateway
import com.promenar.infinity.recording.host.InfinityRecordingModelAssetGateway
import com.promenar.infinity.recording.host.InfinityRecordingModelDownloadPort
import com.promenar.infinity.recording.host.InfinityRecordingTextProcessingGateway
import com.promenar.infinity.recording.host.RecordingAsrHttpDownload
import com.promenar.infinity.recording.host.RecordingRefineHttpDownload
import com.promenar.infinity.recording.host.RecordingSpeakerHttpDownload
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecordingHostSeamsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun brandConfigPreservesLegacyLinkAndSupportsCustomBrand() {
        val defaults = RecordingBrandConfig()
        assertEquals("Infinity Deck", defaults.displayName)
        assertEquals("infinitydeck", defaults.deepLinkScheme)
        assertEquals("com.promenar.infinity.action.OPEN_RECORDING", defaults.openAction)
        assertEquals("infinitydeck://recording/open", defaults.openUri)
        assertEquals(RECORDING_LINK_ACTION, defaults.openAction)
        assertEquals(RECORDING_LINK_URI, defaults.openUri)
        assertTrue(matchesRecordingLink(defaults.openAction, null))
        assertTrue(matchesRecordingLink(Intent.ACTION_VIEW, defaults.openUri))

        val custom = RecordingBrandConfig("录音应用", "example", "example.action.OPEN_RECORDING")
        assertEquals("录音应用", custom.displayName)
        assertEquals("example://recording/open", custom.openUri)
        assertTrue(matchesRecordingLink(custom.openAction, null, custom))
        assertTrue(matchesRecordingLink(Intent.ACTION_VIEW, custom.openUri, custom))
        assertFalse(matchesRecordingLink(defaults.openAction, null, custom))
        assertFalse(matchesRecordingLink(Intent.ACTION_VIEW, defaults.openUri, custom))
        assertFalse(matchesRecordingLink(Intent.ACTION_VIEW, "example://recording/other", custom))
        assertFalse(matchesRecordingLink(null, custom.openUri, custom))
    }

    @Test
    fun atomicFilesReplaceExistingContentAndCleanTemporaryFilesOnFailure() {
        val root = temporaryFolder.newFolder("atomic-files")
        val target = File(root, "nested/data.txt")
        val files: RecordingAtomicFiles = DefaultRecordingAtomicFiles
        files.writeTextAtomically(target, "初始内容")
        assertEquals("初始内容", target.readText())
        val bytes = byteArrayOf(0, 1, 2, -1)
        files.writeBytesAtomically(target, bytes)
        assertArrayEquals(bytes, target.readBytes())
        assertEquals(listOf(target.name), target.parentFile!!.list()!!.toList())

        val directoryTarget = File(root, "occupied").apply { mkdirs() }
        val child = File(directoryTarget, "keep.txt").apply { writeText("保留") }
        expectFailure<IOException> { files.writeTextAtomically(directoryTarget, "替换失败") }
        assertEquals("保留", child.readText())
        assertEquals(setOf("nested", "occupied"), root.list()!!.toSet())
    }

    @Test
    fun storeVoiceStoreAndEnvelopeUseInjectedAtomicFiles() = runBlocking {
        val root = temporaryFolder.newFolder("injected-files")
        val names = mutableListOf<String>()
        val files = object : RecordingAtomicFiles {
            override fun writeBytesAtomically(target: File, bytes: ByteArray) {
                names.add(target.name)
                DefaultRecordingAtomicFiles.writeBytesAtomically(target, bytes)
            }

            override fun writeTextAtomically(target: File, text: String) {
                writeBytesAtomically(target, text.encodeToByteArray())
            }
        }
        val store = RecordingStore(root, atomicFiles = files)
        val session = store.newSession("录音")
        store.write(session)
        assertEquals(session, store.readSession(session.id))
        val voiceFile = File(root, "voice.json")
        val voiceStore = RecordingVoiceStore(voiceFile, files)
        voiceStore.write(emptyList())
        assertTrue(voiceStore.read().isEmpty())
        val ref = RecordingAudioRef(session.id)
        assertTrue(store.envelopeRepository.loadOrBuild(
            store.envelopeFile(session.id), ref, 0L, FakeAudioSourceProvider(ShortArray(0)),
        ).isEmpty())
        assertEquals(listOf("transcript.json", voiceFile.name, "envelope.json"), names)
    }

    @Test
    fun loggerDiagnosticSupportsExistingStringLoggerAndNoOp() {
        val events = mutableListOf<Pair<String, Map<String, String>>>()
        val logger = object : RecordingLogger {
            override fun info(event: String, fields: Map<String, String>) {
                events.add(event to fields)
            }

            override fun warn(event: String, fields: Map<String, String>) = Unit
            override fun error(event: String, cause: Throwable?, fields: Map<String, String>) = Unit
        }
        val fields = mapOf("audio_ms" to 120L, "beam_search" to true, "label" to "测试")
        logger.diagnostic("recording.decode", fields)
        assertEquals(listOf("recording.decode" to mapOf(
            "audio_ms" to "120", "beam_search" to "true", "label" to "测试",
        )), events)
        NoOpRecordingLogger.diagnostic("recording.decode", fields)
        val decoderLogger = object : RecordingLogger by logger {
            override fun diagnostic(event: String, fields: Map<String, Any?>) {
                assertEquals("recording.decode", event)
                assertEquals(100L, fields["audio_ms"])
                assertEquals(false, fields["beam_search"])
                assertEquals(0, fields["hotword_count"])
                logger.diagnostic(event, fields)
            }
        }
        val decoder = createRecordingDecoder(
            RecordingDecoderRequest(null, emptyList(), emptySet()), mockk(), decoderLogger,
        )
        decoder.accept(ShortArray(1_600))
        decoder.close()
        assertEquals(2, events.size)
    }

    @Test
    fun binaryDownloadAdaptersForwardFilesProgressIntegrityFailureAndCancellation() = runBlocking {
        val directory = temporaryFolder.newFolder("binary-adapters")
        val gateway = mockk<RecordingBinaryDownloadGateway>(relaxed = true)
        val spec = RecordingAsrPackage.CURRENT
        val asrFile = File(directory, spec.archiveName)
        val progress = mockk<(Long, Long) -> Unit>(relaxed = true)
        coEvery {
            gateway.downloadFile(spec.url, spec.archiveName, directory, spec.sha256, spec.bytes, progress)
        } coAnswers {
            progress(spec.bytes, spec.bytes)
            asrFile
        }
        val asr = RecordingAsrHttpDownload(gateway)
        assertSame(asrFile, asr.download(spec, directory, progress))
        verify(exactly = 1) { progress(spec.bytes, spec.bytes) }
        asr.cancel()

        val url = "https://example.invalid/model"
        val hash = "0".repeat(64)
        val failure = RecordingModelIntegrityException("校验失败")
        val refineFile = File(directory, "refine.onnx")
        coEvery {
            gateway.downloadFile(url, refineFile.name, directory, hash, 3L, progress)
        } returns refineFile
        coEvery {
            gateway.downloadFile(url, "speaker.onnx", directory, hash, 4L, progress)
        } throws failure
        val refine = RecordingRefineHttpDownload(gateway)
        val speaker = RecordingSpeakerHttpDownload(gateway)
        assertSame(refineFile, refine.downloadFile(url, refineFile.name, directory, hash, 3L, progress))
        assertSame(failure, expectFailure<RecordingModelIntegrityException> {
            speaker.downloadFile(url, "speaker.onnx", directory, hash, 4L, progress)
        })
        refine.cancel()
        speaker.cancel()
        verify(exactly = 3) { gateway.cancel() }
    }

    @Test
    fun recommendedCatalogControlsBudgetsAndModelTimeoutThroughContracts() {
        val entry = RecordingRecommendedModelEntry(
            id = "test", displayName = "测试模型", filename = "test.gguf",
            recordingBatchCharBudget = 800, recordingOverviewCharBudget = 1200, recordingMaxOutputTokens = 300,
        )
        val catalog = RecordingRecommendedModelCatalog { listOf(entry) }
        val expected = LocalRecordingBudgets(800, 1200, 300)
        assertEquals(expected, resolveLocalRecordingBudgets("models/TEST.GGUF", catalog))
        assertEquals(expected, resolveLocalRecordingBudgets(entry.displayName, catalog))
        val fallback = LocalRecordingBudgets(
            LOCAL_POINT_BATCH_CHAR_BUDGET, LOCAL_OVERVIEW_CHAR_BUDGET, LOCAL_RECORDING_MAX_OUTPUT_TOKENS,
        )
        assertEquals(fallback, resolveLocalRecordingBudgets(entry.id, RecordingRecommendedModelCatalog {
            listOf(entry.copy(engineCompatible = false))
        }))
        val gateway = FakeTextGateway(RecordingCloudTarget("key", "模型"))
        val model = RecordingModel(gateway, { "说话人 $it" }, catalog = catalog)
        assertEquals(30_000L, model.stepTimeoutMs(true))
        assertEquals(240_000L, model.stepTimeoutMs(false))
        val customTimeoutGateway = object : RecordingTextProcessingGateway by gateway {
            override fun stepTimeoutMs(live: Boolean): Long = if (live) 12_000L else 360_000L
        }
        val customModel = RecordingModel(customTimeoutGateway, { "说话人 $it" }, catalog = catalog)
        assertEquals(12_000L, customModel.stepTimeoutMs(true))
        assertEquals(360_000L, customModel.stepTimeoutMs(false))
    }

    @Test
    fun recommendedModelDownloadPortDelegatesInstallerStateAndCommands() = runBlocking {
        val installer = mockk<RecordingModelInstaller>(relaxed = true)
        val manifest = RecordingModelPackage.recommendation
        val state = MutableStateFlow<ModelDownloader.DownloadState?>(null)
        every { installer.manifest } returns manifest
        every { installer.state } returns state
        every { installer.installed() } returns false
        val port: RecordingModelDownloadPort = InfinityRecordingModelDownloadPort(installer)
        assertEquals(manifest.id, port.manifest.id)
        assertEquals(manifest.filename, port.manifest.filename)
        assertFalse(port.installed())
        assertEquals(RecordingModelAssetState.Missing, port.state.first())
        state.value = ModelDownloader.DownloadState(manifest.url, manifest.filename, 10L, 3L, isDownloading = true)
        assertEquals(RecordingModelAssetState.Downloading(3L, 10L), port.state.first())
        port.start()
        port.pause()
        verify(exactly = 1) { installer.start() }
        verify(exactly = 1) { installer.pause(null) }
        every { installer.installed() } returns true
        assertTrue(port.installed())
        assertEquals(RecordingModelAssetState.Installed, port.state.first())
    }

    @Test
    fun recordingCoreDoesNotImportHostPrimitivesDirectly() {
        val relative = "src/jvmSharedMain/kotlin/com/promenar/infinity/recording/RecordingController.kt"
        val module = generateSequence(File(requireNotNull(System.getProperty("user.dir"))).absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(it, it.resolve("core-recording"), it.resolve("native-ui/core-recording")) }
            .first { it.resolve(relative).isFile }
        val files = listOf(
            "jvmSharedMain" to "RecordingController.kt",
            "jvmSharedMain" to "RecordingAudioArchiver.kt",
            "jvmSharedMain" to "RecordingStore.kt",
            "jvmSharedMain" to "RecordingSpeakers.kt",
            "jvmSharedMain" to "RecordingEnvelopeCache.kt",
            "androidMain" to "RecordingCaptureAndroid.kt",
            "androidMain" to "RecordingRecognizerAndroid.kt",
        )
        val forbidden = Regex("""(?m)^\s*import\s+.*\.(InfinityLogger|Sha256Utils|AtomicFileOps)(?:[.\s]|$)""")
        for ((sourceSet, filename) in files) {
            val source = module.resolve("src/$sourceSet/kotlin/com/promenar/infinity/recording/$filename")
            assertTrue("缺少录音核心源码 $filename", source.isFile)
            assertFalse("$filename 仍直接导入宿主原语", forbidden.containsMatchIn(source.readText()))
        }
    }

    @Test
    fun staleTranscriptRevisionThrowsStaleException() = runBlocking {
        val cloud = RecordingCloudTarget("cloud", "测试模型", "test-model")
        val session = RecordingSession(
            id = "text-session",
            createdAt = 1L,
            title = "会议",
            cloudConsent = cloud.key,
            segments = listOf(RecordingSegment(0L, 1000L, "讨论会议安排")),
            audio = RecordingAudioMetadata(audioRevision = 7L),
        )
        val gateway = FakeTextGateway(cloud)
        val model = RecordingModel(gateway, defaultSpeakerName = { "说话人 $it" })
        val progress = RecordingSummaryProgress(fingerprint = "test")
        val overviewProgress = progress.copy(
            cursor = 1,
            points = listOf(RecordingSummaryPoint(null, "讨论会议安排。", listOf(0L))),
        )

        val expectedRevision = 7_000_001L
        val failures = listOf(
            expectFailure<StaleRecordingTextResultException> {
                model.organize(session, 0..0, cloud, null, "") {}
            },
            expectFailure<StaleRecordingTextResultException> {
                model.summarizeBatch(session, progress, cloud, null, "")
            },
            expectFailure<StaleRecordingTextResultException> {
                model.advanceOverview(session, overviewProgress, cloud, null)
            },
        )
        failures.forEach { failure ->
            assertEquals(expectedRevision, failure.expectedRevision)
            assertEquals(expectedRevision - 1L, failure.actualRevision)
        }

        gateway.revisionOffset = 0L
        assertEquals("讨论会议安排。", model.organize(session, 0..0, cloud, null, "") {})
        val summarized = model.summarizeBatch(session, progress, cloud, null, "")
        assertEquals(1, summarized.cursor)
        assertEquals("会议安排要点。", summarized.points.single().text)
        val overview = model.advanceOverview(session, summarized, cloud, null)
        assertEquals(1, overview.overviewCursor)
        assertEquals("会议安排综述。", overview.overview)
        val tasks = listOf(
            RecordingTextTask.TRANSCRIPT_REFINEMENT,
            RecordingTextTask.MEETING_SUMMARY,
            RecordingTextTask.CONTENT_ORGANIZATION,
        )
        assertEquals(tasks + tasks, gateway.requests.map { it.task })
        assertTrue(gateway.requests.all { it.transcriptRevision == expectedRevision })
    }

    @Test
    fun infinityTextGatewayMapsTargetsTimeoutAndErrorLogs() = runBlocking {
        val config = UnifiedProviderConfig(
            protocolType = ProtocolType.Generic_OpenAI_Compat,
            baseUrl = "https://example.invalid/v1",
            apiKey = "",
            defaultModel = "test-model",
            projectId = "test-project",
            location = "test-location",
        )
        val route = ResolvedProviderModel("model", "test-model", "provider", "测试提供商", config)
        var currentRoute = route.copy(config = config.copy(protocolType = ProtocolType.Local))
        val local = SlotState(modelName = "local-model", modelPath = "local.gguf")
        val protocol = mockk<LlmProtocol>()
        val logger = mockk<RecordingLogger>(relaxed = true)
        val prompt = slot<PromptRequest>()
        coEvery { protocol.sendPrompt(capture(prompt)) } returns flowOf(
            StreamChunk.TextDelta("整理结果"),
            StreamChunk.Completed(CompletionReason.END_TURN),
        )
        val gateway = InfinityRecordingTextProcessingGateway(
            cloudRoute = { currentRoute },
            localModel = { local },
            cloudProtocol = { resolved ->
                assertEquals(route, resolved)
                protocol
            },
            localProtocol = { _, _ -> error("云端请求不应使用本地协议") },
            logger = logger,
        )

        assertNull(gateway.currentCloudTarget())
        assertEquals(RecordingLocalTarget("local-model", "local.gguf"), gateway.currentLocalTarget())
        currentRoute = route
        val target = requireNotNull(gateway.currentCloudTarget())
        val fingerprintInput = listOf(
            route.providerId, route.remoteModelId, config.protocolType.persistedId,
            config.baseUrl, config.projectId, config.location,
        ).joinToString("\u0000")
        assertEquals(sha256(fingerprintInput.toByteArray()), target.key)
        assertEquals(64, target.key.length)
        assertEquals("测试提供商 · test-model", target.label)
        assertEquals(route.remoteModelId, target.modelId)
        currentRoute = route.copy(config = config.copy())
        assertEquals(target, gateway.currentCloudTarget())

        val request = RecordingTextRequest(
            task = RecordingTextTask.MEETING_SUMMARY,
            sessionId = "cloud-session",
            transcriptRevision = 9L,
            systemInstruction = "整理会议",
            input = "讨论安排",
            cloudTarget = target,
        )
        var firstOutputCount = 0
        assertEquals(
            RecordingTextResult("整理结果", route.remoteModelId, 9L),
            gateway.process(request) { firstOutputCount++ },
        )
        assertEquals(1, firstOutputCount)
        assertEquals(ReasoningEffort.LOW, prompt.captured.reasoningEffort)
        assertEquals(route.remoteModelId, prompt.captured.model)
        assertEquals(request.sessionId, prompt.captured.sessionId)

        coEvery { protocol.sendPrompt(any()) } returns flowOf(
            StreamChunk.TextDelta("部分"),
            StreamChunk.Error(code = GenerationFailureCode.TIMEOUT, retryable = true, retryAfterSeconds = 3),
        )
        expectFailure<TimeoutException> { gateway.process(request) }
        verify(exactly = 1) {
            logger.warn(
                "recording.model_error",
                mapOf(
                    "code" to GenerationFailureCode.TIMEOUT.name,
                    "retryable" to "true",
                    "retry_after_s" to "3",
                    "remote" to "true",
                    "chars" to "2",
                ),
            )
        }
        val extractionTimeout = expectFailure<TimeoutException> {
            gateway.process(request.copy(task = RecordingTextTask.HOTWORD_EXTRACTION))
        }
        assertEquals("热词提取请求超时", extractionTimeout.message)
    }

    @Test
    fun modelAssetGatewayEnsureAvailableIsIdempotentAndTracksLease() = runBlocking {
        val root = temporaryFolder.newFolder("assets")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val tokens = "张 1\n▁永 2\n".toByteArray()
            val vocab = "vocab".toByteArray()
            val payload = mapOf(
                "encoder.int8.onnx" to "encoder".toByteArray(),
                "decoder.onnx" to "decoder".toByteArray(),
                "joiner.int8.onnx" to "joiner".toByteArray(),
                "tokens.txt" to tokens,
            )
            val archive = File(root, "source.tar.bz2")
            BZip2CompressorOutputStream(archive.outputStream()).use { compressed ->
                TarArchiveOutputStream(compressed).use { tar ->
                    payload.forEach { (name, bytes) ->
                        val entry = TarArchiveEntry("upstream/$name").also {
                            it.size = bytes.size.toLong()
                        }
                        tar.putArchiveEntry(entry)
                        tar.write(bytes)
                        tar.closeArchiveEntry()
                    }
                }
            }
            val spec = RecordingAsrPackage(
                version = "test-version",
                archiveRoot = "upstream",
                url = "https://example.invalid/model",
                bytes = archive.length(),
                sha256 = sha256(archive.readBytes()),
                files = payload.map { (name, bytes) ->
                    RecordingAsrFile(name, bytes.size.toLong(), sha256(bytes))
                },
                vocab = RecordingAsrFile("bpe.vocab", vocab.size.toLong(), sha256(vocab)),
            )
            val downloads = AtomicInteger()
            val asrDownload = object : RecordingAsrDownload {
                override suspend fun download(
                    spec: RecordingAsrPackage,
                    directory: File,
                    progress: (Long, Long) -> Unit,
                ): File {
                    downloads.incrementAndGet()
                    directory.mkdirs()
                    progress(spec.bytes, spec.bytes)
                    return archive.copyTo(File(directory, spec.archiveName), overwrite = true)
                }

                override fun cancel() = Unit
            }
            val asr = RecordingAsrModelManager(
                File(root, "asr"), scope, asrDownload, { vocab.inputStream() }, spec,
            ) { Long.MAX_VALUE }
            val refine = RecordingRefineModelManager(File(root, "refine"), scope, mockk())
            val speaker = RecordingSpeakerModelManager(File(root, "speaker"), scope, mockk())
            val gateway = InfinityRecordingModelAssetGateway(asr, refine, speaker, logger = NoOpRecordingLogger)
            val key = RecordingModelKeys.asrStreaming(spec.version)

            assertEquals(RecordingModelAssetState.Missing, gateway.observe(key).first())
            withTimeout(10_000L) {
                gateway.ensureAvailable(key)
                gateway.ensureAvailable(key)
            }
            assertEquals(1, downloads.get())
            assertEquals(RecordingModelAssetState.Installed, gateway.observe(key).first())
            assertFalse(gateway.isLeased(key))
            assertTrue(gateway.canClean(key))

            val lease: RecordingModelAssetLease = gateway.acquire(key)
            try {
                assertEquals(key, lease.key)
                val tokenFile = File(requireNotNull(asr.installedDirectory()), "tokens.txt")
                assertEquals(tokenFile.absolutePath, lease.localPath("tokens.txt"))
                assertArrayEquals(tokens, File(lease.localPath("tokens.txt")).readBytes())
                assertTrue(gateway.isLeased(key))
                assertFalse(gateway.canClean(key))
            } finally {
                lease.close()
                lease.close()
            }
            assertFalse(gateway.isLeased(key))
            assertTrue(gateway.canClean(key))
            assertEquals(1, downloads.get())
        } finally {
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    @Test
    fun binaryDownloadGatewayTranslatesIntegrityException() = runBlocking {
        val directory = temporaryFolder.newFolder("download")
        val downloader = mockk<ModelDownloader>()
        val cause = ModelDownloadIntegrityException("bad sha")
        val url = "https://example.invalid/model"
        val hash = "0".repeat(64)
        coEvery {
            downloader.downloadFile(url, "model.bin", directory, hash, 10L, any(), any())
        } returns Result.failure<File>(cause)

        val gateway = InfinityRecordingBinaryDownloadGateway(downloader)
        val failure = expectFailure<RecordingModelIntegrityException> {
            gateway.downloadFile(url, "model.bin", directory, hash, 10L) { _, _ -> }
        }
        assertEquals("bad sha", failure.message)
        assertSame(cause, failure.cause)
        coVerify(exactly = 1) {
            downloader.downloadFile(url, "model.bin", directory, hash, 10L, any(), any())
        }
    }

    @Test
    fun libraryGatewayUpsertIsIdempotentRetriesAfterFailureAndRemoves() = runBlocking {
        val backend = FakeLibraryBackend()
        val gateway = BackendRecordingLibraryGateway { backend }
        val entry = RecordingLibraryEntry("session1", "会议", 1000L, 2L, 3L)
        val content = "# 会议记录"
        val hash = sha256(content.toByteArray())
        val writes = mutableListOf<Pair<String?, String>>()
        val prepare: suspend (String?, String) -> Unit = { base, target ->
            writes.add(base to target)
        }

        val created = gateway.upsert(entry, content, prepare)
        assertEquals("library/会议-session1.md", created.documentPath)
        assertEquals(hash, created.contentHash)
        assertEquals(entry.copy(documentPath = created.documentPath, contentHash = hash), created)
        assertEquals(listOf("create:session1", "confirm:session1"), backend.events)
        assertEquals(listOf(null to hash), writes)

        backend.events.clear()
        assertEquals(created, gateway.upsert(entry, content, prepare))
        assertEquals(listOf("confirm:session1"), backend.events)
        assertEquals(listOf(null to hash), writes)

        val retryEntry = entry.copy(sessionId = "session2")
        backend.events.clear()
        backend.failNextCreate = true
        expectFailure<IOException> { gateway.upsert(retryEntry, content, prepare) }
        assertNull(gateway.find(retryEntry.sessionId))
        assertEquals(listOf("create:session2"), backend.events)

        val retried = gateway.upsert(retryEntry, content, prepare)
        assertEquals("library/会议-session2.md", retried.documentPath)
        assertEquals(hash, retried.contentHash)
        assertEquals(
            listOf("create:session2", "create:session2", "confirm:session2"),
            backend.events,
        )
        assertEquals(List(3) { null to hash }, writes)
        val found = requireNotNull(gateway.find(retryEntry.sessionId))
        assertEquals(retryEntry.sessionId, found.sessionId)
        assertEquals(retried.documentPath, found.documentPath)
        assertEquals(hash, found.contentHash)

        val updatedContent = "# 更新的会议记录"
        val updatedHash = sha256(updatedContent.toByteArray())
        val updated = gateway.upsert(entry, updatedContent, prepare)
        assertEquals(created.documentPath, updated.documentPath)
        assertEquals(updatedHash, updated.contentHash)
        assertEquals(hash to updatedHash, writes.last())
        assertEquals("update:session1", backend.events.last())

        gateway.remove(retryEntry.sessionId)
        assertNull(gateway.find(retryEntry.sessionId))
        gateway.remove(retryEntry.sessionId)
        assertNull(gateway.find(retryEntry.sessionId))
        assertEquals(updatedHash, gateway.find(entry.sessionId)?.contentHash)
    }

    @Test
    fun exporterStreamsWavToSinkAndClosesReader() = runBlocking {
        val samples = testSamples()
        val session = audioSession(samples)
        val source = FakeAudioSourceProvider(samples)
        val exporter = RecordingExporter(
            cacheDir = { temporaryFolder.root },
            audioSourceProvider = source,
        )
        val sink = MemoryExportSink()
        sink.use {
            exporter.exportToSink(RecordingExportRequest(session, format = RecordingExportFormat.WAV), it)
            assertFalse(it.closed)
        }

        assertEquals(RecordingAudioRef(session.id, session.audio.audioRevision), source.reader.descriptor.ref)
        assertTrue(source.reader.closed)
        assertTrue(sink.closed)
        val bytes = sink.output.toByteArray()
        val pcm = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
            samples.forEach { putShort(it) }
        }.array()
        assertEquals(44 + pcm.size, bytes.size)
        assertEquals(44, sink.writeSizes.first())
        assertTrue(sink.writeSizes.size > 2)

        val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", bytes.decodeToString(0, 4))
        assertEquals(36 + pcm.size, header.getInt(4))
        assertEquals("WAVEfmt ", bytes.decodeToString(8, 16))
        assertEquals(16, header.getInt(16))
        assertEquals(1, header.getShort(20).toInt())
        assertEquals(1, header.getShort(22).toInt())
        assertEquals(16_000, header.getInt(24))
        assertEquals(32_000, header.getInt(28))
        assertEquals(2, header.getShort(32).toInt())
        assertEquals(16, header.getShort(34).toInt())
        assertEquals("data", bytes.decodeToString(36, 40))
        assertEquals(pcm.size, header.getInt(40))
        assertArrayEquals(pcm, bytes.copyOfRange(44, bytes.size))
        assertEquals(samples.size.toLong(), source.reader.positionFrames)
    }

    @Test
    fun exporterCancellationClosesReaderAndCleansStagingDirectory() = runBlocking {
        val cacheDir = temporaryFolder.newFolder("cache")
        val samples = testSamples()
        val session = audioSession(samples)
        val writing = CompletableDeferred<Unit>()
        val source = FakeAudioSourceProvider(samples) { position ->
            // 下一次读取时，前一批 PCM 已经写入临时文件。
            if (position > 0L) {
                writing.complete(Unit)
                awaitCancellation()
            }
        }
        val exporter = RecordingExporter(cacheDir = { cacheDir }, audioSourceProvider = source)
        val job = launch {
            exporter.export(session, RecordingExportFormat.WAV, RecordingExportScope.RAW_ONLY)
        }
        val stagingRoot = File(cacheDir, "recording-export")
        try {
            withTimeout(5_000L) { writing.await() }
            assertFalse(source.reader.closed)
            val staged = requireNotNull(stagingRoot.listFiles()).single()
            assertTrue(staged.isDirectory)
            assertTrue(requireNotNull(staged.listFiles()).single().length() > 44L)
        } finally {
            job.cancelAndJoin()
        }
        assertTrue(job.isCancelled)
        assertTrue(source.reader.closed)
        assertTrue(requireNotNull(stagingRoot.listFiles()).isEmpty())
    }

    @Test
    fun exporterCopiesVerifiedM4aArchiveAndSkipsDocumentRenderer() = runBlocking {
        val archiveBytes = ByteArray(150_001) { (it * 31).toByte() }
        val archiveFile = temporaryFolder.newFile("archive.m4a").apply { writeBytes(archiveBytes) }
        val samples = testSamples()
        val session = audioSession(samples)
        val archivedSession = session.copy(
            audio = session.audio.copy(
                availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
                archive = RecordingArchiveInfo(
                    format = RecordingAudioFormat.M4A_AAC_LC,
                    audioRevision = session.audio.audioRevision,
                    pcmFrameCount = samples.size.toLong(),
                    encodedBytes = archiveBytes.size.toLong(),
                    sha256 = sha256(archiveBytes),
                    createdAtEpochMs = 1L,
                    targetBitrate = 48_000,
                    verificationVersion = 1,
                ),
            ),
        )
        val lookups = mutableListOf<Pair<String, Long>>()
        val locator = object : RecordingAudioArchiveLocator {
            override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? {
                lookups.add(sessionId to audioRevision)
                return archiveFile.takeIf {
                    sessionId == archivedSession.id && audioRevision == archivedSession.audio.audioRevision
                }
            }
        }
        var htmlCalls = 0
        var pageCalls = 0
        val exporter = RecordingExporter(
            cacheDir = { temporaryFolder.root },
            htmlRenderer = { _, _ ->
                htmlCalls++
                ""
            },
            renderPages = { _, _, _, _, _ ->
                pageCalls++
                emptyList()
            },
            audioArchiveLocator = locator,
        )
        val scope = RecordingExportScope.RAW_ONLY
        val sink = MemoryExportSink()
        sink.use {
            exporter.exportToSink(RecordingExportRequest(archivedSession, format = RecordingExportFormat.M4A), it)
        }
        assertArrayEquals(archiveBytes, sink.output.toByteArray())
        assertTrue(sink.writeSizes.size > 1)
        assertEquals(listOf(session.id to session.audio.audioRevision), lookups)

        val missingSession = session.copy(id = "missing-archive")
        MemoryExportSink().use {
            expectFailure<UnsupportedOperationException> {
                exporter.exportToSink(RecordingExportRequest(missingSession, format = RecordingExportFormat.M4A), it)
            }
            assertEquals(0, it.output.size())
        }
        assertEquals(missingSession.id to missingSession.audio.audioRevision, lookups.last())
        assertEquals(
            RecordingExportEstimate(1, false, 44L + session.audioBytes),
            exporter.estimate(session, RecordingExportFormat.WAV, scope),
        )
        assertEquals(
            RecordingExportEstimate(1, false, archiveBytes.size.toLong()),
            exporter.estimate(archivedSession, RecordingExportFormat.M4A, scope),
        )
        assertEquals(
            RecordingExportEstimate(1, false, missingSession.durationMs * 6L),
            exporter.estimate(missingSession, RecordingExportFormat.M4A, scope),
        )
        assertEquals(0, htmlCalls)
        assertEquals(0, pageCalls)
    }

    @Test
    fun recordingDigestMatchesAcrossFileBytesAndString() {
        val content = "会议记录及 SHA-256 校验\n".repeat(7_001)
        val bytes = content.toByteArray(Charsets.UTF_8)
        val file = temporaryFolder.newFile("digest.txt").apply { writeBytes(bytes) }
        assertTrue(file.length() > 128L * 1024L)
        val expected = sha256(bytes)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", RecordingDigest.sha256Hex("abc"))
        assertEquals(expected, RecordingDigest.sha256Hex(file))
        assertEquals(expected, RecordingDigest.sha256Hex(bytes))
        assertEquals(expected, RecordingDigest.sha256Hex(content))
    }

    private class FakeTextGateway(private val cloud: RecordingCloudTarget) : RecordingTextProcessingGateway {
        var revisionOffset = -1L
        val requests = mutableListOf<RecordingTextRequest>()

        override fun currentCloudTarget(): RecordingCloudTarget = cloud
        override fun currentLocalTarget(): RecordingLocalTarget? = null

        override suspend fun process(request: RecordingTextRequest, onFirstOutput: () -> Unit): RecordingTextResult {
            requests.add(request)
            onFirstOutput()
            val text = when (request.task) {
                RecordingTextTask.TRANSCRIPT_REFINEMENT -> "讨论会议安排。"
                RecordingTextTask.MEETING_SUMMARY -> "会议安排要点。"
                RecordingTextTask.CONTENT_ORGANIZATION -> "会议安排综述。"
                RecordingTextTask.HOTWORD_EXTRACTION -> "[]"
            }
            return RecordingTextResult(text, cloud.modelId, request.transcriptRevision + revisionOffset)
        }
    }

    private class FakeLibraryBackend : RecordingLibraryBackend {
        private val documents = mutableMapOf<String, RecordingDocument>()
        val events = mutableListOf<String>()
        var failNextCreate = false

        override suspend fun find(id: String): RecordingDocument? = documents[id]

        override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument {
            events.add("create:$id")
            if (failNextCreate) {
                failNextCreate = false
                throw IOException("写入失败")
            }
            check(id !in documents)
            return RecordingDocument("library/$filename", sha256(content)).also { documents[id] = it }
        }

        override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument {
            events.add("update:$id")
            check(documents[id] == base)
            return base.copy(hash = sha256(content.toByteArray())).also { documents[id] = it }
        }

        override suspend fun confirm(id: String) {
            check(id in documents)
            events.add("confirm:$id")
        }

        override suspend fun remove(id: String) {
            documents.remove(id)
        }
    }

    private class FakeAudioSourceProvider(
        private val samples: ShortArray,
        private val beforeRead: suspend (Long) -> Unit = {},
    ) : RecordingAudioSourceProvider {
        lateinit var reader: FakeAudioReader
            private set

        override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader {
            assertNull(range)
            reader = FakeAudioReader(ref, samples, beforeRead)
            return reader
        }
    }

    private class FakeAudioReader(
        ref: RecordingAudioRef,
        private val samples: ShortArray,
        private val beforeRead: suspend (Long) -> Unit,
    ) : RecordingAudioSourceReader {
        override val descriptor = RecordingAudioDescriptor(ref, RecordingAudioFormatSpec(), samples.size.toLong())
        override var positionFrames = 0L
            private set
        var closed = false
            private set

        override suspend fun seekTo(frame: Long) {
            check(!closed)
            require(frame in 0L..descriptor.totalFrames)
            positionFrames = frame
        }

        override suspend fun read(destination: ShortArray, offsetFrames: Int, maxFrames: Int): Int {
            check(!closed)
            require(offsetFrames in 0..destination.size && maxFrames in 0..(destination.size - offsetFrames))
            beforeRead(positionFrames)
            val start = positionFrames.toInt()
            val count = minOf(maxFrames, samples.size - start)
            samples.copyInto(destination, offsetFrames, start, start + count)
            positionFrames += count.toLong()
            return count
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun recordingDocumentsAreNotEligibleForAutomaticRemoteIndexing() {
        assertFalse(LOCAL_RECORDING_MIME in DocumentReferenceExtractor.SUPPORTED_MIME_TYPES)
    }

    @Test
    fun androidRecordingLibraryPublishesAgainstLatestWorkspaceEntryHash() = kotlinx.coroutines.runBlocking {
        val app = mockk<InfinityApplication>(relaxed = true)
        every { app.startupState } returns MutableStateFlow<com.promenar.infinity.data.backup.BackupStartupState>(
            com.promenar.infinity.data.backup.BackupStartupState.Ready,
        )
        val sessionId = "cas-publish-session"
        val session = RecordingSession(
            id = sessionId,
            createdAt = 1L,
            title = "会议记录",
            phase = RecordingPhase.Finished,
            segments = listOf(RecordingSegment(0L, 100L, "原始内容")),
            organized = "再次发布",
            documentHash = "旧版本",
        )
        val workspaceRoot = mockk<FileEntry> { every { uuid } returns "知识库" }
        coEvery { app.globalKnowledgeWorkspaceProvisioner.ensureRoot() } returns workspaceRoot
        val entry = mockk<FileEntry> {
            every { hash } returns "当前资料库版本"
            every { uuid } returns sessionId
            every { materializedPath } returns "/录音.md"
        }
        coEvery { app.workspaceRepository.getByUuid("知识库", sessionId) } returns entry
        coEvery {
            app.fileOperationRepository.writeFileAtomicExact("知识库", sessionId, any(), "recording", "当前资料库版本")
        } answers {
            WriteResult.Success(RecordingDigest.sha256Hex(thirdArg<String>().toByteArray()))
        }
        var prepared: Pair<String?, String>? = null
        val published = RecordingLibrary(app).publish(session) { base, target -> prepared = base to target }
        org.junit.Assert.assertEquals("当前资料库版本" to published.hash, prepared)
        org.junit.Assert.assertEquals("/录音.md", published.path)
    }

    private class MemoryExportSink : RecordingExportSink {
        val output = ByteArrayOutputStream()
        val writeSizes = mutableListOf<Int>()
        var closed = false
            private set

        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) {
            check(!closed)
            output.write(bytes, offset, length)
            writeSizes.add(length)
        }

        override fun close() {
            closed = true
            output.close()
        }
    }

    private fun testSamples(): ShortArray = ShortArray(20_000) { (it * 257 - 32_768).toShort() }

    private fun audioSession(samples: ShortArray) = RecordingSession(
        id = "audio-session",
        createdAt = 1L,
        title = "录音导出",
        audioBytes = samples.size * 2L,
        audio = RecordingAudioMetadata(audioRevision = 5L),
    )

    private inline fun <reified T : Throwable> expectFailure(block: () -> Unit): T {
        val failure = runCatching(block).exceptionOrNull()
        assertTrue("预期 ${T::class.java.simpleName}，实际为 $failure", failure is T)
        return failure as T
    }

    private companion object {
        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
