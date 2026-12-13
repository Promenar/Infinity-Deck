package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_DESKTOP_AVATAR_READ_BYTES = 32 * 1024 * 1024

private val DESKTOP_PORTRAIT_IMAGE_MIME_TYPES = listOf(
    "image/png",
    "image/webp",
    "image/jpeg",
    "image/gif",
)

private fun desktopAvatarCropTempDir(): File =
    File(System.getProperty("java.io.tmpdir"), "infinity-deck-avatar-cache")

@Composable
internal actual fun rememberTheaterCroppedAvatarReader(): suspend (LegacyImageUri) -> ByteArray {
    val cropTempDir = remember { desktopAvatarCropTempDir() }
    return remember(cropTempDir) {
        { croppedUri: LegacyImageUri ->
            withContext(Dispatchers.IO) {
                try {
                    val file = resolveDesktopFileOrUri(croppedUri.file.path)
                        ?: error("无法解析裁切后的头像路径")
                    val path = file.toPath()
                    require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "裁切后的头像文件不可用" }
                    Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
                        readBoundedStreamBytes(
                            input = input,
                            maxBytes = MAX_DESKTOP_AVATAR_READ_BYTES,
                            tooLargeMessage = "头像文件超出大小限制",
                            emptyMessage = "头像文件为空",
                        )
                    }
                } finally {
                    AvatarCropFiles.deleteIfOwned(cropTempDir, croppedUri)
                }
            }
        }
    }
}

@Composable
internal actual fun rememberTheaterSingleFilePicker(
    mimeTypes: List<String>,
    maxBytes: Int,
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestUiActions by rememberUpdatedState(uiActions)
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)

    return remember(scope, mimeTypes, maxBytes) {
        {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    latestUiActions.pickFiles(mimeTypes = mimeTypes, allowMultiple = false).firstOrNull()
                } ?: return@launch
                runCatching {
                    withContext(Dispatchers.IO) {
                        val file = resolveDesktopFileOrUri(picked.pathOrUri) ?: error("无法解析所选文件路径")
                        val path = file.toPath()
                        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "所选目标不是有效文件" }
                        Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
                            readBoundedStreamBytes(input = input, maxBytes = maxBytes)
                        }
                    }
                }.onSuccess { bytes ->
                    currentOnPicked(bytes)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    currentOnError(err.message ?: err.javaClass.simpleName)
                }
            }
        }
    }
}

@Composable
internal actual fun rememberTheaterFileExporter(
    mimeType: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestUiActions by rememberUpdatedState(uiActions)
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)

    return remember(scope, mimeType) {
        { suggestedFileName, bytes ->
            scope.launch {
                val targetRaw = withContext(Dispatchers.IO) {
                    latestUiActions.saveFile(suggestedName = suggestedFileName, mimeType = mimeType)
                } ?: return@launch
                runCatching {
                    withContext(Dispatchers.IO) {
                        val destination = resolveDesktopFileOrUri(targetRaw) ?: error("导出路径无效")
                        val parent = destination.absoluteFile.parentFile ?: error("导出目录无效")
                        parent.mkdirs()
                        val temp = Files.createTempFile(parent.toPath(), ".theater-export-", ".tmp")
                        try {
                            Files.newOutputStream(temp).use { it.write(bytes) }
                            runCatching {
                                Files.move(temp, destination.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                            }.getOrElse {
                                Files.move(temp, destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
                            }
                        } finally {
                            runCatching { Files.deleteIfExists(temp) }
                        }
                    }
                }.onSuccess {
                    currentOnSuccess()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    currentOnError(err.message ?: err.javaClass.simpleName)
                }
            }
        }
    }
}

@Composable
internal actual fun rememberTheaterBatchPortraitPicker(
    catalog: StoryCatalogRepository,
    allowVideo: Boolean,
    onLoadingChange: (Boolean) -> Unit,
    onImported: (List<TheaterImportedPortraitItem>) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val host = rememberPlatformTheaterHost()
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestUiActions by rememberUpdatedState(uiActions)
    val currentOnLoading by rememberUpdatedState(onLoadingChange)
    val currentOnImported by rememberUpdatedState(onImported)
    val currentOnError by rememberUpdatedState(onError)

    return remember(scope, catalog, host.stagingCacheDir) {
        {
            scope.launch {
                val pickedList = withContext(Dispatchers.IO) {
                    latestUiActions.pickFiles(
                        mimeTypes = DESKTOP_PORTRAIT_IMAGE_MIME_TYPES,
                        allowMultiple = true,
                    )
                }
                if (pickedList.isEmpty()) return@launch
                currentOnLoading(true)
                try {
                    val items = mutableListOf<TheaterImportedPortraitItem>()
                    val stagingDir = File(host.stagingCacheDir, "theater-portrait-import").apply { mkdirs() }
                    for (picked in pickedList) {
                        val asset = runCatching {
                            withContext(Dispatchers.IO) {
                                val file = resolveDesktopFileOrUri(picked.pathOrUri) ?: error("无法解析立绘路径")
                                val path = file.toPath()
                                require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "立绘不是有效文件" }
                                val tempFile = File.createTempFile("theater-portrait-", ".tmp", stagingDir)
                                try {
                                    Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
                                        copyBoundedStreamToFile(
                                            input = input,
                                            destination = tempFile,
                                            maxBytes = StoryPortraitStore.MAX_IMAGE_BYTES.toLong(),
                                            tooLargeMessage = "立绘文件超出大小限制",
                                            emptyMessage = "立绘文件为空",
                                        )
                                    }
                                    catalog.importPortraitAssetFromFile(tempFile, picked.mimeType)
                                } finally {
                                    runCatching { tempFile.delete() }
                                }
                            }
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                            currentOnError(err.message ?: err.javaClass.simpleName)
                        }.getOrNull() ?: continue
                        items += TheaterImportedPortraitItem(
                            displayName = picked.displayName.ifBlank { resolveDesktopFileOrUri(picked.pathOrUri)?.name },
                            asset = asset,
                        )
                    }
                    if (items.isNotEmpty()) {
                        currentOnImported(items)
                    }
                } finally {
                    currentOnLoading(false)
                }
            }
        }
    }
}
