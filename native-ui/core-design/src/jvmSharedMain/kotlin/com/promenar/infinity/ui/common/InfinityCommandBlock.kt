package com.promenar.infinity.ui.common

import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.promenar.infinity.design.resources.Res
import com.promenar.infinity.design.resources.settings_command_copied
import com.promenar.infinity.design.resources.settings_command_label
import com.promenar.infinity.design.resources.settings_copy_command
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 命令以原文复制；横向滚动仅作用于自有文本容器，不进入第三方渲染回调。 */
@Composable
fun InfinityCommandBlock(
    command: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCopy: ((String) -> Unit)? = null,
) {
    val haptics = LocalInfinityHaptics.current
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(Res.string.settings_command_copied)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = InfinitySpacing.Large),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.settings_command_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(Res.string.settings_copy_command),
                        enabled = enabled,
                        onClick = {
                            haptics.perform(InfinityHapticEvent.CONFIRM)
                            if (onCopy != null) onCopy(command)
                            else {
                                clipboard.setText(AnnotatedString(command))
                                scope.launch {
                                    snackbarHost.currentSnackbarData?.dismiss()
                                    snackbarHost.showSnackbar(copiedMessage)
                                }
                            }
                        },
                        modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                    )
                }
                SelectionContainer {
                    Text(
                        command,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                        softWrap = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(
                                start = InfinitySpacing.Large,
                                end = InfinitySpacing.Large,
                                bottom = InfinitySpacing.Large,
                            ),
                    )
                }
            }
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) { data -> InfinitySnackbar(InfinitySnackbarData(data.visuals.message, SnackbarType.SUCCESS)) }
        }
    }
}
