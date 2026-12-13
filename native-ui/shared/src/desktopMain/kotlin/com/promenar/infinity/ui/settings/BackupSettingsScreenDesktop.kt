package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 安全解析桌面文件选择器返回的本地路径或 `file:` URI；非法 URI 返回 null，避免击穿 UI 协程。 */
internal fun resolveDesktopPickedFile(pathOrUri: String): File? {
    val trimmed = pathOrUri.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file:", ignoreCase = true)) {
        return runCatching {
            val uri = URI(trimmed)
            if (uri.scheme.equals("file", ignoreCase = true) && !uri.isOpaque) File(uri) else null
        }.getOrNull()
    }
    return File(trimmed)
}

@Composable
internal actual fun rememberPlatformBackupDocumentHandler(
    onExportTarget: (openStream: () -> OutputStream?) -> Unit,
    onExportCancelled: () -> Unit,
    onImportSource: (BackupDocumentSource) -> Unit,
): BackupDocumentHandler {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestExportTarget by rememberUpdatedState(onExportTarget)
    val latestExportCancelled by rememberUpdatedState(onExportCancelled)
    val latestImportSource by rememberUpdatedState(onImportSource)

    return remember(uiActions, scope) {
        object : BackupDocumentHandler {
            override fun launchExport(suggestedName: String) {
                scope.launch {
                    val path = try {
                        withContext(Dispatchers.IO) {
                            uiActions.saveFile(suggestedName, "application/octet-stream")
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (err: Exception) {
                        latestExportTarget { throw IOException(err.message ?: "无法创建导出文件", err) }
                        return@launch
                    }
                    if (path.isNullOrBlank()) {
                        latestExportCancelled()
                    } else {
                        latestExportTarget {
                            val target = resolveDesktopPickedFile(path)
                                ?: throw IOException("无效的导出文件路径")
                            target.parentFile?.mkdirs()
                            target.outputStream()
                        }
                    }
                }
            }

            override fun launchImport() {
                scope.launch {
                    val picked = try {
                        withContext(Dispatchers.IO) {
                            uiActions.pickFiles(emptyList(), allowMultiple = false).firstOrNull()
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        return@launch
                    }
                    if (picked != null && picked.pathOrUri.isNotBlank()) {
                        val rawPath = picked.pathOrUri
                        latestImportSource(
                            object : BackupDocumentSource {
                                override fun openInputStream(): InputStream? {
                                    val file = resolveDesktopPickedFile(rawPath)
                                        ?: throw IOException("无效的备份文件路径")
                                    return file.takeIf { it.isFile }?.inputStream()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
