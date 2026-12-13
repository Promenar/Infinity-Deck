package com.promenar.infinity.data.files

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.*
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.PinnedFolderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal interface PinPersistence {
    fun observe(): Flow<List<FileRef>>
    fun read(): List<FileRef>
    fun write(pins: List<FileRef>)
}

internal class PreferencesPinPersistence(private val preferences: KeyValueStore) : PinPersistence {
    constructor(preferences: LegacyPreferences) : this(preferences.asKeyValueStore("infinity_settings"))

    override fun observe(): Flow<List<FileRef>> = preferences.observeKeys()
        .filter { it == null || it == KEY }.onStart { emit(KEY) }.map { read() }

    override fun read(): List<FileRef> = try {
        val array = Json.parseToJsonElement(preferences.getString(KEY, "[]") ?: "[]") as JsonArray
        array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = (item["location"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val path = (item["path"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull ?: return@mapNotNull null
            if (parseLocationId(id) == null) null else runCatching { FileRef(id, normalizeFilePath(path)) }.getOrNull()
        }.distinct().take(PinnedFolderStore.MAX_PINS)
    } catch (_: IllegalArgumentException) { emptyList() }
      catch (_: ClassCastException) { emptyList() }

    override fun write(pins: List<FileRef>) {
        val array = buildJsonArray {
            pins.forEach { ref -> add(buildJsonObject { put("location", ref.locationId); put("path", ref.path) }) }
        }
        check(preferences.edit().putString(KEY, array.toString()).commit()) { "无法保存固定文件夹" }
    }

    private companion object { const val KEY = "file_manager_pins" }
}

internal class DefaultPinnedFolderStore(
    private val persistence: PinPersistence,
    private val validLocations: Flow<Set<String>>,
) : PinnedFolderStore {
    private val mutex = Mutex()

    override fun observePins(): Flow<List<FileRef>> = combine(persistence.observe(), validLocations) { pins, valid ->
        pins.filter { it.locationId in valid }
    }

    override suspend fun pin(ref: FileRef): Boolean = withContext(Dispatchers.IO) {
        val normalized = ref.copy(path = normalizeFilePath(ref.path))
        require(parseLocationId(normalized.locationId) != null) { "固定位置标识无效" }
        mutex.withLock {
            val valid = validLocations.first()
            val pins = persistence.read().filter { it.locationId in valid }
            if (normalized.locationId !in valid || normalized in pins || pins.size >= PinnedFolderStore.MAX_PINS) false
            else { persistence.write(pins + normalized); true }
        }
    }

    override suspend fun unpin(ref: FileRef) = withContext(Dispatchers.IO) {
        val normalized = ref.copy(path = normalizeFilePath(ref.path))
        mutex.withLock { persistence.write(persistence.read() - normalized) }
    }

    override suspend fun unpinLocation(locationId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = persistence.read()
            val remaining = current.filterNot { it.locationId == locationId }
            if (remaining.size != current.size) persistence.write(remaining)
        }
    }
}
