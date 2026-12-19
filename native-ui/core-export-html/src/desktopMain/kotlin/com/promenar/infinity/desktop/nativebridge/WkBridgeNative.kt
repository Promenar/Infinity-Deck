package com.promenar.infinity.desktop.nativebridge

import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

object WkBridgeNative {
    /** 加载 libwkbridge.dylib；查找顺序见 [WkBridgeDylibLoader]。 */
    fun load() = WkBridgeDylibLoader.load()

    @JvmStatic external fun create(windowTitle: String, listener: WkBridgeListener, above: Boolean): Long
    @JvmStatic external fun createOffscreen(width: Int, height: Int, listener: WkBridgeListener): Long
    @JvmStatic external fun destroy(handle: Long)
    @JvmStatic external fun setBounds(handle: Long, x: Double, y: Double, w: Double, height: Double)
    @JvmStatic external fun loadHtml(handle: Long, html: String)
    @JvmStatic external fun loadWebUrl(handle: Long, url: String)
    @JvmStatic external fun loadExportHtml(handle: Long, html: String)
    @JvmStatic external fun pdf(handle: Long, reqId: Int, x: Double, y: Double, w: Double, h: Double)
    @JvmStatic external fun extractPdfText(path: String, maxChars: Int): String?
    @JvmStatic external fun joinPdfPages(paths: Array<String>, output: String): Boolean
    @JvmStatic external fun loadFile(handle: Long, path: String, readDir: String)
    @JvmStatic external fun eval(handle: Long, reqId: Int, js: String)
    @JvmStatic external fun snapshot(handle: Long, reqId: Int, x: Double, y: Double, w: Double, h: Double)
    @JvmStatic external fun setOverlayActive(active: Boolean)
}

/** 原生回调发生在 AppKit 主线程，订阅者应尽快返回。 */
interface WkBridgeListener {
    fun onEvent(handle: Long, kind: String, payload: String)
    fun onSnapshot(handle: Long, reqId: Int, png: ByteArray, width: Int, height: Int, elapsedMs: Double)
}

class WkOffscreenClient private constructor(width: Int, height: Int) : AutoCloseable {
    data class Snapshot(val png: ByteArray, val width: Int, val height: Int, val elapsedMs: Double)

    private val lifecycle = Any()
    private val ready = CompletableDeferred<Unit>()
    private val events = Channel<Pair<String, String>>(64)
    private val eventReader = Mutex()
    private val evals = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val pdfs = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val shots = ConcurrentHashMap<Int, CompletableDeferred<Snapshot>>()
    private val ids = AtomicInteger()
    private var closed = false
    private var terminalError: IOException? = null

    private val listener = object : WkBridgeListener {
        override fun onEvent(handle: Long, kind: String, payload: String) {
            when (kind.substringBefore(':')) {
                "created" -> ready.complete(Unit)
                "eval" -> evals.remove(kind.requestId())?.complete(payload)
                "evalError" -> evals.remove(kind.requestId())?.completeExceptionally(IOException(payload))
                "pdf" -> pdfs.remove(kind.requestId())?.complete(payload)
                "pdfError" -> pdfs.remove(kind.requestId())?.completeExceptionally(IOException(payload))
                "snapshotError" -> shots.remove(kind.requestId())?.completeExceptionally(IOException(payload))
                "terminated" -> failPending(IOException("WebKit 内容进程已终止"))
                else -> events.trySend(kind to payload)
            }
        }

        override fun onSnapshot(handle: Long, reqId: Int, png: ByteArray, width: Int, height: Int, elapsedMs: Double) {
            shots.remove(reqId)?.complete(Snapshot(png, width, height, elapsedMs))
        }
    }

    private val handle = WkBridgeNative.createOffscreen(width, height, listener).also {
        check(it != 0L) { "无法创建离屏 WebKit 视图" }
    }

    fun loadHtml(html: String) = useHandle { WkBridgeNative.loadHtml(it, html) }

    fun loadWebUrl(url: String) = useHandle { WkBridgeNative.loadWebUrl(it, url) }

    fun loadExportHtml(html: String) = useHandle { WkBridgeNative.loadExportHtml(it, html) }

    suspend fun pdf(x: Double, y: Double, width: Double, height: Double): ByteArray {
        val encoded = request(pdfs) { id -> WkBridgeNative.pdf(handle, id, x, y, width, height) }
        return java.util.Base64.getDecoder().decode(encoded)
    }

    fun loadFile(file: File, readDir: File = file.absoluteFile.parentFile) {
        val root = readDir.toPath().toRealPath()
        val path = file.toPath().toRealPath()
        require(path.startsWith(root)) { "WebKit 文件必须位于允许的读取目录内" }
        useHandle { WkBridgeNative.loadFile(it, path.toString(), root.toString()) }
    }

    suspend fun awaitEvent(kind: String): String = withTimeout(REQUEST_TIMEOUT) {
        eventReader.withLock {
            var event = events.receive()
            while (event.first != kind) {
                if (event.first == "error") throw IOException(event.second)
                event = events.receive()
            }
            event.second
        }
    }

    suspend fun eval(js: String): String = request(evals) { id ->
        WkBridgeNative.eval(handle, id, js)
    }

    suspend fun snapshot(x: Double, y: Double, w: Double, h: Double): Snapshot = request(shots) { id ->
        WkBridgeNative.snapshot(handle, id, x, y, w, h)
    }

    private fun <T> useHandle(action: (Long) -> T): T = synchronized(lifecycle) {
        check(!closed) { "WebKit 视图已关闭" }
        terminalError?.let { throw it }
        action(handle)
    }

    private suspend fun <T> request(
        pending: ConcurrentHashMap<Int, CompletableDeferred<T>>,
        call: (Int) -> Unit,
    ): T {
        val id = ids.incrementAndGet()
        val result = CompletableDeferred<T>()
        try {
            useHandle {
                pending[id] = result
                call(id)
            }
            return withTimeout(REQUEST_TIMEOUT) { result.await() }
        } finally {
            pending.remove(id, result)
        }
    }

    private fun failPending(error: IOException) {
        synchronized(lifecycle) {
            terminalError = error
            ready.completeExceptionally(error)
            events.close(error)
            evals.values.forEach { it.completeExceptionally(error) }
            shots.values.forEach { it.completeExceptionally(error) }
            evals.clear()
            shots.clear()
            pdfs.values.forEach { it.completeExceptionally(error) }
            pdfs.clear()
        }
    }

    override fun close() {
        synchronized(lifecycle) {
            if (closed) return
            closed = true
            failPending(IOException("WebKit 视图已关闭"))
            WkBridgeNative.destroy(handle)
        }
    }

    companion object {
        private const val REQUEST_TIMEOUT = 12_000L

        suspend fun create(width: Int, height: Int): WkOffscreenClient {
            require(width in 1..4096 && height in 1..4096)
            WkBridgeNative.load()
            val client = WkOffscreenClient(width, height)
            try {
                withTimeout(REQUEST_TIMEOUT) { client.ready.await() }
                return client
            } catch (failure: Throwable) {
                client.close()
                throw failure
            }
        }

        private fun String.requestId(): Int = substringAfter(':').toInt()
    }
}
