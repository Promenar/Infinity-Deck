package com.promenar.infinity.ui.document.external

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.document.external.ExternalDocument
import com.promenar.infinity.data.document.external.ExternalDocumentSender
import com.promenar.infinity.data.document.external.ExternalDocumentStore
import com.promenar.infinity.platform.KeyValueStore
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** 上次存入的文件夹层级，以 JSON 数组保存在跨端偏好存储中。 */
class PreferencesExternalFolderMemory(
    private val preferences: KeyValueStore,
) : ExternalFolderMemory {
    override fun load(): List<ExternalDocumentFolder> = try {
        val raw = preferences.getString(KEY_TRAIL, null) ?: return emptyList()
        val array: JsonArray = Json.parseToJsonElement(raw).jsonArray
        array.map { element ->
            val obj: JsonObject = element.jsonObject
            val uuid = (obj["uuid"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                ?: throw IllegalArgumentException("missing uuid")
            val name = (obj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                ?: throw IllegalArgumentException("missing name")
            val path = (obj["path"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                ?: throw IllegalArgumentException("missing path")
            ExternalDocumentFolder(uuid, name, path)
        }
    } catch (_: Exception) {
        emptyList()
    }

    override fun save(trail: List<ExternalDocumentFolder>) {
        val encoded = buildJsonArray {
            trail.forEach { folder ->
                add(
                    buildJsonObject {
                        put("uuid", folder.uuid)
                        put("name", folder.name)
                        put("path", folder.path)
                    },
                )
            }
        }.toString()
        preferences.edit { putString(KEY_TRAIL, encoded) }
    }

    internal companion object {
        const val KEY_TRAIL = "last_storage_folder_trail"
    }
}

/** 跨端外部文档查看器 ViewModel 显式注入工厂。 */
fun externalDocumentViewModelFactory(
    stagingDirectory: File,
    librarySave: suspend (ExternalDocument, String, String) -> ExternalDocumentLibrarySaveResult,
    sender: ExternalDocumentSender,
    targets: ExternalDocumentTargets,
    folderMemory: ExternalFolderMemory,
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        ExternalDocumentViewModel(
            store = ExternalDocumentStore(stagingDirectory),
            librarySave = librarySave,
            sender = sender,
            targets = targets,
            folderMemory = folderMemory,
            savedState = createSavedStateHandle(),
        )
    }
}

internal const val EXTERNAL_DOCUMENT_DIRECTORY = "external-documents"
internal const val FOLDER_MEMORY_PREFS = "external_document_viewer"
