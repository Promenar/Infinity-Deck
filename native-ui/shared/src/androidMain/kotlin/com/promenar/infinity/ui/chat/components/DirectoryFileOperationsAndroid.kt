package com.promenar.infinity.ui.chat.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource

/** Android 兼容重载：供尚未上浮的 Android 界面（如 LinuxFilesScreen）传入 `@StringRes Int`。 */
@Composable
internal fun RowScope.DirectorySelectionAction(
    icon: ImageVector,
    @StringRes label: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    danger: Boolean = false,
) = DirectorySelectionActionButton(
    icon = icon,
    labelText = stringResource(label),
    enabled = enabled,
    onClick = onClick,
    tag = tag,
    danger = danger,
)
