package com.promenar.infinity.desktop.service

import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.recording.*
import com.promenar.infinity.utils.AtomicFileOps
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.UUID
import kotlin.math.sqrt

data class DesktopRecordingItem(val id: String, val title: String, val durationMs: Long, val status: String,
    val speakerCount: Int, val transcript: String, val summary: String, val audioPath: String)
data class DesktopRecordingModelStatus(val name: String, val ready: Boolean, val directory: String, val missingFiles: List<String>)
data class DesktopSpeakerVoiceprint(val id: String, val name: String, val sampleCount: Int)
data class DesktopRecordingState(val recordings: List<DesktopRecordingItem> = emptyList(), val selected: DesktopRecordingItem? = null,
    val isRecording: Boolean = false, val elapsedMs: Long = 0, val waveformBars: List<Float> = List(48) { 0f },
    val models: List<DesktopRecordingModelStatus> = emptyList(), val voiceprints: List<DesktopSpeakerVoiceprint> = emptyList(),
    val hotwords: List<String> = emptyList(), val playingRecordingId: String? = null,
    val busyRecordingId: String? = null, val errorMessage: String? = null)

class DesktopRecordingService internal constructor(
    private val paths: DesktopAppPaths, private val store: RecordingStore, private val router: DesktopLlmRouter,
    private val captureFactory: () -> RecordingAudioSource = { DesktopAudioCaptureSource() },
    private val player: RecordingAudioPlayer = DesktopAudioPlaybackPlayer(),
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val captureMutex = Mutex()
    private val mutable = MutableStateFlow(DesktopRecordingState(models = probeModels()))
    val state: StateFlow<DesktopRecordingState> = mutable.asStateFlow()
    private val hotwordStore = RecordingHotwordStore(paths.recordingsDir.resolve(RecordingHotwordStore.FILE_NAME))
    private val voices = RecordingVoiceStore(paths.recordingsDir.resolve(RecordingVoiceStore.FILE_NAME))
    @Volatile private var capture: RecordingAudioSource? = null
    private var captureJob: Job? = null
    private var selectedId: String? = null

    init {
        scope.launch { guarded { refresh() } }
        scope.launch { while (isActive) { delay(250); if (mutable.value.playingRecordingId != null && !player.isPlaying()) mutable.update { it.copy(playingRecordingId = null) } } }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val rows = store.restore().map { it.dto() }.sortedByDescending { it.id }
            mutable.update { it.copy(recordings = rows, selected = rows.firstOrNull { row -> row.id == selectedId },
                models = probeModels(), hotwords = hotwordStore.read().map { word -> word.text },
                voiceprints = voices.read().map { person -> DesktopSpeakerVoiceprint(person.id, person.name, person.samples.size) }) }
        }
    }
    internal suspend fun reloadSyncedLibrary() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val hotwords = hotwordStore.read().map { it.text }
            val voiceprints = voices.read().map { DesktopSpeakerVoiceprint(it.id, it.name, it.samples.size) }
            mutable.update { it.copy(hotwords = hotwords, voiceprints = voiceprints) }
        }
    }

    suspend fun selectRecording(id: String?) { selectedId = id; refresh() }

    suspend fun startRecording(title: String): Boolean = captureMutex.withLock {
        withContext(Dispatchers.IO) {
            check(captureJob?.isActive != true) { "录音已在进行" }
            var source: RecordingAudioSource? = null
            try {
                source = captureFactory()
                source.start()
                val session = store.newSession(title.ifBlank { "新录音" })
                store.beginCapture(null, session)
                selectedId = session.id
                capture = source
                mutable.update { it.copy(isRecording = true, elapsedMs = 0, waveformBars = List(48) { 0f }, errorMessage = null) }
                val input = source
                captureJob = scope.launch { captureAudio(session, input) }
                true
            } catch (cancelled: CancellationException) { source?.stop(); throw cancelled }
            catch (_: Exception) {
                runCatching { source?.stop() }
                mutable.update { it.copy(isRecording = false, errorMessage = "无法开启麦克风，请检查 macOS 麦克风权限及 16 kHz 输入设备") }
                false
            }
        }
    }

    private suspend fun captureAudio(initial: RecordingSession, source: RecordingAudioSource) {
        var bytes = 0L
        var lastCheckpoint = 0L
        try {
            val wav = store.audio(initial.id)
            Files.createDirectories(wav.parentFile.toPath())
            RandomAccessFile(wav, "rw").use { file ->
                file.setLength(44)
                updateRecordingWavHeader(file, 0)
                val buffer = ShortArray(1_600)
                while (currentCoroutineContext().isActive && capture === source) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    if (count == 0) { delay(10); continue }
                    if (bytes + count * 2L > RecordingStore.MAX_AUDIO_BYTES) break
                    val pcm = ByteArray(count * 2)
                    var squared = 0.0
                    repeat(count) { index ->
                        val sample = buffer[index].toInt()
                        pcm[index * 2] = sample.toByte(); pcm[index * 2 + 1] = (sample shr 8).toByte()
                        squared += (sample / 32768.0) * (sample / 32768.0)
                    }
                    file.write(pcm)
                    bytes += pcm.size
                    val level = sqrt(squared / count).toFloat().coerceIn(0f, 1f)
                    mutable.update { it.copy(elapsedMs = bytes / 32, waveformBars = (it.waveformBars.drop(1) + level)) }
                    if (bytes - lastCheckpoint >= 32_000) {
                        updateRecordingWavHeader(file, bytes); file.fd.sync()
                        store.write(initial.copy(audioBytes = bytes))
                        lastCheckpoint = bytes
                    }
                }
                updateRecordingWavHeader(file, bytes); file.fd.sync()
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { mutable.update { it.copy(errorMessage = "录音采集已中断，已保存可恢复的音频") } }
        finally {
            runCatching { source.stop() }
            if (capture === source) capture = null
            withContext(NonCancellable + Dispatchers.IO) {
                val audio = store.audio(initial.id)
                if (audio.isFile) RandomAccessFile(audio, "rw").use { file ->
                    bytes = (file.length() - 44).coerceAtLeast(0) / 2 * 2
                    updateRecordingWavHeader(file, bytes); file.fd.sync()
                }
                store.write(initial.copy(audioBytes = bytes, phase = RecordingPhase.Finished))
                store.clearCapture(initial.id)
                mutable.update { it.copy(isRecording = false, elapsedMs = bytes / 32) }
                refresh()
            }
        }
    }
    suspend fun stopRecording() = captureMutex.withLock {
        withContext(Dispatchers.IO) { capture?.let { capture = null; it.stop() }; captureJob?.join(); captureJob = null }
    }

    suspend fun transcribeRecording(recordingId: String): Boolean = guarded {
        require(!mutable.value.isRecording) { "请先结束录音" }
        mutable.update { it.copy(busyRecordingId = recordingId) }
        val models = probeModels()
        val zip = models.single { it.name == "Zipformer" }
        val sense = models.single { it.name == "SenseVoice" }
        val vad = models.single { it.name == "Silero VAD" }
        require((zip.ready || sense.ready) && vad.ready) {
            "离线模型未就绪：${paths.recordingModelsDir.absolutePath}；所需文件：${models.filterNot { it.ready }.flatMap { it.missingFiles }.joinToString()}"
        }
        val original = requireSession(recordingId)
        val words = hotwordStore.read()
        val segments = mutableListOf<RecordingSegment>()
        val decoder = if (zip.ready) DesktopSherpaAsrEngine.createDecoder(File(zip.directory), File(vad.directory).resolve("silero_vad.onnx"), words) else null
        val refiner = if (sense.ready) DesktopSherpaAsrEngine.createRefiner(File(sense.directory), words) else null
        try {
            RandomAccessFile(store.audio(recordingId), "r").use { file ->
                file.seek(44)
                val buffer = ByteArray(16_000 * 2 * 15)
                var elapsed = 0L
                while (file.filePointer < file.length()) {
                    currentCoroutineContext().ensureActive()
                    val count = file.read(buffer)
                    if (count <= 0) break
                    val pcm = ShortArray(count / 2) { i -> ((buffer[i * 2].toInt() and 255) or (buffer[i * 2 + 1].toInt() shl 8)).toShort() }
                    val text = if (refiner != null) refiner.refine(pcm).orEmpty() else {
                        checkNotNull(decoder).accept(pcm); decoder.finish().also { decoder.reset() }
                    }
                    val end = elapsed + pcm.size / 16
                    if (text.isNotBlank()) segments += RecordingSegment(elapsed, end, text)
                    elapsed = end
                }
            }
        } finally { decoder?.close(); refiner?.close() }
        var result = original.copy(segments = segments, checkpointText = null)
        val speaker = models.single { it.name == "3D-Speaker" }
        if (speaker.ready) {
            val analyzed = DesktopSherpaSpeakerEngine.analyze(RecordingSpeakerModels(File(speaker.directory).resolve("segmentation.onnx"),
                File(speaker.directory).resolve("embedding.onnx")), store.audio(recordingId), original.durationMs, voices.read()) { }
            result = result.applySpeakerAnalysis(analyzed)
        }
        store.write(result)
        refresh()
    }

    suspend fun togglePlayback(recordingId: String): Boolean = guarded {
        if (mutable.value.playingRecordingId == recordingId && player.isPlaying()) {
            player.pause(); mutable.update { it.copy(playingRecordingId = null) }
        } else { requireSession(recordingId); player.open(store.audio(recordingId)); player.play(); mutable.update { it.copy(playingRecordingId = recordingId) } }
    }
    suspend fun summarizeRecording(recordingId: String): Boolean = guarded {
        val original = requireSession(recordingId)
        require(original.segments.isNotEmpty()) { "请先生成逐字稿" }
        mutable.update { it.copy(busyRecordingId = recordingId) }
        val text = StringBuilder()
        router.streamCompletion(DesktopCompletionRequest(messages = listOf(DesktopLlmMessage("system", "根据逐字稿输出简体中文 Markdown 会议纪要，包含摘要、要点、决定和待办。只记录逐字稿支持的事实。"),
            DesktopLlmMessage("user", original.segments.joinToString("\n") { it.text })))).collect { if (it is DesktopCompletionEvent.Text) text.append(it.text) }
        require(text.isNotBlank()) { "纪要返回空内容" }
        store.write(original.copy(organized = text.toString(), organizedThrough = original.segments.size))
        refresh()
    }
    suspend fun exportMarkdown(recordingId: String, destinationFile: String) = withContext(Dispatchers.IO) {
        val session = requireSession(recordingId)
        val body = buildString {
            appendLine("# ${session.title.replace('\n', ' ')}"); appendLine(); appendLine("## 逐字稿"); appendLine()
            session.segments.forEach { appendLine("[${it.startMs / 1000}s] ${it.text}"); appendLine() }
            if (session.organized.isNotBlank()) { appendLine("## AI 纪要"); appendLine(); appendLine(session.organized) }
        }
        AtomicFileOps.writeTextAtomically(File(destinationFile), body)
    }
    suspend fun deleteRecording(recordingId: String) {
        require(!mutable.value.isRecording && mutable.value.busyRecordingId != recordingId) { "录音正在使用中" }
        withContext(Dispatchers.IO) { if (mutable.value.playingRecordingId == recordingId) { player.stop(); mutable.update { it.copy(playingRecordingId = null) } }; store.delete(recordingId) }
        refresh()
    }
    suspend fun addHotword(word: String) = withContext(Dispatchers.IO) { mutex.withLock {
        val current = hotwordStore.read()
        if (current.none { it.text == word.trim() }) hotwordStore.write(current + RecordingHotword(UUID.randomUUID().toString(), word.trim()))
    }; refresh() }
    suspend fun removeHotword(word: String) = withContext(Dispatchers.IO) { mutex.withLock { hotwordStore.write(hotwordStore.read().filterNot { it.text == word }) }; refresh() }
    suspend fun renameSpeakerVoiceprint(id: String, name: String) = withContext(Dispatchers.IO) {
        require(name.isNotBlank()) { "声纹名称不能为空" }
        mutex.withLock { val people = voices.read(); require(people.any { it.id == id }) { "声纹不存在" }; voices.write(people.map { if (it.id == id) it.copy(name = name) else it }) }; refresh()
    }
    suspend fun deleteSpeakerVoiceprint(id: String) = withContext(Dispatchers.IO) { mutex.withLock { voices.write(voices.read().filterNot { it.id == id }) }; refresh() }
    suspend fun importSampleRecording(title: String, durationMs: Long, lines: List<Pair<Long, String>>, summary: String): String = withContext(Dispatchers.IO) {
        val bytes = (durationMs.coerceAtLeast(1_000L) * 32L)
        val segments = lines.mapIndexed { idx, (startMs, text) ->
            RecordingSegment(startMs, startMs + 24_000L, text, speakerId = (idx % 2) + 1)
        }
        val session = store.newSession(title).copy(
            phase = RecordingPhase.Finished,
            audioBytes = bytes,
            segments = segments,
            speakers = if (segments.isEmpty()) emptyList() else listOf(RecordingSpeaker(1, "主讲人"), RecordingSpeaker(2, "工程评审")),
            organized = summary,
            organizedThrough = segments.size,
        )
        val audioFile = store.audio(session.id)
        audioFile.parentFile?.mkdirs()
        RandomAccessFile(audioFile, "rw").use { raf ->
            raf.setLength(44 + 3200)
            updateRecordingWavHeader(raf, 3200)
        }
        store.write(session)
        refresh()
        session.id
    }
    suspend fun addSpeakerVoiceprint(recordingId: String, startMs: Long, endMs: Long, name: String): String = withContext(Dispatchers.IO) {
        val session = requireSession(recordingId)
        require(startMs >= 0 && endMs <= session.durationMs) { "声纹范围超出音频" }
        val directory = paths.recordingModelsDir.resolve("3d-speaker")
        val sample = DesktopSherpaSpeakerEngine.sample(RecordingSpeakerModels(directory.resolve("segmentation.onnx"), directory.resolve("embedding.onnx")),
            store.audio(recordingId), RecordingSegment(startMs, endMs, ""), session.title)
        val person = RecordingVoicePerson(name = name, samples = listOf(sample))
        mutex.withLock { voices.write(voices.read() + person) }; refresh(); person.id
    }
    private fun probeModels(): List<DesktopRecordingModelStatus> = listOf(
        Triple("SenseVoice", "sensevoice", listOf("model.int8.onnx", "tokens.txt")),
        Triple("Zipformer", "zipformer", listOf("encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt")),
        Triple("Silero VAD", "silero-vad", listOf("silero_vad.onnx")),
        Triple("3D-Speaker", "3d-speaker", listOf("segmentation.onnx", "embedding.onnx")),
    ).map { (name, subdir, required) ->
        val directory = paths.recordingModelsDir.resolve(subdir)
        val missing = required.filterNot { directory.resolve(it).let { file -> file.isFile && file.canRead() && file.length() > 0 } }
        DesktopRecordingModelStatus(name, missing.isEmpty(), directory.absolutePath, missing)
    }
    private suspend fun requireSession(id: String) = requireNotNull(store.restore().firstOrNull { it.id == id }) { "录音不存在" }
    private fun RecordingSession.dto() = DesktopRecordingItem(id, title, durationMs, phase.name, speakers.size,
        segments.joinToString("\n") { it.text }, organized, store.audio(id).absolutePath)
    private suspend fun guarded(action: suspend () -> Unit): Boolean = withContext(Dispatchers.IO) {
        try { mutable.update { it.copy(errorMessage = null) }; action(); true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: IllegalArgumentException) { mutable.update { it.copy(errorMessage = failure.message ?: "录音参数无效") }; false }
        catch (_: Exception) { mutable.update { it.copy(errorMessage = "录音操作失败，请检查音频设备、本地模型和文件权限") }; false }
        finally { mutable.update { it.copy(busyRecordingId = null) } }
    }
    internal suspend fun shutdown() { stopRecording(); scope.coroutineContext[Job]?.cancelAndJoin(); player.close() }
    override fun close() { capture?.stop(); scope.cancel(); player.close() }
}
