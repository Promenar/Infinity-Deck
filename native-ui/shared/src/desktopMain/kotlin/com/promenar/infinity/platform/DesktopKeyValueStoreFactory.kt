package com.promenar.infinity.platform

import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.json.*

/** 同步磁盘契约：调用方在 IO 调度器中执行偏好读写。 */
class DesktopKeyValueStoreFactory(private val prefsDir: File) : KeyValueStoreFactory {
    private val stores = ConcurrentHashMap<String, KeyValueStore>()
    override fun open(name: String): KeyValueStore {
        require(name.isNotBlank()) { "偏好名称不能为空" }
        return stores.computeIfAbsent(name) {
            DesktopKeyValueStore(name, prefsDir.resolve("${sanitizeName(name)}.json"))
        }
    }
    companion object {
        // 编码每个 UTF-8 字节，既避免路径穿越，也避免不同名称清洗后发生碰撞。
        internal fun sanitizeName(name: String): String = name.toByteArray(Charsets.UTF_8).joinToString("") {
            val byte = it.toInt() and 0xff
            if (byte in 48..57 || byte in 65..90 || byte in 97..122 || byte == 45 || byte == 95)
                byte.toChar().toString() else "~%02x".format(byte)
        }.also { require(it.length <= 240) { "偏好名称过长" } }
    }
}

private class DesktopKeyValueStore(override val name: String, private val file: File) : KeyValueStore {
    private val lock = locks.computeIfAbsent(file.canonicalPath) { Any() }
    private val changes = notifications.computeIfAbsent(file.canonicalPath) {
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

    private fun readState(): MutableMap<String, Any> {
        if (!file.exists()) return linkedMapOf()
        val text = file.readText()
        return try {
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
            quarantine()
        } catch (_: IllegalStateException) {
            quarantine()
        } catch (_: NoSuchElementException) {
            quarantine()
        }
    }
    private fun quarantine(): MutableMap<String, Any> {
        // 保留损坏原件以供人工恢复，不把原始内容写进日志。
        Files.move(file.toPath(), file.resolveSibling("${file.name}.${UUID.randomUUID()}.corrupt").toPath())
        return linkedMapOf()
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
        override fun apply() { check(commit()) { "偏好写入失败" } }
        override fun commit(): Boolean = synchronized(lock) {
            try {
                val before = readState()
                val after = if (clearFirst) linkedMapOf() else before.toMutableMap()
                updates.forEach { (key, value) -> if (value == null) after.remove(key) else after[key] = value }
                AtomicFileOps.writeTextAtomically(file, encode(after))
                if (clearFirst) changes.tryEmit(null)
                updates.keys.filter { before[it] != after[it] }.forEach { changes.tryEmit(it) }
                updates.clear()
                clearFirst = false
                true
            } catch (_: java.io.IOException) { false }
        }
    }
    private fun copyValue(value: Any): Any = if (value is Set<*>) value.toSet() else value
    companion object {
        private val locks = ConcurrentHashMap<String, Any>()
        private val notifications = ConcurrentHashMap<String, MutableSharedFlow<String?>>()
    }
}
