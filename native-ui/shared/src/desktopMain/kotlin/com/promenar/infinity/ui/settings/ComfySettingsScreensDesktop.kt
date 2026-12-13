package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformComfyFilePicker(
    onPicked: (PickedComfyScriptFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestError by rememberUpdatedState(onError)
    return {
        scope.launch {
            try {
                val picked = withContext(Dispatchers.IO) {
                    val item = uiActions.pickFiles(allowMultiple = false).firstOrNull() ?: return@withContext null
                    val file = resolveDesktopPickedFile(item.pathOrUri)
                        ?: throw IllegalArgumentException("无法读取所选文件内容")
                    require(file.isFile) { "无法读取所选文件内容" }
                    val bytes = file.inputStream().use { readBoundedComfyScriptBytes(it) }
                    PickedComfyScriptFile(
                        displayName = item.displayName.ifBlank { file.name },
                        bytes = bytes,
                    )
                }
                if (picked != null) latestPicked(picked)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (err: Exception) {
                latestError(err.message ?: "无法读取所选文件内容")
            }
        }
    }
}

@Composable
internal actual fun rememberComfyDisplayLocale(): Locale = rememberAppDisplayLocale()
