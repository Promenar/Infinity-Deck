package com.promenar.infinity.ui.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.platform.LocalAppLocale
import java.util.Locale

@Composable
internal actual fun rememberPlatformComfyFilePicker(
    onPicked: (PickedComfyScriptFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestPicked by rememberUpdatedState(onPicked)
    val latestError by rememberUpdatedState(onError)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val (name, bytes) = readComfyUriNameAndBytes(context, uri)
                PickedComfyScriptFile(displayName = name, bytes = bytes)
            }.onSuccess(latestPicked).onFailure { err ->
                latestError(err.message ?: "无法读取所选文件内容")
            }
        }
    }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
internal actual fun rememberComfyDisplayLocale(): Locale {
    val tag = LocalAppLocale.current
    if (tag == "system" || tag.isBlank()) {
        return LocalConfiguration.current.locales[0]
    }
    return rememberAppDisplayLocale()
}

private fun readComfyUriNameAndBytes(context: Context, uri: Uri): Pair<String, ByteArray> {
    var name = "script.py"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
        }
    }
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalArgumentException("无法读取所选文件内容")
    require(bytes.size <= MAX_COMFY_SCRIPT_BYTES) { "文件大小超过 2 MiB 上限" }
    return name to bytes
}
