package com.promenar.infinity.ui.avatar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun desktopAvatarCacheDir(): File =
    File(System.getProperty("java.io.tmpdir"), "infinity-deck-avatar-cache")

@Composable
internal actual fun rememberAvatarCropFromUriLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit,
): AvatarDirectCropLauncher {
    val uiActions = LocalPlatformUiActions.current
    val currentOnCropped by rememberUpdatedState(onCropped)
    val currentOnFailure by rememberUpdatedState(onFailure)
    val cacheDir = remember { desktopAvatarCacheDir() }
    var activeRequest by remember { mutableStateOf<AvatarEditorRequest?>(null) }

    activeRequest?.let { request ->
        AvatarEditorFullscreenDialog(
            request = request,
            imageIO = DesktopAvatarImagePlatformIO,
            onPickReplacement = {
                withContext(Dispatchers.IO) {
                    uiActions.pickFiles(mimeTypes = listOf("image/*"), allowMultiple = false)
                        .firstOrNull()
                        ?.let { avatarFileImageUri(File(it.pathOrUri)) }
                }
            },
            onResult = { result ->
                activeRequest = null
                when (result) {
                    is AvatarEditorResult.Saved -> currentOnCropped(result.destination)
                    is AvatarEditorResult.Failed -> {
                        AvatarCropFiles.deleteIfOwned(cacheDir, result.destination)
                        currentOnFailure()
                    }
                    is AvatarEditorResult.Cancelled -> AvatarCropFiles.deleteIfOwned(cacheDir, result.destination)
                }
            },
        )
    }

    return remember(cacheDir) {
        AvatarDirectCropLauncher { source ->
            val destination = runCatching { AvatarCropFiles.createDestination(cacheDir) }.getOrNull()
            if (destination == null) {
                currentOnFailure()
            } else {
                activeRequest = AvatarEditorRequest(source = source, destination = destination)
            }
        }
    }
}

@Composable
internal actual fun rememberAvatarCropLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit,
): AvatarCropLauncher {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val directLauncher = rememberAvatarCropFromUriLauncher(onCropped = onCropped, onFailure = onFailure)

    return remember(uiActions, directLauncher) {
        AvatarCropLauncher {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    uiActions.pickFiles(mimeTypes = listOf("image/*"), allowMultiple = false).firstOrNull()
                } ?: return@launch
                directLauncher.launch(avatarFileImageUri(File(picked.pathOrUri)))
            }
        }
    }
}
