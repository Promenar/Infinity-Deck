package com.promenar.infinity.ui.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.awt.Desktop
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberExternalFoldersPlatformHost(
    sessionId: String?,
    mounts: List<ExternalMount>,
    primaryVolumeLabel: String,
    onSafReauthorize: (mountId: String, treeUri: String, flags: Int) -> Unit,
    onSafFormPicked: (treeUri: String, flags: Int, picked: PickedMountFolder) -> Unit,
    onSafPickFailed: () -> Unit,
    onSafPickerActiveChanged: (Boolean) -> Unit,
): ExternalFoldersPlatformHost {
    val uiActions = LocalPlatformUiActions.current
    return remember(uiActions) {
        object : ExternalFoldersPlatformHost {
            override val linuxSession: Boolean = false
            override val knowledgeMount: KnowledgeMountOption? = null
            override val openAccessSettings: (() -> Unit)? = null
            override val supportsNativeDirectoryPicker: Boolean = true

            override fun hasRealPathPermission(): Boolean = true

            override fun launchSafTreePicker(formPick: Boolean, requestedMountId: String?) {
                onSafPickFailed()
            }

            override fun pickNativeDirectory(initialPath: String?): String? =
                uiActions.pickDirectory(initialPath)

            override suspend fun mountKnowledge() = Unit

            override suspend fun openExternalFile(
                name: String,
                externalOpenTitle: String,
                read: suspend (maxBytes: Long) -> ByteArray,
            ) {
                val snapshot = withContext(Dispatchers.IO) {
                    val bytes = read(EXTERNAL_OPEN_BYTES)
                    check(bytes.size.toLong() <= EXTERNAL_OPEN_BYTES)
                    val previewsRoot = File(System.getProperty("java.io.tmpdir"), "infinity-external-folder-previews")
                    check(previewsRoot.isDirectory || previewsRoot.mkdirs())
                    val retained = previewsRoot.listFiles().orEmpty().sortedByDescending { it.lastModified() }
                    retained.forEachIndexed { index, file ->
                        if (index >= 3 || System.currentTimeMillis() - file.lastModified() > EXTERNAL_PREVIEW_RETENTION_MS) {
                            file.deleteRecursively()
                        }
                    }
                    val directory = File(previewsRoot, UUID.randomUUID().toString())
                    check(directory.mkdir())
                    val file = File(directory, externalPreviewFileName(name))
                    file.writeBytes(bytes)
                    file
                }
                val opened = withContext(Dispatchers.IO) {
                    runCatching {
                        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                            Desktop.getDesktop().open(snapshot)
                            true
                        } else {
                            false
                        }
                    }.getOrDefault(false)
                }
                if (!opened) {
                    check(uiActions.revealInFileManager(snapshot.absolutePath))
                }
            }

            @Composable
            override fun ObserveResume(onResume: () -> Unit) = Unit
        }
    }
}
