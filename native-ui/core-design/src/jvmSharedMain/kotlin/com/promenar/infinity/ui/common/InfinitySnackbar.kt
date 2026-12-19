package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

enum class SnackbarType(val icon: ImageVector, val iconColor: Color) {
    SUCCESS(Icons.Rounded.CheckCircle, Color.Unspecified),
    ERROR(Icons.Rounded.Error, Color.Unspecified),
    INFO(Icons.Rounded.Info, Color.Unspecified)
}

@Stable
data class InfinitySnackbarData(
    val message: String,
    val type: SnackbarType = SnackbarType.INFO,
    val actionLabel: String? = null
)

@Composable
fun InfinitySnackbarHost(
    hostState: SnackbarHostState,
    snackbarData: InfinitySnackbarData?,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        if (snackbarData != null) {
            InfinitySnackbar(
                data = snackbarData,
                onAction = onAction
            )
        }
    }
}

@Composable
fun InfinitySnackbar(
    data: InfinitySnackbarData,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Snackbar(
        modifier = modifier.padding(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = InfinityShapeTokens.Medium,
        action = {
            if (data.actionLabel != null) {
                InfinityButton(
                    text = data.actionLabel,
                    onClick = onAction,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                )
            }
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = data.type.icon,
                contentDescription = null,
                tint = if (data.type.iconColor == Color.Unspecified) {
                    when (data.type) {
                        SnackbarType.SUCCESS -> MaterialTheme.infinityDomainColors.success
                        SnackbarType.ERROR -> MaterialTheme.colorScheme.error
                        SnackbarType.INFO -> MaterialTheme.infinityDomainColors.info
                    }
                } else {
                    data.type.iconColor
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = data.message,
                style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
