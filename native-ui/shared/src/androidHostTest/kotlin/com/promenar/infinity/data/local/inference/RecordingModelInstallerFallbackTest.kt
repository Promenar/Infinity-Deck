package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.localRecommendationFixture
import com.promenar.infinity.platform.KeyValueStore
import io.mockk.mockk
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class RecordingModelInstallerFallbackTest {
    private val gguf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        .put("GGUF".toByteArray()).putInt(3).putLong(0).putLong(0).array()
    private val digest = MessageDigest.getInstance("SHA-256").digest(gguf).joinToString("") { "%02x".format(it) }
    private val recommendations = LocalModelRecommendation.fromJson(localRecommendationFixture().readText())
    private val primary = "https://primary.invalid/model"
    private val mirror = "https://mirror.invalid/model"

    @Test fun httpFailureFallsBackToMirror() = runBlocking {
        val directory = Files.createTempDirectory("recording-mirror-").toFile()
        val requests = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request.url.toString()
            response(request, if (request.url.host == "primary.invalid") 503 else 200, gguf)
        }.build()
        try {
            val model = ModelDownloader(directory, client)
                .downloadWithFallback(listOf(primary, mirror), "model.gguf", digest, gguf.size.toLong()).getOrThrow()
            assertEquals(listOf(primary, mirror), requests)
            assertArrayEquals(gguf, File(model.filePath).readBytes())
        } finally { directory.deleteRecursively() }
    }

    @Test fun corruptPayloadIsRemovedBeforeNextMirrorAndNeverRetriedOnSameUrl() = runBlocking {
        val directory = Files.createTempDirectory("recording-corrupt-mirror-").toFile()
        val ranges = mutableListOf<String?>()
        val corrupt = gguf.copyOf().also { it[0] = 0 }
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            ranges += request.header("Range")
            if (request.url.host == "mirror.invalid") assertFalse(File(directory, "model.gguf.part").exists())
            response(request, 200, if (request.url.host == "primary.invalid") corrupt else gguf)
        }.build()
        try {
            val model = ModelDownloader(directory, client)
                .downloadWithFallback(listOf(primary, primary, mirror), "model.gguf", digest, gguf.size.toLong()).getOrThrow()
            assertEquals(listOf<String?>(null, null), ranges)
            assertArrayEquals(gguf, File(model.filePath).readBytes())
            assertFalse(File(directory, "model.gguf.part").exists())
        } finally { directory.deleteRecursively() }
    }

    @Test fun ioFailureAndCorruptLastMirrorLeaveNoInstalledFile() = runBlocking {
        val directory = Files.createTempDirectory("recording-mirror-fail-").toFile()
        val requests = mutableListOf<String>()
        val corrupt = gguf.copyOf().also { it[0] = 0 }
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request.url.toString()
            if (request.url.host == "primary.invalid") throw IOException("模拟网络中断")
            response(request, 200, corrupt)
        }.build()
        try {
            val result = ModelDownloader(directory, client)
                .downloadWithFallback(listOf(primary, mirror), "model.gguf", digest, gguf.size.toLong())
            assertTrue(result.exceptionOrNull() is ModelDownloadIntegrityException)
            assertEquals(listOf(primary, mirror), requests)
            assertFalse(File(directory, "model.gguf.part").exists())
            assertFalse(File(directory, "model.gguf").exists())
        } finally { directory.deleteRecursively() }
    }

    @Test fun cancellationDoesNotTryMirrorAndKeepsPartial() = runBlocking {
        val directory = Files.createTempDirectory("recording-cancel-mirror-").toFile()
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            response(chain.request(), 200, gguf)
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            val result = downloader.downloadWithFallback(listOf(primary, mirror), "model.gguf", digest, gguf.size.toLong()) {
                if (it > 0) downloader.cancel()
            }
            assertTrue(result.exceptionOrNull() is CancellationException)
            assertEquals(1, calls)
            assertTrue(File(directory, "model.gguf.part").exists())
            assertFalse(File(directory, "model.gguf").exists())
        } finally { directory.deleteRecursively() }
    }

    @Test fun installerSelectsInstalledRecordingAndLegacyCompatibility() {
        val directory = Files.createTempDirectory("recording-installed-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val installer = RecordingModelInstaller(
                directory, mockk<KeyValueStore>(relaxed = true), ModelDownloader(directory, OkHttpClient()), scope,
                totalRamBytes = { 6_000_000_000L }, recommendations = { recommendations },
            )
            assertEquals(recommendations[1], installer.manifest)
            assertFalse(installer.installed())
            val legacy = RecordingModelPackage.legacyRecommendation
            RandomAccessFile(File(directory, legacy.filename), "rw").use { it.setLength(legacy.bytes) }
            assertEquals(legacy, installer.installedRecordingModel(recommendations))
            assertEquals(legacy, installer.manifest)
            assertTrue(installer.installed())
            installer.start()
            assertTrue(installer.downloadsState.value.isEmpty())
            val balanced = recommendations[0]
            RandomAccessFile(File(directory, balanced.filename), "rw").use { it.setLength(balanced.bytes) }
            assertEquals(balanced, installer.installedRecordingModel(recommendations))
            val light = recommendations[1]
            RandomAccessFile(File(directory, light.filename), "rw").use { it.setLength(light.bytes) }
            assertEquals(light, installer.installedRecordingModel(recommendations))
        } finally {
            scope.cancel()
            directory.deleteRecursively()
        }
    }

    @Test fun independentDownloadsAndTargetedPauseKeepRecordingStateIsolated() = runBlocking {
        val directory = Files.createTempDirectory("recording-download-map-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val reachedPrimary = CountDownLatch(1)
        val releasePrimary = CountDownLatch(1)
        val recording = recommendations[0].copy(url = primary, fallbackUrls = listOf(mirror), bytes = gguf.size.toLong(), sha256 = digest)
        val embedding = recommendations[2].copy(url = mirror, fallbackUrls = emptyList(), bytes = gguf.size.toLong(), sha256 = digest)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            if (chain.request().url.host == "primary.invalid") {
                reachedPrimary.countDown()
                check(releasePrimary.await(10, TimeUnit.SECONDS))
            }
            response(chain.request(), 200, gguf)
        }.build()
        try {
            val installer = RecordingModelInstaller(
                directory, mockk<KeyValueStore>(relaxed = true), ModelDownloader(directory, client), scope,
                recommendations = { listOf(recording, embedding) },
            )
            installer.start()
            assertTrue(withContext(Dispatchers.IO) { reachedPrimary.await(5, TimeUnit.SECONDS) })
            installer.start(embedding)
            withTimeout(5_000) {
                installer.downloadsState.first { it[embedding.id]?.isComplete == true }
            }
            assertEquals(recording.filename, installer.state.value?.fileName)
            assertTrue(installer.installed(embedding))
            assertFalse(installer.installed())
            installer.pause(recording.id)
            releasePrimary.countDown()
            val stopped = withTimeout(5_000) {
                installer.downloadsState.first { it[recording.id]?.isDownloading == false }
            }
            assertFalse(stopped.getValue(recording.id).isComplete)
            assertNull(stopped.getValue(recording.id).error)
            assertTrue(stopped.getValue(embedding.id).isComplete)
            assertFalse(installer.installed(recording))
            installer.start(recording)
            withTimeout(5_000) {
                installer.downloadsState.first { it[recording.id]?.isComplete == true && it[recording.id]?.isDownloading == false }
            }
            assertTrue(installer.installed(recording))
            assertTrue(installer.installed())
        } finally {
            releasePrimary.countDown()
            scope.cancel()
            directory.deleteRecursively()
        }
    }

    private fun response(request: okhttp3.Request, code: Int, bytes: ByteArray): Response =
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("测试响应")
            .body(bytes.toResponseBody()).build()
}
