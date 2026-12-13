package com.promenar.infinity.data.backup

import android.content.Context
import android.util.AtomicFile
import android.util.JsonReader
import android.util.JsonToken
import com.promenar.infinity.data.model.CUSTOM_MODEL_PRICING_OVERRIDES_KEY
import com.promenar.infinity.data.model.catalog.parseModelPricing
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingVoiceStore
import androidx.core.content.ContextCompat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.io.StringReader
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory

internal class AndroidTransactionalBackupPreferenceStore(
    context: Context,
    ledgerFile: File = File(
        requireNotNull(ContextCompat.getNoBackupFilesDir(context)) { "noBackupFilesDir 不可用" },
        "backup-preference-transactions-v1.json",
    ),
    namespaceAppliedHook: (String, PreferenceApplyDirection) -> Unit = { _, _ -> },
    maxLedgerBytes: Long = DurableBackupPreferenceStore.MAX_LEDGER_BYTES,
) : TransactionalBackupPreferenceStore by DurableBackupPreferenceStore(
    preferences = AndroidKeyValueStoreFactory(context),
    ledgerFile = ledgerFile,
    atomicLedger = AndroidPendingRestoreAtomicFile(AtomicFile(ledgerFile)),
    hotwordFile = context.applicationContext.filesDir.resolve(RecordingHotwordStore.FILE_NAME),
    voiceFile = context.applicationContext.noBackupFilesDir.resolve(RecordingVoiceStore.FILE_NAME),
    validateCustomPricing = ::validateAndroidCustomPricing,
    namespaceAppliedHook = namespaceAppliedHook,
    maxLedgerBytes = maxLedgerBytes,
) {
    companion object {
        internal fun expectedType(namespace: String, key: String, modelIds: Set<String> = emptySet()): PreferenceValueType =
            DurableBackupPreferenceStore.expectedType(namespace, key, modelIds)
    }
}

private fun validateAndroidCustomPricing(entry: BackupPreferenceEntry) {
    val valid = try {
        JsonReader(StringReader(entry.value)).use { reader ->
            if (entry.key.equals(CUSTOM_MODEL_PRICING_OVERRIDES_KEY, ignoreCase = true)) {
                reader.beginObject()
                val ids = mutableSetOf<String>()
                while (reader.hasNext()) {
                    val modelId = reader.nextName()
                    require(modelId.isNotBlank() && ids.add(modelId))
                    reader.readPricingObject()
                }
                reader.endObject()
            } else {
                reader.readPricingObject()
            }
            reader.peek() == JsonToken.END_DOCUMENT
        }
    } catch (_: IllegalArgumentException) {
        false
    } catch (_: IllegalStateException) {
        false
    } catch (_: IOException) {
        false
    }
    if (!valid) throw BackupValidationException("模型单价备份内容无效")
}

private fun JsonReader.readPricingObject() {
    beginObject()
    val fields = mutableMapOf<String, JsonPrimitive>()
    while (hasNext()) {
        val name = nextName()
        require(name !in fields && peek() == JsonToken.NUMBER)
        fields[name] = JsonPrimitive(nextDouble())
    }
    endObject()
    JsonObject(fields).parseModelPricing(strictFields = true)
}
