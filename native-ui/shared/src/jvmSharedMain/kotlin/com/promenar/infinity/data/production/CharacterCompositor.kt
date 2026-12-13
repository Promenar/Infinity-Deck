package com.promenar.infinity.data.production

import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface HorizontalImageCodec { fun compose(parts: List<ByteArray>): ByteArray }

/** 缓存键包含算法版本、有序路径和素材内容；原图被覆盖也会产生新派生文件。 */
class CachedCharacterCompositor(private val files: ProductionWorkspaceFiles, private val codec: HorizontalImageCodec = defaultHorizontalImageCodec(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) {
    private val mutex = Mutex()
    private val verified = mutableMapOf<Pair<String, String>, String>()
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    suspend fun materialize(sessionId: String, rootPath: String, paths: List<String>): String = withContext(ioDispatcher) {
        mutex.withLock {
            require(paths.isNotEmpty())
            ProductionManifestCodec.validatePath(rootPath)
            val parts = paths.map { path -> ProductionManifestCodec.validatePath(path); requireNotNull(files.read(sessionId, path)) { "MISSING_REFERENCE_IMAGE" } }
            require(parts.sumOf { it.size.toLong() } <= 64L * 1024 * 1024)
            val hash = MessageDigest.getInstance("SHA-256")
            hash.update("horizontal-original-pixels-v1".toByteArray())
            paths.zip(parts).forEach { (path, bytes) ->
                hash.update(path.toByteArray()); hash.update(0.toByte()); hash.update(bytes.size.toString().toByteArray()); hash.update(0.toByte()); hash.update(bytes)
            }
            val key = hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            val target = "$rootPath/derived/character-sheets/$key.png"
            val cached = files.read(sessionId, target)
            if (cached == null) {
                val bytes = codec.compose(parts)
                try { files.write(sessionId, target, bytes, null) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { if (files.read(sessionId, target)?.contentEquals(bytes) != true) throw failure }
                verified[sessionId to target] = digest(bytes)
            } else {
                val currentDigest = digest(cached)
                if (verified[sessionId to target] != currentDigest) {
                    require(cached.contentEquals(codec.compose(parts))) { "INVALID_REFERENCE_SHEET" }
                    verified[sessionId to target] = currentDigest
                }
            }
            target
        }
    }
}

internal expect fun defaultHorizontalImageCodec(): HorizontalImageCodec
