package com.promenar.infinity.data.mediagen.registry

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.promenar.infinity.domain.mediagen.MediaChannel
import com.promenar.infinity.domain.mediagen.MediaGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** 三组顺序写入现有 settings 偏好，配置备份不包含凭证。 */
class MediaChannelOrderStore(
    private val prefs: KeyValueStore,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
) : AutoCloseable {
    constructor(prefs: LegacyPreferences) : this(
        prefs.asKeyValueStore("infinity_settings"), CoroutineScope(Dispatchers.Unconfined),
    )

    private val lock = Any()
    private fun key(group: MediaGroup) = "media_channel_order_${group.name.lowercase()}"
    private fun read(group: MediaGroup): List<String> = runCatching {
        val raw = prefs.getString(key(group), null)
            ?: if (group == MediaGroup.SPEECH || group == MediaGroup.MUSIC) prefs.getString("media_channel_order_audio", "[]") else "[]"
        Json.parseToJsonElement(raw ?: "[]").jsonArray
            .map { it.jsonPrimitive.content }.filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())
    private val _orders = MutableStateFlow(MediaGroup.entries.associateWith(::read))
    val orders: StateFlow<Map<MediaGroup, List<String>>> = _orders.asStateFlow()

    private val observation = scope.launch(start = CoroutineStart.UNDISPATCHED) {
        prefs.observeKeys().collect { changed ->
            if (changed == null || changed == "media_channel_order_audio" ||
                MediaGroup.entries.any { key(it) == changed }
            ) reload()
        }
    }

    internal fun project(write: () -> Unit) = synchronized(lock) {
        try {
            write()
        } finally {
            reload()
        }
    }

    internal fun reload() = synchronized(lock) {
        _orders.value = MediaGroup.entries.associateWith(::read)
    }

    override fun close() {
        observation.cancel()
    }

    fun reconcile(channels: List<MediaChannel>): Map<MediaGroup, List<String>> = synchronized(lock) {
        reload()
        val next = MediaGroup.entries.associateWith { group ->
            val available = channels.filter { it.group == group }.map { it.id }.distinct()
            val saved = _orders.value[group].orEmpty()
            val initial = if (group == MediaGroup.IMAGE && !prefs.contains(key(group))) {
                prefs.getString("preset_image_model", null)?.takeIf { it.isNotBlank() }?.let { listOf("cloud:$it") }.orEmpty()
            } else saved
            initial.filter { it in available } + available.filter { it !in initial }
        }
        write(next)
        next
    }

    /** 允许传入需要优先的子集，其余有效通道保持原顺序并排在其后。 */
    fun reorder(group: MediaGroup, channelIds: List<String>) = synchronized(lock) {
        reload()
        require(channelIds.distinct().size == channelIds.size && channelIds.all { it in _orders.value[group].orEmpty() }) { "顺序含重复或失效通道" }
        write(_orders.value + (group to (channelIds.toList() + _orders.value[group].orEmpty().filter { it !in channelIds })))
    }

    private fun write(next: Map<MediaGroup, List<String>>) {
        if (next == _orders.value && MediaGroup.entries.all { prefs.contains(key(it)) }) {
            return
        }
        val editor = prefs.edit()
        next.forEach { (group, order) -> editor.putString(key(group), JsonArray(order.map(::JsonPrimitive)).toString()) }
        check(editor.commit()) { "媒体通道顺序保存失败" }
        _orders.value = next
    }
}
