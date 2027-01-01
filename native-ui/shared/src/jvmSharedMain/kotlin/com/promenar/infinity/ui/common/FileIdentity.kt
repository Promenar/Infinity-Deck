package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 只给末尾的短扩展名预留空间，保留原始大小写。 */
internal fun reservedFileExtension(name: String): String {
    val dot = name.lastIndexOf('.')
    return if (dot > 0 && name.length - dot in 2..7) name.substring(dot) else ""
}

@Composable
internal fun FileIdentityTitle(
    name: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val suffix = reservedFileExtension(name)
    Row(modifier.clearAndSetSemantics { contentDescription = name }) {
        Text(
            name.removeSuffix(suffix), Modifier.weight(1f, fill = false),
            style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        if (suffix.isNotEmpty()) {
            Text(
                suffix, style = style, color = color,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun FileIdentityDetails(
    visible: Boolean,
    onDismiss: () -> Unit,
    name: String,
    details: String,
    modifier: Modifier = Modifier,
) {
    InfinityDropdownMenu(visible, onDismiss, minWidth = 212.dp, maxWidth = 280.dp) {
        Column(
            modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
