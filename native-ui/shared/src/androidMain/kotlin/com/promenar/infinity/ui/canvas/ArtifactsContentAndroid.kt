package com.promenar.infinity.ui.canvas

import com.promenar.infinity.R
import com.promenar.infinity.data.artifact.ArtifactKind

/** Android 兼容资源 ID 映射，供尚未上浮的 Android 侧调用方（如 `CanvasInvocationCards`）复用。 */
internal val ArtifactKind.sectionRes: Int
    get() = when (this) {
        ArtifactKind.PROTOTYPE -> R.string.artifact_section_prototype
        ArtifactKind.PAGE -> R.string.artifact_section_page
        ArtifactKind.DOCUMENT -> R.string.artifact_section_document
        ArtifactKind.IMAGE -> R.string.artifact_section_image
        ArtifactKind.OTHER -> R.string.artifact_section_other
    }

internal val ArtifactKind.labelRes: Int
    get() = when (this) {
        ArtifactKind.PROTOTYPE -> R.string.artifact_kind_prototype
        ArtifactKind.PAGE -> R.string.artifact_kind_page
        ArtifactKind.DOCUMENT -> R.string.artifact_kind_document
        ArtifactKind.IMAGE -> R.string.artifact_kind_image
        ArtifactKind.OTHER -> R.string.artifact_kind_other
    }
