package com.promenar.infinity.data.generation

import com.promenar.infinity.utils.AtomicFileOps
import java.nio.file.Files
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray

/** 确认点不随备份传播；正文与工具结果由会话数据库保存。 */
class FileHeadlessInteractionPersistence(private val file: File) : HeadlessInteractionPersistence {
    override suspend fun read(): GenerationInteraction? = readAll().firstOrNull()

    override suspend fun readAll(): List<GenerationInteraction> = withContext(Dispatchers.IO) {
        val backup = File(file.path + ".bak")
        val readable = backup.takeIf { it.isFile } ?: file
        if (!readable.isFile) emptyList()
        else readable.bufferedReader(Charsets.UTF_8).use {
            val element = Json.parseToJsonElement(it.readText())
            if (element is JsonArray) Json.decodeFromJsonElement(ListSerializer(GenerationInteraction.serializer()), element)
            else listOf(Json.decodeFromJsonElement(GenerationInteraction.serializer(), element))
        }
    }

    override suspend fun write(interaction: GenerationInteraction?) = writeAll(listOfNotNull(interaction))

    override suspend fun writeAll(interactions: List<GenerationInteraction>) = withContext(Dispatchers.IO) {
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(subsystem = com.promenar.infinity.startup.StartupSubsystem.HEADLESS_INTERACTIONS)
        val backup = File(file.path + ".bak")
        if (backup.isFile) {
            Files.move(backup.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        if (interactions.isEmpty()) {
            Files.deleteIfExists(file.toPath())
        } else {
            AtomicFileOps.writeTextAtomically(file, Json.encodeToString(ListSerializer(GenerationInteraction.serializer()), interactions))
        }
        Files.deleteIfExists(File(file.path + ".new").toPath())
        Unit
    }
}
