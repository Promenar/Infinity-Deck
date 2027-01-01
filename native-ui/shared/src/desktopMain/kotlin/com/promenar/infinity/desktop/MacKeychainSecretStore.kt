package com.promenar.infinity.desktop

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretMutationRevision
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal interface SecurityCliRunner {
    fun run(args: List<String>, stdin: ByteArray? = null): SecurityCliResult
}

internal data class SecurityCliResult(val exitCode: Int, val stdout: ByteArray = ByteArray(0))

internal object ProcessSecurityCliRunner : SecurityCliRunner {
    override fun run(args: List<String>, stdin: ByteArray?): SecurityCliResult {
        val process = ProcessBuilder(listOf("/usr/bin/security") + args)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        try {
            process.outputStream.use { stream -> if (stdin != null) stream.write(stdin) }
            val stdout = process.inputStream.use(::readSecurityOutput)
            try {
                return SecurityCliResult(process.waitFor(), stdout)
            } catch (failure: Throwable) {
                stdout.fill(0)
                throw failure
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    private fun readSecurityOutput(input: InputStream): ByteArray {
        var bytes = ByteArray(512)
        val chunk = ByteArray(4_096)
        var size = 0
        try {
            while (true) {
                val count = input.read(chunk)
                if (count < 0) return bytes.copyOf(size)
                if (size + count > 4 * 1024 * 1024) throw IOException("钥匙串响应超过大小上限")
                if (size + count > bytes.size) {
                    val larger = bytes.copyOf(maxOf(bytes.size * 2, size + count))
                    bytes.fill(0)
                    bytes = larger
                }
                chunk.copyInto(bytes, size, 0, count)
                size += count
            }
        } finally {
            chunk.fill(0)
            bytes.fill(0)
        }
    }
}

class MacKeychainSecretStore internal constructor(
    private val indexFile: File,
    private val keychainFile: File?,
    private val runner: SecurityCliRunner,
    private val service: String = DEFAULT_SERVICE,
) : SecretStore {
    constructor(indexFile: File, keychainFile: File? = null) :
        this(indexFile, keychainFile, ProcessSecurityCliRunner)

    private val revision = MutableStateFlow(0L)
    private val listeners = CopyOnWriteArrayList<(SecretId) -> Unit>()
    private val cacheScope = CacheScope(service, keychainFile?.absoluteFile?.normalize(), runner)
    override val changes = revision.asStateFlow()

    override fun put(id: SecretId, value: ByteArray) = SecretMutationRevision.blocking {
        val stdin = addCommand(id, value)
        try {
            synchronized(mutationLock) {
                val ids = readIndex()
                // 先登记标识，确保写入进程意外退出后仍可定位对应钥匙串项。
                if (id !in ids) writeIndex(ids + id)
                invalidate(id)
                try {
                    val result = runner.run(listOf("-i"), stdin)
                    result.stdout.fill(0)
                    check(result.exitCode == 0) { "写入 macOS 钥匙串失败" }
                    // 交互模式的退出码可能只代表会话结束，借读取回执确认实际写入。
                    val written = readKeychain(id, cacheMissing = false)
                    try {
                        check(written != null && written.contentEquals(value)) { "无法确认 macOS 钥匙串写入" }
                        cache(id, written)
                    } finally {
                        written?.fill(0)
                    }
                } catch (failure: Throwable) {
                    if (id !in ids) {
                        runCatching { if (findStatus(id) == ITEM_NOT_FOUND) writeIndex(ids) }
                            .onFailure(failure::addSuppressed)
                    }
                    throw failure
                }
                notifyChanged(id)
            }
        } finally {
            stdin.fill(0)
        }
    }

    override fun get(id: SecretId): ByteArray? = synchronized(mutationLock) {
        cached(id)?.let { return@synchronized it.value?.copyOf() }
        val value = readKeychain(id, cacheMissing = true)
        if (value != null) cache(id, value)
        value
    }

    private fun readKeychain(id: SecretId, cacheMissing: Boolean): ByteArray? {
        val result = try {
            runner.run(itemArgs("find-generic-password", id, passwordOnly = true))
        } catch (_: IOException) {
            return null
        } catch (_: SecurityException) {
            return null
        }
        return try {
            when (result.exitCode) {
                0 -> decodePassword(result.stdout)
                ITEM_NOT_FOUND -> {
                    if (cacheMissing) cache(id, null)
                    null
                }
                else -> null
            }
        } finally {
            result.stdout.fill(0)
        }
    }

    override fun contains(id: SecretId): Boolean = synchronized(mutationLock) {
        cached(id)?.let { return@synchronized it.value != null }
        val key = cacheScope to id
        val known = presenceCache[key]
        if (known != null && System.nanoTime() - known < PRESENCE_CACHE_TTL_NANOS) return@synchronized true
        presenceCache.remove(key)
        val status = findStatus(id)
        if (status == 0) presenceCache[key] = System.nanoTime()
        if (status == ITEM_NOT_FOUND) cache(id, null)
        status == 0
    }

    override fun ids(): Set<SecretId> = synchronized(mutationLock) { readIndex() }

    override fun remove(id: SecretId) = SecretMutationRevision.blocking {
        synchronized(mutationLock) {
            val ids = readIndex()
            invalidate(id)
            val result = runner.run(itemArgs("delete-generic-password", id))
            result.stdout.fill(0)
            check(result.exitCode == 0 || result.exitCode == ITEM_NOT_FOUND) { "删除 macOS 钥匙串项失败" }
            cache(id, null)
            if (id in ids) writeIndex(ids - id)
            notifyChanged(id)
        }
    }

    override fun observeChanges(listener: (SecretId) -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    private fun notifyChanged(id: SecretId) {
        revision.value += 1
        listeners.forEach { listener -> runCatching { listener(id) } }
    }

    private fun cached(id: SecretId): CachedSecret? {
        val key = cacheScope to id
        val entry = readCache[key] ?: return null
        if (System.nanoTime() - entry.readAt < CACHE_TTL_NANOS) return entry
        // 严格遵守 30s 明文清零 TTL；仅淘汰明文缓存，不误清不含明文的存在性正缓存。
        readCache.remove(key)?.value?.fill(0)
        return null
    }

    private fun cache(id: SecretId, value: ByteArray?) {
        val now = System.nanoTime()
        val key = cacheScope to id
        if (value != null) {
            presenceCache[key] = now
        } else {
            presenceCache.remove(key)
        }
        readCache.put(key, CachedSecret(value?.copyOf(), now))?.value?.fill(0)
    }

    private fun invalidate(id: SecretId) {
        presenceCache.remove(cacheScope to id)
        readCache.remove(cacheScope to id)?.value?.fill(0)
    }

    private fun readIndex(): Set<SecretId> {
        if (!indexFile.exists()) return emptySet()
        return Json.decodeFromString<List<String>>(indexFile.readText()).mapTo(linkedSetOf(), ::SecretId)
    }

    private fun writeIndex(ids: Set<SecretId>) =
        AtomicFileOps.writeTextAtomically(indexFile, Json.encodeToString(ids.map(SecretId::value).sorted()))

    private fun findStatus(id: SecretId): Int {
        val result = runner.run(itemArgs("find-generic-password", id))
        result.stdout.fill(0)
        return result.exitCode
    }

    private fun itemArgs(action: String, id: SecretId, passwordOnly: Boolean = false) = buildList {
        require(id.value.isNotEmpty()) { "钥匙串标识不能为空" }
        addAll(listOf(action, "-s", service, "-a", id.value))
        if (passwordOnly) add("-w")
        keychainFile?.let { add(it.absolutePath) }
    }

    private fun addCommand(id: SecretId, value: ByteArray): ByteArray {
        require(id.value.isNotEmpty()) { "钥匙串标识不能为空" }
        val prefix = "add-generic-password -U -s ${securityCliQuote(service)} -a ${securityCliQuote(id.value)} -X \""
            .encodeToByteArray()
        val suffix = ("\"" + keychainFile?.let { " ${securityCliQuote(it.absolutePath)}" }.orEmpty() + "\n").encodeToByteArray()
        // 以可打印信封保存任意二进制数据，避免 -w 对内嵌 NUL 与换行的文本输出产生歧义。
        val base64 = Base64.getEncoder().encode(value)
        try {
            val command = ByteArray(prefix.size + (FORMAT.size + base64.size) * 2 + suffix.size)
            prefix.copyInto(command)
            encodeHex(FORMAT, command, prefix.size)
            encodeHex(base64, command, prefix.size + FORMAT.size * 2)
            suffix.copyInto(command, command.size - suffix.size)
            return command
        } finally {
            base64.fill(0)
        }
    }

    private fun encodeHex(bytes: ByteArray, output: ByteArray, start: Int) {
        bytes.forEachIndexed { index, byte ->
            val unsigned = byte.toInt() and 0xff
            output[start + index * 2] = HEX[unsigned ushr 4].code.toByte()
            output[start + index * 2 + 1] = HEX[unsigned and 0x0f].code.toByte()
        }
    }

    private fun decodePassword(stdout: ByteArray): ByteArray? {
        var end = stdout.size
        if (end > 0 && stdout[end - 1] == '\n'.code.toByte()) end--
        if (end > 0 && stdout[end - 1] == '\r'.code.toByte()) end--
        if (end < FORMAT.size || FORMAT.indices.any { stdout[it] != FORMAT[it] }) return null
        val body = stdout.copyOfRange(FORMAT.size, end)
        val decoded = ByteArray(body.size)
        return try {
            val size = Base64.getDecoder().decode(body, decoded)
            decoded.copyOf(size)
        } catch (_: IllegalArgumentException) {
            null
        } finally {
            decoded.fill(0)
            body.fill(0)
        }
    }

    private data class CacheScope(val service: String, val keychain: File?, val runner: SecurityCliRunner)
    private data class CachedSecret(val value: ByteArray?, val readAt: Long)

    companion object {
        private const val DEFAULT_SERVICE = "work.infinityware.infinity-deck.secrets"
        private const val ITEM_NOT_FOUND = 44
        private const val HEX = "0123456789abcdef"
        private val FORMAT = "InfinityDeck:1:".encodeToByteArray()
        private val mutationLock = Any()
        // 限制进程内副本数量，明文缓存 30s 过期清零；无明文的存在性缓存延长至 5 分钟以减少重复 security fork。
        private const val CACHE_TTL_NANOS = 30_000_000_000L
        private const val PRESENCE_CACHE_TTL_NANOS = 300_000_000_000L
        // 仅缓存存在性，不读取或保存密钥内容。
        private val presenceCache = object : LinkedHashMap<Pair<CacheScope, SecretId>, Long>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<CacheScope, SecretId>, Long>?): Boolean =
                size > 256
        }
        private val readCache = object : LinkedHashMap<Pair<CacheScope, SecretId>, CachedSecret>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<CacheScope, SecretId>, CachedSecret>): Boolean {
                if (size <= 256) return false
                eldest.value.value?.fill(0)
                return true
            }
        }
    }
}

internal fun securityCliQuote(value: String): String {
    require(value.none(Char::isISOControl)) { "钥匙串命令参数包含控制字符" }
    return "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
}
