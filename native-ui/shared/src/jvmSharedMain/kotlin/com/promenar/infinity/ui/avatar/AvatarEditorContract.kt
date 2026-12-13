package com.promenar.infinity.ui.avatar

import com.promenar.infinity.platform.LegacyImageUri

internal data class AvatarEditorRequest(
    val source: LegacyImageUri,
    val destination: LegacyImageUri,
)

internal sealed interface AvatarEditorResult {
    /** 输出文件 Uri；取消或失败时由调用方清理。 */
    val destination: LegacyImageUri?

    data class Saved(override val destination: LegacyImageUri) : AvatarEditorResult
    data class Failed(override val destination: LegacyImageUri?) : AvatarEditorResult
    data class Cancelled(override val destination: LegacyImageUri?) : AvatarEditorResult
}
