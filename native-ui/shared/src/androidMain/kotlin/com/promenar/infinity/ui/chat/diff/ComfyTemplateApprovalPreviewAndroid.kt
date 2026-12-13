package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.data.mediagen.comfy.ComfyConfigurationCodec
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.domain.mediagen.ComfyTemplate
import kotlinx.serialization.json.JsonObject

internal actual fun decodeComfyTemplateJson(raw: JsonObject): ComfyTemplate =
    ComfyConfigurationCodec.decodeTemplate(raw)

internal class AppComfyTemplatePreviewSources(private val repository: ComfyRepository) : ComfyTemplatePreviewSources {
    override suspend fun template(id: String): ComfyTemplate? = repository.templates().firstOrNull { it.template.id == id }?.template
    override suspend fun hostName(id: String): String? = repository.hosts().firstOrNull { it.id == id }?.name
}
