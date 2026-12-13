package com.promenar.infinity.ui.common

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_mode_full_access
import com.promenar.infinity.resources.common_mode_full_access_desc
import com.promenar.infinity.resources.common_mode_workspace
import com.promenar.infinity.resources.common_mode_workspace_desc
import org.jetbrains.compose.resources.StringResource

actual enum class ExecutionMode(
    actual val labelResource: StringResource,
    actual val descriptionResource: StringResource,
) {
    WORKSPACE(Res.string.common_mode_workspace, Res.string.common_mode_workspace_desc),
    FULL_ACCESS(Res.string.common_mode_full_access, Res.string.common_mode_full_access_desc),
}
