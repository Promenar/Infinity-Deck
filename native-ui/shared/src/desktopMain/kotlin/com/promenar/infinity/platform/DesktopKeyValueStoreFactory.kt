package com.promenar.infinity.platform

import com.promenar.infinity.utils.AtomicFileOps
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.json.*

/** 桌面偏好支持同步提交，以及立即更新内存的异步写入。 */
class DesktopKeyValueStoreFactory internal constructor(
    private val prefsDir: File,
    private val statRecheckIntervalNanos: Long,
    private val nanoTime: () -> Long,
    private val onFileStat: () -> Unit,
    private val writeTextAtomically: (File, String) -> Unit,
) : KeyValueStoreFactory {
    constructor(prefsDir: File) : this(
        prefsDir = prefsDir,
        statRecheckIntervalNanos = DEFAULT_STAT_RECHECK_INTERVAL_NANOS,
        nanoTime = System::nanoTime,
        onFileStat = {},
        writeTextAtomically = { file, text -> AtomicFileOps.writeTextAtomically(file, text) },
    )

    internal constructor(
        prefsDir: File,
        writeTextAtomically: (File, String) -> Unit,
    ) : this(
        prefsDir = prefsDir,
        statRecheckIntervalNanos = DEFAULT_STAT_RECHECK_INTERVAL_NANOS,
        nanoTime = System::nanoTime,
        onFileStat = {},
        writeTextAtomically = writeTextAtomically,
    )

    private val stores = ConcurrentHashMap<String, KeyValueStore>()
    override fun open(name: String): KeyValueStore {
        require(name.isNotBlank()) { "偏好名称不能为空" }
        return stores.computeIfAbsent(name) {
            DesktopKeyValueStore(
                name = name,
                file = prefsDir.resolve("${sanitizeName(name)}.json"),
                writeTextAtomically = writeTextAtomically,
                statRecheckIntervalNanos = statRecheckIntervalNanos,
                nanoTime = nanoTime,
                onFileStat = onFileStat,
            )
        }
    }

    /** 等待已提交的后台写入结束，包含其处理期间合并的版本。 */
    internal fun awaitPendingWrites(timeoutMillis: Long = 5_000L) {
        DesktopKeyValueStore.awaitPendingWrites(timeoutMillis)
    }

    /** 同步结清同一偏好目录中的待写快照，包含其它工厂提交的版本。 */
    internal fun flushPendingWrites() {
        DesktopKeyValueStore.flushPendingWrites(prefsDir.canonicalFile)
    }

    companion object {
        /** 磁盘元数据最小重检间隔：避免高频读取产生无意义密集 stat，同时保持外部变更低延迟可见。 */
        internal val DEFAULT_STAT_RECHECK_INTERVAL_NANOS: Long = TimeUnit.MILLISECONDS.toNanos(150L)

        // 编码每个 UTF-8 字节，既避免路径穿越，也避免不同名称清洗后发生碰撞。
        internal fun sanitizeName(name: String): String = name.toByteArray(Charsets.UTF_8).joinToString("") {
            val byte = it.toInt() and 0xff
            if (byte in 48..57 || byte in 65..90 || byte in 97..122 || byte == 45 || byte == 95)
                byte.toChar().toString() else "~%02x".format(byte)
        }.also { require(it.length <= 240) { "偏好名称过长" } }
    }
}

private data class DesktopPrefsFileStamp(
    val fileKey: Any?,
    val lastModifiedNanos: Long,
    val size: Long,
)

private data class DesktopPrefsCachedState(
    val stamp: DesktopPrefsFileStamp?,
    val values: Map<String, Any>,
    val generation: Long,
    val pendingStore: DesktopKeyValueStore? = null,
    val checkedAtNanos: Long = Long.MIN_VALUE,
    val needsDiskRevalidation: Boolean = false,
) {
    val dirty: Boolean get() = pendingStore != null
}

private class DesktopPrefsPathLock {
    val monitor = java.lang.Object()
    var generation = 0L
    var writeScheduled = false
    var writeInProgress = false
}

private class DesktopKeyValueStore(
    override val name: String,
    private val file: File,
    private val writeTextAtomically: (File, String) -> Unit,
    private val statRecheckIntervalNanos: Long,
    private val nanoTime: () -> Long,
    private val onFileStat: () -> Unit,
) : KeyValueStore {
    private val canonicalPath = file.canonicalPath
    private val pathLock = locks.computeIfAbsent(canonicalPath) { DesktopPrefsPathLock() }
    private val lock = pathLock.monitor
    private val changes = notifications.computeIfAbsent(canonicalPath) {
        MutableSharedFlow<String?>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    override fun observeKeys(): Flow<String?> = changes
    override fun contains(key: String) = synchronized(lock) { readState().containsKey(key) }
    override fun all(): Map<String, Any?> = synchronized(lock) { readState().mapValues { copyValue(it.value) } }
    private inline fun <reified T> get(key: String, default: T): T = synchronized(lock) {
        val value = readState()[key] ?: return@synchronized default
        if (value is T) value else throw ClassCastException("偏好类型不匹配：$key")
    }
    override fun getString(key: String, defaultValue: String?) = get(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int) = get(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long) = get(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float) = get(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean) = get(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? = synchronized(lock) {
        val value = readState()[key] ?: return@synchronized defaultValue?.toSet()
        @Suppress("UNCHECKED_CAST")
        (value as Set<String>).toSet()
    }
    override fun edit(): KeyValueEditor = Editor()

    private fun readFileStamp(): DesktopPrefsFileStamp? {
        onFileStat()
        val attrs = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
        } catch (_: NoSuchFileException) {
            return null
        }
        if (!attrs.isRegularFile) {
            throw IOException("偏好文件不是常规文件：${file.name}")
        }
        return DesktopPrefsFileStamp(
            fileKey = attrs.fileKey(),
            lastModifiedNanos = attrs.lastModifiedTime().to(TimeUnit.NANOSECONDS),
            size = attrs.size(),
        )
    }

    /**
     * 基于文件元数据（inode/fileKey + 修改纳秒 + 字节数）校验的内存缓存：
     * - 消除大型偏好文件（如数 MB 的模型元数据）逐键重复读盘与反序列化；
     * - 通过极克制的最小重检间隔节流热路径重复 stat，同进程写入自刷新零延迟可见，外部原子替换在重检窗口后即刻失效。
     */
    private fun readState(forceStat: Boolean = false): Map<String, Any> {
        val cached = states[canonicalPath]
        if (cached?.dirty == true) return cached.values
        val nowNanos = nanoTime()
        if (!forceStat &&
            cached != null &&
            !cached.needsDiskRevalidation &&
            statRecheckIntervalNanos > 0L &&
            (nowNanos - cached.checkedAtNanos) in 0L until statRecheckIntervalNanos
        ) {
            return cached.values
        }
        val stamp = readFileStamp()
        if (stamp == null) {
            val empty = emptyMap<String, Any>()
            states[canonicalPath] = DesktopPrefsCachedState(
                stamp = null,
                values = empty,
                generation = pathLock.generation,
                checkedAtNanos = nowNanos,
            )
            return empty
        }
        if (cached != null && cached.stamp == stamp) {
            states[canonicalPath] = cached.copy(
                checkedAtNanos = nowNanos,
                needsDiskRevalidation = false,
            )
            return cached.values
        }
        val text = file.readText()
        val parsed = try {
            Json.parseToJsonElement(text).jsonObject.mapValuesTo(linkedMapOf()) { (_, node) ->
                val entry = node.jsonObject
                val value = entry.getValue("value")
                when (entry.getValue("type").jsonPrimitive.content) {
                    "string" -> value.jsonPrimitive.also { require(it.isString) }.content
                    "int" -> value.jsonPrimitive.int
                    "long" -> value.jsonPrimitive.long
                    "float" -> Float.fromBits(value.jsonPrimitive.int)
                    "boolean" -> value.jsonPrimitive.boolean
                    "stringSet" -> value.jsonArray.map { it.jsonPrimitive.also { p -> require(p.isString) }.content }.toSet()
                    else -> error("未知偏好类型")
                }
            }
        } catch (_: IllegalArgumentException) {
            return quarantine()
        } catch (_: IllegalStateException) {
            return quarantine()
        } catch (_: NoSuchElementException) {
            return quarantine()
        }
        states[canonicalPath] = DesktopPrefsCachedState(
            stamp = stamp,
            values = parsed,
            generation = pathLock.generation,
            checkedAtNanos = nowNanos,
        )
        return parsed
    }

    private fun quarantine(): Map<String, Any> {
        // 保留损坏原件以供人工恢复，不把原始内容写进日志。
        Files.move(file.toPath(), file.resolveSibling("${file.name}.${UUID.randomUUID()}.corrupt").toPath())
        val empty = emptyMap<String, Any>()
        states[canonicalPath] = DesktopPrefsCachedState(
            stamp = null,
            values = empty,
            generation = pathLock.generation,
            checkedAtNanos = nanoTime(),
        )
        return empty
    }
    private fun encode(values: Map<String, Any>): String = buildJsonObject {
        values.toSortedMap().forEach { (key, value) ->
            put(key, buildJsonObject {
                val type: String
                val encoded: JsonElement
                when (value) {
                    is String -> { type = "string"; encoded = JsonPrimitive(value) }
                    is Int -> { type = "int"; encoded = JsonPrimitive(value) }
                    is Long -> { type = "long"; encoded = JsonPrimitive(value) }
                    is Float -> { type = "float"; encoded = JsonPrimitive(value.toRawBits()) }
                    is Boolean -> { type = "boolean"; encoded = JsonPrimitive(value) }
                    is Set<*> -> { type = "stringSet"; encoded = JsonArray(value.map { JsonPrimitive(it as String) }.sortedBy { it.content }) }
                    else -> error("不支持的偏好类型")
                }
                put("type", type)
                put("value", encoded)
            })
        }
    }.toString()

    private fun persist(values: Map<String, Any>): DesktopPrefsFileStamp? {
        writeTextAtomically(file, encode(values))
        return try {
            readFileStamp()
        } catch (_: IOException) {
            // 原子替换已经成功。下次读取重新校验磁盘状态。
            null
        }
    }

    private fun scheduleWrite() {
        if (pathLock.writeScheduled) return
        pathLock.writeScheduled = true
        writer.execute {
            while (writePendingSnapshot()) {
                // 在途写入期间出现新版本时，下一轮只取最新快照。
            }
        }
    }

    private fun writePendingSnapshot(): Boolean {
        val snapshot = synchronized(lock) {
            val state = states[canonicalPath]
            if (state?.dirty != true) {
                pathLock.writeScheduled = false
                return false
            }
            pathLock.writeInProgress = true
            state
        }

        var persisted: DesktopPrefsCachedState? = null
        var finished = false
        val writeAgain: Boolean
        try {
            persisted = persistPending(snapshot)
            finished = true
        } finally {
            writeAgain = synchronized(lock) {
                val current = states[canonicalPath]
                val saved = persisted
                if (current?.generation == snapshot.generation && saved != null) {
                    states[canonicalPath] = saved
                }
                val newer = finished && current?.dirty == true && current.generation != snapshot.generation
                pathLock.writeScheduled = newer
                pathLock.writeInProgress = false
                lock.notifyAll()
                newer
            }
        }
        return writeAgain
    }

    private fun persistPending(snapshot: DesktopPrefsCachedState): DesktopPrefsCachedState? = try {
        val store = checkNotNull(snapshot.pendingStore)
        val stamp = store.persist(snapshot.values)
        snapshot.copy(
            stamp = stamp,
            pendingStore = null,
            checkedAtNanos = store.nanoTime(),
            needsDiskRevalidation = stamp == null,
        )
    } catch (e: IOException) {
        InfinityLogger.logError("桌面偏好异步落盘失败", e)
        null
    }

    private fun waitForActiveWrite() {
        // 等待时释放状态锁，让后台写入可以发布结果，也让读取和 apply 继续执行。
        while (pathLock.writeInProgress) lock.wait()
    }

    private fun flushPending(): Boolean = synchronized(lock) {
        waitForActiveWrite()
        val snapshot = states[canonicalPath] ?: return@synchronized true
        if (!snapshot.dirty) return@synchronized true
        val saved = persistPending(snapshot) ?: persistPending(snapshot) ?: return@synchronized false
        states[canonicalPath] = saved
        true
    }

    private inner class Editor : KeyValueEditor {
        private val updates = linkedMapOf<String, Any?>()
        private var clearFirst = false
        override fun putString(key: String, value: String?) = apply { updates[key] = value }
        override fun putInt(key: String, value: Int) = apply { updates[key] = value }
        override fun putLong(key: String, value: Long) = apply { updates[key] = value }
        override fun putFloat(key: String, value: Float) = apply { updates[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { updates[key] = value }
        override fun putStringSet(key: String, value: Set<String>?) = apply { updates[key] = value?.toSet() }
        override fun remove(key: String) = apply { updates[key] = null }
        override fun clear() = apply { clearFirst = true }
        override fun apply() {
            synchronized(lock) {
                val before = try {
                    readState(forceStat = true)
                } catch (e: IOException) {
                    InfinityLogger.logError("桌面偏好读取失败，本次编辑未应用", e)
                    return
                }
                val after = merge(before)
                states[canonicalPath] = DesktopPrefsCachedState(
                    stamp = states[canonicalPath]?.stamp,
                    values = after,
                    generation = ++pathLock.generation,
                    pendingStore = this@DesktopKeyValueStore,
                    checkedAtNanos = nanoTime(),
                )
                finishEdit(before, after)
                scheduleWrite()
            }
        }

        override fun commit(): Boolean = synchronized(lock) {
            try {
                waitForActiveWrite()
                val before = readState(forceStat = true)
                val after = merge(before)
                val stamp = persist(after)
                states[canonicalPath] = DesktopPrefsCachedState(
                    stamp = stamp,
                    values = after,
                    generation = ++pathLock.generation,
                    checkedAtNanos = nanoTime(),
                    needsDiskRevalidation = stamp == null,
                )
                finishEdit(before, after)
                true
            } catch (_: IOException) {
                false
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                false
            }
        }

        private fun merge(before: Map<String, Any>): Map<String, Any> {
            val after = if (clearFirst) linkedMapOf() else LinkedHashMap(before)
            updates.forEach { (key, value) -> if (value == null) after.remove(key) else after[key] = value }
            return after
        }

        private fun finishEdit(before: Map<String, Any>, after: Map<String, Any>) {
            val cleared = clearFirst
            val changedKeys = updates.keys.filter { before[it] != after[it] }
            updates.clear()
            clearFirst = false
            if (cleared) changes.tryEmit(null)
            changedKeys.forEach { changes.tryEmit(it) }
        }
    }
    private fun copyValue(value: Any): Any = if (value is Set<*>) value.toSet() else value
    companion object {
        private val locks = ConcurrentHashMap<String, DesktopPrefsPathLock>()
        private val notifications = ConcurrentHashMap<String, MutableSharedFlow<String?>>()
        private val states = ConcurrentHashMap<String, DesktopPrefsCachedState>()
        private val writer = Executors.newSingleThreadExecutor { task ->
            Thread(task, "infinity-desktop-prefs-writer").apply { isDaemon = true }
        }

        init {
            try {
                Runtime.getRuntime().addShutdownHook(Thread({
                    states.values.mapNotNull { it.pendingStore }.forEach { it.flushPending() }
                }, "infinity-desktop-prefs-shutdown"))
            } catch (_: IllegalStateException) {
                // JVM 已经开始退出。
            }
        }

        fun awaitPendingWrites(timeoutMillis: Long) {
            writer.submit {}.get(timeoutMillis, TimeUnit.MILLISECONDS)
        }

        fun flushPendingWrites(directory: File) {
            var failed = false
            states.values.mapNotNull { it.pendingStore }.forEach { store ->
                if (store.file.parentFile.canonicalFile == directory && !store.flushPending()) failed = true
            }
            if (failed) throw IOException("关闭时仍有桌面偏好未能落盘")
        }
    }
}
