package com.promenar.infinity.data.local.inference

import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDownloaderTest {
    private fun hash(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @After
    fun tearDown() {
        ModelDownloader.resetDefaultClientDecorator()
    }

    @Test fun genericDownloadCancelsKeepsPartialAndUsesValidatedRangeOnResume() = runBlocking {
        val directory = Files.createTempDirectory("download-resume-").toFile()
        val bytes = ByteArray(200_000) { (it % 251).toByte() }
        val ranges = mutableListOf<String?>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val range = chain.request().header("Range")
            ranges += range
            val start = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(if (range == null) 200 else 206).message("OK")
                .header("Content-Range", "bytes $start-${bytes.lastIndex}/${bytes.size}")
                .body(bytes.copyOfRange(start, bytes.size).toResponseBody()).build()
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            val failed = downloader.downloadFile(
                "https://example.invalid/model", "model.tar.bz2", directory, hash(bytes), bytes.size.toLong(),
                onProgress = { done, _ -> if (done > 0) downloader.cancel() },
            )
            assertTrue(failed.exceptionOrNull() is CancellationException)
            val partial = File(directory, "model.tar.bz2.part")
            val retained = partial.length()
            assertTrue(retained in 1 until bytes.size.toLong())
            val completed = downloader.downloadFile("https://example.invalid/model", "model.tar.bz2", directory, hash(bytes), bytes.size.toLong()).getOrThrow()
            assertEquals(listOf(null, "bytes=$retained-"), ranges)
            assertArrayEquals(bytes, completed.readBytes())
            assertFalse(partial.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun serverIgnoringRangeRestartsAndHashMismatchDeletesPartial() = runBlocking {
        val directory = Files.createTempDirectory("download-restart-").toFile()
        val bytes = "archive".toByteArray()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(bytes.toResponseBody()).build()
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            File(directory, "model.part").writeText("old")
            assertArrayEquals(bytes, downloader.downloadFile("https://example.invalid/model", "model", directory, hash(bytes), bytes.size.toLong()).getOrThrow().readBytes())
            val failed = downloader.downloadFile("https://example.invalid/model", "wrong", directory, "0".repeat(64), bytes.size.toLong())
            assertTrue(failed.exceptionOrNull() is ModelDownloadIntegrityException)
            assertFalse(File(directory, "wrong.part").exists())
            assertFalse(File(directory, "wrong").exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun completePartialIsVerifiedWithoutNetworkAndBadRangeNeverAppends() = runBlocking {
        val directory = Files.createTempDirectory("download-complete-").toFile()
        var calls = 0
        val bytes = "complete".toByteArray()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(206).message("OK")
                .header("Content-Range", "bytes 0-7/8").body(bytes.toResponseBody()).build()
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            File(directory, "model.part").writeBytes(bytes)
            downloader.downloadFile("https://example.invalid/model", "model", directory, hash(bytes), bytes.size.toLong()).getOrThrow()
            assertEquals(0, calls)
            File(directory, "another.part").writeText("old")
            assertTrue(downloader.downloadFile("https://example.invalid/model", "another", directory, hash(bytes), bytes.size.toLong()).isFailure)
            assertEquals("old", File(directory, "another.part").readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun ggufEntryPointPreservesModelMetadataAndRejectsOtherExtensions() = runBlocking {
        val directory = Files.createTempDirectory("download-gguf-").toFile()
        val bytes = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).put("GGUF".toByteArray())
            .putInt(3).putLong(0).putLong(0).array()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(bytes.toResponseBody()).build()
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            val model = downloader.download("https://example.invalid/model", "fixture.gguf", hash(bytes), bytes.size.toLong()).getOrThrow()
            assertEquals("GGUF", model.format)
            assertEquals(File(directory, "fixture.gguf").absolutePath, model.filePath)
            assertEquals(bytes.size.toLong(), model.sizeBytes)
            assertTrue(downloader.download("https://example.invalid/model", "fixture.bin").isFailure)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun staleOrCorruptDestinationIsDeletedAndRedownloadedInSingleAttempt() = runBlocking {
        val directory = Files.createTempDirectory("download-stale-dest-").toFile()
        val freshBytes = "updated-campplus-model-payload".toByteArray()
        val sameSizeCorruptBytes = "corrupt-campplus-model-payload".toByteArray()
        assertEquals(freshBytes.size, sameSizeCorruptBytes.size)
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(freshBytes.toResponseBody()).build()
        }.build()
        try {
            val downloader = ModelDownloader(directory, client)
            val staleTarget = File(directory, "campplus.onnx")
            staleTarget.writeBytes("legacy-length-mismatch".toByteArray())
            val first = downloader.downloadFile(
                url = "https://example.invalid/campplus.onnx",
                fileName = "campplus.onnx",
                directory = directory,
                expectedSha256 = hash(freshBytes),
                expectedBytes = freshBytes.size.toLong(),
            ).getOrThrow()
            assertArrayEquals(freshBytes, first.readBytes())
            assertEquals(1, calls)

            staleTarget.writeBytes(sameSizeCorruptBytes)
            val second = downloader.downloadFile(
                url = "https://example.invalid/campplus.onnx",
                fileName = "campplus.onnx",
                directory = directory,
                expectedSha256 = hash(freshBytes),
                expectedBytes = freshBytes.size.toLong(),
            ).getOrThrow()
            assertArrayEquals(freshBytes, second.readBytes())
            assertEquals(2, calls)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `ModelDownloader 惰性求值注入的 clientProvider 并在独立下载句柄间复用客户端`() = runTest {
        val directory = Files.createTempDirectory("downloader-client-provider-").toFile()
        val payload = "voice-asr-model-fixture".encodeToByteArray()
        val providerInvocations = AtomicInteger(0)
        val interceptedUrls = mutableListOf<String>()
        val customClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                synchronized(interceptedUrls) {
                    interceptedUrls += chain.request().url.toString()
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

        try {
            val downloader = ModelDownloader(
                modelsDir = directory,
                clientProvider = {
                    providerInvocations.incrementAndGet()
                    customClient
                },
            )
            assertThat(providerInvocations.get()).isEqualTo(0)

            val first = downloader.downloadFile(
                url = "https://models.voice.invalid/first.onnx",
                fileName = "first.onnx",
                directory = directory,
                expectedSha256 = hash(payload),
                expectedBytes = payload.size.toLong(),
            ).getOrThrow()
            val second = downloader.forIndependentDownload().downloadFile(
                url = "https://models.voice.invalid/second.onnx",
                fileName = "second.onnx",
                directory = directory,
                expectedSha256 = hash(payload),
                expectedBytes = payload.size.toLong(),
            ).getOrThrow()

            assertThat(providerInvocations.get()).isEqualTo(1)
            assertThat(first.readBytes()).isEqualTo(payload)
            assertThat(second.readBytes()).isEqualTo(payload)
            assertThat(interceptedUrls).containsExactly(
                "https://models.voice.invalid/first.onnx",
                "https://models.voice.invalid/second.onnx",
            ).inOrder()
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `可插拔默认客户端修饰钩子默认直连且注册后在默认客户端生效`() = runTest {
        val directory = Files.createTempDirectory("downloader-hook-").toFile()
        val payload = "hook-payload".encodeToByteArray()
        val hookApplied = AtomicInteger(0)
        try {
            val plainClient = ModelDownloader.createDefaultModelDownloadClient()
            assertThat(plainClient.interceptors).isEmpty()

            ModelDownloader.registerDefaultClientDecorator { builder ->
                hookApplied.incrementAndGet()
                builder.addInterceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payload.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
            }

            val downloader = ModelDownloader(directory)
            assertThat(hookApplied.get()).isEqualTo(0)
            val downloaded = downloader.downloadFile(
                url = "https://models.voice.invalid/hook.bin",
                fileName = "hook.bin",
                directory = directory,
                expectedSha256 = hash(payload),
                expectedBytes = payload.size.toLong(),
            ).getOrThrow()
            assertThat(hookApplied.get()).isEqualTo(1)
            assertThat(downloaded.readBytes()).isEqualTo(payload)

            ModelDownloader.resetDefaultClientDecorator()
            assertThat(ModelDownloader.createDefaultModelDownloadClient().interceptors).isEmpty()
        } finally {
            directory.deleteRecursively()
        }
    }
}
