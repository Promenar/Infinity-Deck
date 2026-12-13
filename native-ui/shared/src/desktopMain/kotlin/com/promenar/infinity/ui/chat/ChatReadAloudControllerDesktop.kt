package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.recording.DesktopAudioPlaybackPlayer
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 由桌面端 [DesktopChatRoute] 注入的朗读音频缓存根目录（来自 `graph.paths.cachesDir`），避免隔离/测试图写入全局缓存目录。 */
internal val LocalDesktopReadAloudCacheDir = staticCompositionLocalOf<File?> { null }

private const val MAX_AFCONVERT_OUTPUT_BYTES = 16 * 1024

/**
 * macOS / Desktop 朗读播放引擎：
 * - 复用真实 [DesktopAudioPlaybackPlayer] 播放标准 PCM WAV；
 * - 若云端 TTS 返回 MP3 / M4A / OGG / FLAC / AAC 等封装，先经 macOS 系统 `/usr/bin/afconvert` 转为 16-bit PCM WAV 缓存后再播放；
 * - 完整响应停止、打断、播放结束回调，并在释放时清理句柄与转码临时文件。
 */
private class DesktopReadAloudAudioEngine(
    private val cacheDir: File,
) : ReadAloudAudioEngine {
    private val player = DesktopAudioPlaybackPlayer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val generation = AtomicLong(0L)
    private var monitorJob: Job? = null

    override fun play(
        file: File,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val token = generation.incrementAndGet()
        monitorJob?.cancel()
        runCatching { player.stop() }
        monitorJob = scope.launch {
            try {
                val wavFile = ensurePlayableWav(file)
                if (!isActive || generation.get() != token) return@launch
                player.open(wavFile)
                player.play()
                withContext(Dispatchers.Main) {
                    if (generation.get() == token) onStarted()
                }
                // 轮询播放状态直到自然结束或被外部中断。
                delay(60L)
                while (isActive && generation.get() == token && player.isPlaying()) {
                    delay(80L)
                }
                if (isActive && generation.get() == token) {
                    withContext(Dispatchers.Main) {
                        if (generation.get() == token) onEnded()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val detail = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
                withContext(Dispatchers.Main) {
                    if (generation.get() == token) onError(detail)
                }
            }
        }
    }

    private fun ensurePlayableWav(source: File): File {
        if (source.extension.equals("wav", ignoreCase = true)) {
            return source
        }
        val convertedDir = File(cacheDir, "converted").apply { mkdirs() }
        val target = File(convertedDir, "${source.nameWithoutExtension}.wav")
        if (target.isFile && target.length() > 44L && target.lastModified() >= source.lastModified()) {
            return target
        }
        val temp = File(convertedDir, "${source.nameWithoutExtension}.${System.nanoTime()}.tmp.wav")
        try {
            val process = ProcessBuilder(
                "/usr/bin/afconvert",
                "-f", "WAVE",
                "-d", "LEI16@44100",
                source.absolutePath,
                temp.absolutePath,
            ).redirectErrorStream(true).start()
            // 先异步排空合并输出流并限制留存字节，避免子进程填满管道缓冲区导致 waitFor 死锁。
            val outputBuffer = ByteArrayOutputStream()
            val drainThread = Thread({
                runCatching {
                    process.inputStream.use { input ->
                        val chunk = ByteArray(4096)
                        var captured = 0
                        while (true) {
                            val read = input.read(chunk)
                            if (read < 0) break
                            val remaining = MAX_AFCONVERT_OUTPUT_BYTES - captured
                            if (remaining > 0) {
                                val toWrite = minOf(read, remaining)
                                outputBuffer.write(chunk, 0, toWrite)
                                captured += toWrite
                            }
                        }
                    }
                }
            }, "infinity-afconvert-drain").apply {
                isDaemon = true
                start()
            }
            val finished = process.waitFor(20, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                drainThread.join(500L)
                error("音频转码超时")
            }
            drainThread.join(1_000L)
            if (process.exitValue() != 0 || !temp.isFile || temp.length() <= 44L) {
                val out = runCatching { outputBuffer.toString(Charsets.UTF_8.name()).trim() }.getOrDefault("")
                error(out.ifBlank { "afconvert 转码失败（exit=${process.exitValue()}）" })
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            trimConvertedCache(convertedDir)
            return target
        } finally {
            if (temp.exists()) runCatching { temp.delete() }
        }
    }

    private fun trimConvertedCache(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && it.extension == "wav" }?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(12).forEach { runCatching { it.delete() } }
    }

    override fun stop() {
        generation.incrementAndGet()
        monitorJob?.cancel()
        monitorJob = null
        runCatching { player.stop() }
    }

    override fun release() {
        stop()
        runCatching { player.close() }
        scope.cancel()
    }
}

@Composable
internal actual fun rememberPlatformReadAloudHost(): PlatformReadAloudHost {
    val injectedCachesDir = LocalDesktopReadAloudCacheDir.current
        ?: LocalDesktopResourceExplorerGraph.current?.paths?.cachesDir
    val dir = remember(injectedCachesDir) {
        val base = injectedCachesDir ?: File(System.getProperty("java.io.tmpdir"), "infinity-deck-read-aloud")
        base.resolve("chat_read_aloud")
    }
    return remember(dir) {
        PlatformReadAloudHost(
            cacheDir = dir,
            engineFactory = { DesktopReadAloudAudioEngine(dir) },
        )
    }
}
