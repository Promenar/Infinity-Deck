package com.promenar.infinity.recording

import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class RecordingControllerM1cWiringTest {
    @TempDir
    lateinit var root: File

    @Test
    fun archivePolicyUpdatesStateAndSurvivesControllerRecreation() = withFixture {
        val controller = createController()
        assertEquals(RecordingArchivePolicy.KEEP_PCM, controller.state.value.archivePolicy)

        for (policy in RecordingArchivePolicy.entries) {
            controller.setArchivePolicy(policy)
            assertEquals(policy, controller.state.value.archivePolicy)
            assertEquals(policy, store.archivePolicy)
        }

        val recreated = createController()
        assertEquals(RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION, recreated.state.value.archivePolicy)
    }

    @Test
    fun `初始化后短时间内重复调用 refreshCloudModelState 合并去重，超时或强制刷新后重新拉取`() = withFixture {
        val nowMs = java.util.concurrent.atomic.AtomicLong(10_000L)
        val cloudOptionReads = java.util.concurrent.atomic.AtomicInteger(0)
        val controller = createController(
            elapsedRealtime = { nowMs.get() },
            listCloudModelOptions = {
                cloudOptionReads.incrementAndGet()
                emptyList()
            },
        )
        assertEquals(1, cloudOptionReads.get())

        // 模拟设置页 LaunchedEffect 紧跟 init 触发 refreshCloudModelState()：在防抖窗口内直接跳过。
        nowMs.set(10_200L)
        controller.refreshCloudModelState()
        delay(50)
        assertEquals(1, cloudOptionReads.get())

        // 超过防抖合并窗口后重新拉取一次。
        nowMs.set(10_000L + CLOUD_MODEL_REFRESH_COALESCE_MS + 10L)
        controller.refreshCloudModelState()
        withTimeout(2_000) {
            while (cloudOptionReads.get() < 2) delay(10)
        }
        assertEquals(2, cloudOptionReads.get())

        // 显式 force=true（如用户更改模型）不受防抖窗口限制。
        controller.refreshCloudModelState(force = true)
        withTimeout(2_000) {
            while (cloudOptionReads.get() < 3) delay(10)
        }
        assertEquals(3, cloudOptionReads.get())
    }

    @Test
    fun finishWithArchiveDisabledKeepsOnlyPcm() = withFixture {
        val controller = createController()
        controller.setArchivePolicy(RecordingArchivePolicy.DISABLED)
        val recording = startCapture(controller)
        val originalWav = store.audio(recording.id).readBytes()

        finishAndWait(controller)

        val finished = assertFinished(controller, RecordingAudioAvailability.PCM_ONLY)
        assertEquals(0, archiver.encodeCalls)
        assertEquals(0, archiver.decodeCalls)
        assertNull(finished.audio.archive)
        assertFalse(store.archiveAudio(finished.id).exists())
        assertArrayEquals(originalWav, store.audio(finished.id).readBytes())
    }

    @Test
    fun finishWithKeepPcmArchivesAsynchronouslyAndRetainsBothFiles() = withFixture {
        val controller = createController()
        controller.setArchivePolicy(RecordingArchivePolicy.KEEP_PCM)
        val recording = startCapture(controller)
        val originalWav = store.audio(recording.id).readBytes()

        val jobs = finish(controller)
        archiver.encodingStarted.await()
        assertFinished(controller, RecordingAudioAvailability.PCM_ONLY, checkPersisted = false)
        archiver.allowEncoding.complete(Unit)
        jobs.joinAll()

        val archived = assertFinished(controller, RecordingAudioAvailability.PCM_AND_ARCHIVE)
        assertArrayEquals(originalWav, store.audio(archived.id).readBytes())
        assertVerifiedArchive(archived)
    }

    @Test
    fun finishWithReplacePcmArchivesAndCachesEnvelopeBeforeReleasingWav() = withFixture {
        val controller = createController()
        val archived = archiveOnly(controller)

        assertTrue(store.envelopeFile(archived.id).isFile)
        assertTrue(controller.playbackEnvelope(archived).any { it > 0f })
        assertEquals(0, archiver.decodeCalls)
    }

    @Test
    fun encodingFailureDoesNotBlockFinishOrReportCaptureFailure() = withFixture {
        val controller = createController()
        controller.setArchivePolicy(RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION)
        archiver.failEncode = true
        val recording = startCapture(controller)
        val originalWav = store.audio(recording.id).readBytes()

        val jobs = finish(controller)
        archiver.encodingStarted.await()
        assertFinished(controller, RecordingAudioAvailability.PCM_ONLY, checkPersisted = false)
        archiver.allowEncoding.complete(Unit)
        jobs.joinAll()

        val finished = assertFinished(controller, RecordingAudioAvailability.PCM_ONLY)
        assertEquals(1, archiver.encodeCalls)
        assertNull(finished.audio.archive)
        assertArrayEquals(originalWav, store.audio(finished.id).readBytes())
        assertFalse(store.archiveAudio(finished.id).exists())
        assertFalse(store.archiveStaging(finished.id).exists())
    }

    @Test
    fun archiveOnlyPlaybackAndExportAvailabilityNeverDecodeAudio() = withFixture {
        val controller = createController()
        val archived = archiveOnly(controller)
        val m4a = store.archiveAudio(archived.id)

        assertEquals(m4a, controller.playableAudioFile(archived))
        assertEquals(
            RecordingAudioExportAvailability(null, m4a, true, true),
            controller.audioExportAvailability(archived),
        )
        val staleAvailability = archived.copy(audio = archived.audio.copy(availability = RecordingAudioAvailability.PCM_AND_ARCHIVE))
        assertEquals(
            RecordingAudioExportAvailability(null, m4a, true, true),
            controller.audioExportAvailability(staleAvailability),
        )

        val withoutCoordinator = createController(archiveCoordinator = null)
        assertEquals(m4a, withoutCoordinator.playableAudioFile(archived))
        assertEquals(
            RecordingAudioExportAvailability(null, m4a, false, true),
            withoutCoordinator.audioExportAvailability(archived),
        )

        // 长度校验失败与文件缺失均不可宣告归档可用。
        m4a.writeBytes(byteArrayOf(0))
        assertUnavailable(controller, archived)
        assertUnavailable(withoutCoordinator, archived)
        assertTrue(m4a.delete())
        assertUnavailable(controller, archived)
        assertUnavailable(withoutCoordinator, archived)
        assertEquals(0, archiver.decodeCalls)
        assertFalse(store.audio(archived.id).exists())
    }

    @Test
    fun archiveOnlyPlaybackEnvelopeMatchesOriginalWithoutDecoding() = withFixture {
        val controller = createController()
        controller.setArchivePolicy(RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION)
        val recording = startCapture(controller)
        val originalEnvelope = controller.playbackEnvelope(recording)
        assertEquals(96, originalEnvelope.size)
        assertTrue(originalEnvelope.any { it > 0f })
        assertEquals(512, controller.playbackEnvelope(recording, forDisplay = true).size)
        val cache = store.envelopeFile(recording.id)
        // 清除提前读取时生成的缓存，验证归档流程会在释放 PCM 前重新生成缓存。
        assertTrue(cache.delete())

        finishAndWait(controller)
        val archived = assertFinished(controller, RecordingAudioAvailability.ARCHIVE_ONLY)
        assertFalse(store.audio(archived.id).exists())
        val cachedBytes = cache.readBytes()

        assertEquals(originalEnvelope, controller.playbackEnvelope(archived))
        assertEquals(originalEnvelope, controller.playbackEnvelope(archived, forDisplay = true))
        assertArrayEquals(cachedBytes, cache.readBytes())
        assertEquals(0, archiver.decodeCalls)
    }

    @Test
    fun recognizeArchiveOnlyRestoresPcmAndCommitsNewTranscript() = withFixture {
        val controller = createController()
        val archived = archiveOnly(controller)
        assertEquals(OLD_TRANSCRIPT, archived.segments.single().text)
        // 模拟有损编解码产生允许范围内的帧数差异，覆盖恢复后的快照一致性比对。
        archiver.additionalDecodedFrames = 640

        controller.recognize(archived.id, rewriteOrganized = false)
        controller.state.first { it.recognizingId == archived.id }
        val state = controller.state.first { it.recognizingId == null }

        val recognized = state.sessions.single()
        assertEquals(RecordingPhase.Finished, recognized.phase)
        assertNull(state.failure)
        assertEquals(RecordingAudioAvailability.PCM_AND_ARCHIVE, recognized.audio.availability)
        assertTrue(recognized.audio.restoredFromLossyArchive)
        assertEquals(archived.audio.audioRevision, recognized.audio.audioRevision)
        assertEquals(archived.audio.representationRevision + 1, recognized.audio.representationRevision)
        assertEquals(NEW_TRANSCRIPT, recognized.segments.single().text)
        assertEquals(recognized.segments.size, recognized.organizedThrough)
        assertNull(recognized.reprocessThrough)
        val expectedFrames = samples.size + archiver.additionalDecodedFrames
        assertEquals(expectedFrames * 2L, recognized.audioBytes)
        assertEquals(expectedFrames.toLong(), readValidatedWavPcmFrameCount(store.audio(archived.id)))
        assertEquals(expectedFrames, decoderFrames)
        assertEquals(1, archiver.decodeCalls)
        val persisted = requireNotNull(store.readSession(archived.id))
        assertEquals(recognized.audio, persisted.audio)
        assertEquals(recognized.segments, persisted.segments)
        assertEquals(recognized.audioBytes, persisted.audioBytes)
    }

    @Test
    fun archiveOnlyM4aExportCopiesArchiveAndWavExportRestoresPcmOnDemand() = withFixture {
        val controller = createController()
        val archived = archiveOnly(controller)
        val exporter = RecordingExporter(
            cacheDir = { root },
            audioSourceProvider = coordinator.asResolvingAudioSourceProvider(
                loadSession = { store.readSession(it) },
                onSessionRestored = { controller.applyRestoredAudio(it) },
            ),
            audioArchiveLocator = object : RecordingAudioArchiveLocator {
                override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? =
                    controller.state.value.sessions.firstOrNull {
                        it.id == sessionId && it.audio.audioRevision == audioRevision
                    }?.let { controller.audioExportAvailability(it).m4aFile }
            },
        )

        // 先在仅归档状态导出 M4A，确保直拷路径没有偷偷恢复 WAV。
        val m4a = exportBytes(exporter, archived, RecordingExportFormat.M4A)
        assertArrayEquals(store.archiveAudio(archived.id).readBytes(), m4a)
        assertEquals(0, archiver.decodeCalls)
        assertFalse(store.audio(archived.id).exists())

        val wav = exportBytes(exporter, archived, RecordingExportFormat.WAV)
        val expectedWav = root.resolve("expected.wav")
        writeTestRecordingWav(expectedWav, samples)
        assertArrayEquals(expectedWav.readBytes(), wav)
        assertArrayEquals(wav, store.audio(archived.id).readBytes())
        assertEquals(samples.size.toLong(), readValidatedWavPcmFrameCount(store.audio(archived.id)))
        assertEquals(1, archiver.decodeCalls)
        assertEquals(1, archiver.encodeCalls)
        val restored = assertFinished(controller, RecordingAudioAvailability.PCM_AND_ARCHIVE)
        assertTrue(restored.audio.restoredFromLossyArchive)
        assertFalse(store.audioLeases.hasActiveReadLeases(archived.id))
    }

    @Test
    fun resilienceBridgeExposesChangesAndFinishEndsPausedCapture() = withFixture {
        val bridge = FakeCaptureResilienceBridge()
        val controller = createController(captureResilience = bridge)
        controller.setArchivePolicy(RecordingArchivePolicy.DISABLED)
        assertEquals(RecordingCaptureState.Idle, controller.captureState.value)
        val builtin = RecordingInputDevice("builtin", "内置麦克风", RecordingInputDeviceKind.BUILTIN_MIC)
        val usb = RecordingInputDevice("usb", "USB 麦克风", RecordingInputDeviceKind.USB_MIC)
        bridge.inputDevices.value = listOf(builtin, usb)
        assertEquals(listOf(builtin, usb), controller.inputDevices.value)

        controller.selectInputDevice(usb.id)
        assertEquals(listOf(usb.id), bridge.selections)
        assertEquals(usb.id, controller.selectedInputDeviceId.value)

        val recording = startCapture(controller)
        assertEquals(usb.id, (controller.captureState.value as RecordingCaptureState.Recording).inputDeviceId)
        bridge.inputDevices.value = listOf(builtin)
        bridge.selectedInputDeviceId.value = builtin.id
        assertEquals(listOf(builtin), controller.inputDevices.value)
        assertEquals(builtin.id, controller.selectedInputDeviceId.value)
        controller.selectInputDevice(null)
        assertEquals(listOf(usb.id, null), bridge.selections)
        assertNull(controller.selectedInputDeviceId.value)

        pauseCapture(controller, recording.id)
        assertEquals(RecordingCaptureState.Paused(CapturePauseReason.USER_REQUEST), controller.captureState.value)
        assertEquals(0, bridge.endedCalls)
        finishAndWait(controller)

        assertFinished(controller, RecordingAudioAvailability.PCM_ONLY)
        assertEquals(1, bridge.endedCalls)
        assertEquals(RecordingCaptureState.Idle, controller.captureState.value)
    }

    @Test
    fun discardEndsPausedCaptureAndClearsResilienceState() = withFixture {
        val bridge = FakeCaptureResilienceBridge()
        val controller = createController(captureResilience = bridge)
        val recording = startCapture(controller)
        pauseCapture(controller, recording.id)
        assertEquals(0, bridge.endedCalls)

        val idle = CompletableDeferred<Unit>()
        controller.discardCapture { idle.complete(Unit) }
        idle.await()

        assertEquals(1, bridge.endedCalls)
        assertEquals(RecordingCaptureState.Idle, controller.captureState.value)
        assertNull(controller.state.value.activeId)
        assertEquals(recording.id, controller.state.value.lastDiscardedId)
        assertTrue(controller.state.value.sessions.isEmpty())
        assertNull(store.readSession(recording.id))
        assertFalse(store.audio(recording.id).exists())
        assertEquals(0, archiver.encodeCalls)
    }

    @Test
    fun missingResilienceBridgeUsesSafeDesktopDefaults() = withFixture {
        val controller = createController(captureResilience = null)
        assertEquals(RecordingCaptureState.Idle, controller.captureState.value)
        assertTrue(controller.inputDevices.value.isEmpty())
        assertNull(controller.selectedInputDeviceId.value)

        controller.selectInputDevice("usb")
        controller.selectInputDevice(null)

        assertEquals(RecordingCaptureState.Idle, controller.captureState.value)
        assertTrue(controller.inputDevices.value.isEmpty())
        assertNull(controller.selectedInputDeviceId.value)
    }

    private fun withFixture(test: suspend Fixture.() -> Unit) = runBlocking<Unit> {
        val job = Job(coroutineContext[Job])
        val fixture = Fixture(root, CoroutineScope(coroutineContext + job), job)
        try {
            withTimeout(15_000) { fixture.test() }
        } finally {
            job.cancelAndJoin()
        }
    }

    private class Fixture(
        private val root: File,
        private val scope: CoroutineScope,
        private val job: Job,
    ) {
        val store = RecordingStore(root.resolve("recordings"))
        val archiver = FakeRecordingAudioArchiver()
        val coordinator = RecordingAudioArchiveCoordinator(store, archiver)
        var decoderFrames = 0
            private set
        private var captureIdle = CompletableDeferred<Unit>()

        suspend fun createController(
            archiveCoordinator: RecordingAudioArchiveCoordinator? = coordinator,
            captureResilience: FakeCaptureResilienceBridge? = null,
            elapsedRealtime: () -> Long = { System.nanoTime() / 1_000_000L },
            listCloudModelOptions: () -> List<com.promenar.infinity.ui.common.ModelSelectionUiModel> = { emptyList() },
        ): RecordingController {
            val asr = mockk<RecordingAsrModelManager> {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Installed)
                every { spec } returns RecordingAsrPackage.CURRENT
                every { isInstalled() } returns true
                every { installedDirectory() } returns this@Fixture.root.resolve("fake-asr")
                every { tokenCharacters() } returns emptySet()
            }
            val refine = mockk<RecordingRefineModelManager> {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
                every { spec } returns RecordingRefinePackage.CURRENT
                every { isInstalled() } returns false
                every { installedDirectory() } returns null
            }
            val speakerModels = mockk<RecordingSpeakerModelManager> {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
                every { installed() } returns null
            }
            return RecordingController(
                store = store,
                recommendedModel = mockk(),
                model = mockk(),
                asr = asr,
                refine = refine,
                speakerModels = speakerModels,
                hotwordStore = RecordingHotwordStore(root.resolve("hotwords.json")),
                voiceStore = RecordingVoiceStore(root.resolve("voiceprints.json")),
                io = scope,
                decoderFactory = RecordingDecoderFactory {
                    object : RecordingDecoder {
                        override fun accept(pcm: ShortArray): RecordingRecognition {
                            decoderFrames += pcm.size
                            return RecordingRecognition(NEW_TRANSCRIPT)
                        }

                        override fun reset() = Unit
                        override fun finish() = NEW_TRANSCRIPT
                    }
                },
                recordAudio = { store, session, command, _, started, _, emit ->
                    writeTestRecordingWav(store.audio(session.id), samples)
                    captureResilience?.captureState?.value = RecordingCaptureState.Recording(
                        inputDeviceId = captureResilience?.selectedInputDeviceId?.value,
                        capturedFrames = samples.size.toLong(),
                    )
                    started()
                    emit(CaptureFrame(samples.size * 2L, "", null,
                        RecordingSegment(0, samples.size / 16L, OLD_TRANSCRIPT), quiet = true, checkpoint = true))
                    while (command() == CaptureCommand.Continue) delay(1)
                    command().also {
                        if (it == CaptureCommand.Pause) {
                            captureResilience?.captureState?.value = RecordingCaptureState.Paused(CapturePauseReason.USER_REQUEST)
                        }
                    }
                },
                publishDocument = { session, _ ->
                    RecordingDocument("doc-${session.id}", Sha256Utils.hash(recordingMarkdown(session).toByteArray()))
                },
                refinerFactory = RecordingRefinerFactory { _, _ -> error("不应调用精修模型") },
                speakerEngine = mockk(),
                platform = RecordingControllerPlatform(
                    defaultTitle = { "录音 $it" },
                    enrollmentTitle = { "声纹录入" },
                    assessHardware = {
                        RecordingHardwareAdvisor.assess(DeviceHardwareMetrics(false, 0L, 0L, true, 1, 0, 0L, "测试设备"))
                    },
                    elapsedRealtime = elapsedRealtime,
                ),
                organizationEnabled = false,
                archiveCoordinator = archiveCoordinator,
                captureResilience = captureResilience,
                listCloudModelOptions = listCloudModelOptions,
            ).also { controller -> controller.state.first { it.ready } }
        }

        suspend fun startCapture(controller: RecordingController): RecordingSession {
            val idle = CompletableDeferred<Unit>()
            captureIdle = idle
            controller.capture(null) { idle.complete(Unit) }
            val state = controller.state.first { state ->
                state.activeId != null && !state.opening && state.sessions.any {
                    it.id == state.activeId && it.audioBytes == samples.size * 2L
                }
            }
            return state.sessions.single { it.id == state.activeId }
        }

        suspend fun pauseCapture(controller: RecordingController, id: String) {
            controller.pause()
            controller.state.first { state ->
                state.activeId == id && state.sessions.any { it.id == id && it.phase == RecordingPhase.Paused }
            }
        }

        suspend fun finish(controller: RecordingController): List<Job> {
            // 只等待 finish 新派发的有限任务，排除控制器常驻调度协程。
            val existingJobs = job.children.toSet()
            controller.finish { captureIdle.complete(Unit) }
            captureIdle.await()
            return job.children.filterNot { it in existingJobs }.toList()
        }

        suspend fun finishAndWait(controller: RecordingController) {
            val jobs = finish(controller)
            archiver.allowEncoding.complete(Unit)
            jobs.joinAll()
        }

        suspend fun archiveOnly(controller: RecordingController): RecordingSession {
            controller.setArchivePolicy(RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION)
            startCapture(controller)
            finishAndWait(controller)
            return assertFinished(controller, RecordingAudioAvailability.ARCHIVE_ONLY).also {
                assertFalse(store.audio(it.id).exists())
                assertVerifiedArchive(it)
            }
        }

        fun assertFinished(
            controller: RecordingController,
            availability: RecordingAudioAvailability,
            checkPersisted: Boolean = true,
        ): RecordingSession {
            val state = controller.state.value
            assertNull(state.activeId)
            assertNull(state.failure)
            val session = state.sessions.single()
            assertEquals(RecordingPhase.Finished, session.phase)
            assertEquals(availability, session.audio.availability)
            if (checkPersisted) assertEquals(session, store.readSession(session.id))
            return session
        }

        fun assertVerifiedArchive(session: RecordingSession) {
            val archive = store.archiveAudio(session.id)
            assertTrue(archive.isFile)
            val info = requireNotNull(session.audio.archive)
            assertEquals(info.encodedBytes, archive.length())
            assertEquals(info.sha256, computeRecordingArchiveSha256(archive))
            assertEquals(1, archiver.encodeCalls)
            assertEquals(0, archiver.decodeCalls)
        }

        fun assertUnavailable(controller: RecordingController, session: RecordingSession) {
            assertNull(controller.playableAudioFile(session))
            assertEquals(
                RecordingAudioExportAvailability(null, null, false, false),
                controller.audioExportAvailability(session),
            )
        }

        suspend fun exportBytes(
            exporter: RecordingExporter,
            session: RecordingSession,
            format: RecordingExportFormat,
        ): ByteArray {
            val output = ByteArrayOutputStream()
            OutputStreamRecordingExportSink(output).use { sink ->
                exporter.exportToSink(RecordingExportRequest(session, format = format), sink)
            }
            return output.toByteArray()
        }
    }

    private class FakeRecordingAudioArchiver : RecordingAudioArchiver {
        override val isAvailable = true
        val encodingStarted = CompletableDeferred<Unit>()
        val allowEncoding = CompletableDeferred<Unit>()
        var failEncode = false
        var additionalDecodedFrames = 0
        @Volatile var encodeCalls = 0
            private set
        @Volatile var decodeCalls = 0
            private set

        override suspend fun encodeWavToM4a(
            sourceWav: File,
            targetM4a: File,
            options: RecordingArchiveEncodeOptions,
        ): RecordingArchiveEncodeResult {
            encodeCalls++
            encodingStarted.complete(Unit)
            allowEncoding.await()
            val frames = readValidatedWavPcmFrameCount(sourceWav)
            // 用 PCM 负载模拟归档内容，保留可验证的长度与哈希。
            targetM4a.writeBytes(sourceWav.readBytes().copyOfRange(
                RecordingStore.WAV_HEADER_BYTES.toInt(), sourceWav.length().toInt(),
            ))
            check(!failEncode) { "模拟归档编码失败" }
            return RecordingArchiveEncodeResult(
                targetM4a.length(), computeRecordingArchiveSha256(targetM4a), frames, options.targetBitrate,
            )
        }

        override suspend fun verifyM4a(
            m4aFile: File,
            expectedPcmFrameCount: Long,
            expectedFormat: RecordingAudioFormatSpec,
        ): RecordingArchiveProbeResult {
            check(m4aFile.isFile && m4aFile.length() == expectedPcmFrameCount * 2L)
            return RecordingArchiveProbeResult(
                expectedPcmFrameCount * 1_000L / expectedFormat.sampleRate,
                expectedFormat.sampleRate, expectedFormat.channelCount, expectedPcmFrameCount,
            )
        }

        override suspend fun decodeM4aToWav(
            sourceM4a: File,
            targetWav: File,
            expectedFormat: RecordingAudioFormatSpec,
        ): Long {
            decodeCalls++
            val bytes = sourceM4a.readBytes()
            val pcm = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val decoded = ShortArray(bytes.size / 2) { pcm.getShort() }.copyOf(bytes.size / 2 + additionalDecodedFrames)
            writeTestRecordingWav(targetWav, decoded)
            return decoded.size.toLong()
        }
    }

    private class FakeCaptureResilienceBridge : RecordingCaptureResilienceBridge {
        override val captureState = MutableStateFlow<RecordingCaptureState>(RecordingCaptureState.Idle)
        override val inputDevices = MutableStateFlow<List<RecordingInputDevice>>(emptyList())
        override val selectedInputDeviceId = MutableStateFlow<String?>(null)
        val selections = mutableListOf<String?>()
        var endedCalls = 0
            private set

        override fun selectInputDevice(deviceId: String?) {
            selections += deviceId
            selectedInputDeviceId.value = deviceId
        }

        override fun onCaptureEnded() {
            endedCalls++
            captureState.value = RecordingCaptureState.Idle
        }
    }

    private companion object {
        const val OLD_TRANSCRIPT = "原始逐字稿"
        const val NEW_TRANSCRIPT = "新逐字稿"
        val samples = ShortArray(3_203) { (it * 73 - 32_768).toShort() }
    }
}
