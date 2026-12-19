package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.LOCAL_LLAMA_ENGINE_BUILD
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.localRecommendationFixture
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingModelInstallerTest {
    private val gguf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        .put("GGUF".toByteArray()).putInt(3).putLong(0).putLong(0).array()
    private val digest = MessageDigest.getInstance("SHA-256").digest(gguf).joinToString("") { "%02x".format(it) }
    private val recommendations = LocalModelRecommendation.fromJson(localRecommendationFixture().readText())
    private val primary = "https://primary.invalid/model"
    private val mirror = "https://mirror.invalid/model"
    private val projectorPrimary = "https://primary.invalid/projector"
    private val projectorMirror = "https://mirror.invalid/projector"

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
        } finally {
            directory.deleteRecursively()
        }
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
        } finally {
            directory.deleteRecursively()
        }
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
        } finally {
            directory.deleteRecursively()
        }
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
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun installerSelectsInstalledRecordingAndLegacyCompatibility() {
        val directory = Files.createTempDirectory("recording-installed-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val installer = RecordingModelInstaller(
                directory, inMemoryStore(), ModelDownloader(directory, OkHttpClient()), scope,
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

    @Test fun recordingRecommendationsFiltersOnlyRecordingOrganizeAndCompatibleEngineBuild() {
        val directory = Files.createTempDirectory("recording-purpose-filter-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val chatOnly = recommendations.first { LocalModelPurpose.RECORDING_ORGANIZE !in it.purposes && LocalModelPurpose.CHAT in it.purposes }
            val embeddingOnly = recommendations.first { LocalModelPurpose.EMBEDDING in it.purposes }
            val rerankOnly = recommendations.first { LocalModelPurpose.RERANK in it.purposes }
            val futureRecording = recommendations[0].copy(
                id = "future-recording",
                filename = "Future-Recording.gguf",
                minEngineBuild = LOCAL_LLAMA_ENGINE_BUILD + 10,
            )
            val validLightRecording = recommendations[1]
            val installer = RecordingModelInstaller(
                directory,
                inMemoryStore(),
                ModelDownloader(directory, OkHttpClient()),
                scope,
                totalRamBytes = { 16_000_000_000L },
                recommendations = { listOf(chatOnly, embeddingOnly, rerankOnly, futureRecording, validLightRecording) },
            )
            assertEquals(listOf(validLightRecording), installer.recordingRecommendations())
            assertEquals(validLightRecording, installer.manifest)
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
        val recording = recommendations[0].copy(url = primary, fallbackUrls = listOf(mirror), bytes = gguf.size.toLong(), sha256 = digest, mmproj = null)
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
                directory, inMemoryStore(), ModelDownloader(directory, client), scope,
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

    @Test fun mainAndProjectorDownloadSequentiallyWithAggregateResumeProgress() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        val requests = ConcurrentLinkedQueue<String>()
        val reachedProjector = CountDownLatch(1)
        val releaseProjector = CountDownLatch(1)
        withInstaller(listOf(rec), { chain ->
            val request = chain.request()
            requests.add(request.url.toString())
            if (request.url.toString() == projectorPrimary) {
                reachedProjector.countDown()
                check(releaseProjector.await(10, TimeUnit.SECONDS))
                assertEquals("bytes=8-", request.header("Range"))
                response(request, 206, gguf.copyOfRange(8, gguf.size)).newBuilder()
                    .header("Content-Range", "bytes 8-${gguf.lastIndex}/${gguf.size}").build()
            } else response(request, 200, gguf)
        }) { directory, installer ->
            try {
                File(directory, "${projector.filename}.part").writeBytes(gguf.copyOfRange(0, 8))
                installer.start(rec)
                assertTrue(withContext(Dispatchers.IO) { reachedProjector.await(5, TimeUnit.SECONDS) })
                assertTrue(installer.installed(rec))
                assertFalse(installer.installedComplete(rec))
                val packageProgress = installer.downloadsState.value.getValue(rec.id)
                val projectorProgress = installer.projectorDownloadsState.value.getValue(projector.filename)
                assertEquals(rec.totalPackageBytes, packageProgress.totalBytes)
                assertEquals(rec.bytes + 8, packageProgress.downloadedBytes)
                assertEquals(projector.bytes, projectorProgress.totalBytes)
                assertEquals(8L, projectorProgress.downloadedBytes)
                assertTrue(packageProgress.isDownloading)
                assertTrue(projectorProgress.isDownloading)
                assertFalse(packageProgress.isComplete)
                releaseProjector.countDown()
                val complete = awaitPackage(installer, rec)
                assertTrue(complete.isComplete)
                assertEquals(rec.totalPackageBytes, complete.downloadedBytes)
                assertTrue(awaitProjector(installer, projector.filename).isComplete)
                assertTrue(installer.installedComplete(rec))
                assertArrayEquals(gguf, File(directory, rec.filename).readBytes())
                assertArrayEquals(gguf, File(directory, projector.filename).readBytes())
                assertEquals(listOf(primary, projectorPrimary), requests.toList())
            } finally {
                releaseProjector.countDown()
            }
        }
    }

    @Test fun installedMainOnlyDownloadsProjectorAndUsesMirror() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        val requests = ConcurrentLinkedQueue<String>()
        withInstaller(listOf(rec), { chain ->
            val request = chain.request()
            requests.add(request.url.toString())
            response(request, if (request.url.toString() == projectorPrimary) 503 else 200, gguf)
        }) { directory, installer ->
            File(directory, rec.filename).writeBytes(gguf)
            File(directory, projector.filename).writeBytes(byteArrayOf(1))
            assertTrue(installer.installed(rec))
            assertFalse(installer.installedProjector(rec))
            installer.start(rec)
            assertTrue(awaitProjector(installer, projector.filename).isComplete)
            assertTrue(installer.installedComplete(rec))
            assertTrue(installer.downloadsState.value.isEmpty())
            installer.start(rec)
            installer.startProjector(rec)
            assertEquals(listOf(projectorPrimary, projectorMirror), requests.toList())
        }
    }

    @Test fun sharedProjectorTaskFeedsBothPackagesAndIndependentRequests() = runBlocking {
        val first = multimodalRecommendation(index = 5)
        val second = multimodalRecommendation(index = 8).copy(url = "https://primary.invalid/second")
        val projector = requireNotNull(first.mmproj)
        val reachedProjector = CountDownLatch(1)
        val releaseProjector = CountDownLatch(1)
        val projectorCalls = AtomicInteger()
        withInstaller(listOf(first, second), { chain ->
            val request = chain.request()
            if (request.url.toString() == projectorPrimary) {
                projectorCalls.incrementAndGet()
                reachedProjector.countDown()
                check(releaseProjector.await(10, TimeUnit.SECONDS))
                response(request, 206, gguf.copyOfRange(8, gguf.size)).newBuilder()
                    .header("Content-Range", "bytes 8-${gguf.lastIndex}/${gguf.size}").build()
            } else response(request, 200, gguf)
        }) { directory, installer ->
            try {
                File(directory, "${projector.filename}.part").writeBytes(gguf.copyOfRange(0, 8))
                installer.start(first)
                assertTrue(withContext(Dispatchers.IO) { reachedProjector.await(5, TimeUnit.SECONDS) })
                installer.startProjector(second)
                val alias = projector.filename.lowercase()
                installer.startProjector(second.copy(mmproj = projector.copy(filename = alias)))
                assertTrue(installer.projectorDownloadsState.value.getValue(alias).isDownloading)
                installer.start(second)
                withTimeout(5_000) {
                    installer.downloadsState.first { it[second.id]?.downloadedBytes == second.bytes + 8 }
                }
                assertEquals(1, projectorCalls.get())
                releaseProjector.countDown()
                assertTrue(awaitPackage(installer, first).isComplete)
                assertTrue(awaitPackage(installer, second).isComplete)
                assertTrue(awaitProjector(installer, projector.filename).isComplete)
                assertTrue(installer.projectorDownloadsState.value.getValue(alias).isComplete)
                assertTrue(installer.installedComplete(first))
                assertTrue(installer.installedComplete(second))
                installer.startProjector(second)
                assertEquals(1, projectorCalls.get())
            } finally {
                releaseProjector.countDown()
            }
        }
    }

    @Test fun cancellingProjectorKeepsMainAndAllowsProjectorOnlyRetry() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        for (cancelPackage in listOf(false, true)) {
            val reachedProjector = CountDownLatch(1)
            val releaseProjector = CountDownLatch(1)
            val mainCalls = AtomicInteger()
            val projectorCalls = AtomicInteger()
            withInstaller(listOf(rec), { chain ->
                val request = chain.request()
                if (request.url.toString() == projectorPrimary) {
                    if (projectorCalls.incrementAndGet() == 1) {
                        reachedProjector.countDown()
                        check(releaseProjector.await(10, TimeUnit.SECONDS))
                    }
                    response(request, 200, gguf)
                } else {
                    mainCalls.incrementAndGet()
                    response(request, 200, gguf)
                }
            }) { directory, installer ->
                try {
                    installer.start(rec)
                    assertTrue(withContext(Dispatchers.IO) { reachedProjector.await(5, TimeUnit.SECONDS) })
                    if (cancelPackage) installer.pause(rec.id)
                    else installer.pauseProjector(projector.filename.lowercase())
                    releaseProjector.countDown()
                    val stoppedProjector = awaitProjector(installer, projector.filename)
                    val stoppedPackage = awaitPackage(installer, rec)
                    assertFalse(stoppedProjector.isComplete)
                    assertNull(stoppedProjector.error)
                    assertFalse(stoppedPackage.isComplete)
                    assertNull(stoppedPackage.error)
                    assertEquals(rec.bytes, stoppedPackage.downloadedBytes)
                    assertTrue(installer.installed(rec))
                    assertFalse(installer.installedProjector(rec))
                    assertArrayEquals(gguf, File(directory, rec.filename).readBytes())
                    installer.start(rec)
                    assertTrue(awaitProjector(installer, projector.filename).isComplete)
                    assertTrue(installer.installedComplete(rec))
                    assertEquals(1, mainCalls.get())
                    assertEquals(2, projectorCalls.get())
                } finally {
                    releaseProjector.countDown()
                }
            }
        }
    }

    @Test fun independentProjectorCancellationClearsTaskAndAllowsRestart() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        withInstaller(listOf(rec), { chain ->
            if (calls.incrementAndGet() == 1) {
                reached.countDown()
                check(release.await(10, TimeUnit.SECONDS))
            }
            response(chain.request(), 200, gguf)
        }) { _, installer ->
            try {
                installer.startProjector(rec)
                assertTrue(withContext(Dispatchers.IO) { reached.await(5, TimeUnit.SECONDS) })
                installer.pauseProjector(projector.filename)
                release.countDown()
                val stopped = awaitProjector(installer, projector.filename)
                assertFalse(stopped.isComplete)
                assertNull(stopped.error)
                assertTrue(installer.downloadsState.value.isEmpty())
                installer.startProjector(rec)
                assertTrue(awaitProjector(installer, projector.filename).isComplete)
                assertTrue(installer.installedProjector(rec))
                assertFalse(installer.installedComplete(rec))
                assertEquals(2, calls.get())
            } finally {
                release.countDown()
            }
        }
    }

    @Test fun projectorFailureRetainsMainAndReportsFailureForBothStates() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        val requests = ConcurrentLinkedQueue<String>()
        withInstaller(listOf(rec), { chain ->
            val request = chain.request()
            requests.add(request.url.toString())
            response(request, if (request.url.toString() == primary) 200 else 503, gguf)
        }) { _, installer ->
            installer.start(rec)
            val failedPackage = awaitPackage(installer, rec)
            val failedProjector = awaitProjector(installer, projector.filename)
            assertFalse(failedPackage.isComplete)
            assertFalse(failedProjector.isComplete)
            assertNotNull(failedPackage.error)
            assertEquals(failedProjector.error, failedPackage.error)
            assertEquals(rec.bytes, failedPackage.downloadedBytes)
            assertTrue(installer.installed(rec))
            assertFalse(installer.installedComplete(rec))
            assertEquals(listOf(primary, projectorPrimary, projectorMirror), requests.toList())
        }
    }

    @Test fun recordingStartWithoutArgumentsOnlyDownloadsMainModel() = runBlocking {
        val rec = multimodalRecommendation()
        val requests = ConcurrentLinkedQueue<String>()
        withInstaller(listOf(rec), { chain ->
            requests.add(chain.request().url.toString())
            response(chain.request(), 200, gguf)
        }) { _, installer ->
            installer.start()
            val done = awaitPackage(installer, rec)
            assertTrue(done.isComplete)
            assertEquals(rec.bytes, done.totalBytes)
            assertTrue(installer.installed())
            assertFalse(installer.installedComplete(rec))
            assertTrue(installer.projectorDownloadsState.value.isEmpty())
            assertEquals(listOf(primary), requests.toList())
        }
    }

    @Test fun explicitStartWithIncludeProjectorFalseNeverDownloadsMmprojEvenWhenMainAlreadyInstalled() = runBlocking {
        val rec = multimodalRecommendation()
        val projector = requireNotNull(rec.mmproj)
        val requests = ConcurrentLinkedQueue<String>()
        withInstaller(listOf(rec), { chain ->
            val url = chain.request().url.toString()
            if (url == projectorPrimary || url == projectorMirror) {
                error("includeProjector = false 时严禁请求视觉编码器：$url")
            }
            requests.add(url)
            response(chain.request(), 200, gguf)
        }) { directory, installer ->
            // 1. 主模型未安装时显式传入 includeProjector = false：只下载主模型，绝不请求 mmproj。
            installer.start(rec, includeProjector = false)
            val done = awaitPackage(installer, rec)
            assertTrue(done.isComplete)
            assertEquals(rec.bytes, done.totalBytes)
            assertEquals(rec.bytes, done.downloadedBytes)
            assertTrue(installer.installed(rec))
            assertFalse(installer.installedProjector(rec))
            assertFalse(File(directory, projector.filename).exists())
            assertFalse(File(directory, "${projector.filename}.part").exists())
            assertTrue(installer.projectorDownloadsState.value.isEmpty())
            assertEquals(listOf(primary), requests.toList())

            // 2. 主模型已安装、mmproj 仍缺失时再次调用 start(rec, includeProjector = false)：绝不补下 mmproj。
            installer.start(rec, includeProjector = false)
            assertTrue(installer.projectorDownloadsState.value.isEmpty())
            assertFalse(File(directory, projector.filename).exists())
            assertEquals(listOf(primary), requests.toList())
        }
    }

    private fun multimodalRecommendation(index: Int = 0): LocalModelRecommendation =
        recommendations[index].let { rec ->
            rec.copy(
                url = primary, fallbackUrls = listOf(mirror), bytes = gguf.size.toLong(), sha256 = digest,
                mmproj = requireNotNull(rec.mmproj).copy(
                    bytes = gguf.size.toLong(), sha256 = digest,
                    url = projectorPrimary, fallbackUrls = listOf(projectorMirror),
                ),
            )
        }

    private suspend fun withInstaller(
        records: List<LocalModelRecommendation>,
        intercept: (Interceptor.Chain) -> Response,
        block: suspend (File, RecordingModelInstaller) -> Unit,
    ) {
        val directory = Files.createTempDirectory("recording-projector-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val client = OkHttpClient.Builder().addInterceptor { intercept(it) }.build()
        try {
            val installer = RecordingModelInstaller(
                directory, inMemoryStore(), ModelDownloader(directory, client), scope,
                recommendations = { records },
            )
            block(directory, installer)
        } finally {
            scope.coroutineContext[Job]?.cancelAndJoin()
            directory.deleteRecursively()
        }
    }

    private suspend fun awaitPackage(installer: RecordingModelInstaller, rec: LocalModelRecommendation) =
        withTimeout(5_000) {
            installer.downloadsState.first { it[rec.id]?.isDownloading == false }.getValue(rec.id)
        }

    private suspend fun awaitProjector(installer: RecordingModelInstaller, filename: String) =
        withTimeout(5_000) {
            installer.projectorDownloadsState.first { it[filename]?.isDownloading == false }.getValue(filename)
        }

    private fun response(request: okhttp3.Request, code: Int, bytes: ByteArray): Response =
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("测试响应")
            .body(bytes.toResponseBody()).build()

    private fun inMemoryStore(): KeyValueStore = object : KeyValueStore {
        override val name: String = "test_revision"
        private val map = mutableMapOf<String, Any?>()
        override fun getString(key: String, defaultValue: String?): String? = map[key] as? String ?: defaultValue
        override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
        override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
        override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? = map[key] as? Set<String> ?: defaultValue
        override fun contains(key: String): Boolean = key in map
        override fun all(): Map<String, Any?> = map.toMap()
        override fun observeKeys(): Flow<String?> = emptyFlow()
        override fun edit(): KeyValueEditor = object : KeyValueEditor {
            private val staged = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var cleared = false
            override fun putString(key: String, value: String?) = apply { staged[key] = value }
            override fun putInt(key: String, value: Int) = apply { staged[key] = value }
            override fun putLong(key: String, value: Long) = apply { staged[key] = value }
            override fun putFloat(key: String, value: Float) = apply { staged[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { staged[key] = value }
            override fun putStringSet(key: String, value: Set<String>?) = apply { staged[key] = value?.toSet() }
            override fun remove(key: String) = apply { removals += key }
            override fun clear() = apply { cleared = true }
            override fun apply() { commit() }
            override fun commit(): Boolean {
                if (cleared) map.clear()
                removals.forEach(map::remove)
                staged.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
                return true
            }
        }
    }
}
