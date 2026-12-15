package com.promenar.infinity.data.backup

import com.promenar.infinity.data.model.CUSTOM_MODEL_PRICING_OVERRIDES_KEY
import com.promenar.infinity.data.model.catalog.parseModelPricing
import com.promenar.infinity.desktop.DesktopRecordingLibraryFiles
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.PlatformPaths
import java.io.File
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal class DesktopTransactionalBackupPreferenceStore(
    preferences: DesktopKeyValueStoreFactory,
    paths: PlatformPaths,
    ledger: File = paths.noBackupFilesDir.resolve("backup-preference-transactions-v1.json"),
) : TransactionalBackupPreferenceStore by createDesktopBackupPreferenceStore(preferences, paths, ledger)

private fun createDesktopBackupPreferenceStore(
    preferences: DesktopKeyValueStoreFactory,
    paths: PlatformPaths,
    ledger: File,
): TransactionalBackupPreferenceStore {
    val recordingFiles = DesktopRecordingLibraryFiles(paths)
    recordingFiles.importLegacyBackupFiles()
    return DurableBackupPreferenceStore(
        preferences = preferences,
        ledgerFile = ledger,
        atomicLedger = DesktopBackupAtomicFile(ledger.toPath()),
        hotwordFile = recordingFiles.hotwords,
        voiceFile = recordingFiles.voiceprints,
        validateCustomPricing = ::validateDesktopCustomPricing,
    )
}

private val pricingFields = UniquePricingMapSerializer(JsonElement.serializer())
private val pricingOverrides = UniquePricingMapSerializer(pricingFields)

private fun validateDesktopCustomPricing(entry: BackupPreferenceEntry) {
    try {
        val rules = if (entry.key.equals(CUSTOM_MODEL_PRICING_OVERRIDES_KEY, ignoreCase = true)) {
            Json.decodeFromString(pricingOverrides, entry.value).also { require(it.keys.none(String::isBlank)) }.values
        } else listOf(Json.decodeFromString(pricingFields, entry.value))
        rules.forEach { pricing ->
            require(pricing.values.all { it is JsonPrimitive && !it.isString && it.content.toDoubleOrNull() != null })
            JsonObject(pricing).parseModelPricing(strictFields = true)
        }
    } catch (error: IllegalArgumentException) {
        throw BackupValidationException("模型单价备份内容无效", error)
    }
}

/** 与平台的流式读取器一致，在构造映射前拒绝重复键。 */
private class UniquePricingMapSerializer<T>(private val valueSerializer: KSerializer<T>) : KSerializer<Map<String, T>> {
    private val delegate = MapSerializer(String.serializer(), valueSerializer)
    override val descriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Map<String, T>) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): Map<String, T> = decoder.decodeStructure(descriptor) {
        val fields = linkedMapOf<String, T>()
        while (true) {
            val index = decodeElementIndex(descriptor)
            if (index == CompositeDecoder.DECODE_DONE) break
            val key = decodeStringElement(descriptor, index)
            val valueIndex = decodeElementIndex(descriptor)
            require(valueIndex == index + 1 && key !in fields)
            fields[key] = decodeSerializableElement(descriptor, valueIndex, valueSerializer)
        }
        fields
    }
}
