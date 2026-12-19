package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.design.resources.Res
import com.promenar.infinity.design.resources.common_dismiss
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.stringResource

/** 只读等宽文本（日志、诊断记录），可选择复制；长文本在框内纵向滚动。 */
@Composable
fun MonospaceTextDialog(title: String, message: String, text: String, onDismiss: () -> Unit) {
    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmText = stringResource(Res.string.common_dismiss),
        cancelText = null,
        onConfirm = onDismiss,
        onCancel = onDismiss,
    ) {
        SelectionContainer {
            Text(
                text,
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, InfinityShapeTokens.Small)
                    .verticalScroll(rememberScrollState())
                    .padding(InfinitySpacing.Small),
            )
        }
    }
}
