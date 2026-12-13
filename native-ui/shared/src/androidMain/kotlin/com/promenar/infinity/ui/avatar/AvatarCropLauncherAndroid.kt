package com.promenar.infinity.ui.avatar

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.platform.LegacyImageUri

@Composable
internal actual fun rememberAvatarCropFromUriLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit,
): AvatarDirectCropLauncher {
    val context = LocalContext.current
    val currentOnCropped by rememberUpdatedState(onCropped)
    val currentOnFailure by rememberUpdatedState(onFailure)
    var pendingOutput by rememberSaveable { mutableStateOf<Uri?>(null) }

    val editorLauncher = rememberLauncherForActivityResult(AvatarEditorContract()) { result ->
        val output = result.destination ?: pendingOutput
        when (result) {
            is AvatarEditorResult.Saved -> currentOnCropped(result.destination)
            is AvatarEditorResult.Failed -> {
                AvatarCropFiles.deleteIfOwned(context.cacheDir, output)
                currentOnFailure()
            }
            is AvatarEditorResult.Cancelled -> AvatarCropFiles.deleteIfOwned(context.cacheDir, output)
        }
        pendingOutput = null
    }

    return remember(editorLauncher) {
        AvatarDirectCropLauncher { source ->
            val destination = runCatching { AvatarCropFiles.createDestination(context.cacheDir) }.getOrNull()
            if (destination == null) {
                currentOnFailure()
            } else {
                pendingOutput = destination
                editorLauncher.launch(AvatarEditorRequest(source = source, destination = destination))
            }
        }
    }
}

@Composable
internal actual fun rememberAvatarCropLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit,
): AvatarCropLauncher {
    val context = LocalContext.current
    val currentOnCropped by rememberUpdatedState(onCropped)
    val currentOnFailure by rememberUpdatedState(onFailure)
    var pendingOutput by rememberSaveable { mutableStateOf<Uri?>(null) }

    val editorLauncher = rememberLauncherForActivityResult(AvatarEditorContract()) { result ->
        val output = result.destination ?: pendingOutput
        when (result) {
            is AvatarEditorResult.Saved -> currentOnCropped(result.destination)
            is AvatarEditorResult.Failed -> {
                AvatarCropFiles.deleteIfOwned(context.cacheDir, output)
                currentOnFailure()
            }
            is AvatarEditorResult.Cancelled -> AvatarCropFiles.deleteIfOwned(context.cacheDir, output)
        }
        pendingOutput = null
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { source ->
        if (source != null) {
            val destination = runCatching { AvatarCropFiles.createDestination(context.cacheDir) }.getOrNull()
            if (destination == null) {
                currentOnFailure()
            } else {
                pendingOutput = destination
                editorLauncher.launch(AvatarEditorRequest(source = source, destination = destination))
            }
        }
    }

    return remember(photoPicker) {
        AvatarCropLauncher {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }
}
