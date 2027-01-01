package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class RecordingEnvelopeCacheTest {
    @TempDir
    lateinit var root: File

    private val json = Json { encodeDefaults = true }

    @Test
    fun firstBuildFindsEveryBarPeakAndSecondStoreHitsWithoutWav() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val samples = ShortArray(96 * 5_000)
        // 峰值位于每柱末尾，且跨越流式缓冲边界。
        repeat(96) { bar ->
            samples[(bar + 1) * 5_000 - 1] = if (bar == 95) Short.MIN_VALUE else (-8192).toShort()
        }
        val session = store.newSession("录音").copy(audioBytes = samples.size * 2L)
        writeTestRecordingWav(store.audio(session.id), samples)
        val expected = List(95) { 0.5f } + 1f
        assertEquals(expected, store.playbackEnvelope(session))
        val cached = json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(session.id).readText())
        assertEquals(session.audio.audioRevision, cached.audioRevision)
        assertEquals(samples.size.toLong(), cached.frameCount)
        assertEquals(96, cached.barCount)
        assertEquals(expected, cached.peakValues)
        assertFalse(store.audioLeases.hasActiveReadLeases(session.id))
        assertTrue(store.audio(session.id).delete())
        assertEquals(expected, RecordingStore(root).playbackEnvelope(session))
    }

    @Test
    fun audioRevisionAndFrameCountChangesRebuildButRepresentationRevisionDoesNot() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val id = store.newSession("录音").id
        val session = RecordingSession(id, 1, "录音", audioBytes = 4)
        writeTestRecordingWav(store.audio(id), shortArrayOf(0, 8192))
        assertEquals(listOf(0f, 0.5f), store.playbackEnvelope(session))
        assertEquals(listOf(0f, 0.5f), store.playbackEnvelope(id, session.audioBytes))
        writeTestRecordingWav(store.audio(id), shortArrayOf(16384, -4096))
        val representationChanged = session.copy(audio = session.audio.copy(representationRevision = 1))
        assertEquals(listOf(0f, 0.5f), store.playbackEnvelope(representationChanged))
        val revised = session.copy(audio = session.audio.copy(audioRevision = 1))
        assertEquals(listOf(1f, 0.25f), store.playbackEnvelope(revised))
        writeTestRecordingWav(store.audio(id), shortArrayOf(8192, 0, Short.MIN_VALUE))
        val extended = revised.copy(audioBytes = 6)
        assertEquals(listOf(0.5f, 0f, 1f), store.playbackEnvelope(extended))
        val cached = json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(id).readText())
        assertEquals(1L, cached.audioRevision)
        assertEquals(3L, cached.frameCount)
    }

    @Test
    fun invalidCacheVersionsCountsAndValuesAreRebuilt() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val session = store.newSession("录音").copy(audioBytes = 4)
        writeTestRecordingWav(store.audio(session.id), shortArrayOf(8192, 0))
        val expected = listOf(0.5f, 0f)
        assertEquals(expected, store.playbackEnvelope(session))
        val file = store.envelopeFile(session.id)
        val current = json.decodeFromString<RecordingEnvelopeCacheData>(file.readText())
        val stale = current.copy(peakValues = listOf(0f, 0f))
        val invalid = listOf(
            stale.copy(schemaVersion = current.schemaVersion + 1),
            stale.copy(algorithmVersion = current.algorithmVersion + 1),
            stale.copy(frameCount = 3),
            stale.copy(barCount = 1, peakValues = listOf(0f)),
            stale.copy(peakValues = listOf(0f)),
            stale.copy(peakValues = listOf(-0.1f, 2f)),
        )
        for (entry in invalid) {
            file.writeText(json.encodeToString(entry))
            assertEquals(expected, store.playbackEnvelope(session))
            assertEquals(current, json.decodeFromString<RecordingEnvelopeCacheData>(file.readText()))
        }
        file.writeText("{损坏")
        assertEquals(expected, store.playbackEnvelope(session))
        assertEquals(current, json.decodeFromString<RecordingEnvelopeCacheData>(file.readText()))
        file.writeText("""{"audioRevision":0,"frameCount":2,"barCount":2,"peakValues":[0,0]}""")
        assertEquals(expected, store.playbackEnvelope(session))
        assertEquals(current, json.decodeFromString<RecordingEnvelopeCacheData>(file.readText()))
    }

    @Test
    fun unevenBarsUseIntegerFrameBoundariesAndLogicalLength() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val session = store.newSession("录音").copy(audioBytes = 97 * 2L)
        val samples = ShortArray(98)
        samples[95] = 4096
        samples[96] = -8192
        samples[97] = Short.MIN_VALUE
        writeTestRecordingWav(store.audio(session.id), samples)
        assertEquals(List(95) { 0f } + 0.5f, store.playbackEnvelope(session))
    }

    @Test
    fun zeroFrameSessionNeedsNoWavAndCanPersistEmptyEnvelope() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val session = store.newSession("录音")
        assertEquals(emptyList<Float>(), store.playbackEnvelope(session))
        val cached = json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(session.id).readText())
        assertEquals(0L, cached.frameCount)
        assertEquals(0, cached.barCount)
        assertEquals(emptyList<Float>(), cached.peakValues)
        assertEquals(emptyList<Float>(), store.playbackEnvelope(session.id, 0))
        assertEquals(emptyList<Float>(), RecordingStore(root).playbackEnvelope(session))
    }

    @Test
    fun cacheWriteFailureStillReturnsComputedEnvelope() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val session = store.newSession("录音").copy(audioBytes = 2)
        writeTestRecordingWav(store.audio(session.id), shortArrayOf(8192))
        val file = store.envelopeFile(session.id)
        assertTrue(file.mkdirs())
        File(file, "occupied").writeText("占用")
        assertEquals(listOf(0.5f), store.playbackEnvelope(session))
        assertFalse(store.audioLeases.hasActiveReadLeases(session.id))
    }

    @Test
    fun rollbackInvalidatesEnvelopeForExistingAndNewSessions() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val original = store.newSession("录音").copy(phase = RecordingPhase.Finished, audioBytes = 2)
        val appended = original.copy(phase = RecordingPhase.Recording, audioBytes = 4)
        writeTestRecordingWav(store.audio(original.id), shortArrayOf(8192, 16384))
        store.beginCapture(original, appended)
        assertEquals(listOf(0.5f, 1f), store.playbackEnvelope(appended))
        store.markDiscard(original.id)
        assertEquals(original, store.rollbackCapture(original.id))
        assertFalse(store.envelopeFile(original.id).exists())
        assertEquals(listOf(0.5f), store.playbackEnvelope(original))

        val fresh = store.newSession("录音").copy(audioBytes = 2)
        writeTestRecordingWav(store.audio(fresh.id), shortArrayOf(8192))
        store.beginCapture(null, fresh)
        assertEquals(listOf(0.5f), store.playbackEnvelope(fresh))
        store.markDiscard(fresh.id)
        store.rollbackCapture(fresh.id)
        assertFalse(store.envelopeFile(fresh.id).exists())
        assertFalse(store.audio(fresh.id).parentFile!!.exists())
    }
    @Test
    fun displayUsesRealPcmWithoutChangingTheSyncedEnvelope() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val samples = ShortArray(512 * 40)
        samples.fill(4096, 40, 80)
        samples[120] = Short.MIN_VALUE
        val session = store.newSession("录音").copy(audioBytes = samples.size * 2L)
        writeTestRecordingWav(store.audio(session.id), samples)
        val visual = store.playbackEnvelope(session, forDisplay = true)
        assertEquals(512, visual.size)
        assertEquals(0f, visual[0])
        assertEquals(.46f, visual[1], .0001f)
        assertEquals(0f, visual[2])
        assertTrue(visual[3] > visual[1])
        assertTrue(visual.drop(4).all { it == 0f })
        val archived = store.playbackEnvelope(session)
        assertEquals(96, archived.size)
        assertEquals(1f, archived.first())
        assertTrue(store.audio(session.id).delete())
        assertEquals(archived, RecordingStore(root).playbackEnvelope(session, forDisplay = true))
    }

    @Test
    fun displayLevelsPersistedInSchemaV1AndColdRepositoryHitsWithoutOpeningWav() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val samples = ShortArray(512 * 16) { idx -> if (idx % 32 == 0) 12_000 else 0 }
        val session = store.newSession("录音").copy(audioBytes = samples.size * 2L)
        writeTestRecordingWav(store.audio(session.id), samples)

        val expectedDisplay = store.playbackEnvelope(session, forDisplay = true)
        val cached = json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(session.id).readText())
        assertEquals(1, cached.schemaVersion)
        assertEquals(96, cached.peakValues.size)
        assertNotNull(cached.displayLevels)
        assertEquals(expectedDisplay, cached.displayLevels)

        // 冷启动新建仓库直接命中持久化 displayLevels，零次打开音频源。
        val openCalls = AtomicInteger(0)
        val countingProvider = object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader {
                openCalls.incrementAndGet()
                error("命中持久化 displayLevels 不应重扫 WAV")
            }
        }
        val coldRepo = RecordingEnvelopeRepository()
        val hit = coldRepo.loadOrBuild(
            file = store.envelopeFile(session.id),
            ref = RecordingAudioRef(session.id, session.audio.audioRevision),
            frameCount = samples.size.toLong(),
            provider = countingProvider,
            forDisplay = true,
        )
        assertEquals(expectedDisplay, hit)
        assertEquals(0, openCalls.get())
    }

    @Test
    fun legacyV1CacheWithoutDisplayLevelsBackfillsDisplayLevelsAndPreservesPeaks() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val samples = ShortArray(512 * 8) { idx -> if (idx < 64) 8192 else 0 }
        val session = store.newSession("旧缓存").copy(audioBytes = samples.size * 2L)
        writeTestRecordingWav(store.audio(session.id), samples)

        val legacyPeaks = List(96) { if (it == 0) 0.75f else 0.1f }
        val legacyJson = """{"schemaVersion":1,"audioRevision":0,"frameCount":${samples.size},"barCount":96,"algorithmVersion":1,"peakValues":[${legacyPeaks.joinToString(",")}]}"""
        store.envelopeFile(session.id).apply {
            parentFile?.mkdirs()
            writeText(legacyJson)
        }

        val display = store.playbackEnvelope(session, forDisplay = true)
        assertEquals(512, display.size)
        val updated = json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(session.id).readText())
        assertEquals(1, updated.schemaVersion)
        assertEquals(legacyPeaks, updated.peakValues)
        assertEquals(display, updated.displayLevels)
    }

    @Test
    fun recentLruRetainsUpToSixteenSessions() = runBlocking<Unit> {
        val repo = RecordingEnvelopeRepository()
        val store = RecordingStore(root)
        val samples = ShortArray(20) { 4096 }
        val sessions = (1..17).map { index ->
            val session = store.newSession("lru-$index").copy(audioBytes = samples.size * 2L)
            writeTestRecordingWav(store.audio(session.id), samples)
            session
        }
        val provider = store.asWavAudioSourceProvider()
        sessions.forEach { session ->
            val levels = repo.loadOrBuild(
                file = store.envelopeFile(session.id),
                ref = RecordingAudioRef(session.id, session.audio.audioRevision),
                frameCount = samples.size.toLong(),
                provider = provider,
                forDisplay = true,
            )
            assertEquals(20, levels.size)
            assertTrue(store.envelopeFile(session.id).delete())
        }
        // 删除全部磁盘缓存后，最近 16 条仍在内存 LRU 命中，最早的第 1 条已被淘汰。
        val openCalls = AtomicInteger(0)
        val trackingProvider = object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader {
                openCalls.incrementAndGet()
                return provider.open(ref, range)
            }
        }
        sessions.drop(1).forEach { session ->
            repo.loadOrBuild(
                file = store.envelopeFile(session.id),
                ref = RecordingAudioRef(session.id, session.audio.audioRevision),
                frameCount = samples.size.toLong(),
                provider = trackingProvider,
                forDisplay = true,
            )
        }
        assertEquals(0, openCalls.get())
        repo.loadOrBuild(
            file = store.envelopeFile(sessions.first().id),
            ref = RecordingAudioRef(sessions.first().id, sessions.first().audio.audioRevision),
            frameCount = samples.size.toLong(),
            provider = trackingProvider,
            forDisplay = true,
        )
        assertEquals(1, openCalls.get())
    }
}
