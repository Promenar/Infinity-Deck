package com.promenar.infinity.ui.avatar

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.promenar.infinity.platform.LegacyImageUri

private const val KEY_SOURCE = "avatar_editor_source"
private const val KEY_STATE = "avatar_editor_state"

internal fun createAndroidAvatarEditorViewModel(
    application: Application,
    handle: SavedStateHandle,
): AvatarEditorViewModel = AvatarEditorViewModel(
    imageIO = AndroidAvatarImagePlatformIO(application.contentResolver),
    persistence = SavedStateAvatarEditorPersistence(handle),
)

private class AndroidAvatarImagePlatformIO(
    private val resolver: ContentResolver,
) : AvatarImagePlatformIO {
    override fun load(source: LegacyImageUri, cropAspectRatio: Float): AvatarSourceImage =
        AvatarImageCodec.load(resolver, source, cropAspectRatio)

    override fun exportCropped(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: LegacyImageUri,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    ) {
        AvatarImageCodec.exportCropped(
            resolver = resolver,
            source = source,
            state = state,
            destination = destination,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            preserveAlphaPng = preserveAlphaPng,
        )
    }
}

private class SavedStateAvatarEditorPersistence(
    private val handle: SavedStateHandle,
) : AvatarEditorStatePersistence {
    override fun readSource(): LegacyImageUri? = handle.get<Uri>(KEY_SOURCE)
    override fun writeSource(source: LegacyImageUri) {
        handle[KEY_SOURCE] = source
    }
    override fun readCropState(): FloatArray? = handle.get<FloatArray>(KEY_STATE)
    override fun writeCropState(values: FloatArray) {
        handle[KEY_STATE] = values
    }
}
