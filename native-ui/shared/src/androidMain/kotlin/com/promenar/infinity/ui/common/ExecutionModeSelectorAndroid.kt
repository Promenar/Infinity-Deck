package com.promenar.infinity.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_mode_full_access
import com.promenar.infinity.resources.common_mode_full_access_desc
import com.promenar.infinity.resources.common_mode_workspace
import com.promenar.infinity.resources.common_mode_workspace_desc
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.StringResource

actual enum class ExecutionMode(
    actual val labelResource: StringResource,
    actual val descriptionResource: StringResource,
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
) {
    WORKSPACE(
        Res.string.common_mode_workspace,
        Res.string.common_mode_workspace_desc,
        R.string.common_mode_workspace,
        R.string.common_mode_workspace_desc,
    ),
    FULL_ACCESS(
        Res.string.common_mode_full_access,
        Res.string.common_mode_full_access_desc,
        R.string.common_mode_full_access,
        R.string.common_mode_full_access_desc,
    ),
}

@Preview(name = "zh_narrow", locale = "zh-rCN", widthDp = 320, showBackground = true, backgroundColor = 0xFF131315)
@Preview(name = "zh_large_font", locale = "zh-rCN", widthDp = 360, fontScale = 1.3f, showBackground = true, backgroundColor = 0xFF131315)
@Preview(name = "en_narrow", locale = "en", widthDp = 320, showBackground = true, backgroundColor = 0xFF131315)
@Preview(name = "en_large_font", locale = "en", widthDp = 360, fontScale = 1.3f, showBackground = true, backgroundColor = 0xFF131315)
@Composable
private fun ExecutionModeCopyPreview() {
    InfinityTheme {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExecutionModeSelector(selected = ExecutionMode.WORKSPACE, onSelect = {})
            InfinitySettingsSection(
                title = stringResource(R.string.agent_reach_section_approval),
                footer = stringResource(R.string.agent_reach_approval_footer),
            ) {
                ProvideUniformRowHeight(twoLine = true) {
                    InfinitySettingsRowLayout(
                        title = stringResource(R.string.common_mode_workspace),
                        subtitle = stringResource(R.string.common_mode_workspace_desc),
                        icon = Icons.Rounded.VerifiedUser,
                    )
                    InfinitySettingsRowLayout(
                        title = stringResource(R.string.common_mode_full_access),
                        subtitle = stringResource(R.string.common_mode_full_access_desc),
                        icon = Icons.Rounded.VerifiedUser,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.common_mode_workspace), style = InfinityTypography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.chat_execution_mode_workspace_hint), style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.common_mode_full_access), style = InfinityTypography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.chat_execution_mode_full_access_hint), style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
