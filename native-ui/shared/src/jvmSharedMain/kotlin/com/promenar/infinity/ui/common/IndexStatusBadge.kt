package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_failed
import com.promenar.infinity.resources.common_cd_success
import com.promenar.infinity.resources.kg_status_partial
import com.promenar.infinity.resources.kg_title
import com.promenar.infinity.resources.rag_status_error
import com.promenar.infinity.resources.rag_status_indexing
import com.promenar.infinity.resources.rag_status_pending
import com.promenar.infinity.resources.rag_status_ready
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class FileIndexStatus {
    INDEXED,
    INDEXING,
    STALE,
    NOT_INDEXED,
    FAILED,
}

internal fun FileIndexStatus.labelStringResource(): StringResource = when (this) {
    FileIndexStatus.INDEXED -> Res.string.rag_status_ready
    FileIndexStatus.INDEXING -> Res.string.rag_status_indexing
    FileIndexStatus.STALE -> Res.string.rag_status_pending
    FileIndexStatus.NOT_INDEXED -> Res.string.rag_status_pending
    FileIndexStatus.FAILED -> Res.string.rag_status_error
}

private data class FileStatusVisuals(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
private fun FileIndexStatus.visuals(): FileStatusVisuals {
    val colors = MaterialTheme.colorScheme
    return when (this) {
        FileIndexStatus.INDEXED -> FileStatusVisuals(
            icon = Icons.Rounded.CheckCircle,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
        )
        FileIndexStatus.INDEXING -> FileStatusVisuals(
            icon = Icons.Rounded.Sync,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
        )
        FileIndexStatus.STALE -> FileStatusVisuals(
            icon = Icons.Rounded.Sync,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
        )
        FileIndexStatus.NOT_INDEXED -> FileStatusVisuals(
            icon = Icons.Rounded.HourglassEmpty,
            containerColor = colors.surfaceContainerHighest,
            contentColor = colors.onSurfaceVariant,
        )
        FileIndexStatus.FAILED -> FileStatusVisuals(
            icon = Icons.Rounded.Error,
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer,
        )
    }
}

@Composable
fun IndexStatusBadge(
    status: FileIndexStatus,
    modifier: Modifier = Modifier,
) {
    val statusLabel = stringResource(status.labelStringResource())
    val visuals = status.visuals()

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            stateDescription = statusLabel
        },
        shape = MaterialTheme.shapes.small,
        color = visuals.containerColor,
        contentColor = visuals.contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = visuals.icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

enum class KgStatus {
    COMPLETED,
    PARTIAL,
    IN_PROGRESS,
    FAILED,
    NOT_STARTED,
}

internal fun KgStatus.descriptionStringResource(): StringResource = when (this) {
    KgStatus.COMPLETED -> Res.string.common_cd_success
    KgStatus.PARTIAL -> Res.string.kg_status_partial
    KgStatus.IN_PROGRESS -> Res.string.rag_status_indexing
    KgStatus.FAILED -> Res.string.common_cd_failed
    KgStatus.NOT_STARTED -> Res.string.rag_status_pending
}

@Composable
fun KgStatusIcon(
    status: KgStatus,
    modifier: Modifier = Modifier,
) {
    val statusDescription = buildString {
        append(stringResource(Res.string.kg_title))
        append(": ")
        append(stringResource(status.descriptionStringResource()))
    }
    val colors = MaterialTheme.colorScheme
    val icon = when (status) {
        KgStatus.COMPLETED -> Icons.Rounded.CheckCircle
        KgStatus.PARTIAL -> Icons.Rounded.HourglassEmpty
        KgStatus.IN_PROGRESS -> Icons.Rounded.Sync
        KgStatus.FAILED -> Icons.Rounded.Error
        KgStatus.NOT_STARTED -> Icons.Rounded.AccountTree
    }
    val tint = when (status) {
        KgStatus.COMPLETED -> colors.tertiary
        KgStatus.PARTIAL -> colors.tertiary
        KgStatus.IN_PROGRESS -> colors.primary
        KgStatus.FAILED -> colors.error
        KgStatus.NOT_STARTED -> colors.onSurfaceVariant
    }

    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier
            .semantics { stateDescription = statusDescription }
            .size(16.dp),
    )
}
