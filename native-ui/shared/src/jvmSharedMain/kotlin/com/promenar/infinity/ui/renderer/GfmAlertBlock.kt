package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors

enum class GfmAlertType(val label: String, val icon: ImageVector) {
    NOTE("NOTE", Icons.Rounded.Info),
    TIP("TIP", Icons.Rounded.Lightbulb),
    IMPORTANT("IMPORTANT", Icons.Rounded.PriorityHigh),
    WARNING("WARNING", Icons.Rounded.Warning),
    CAUTION("CAUTION", Icons.Rounded.ErrorOutline),
}

private val alertTypeMap = GfmAlertType.entries.associateBy { it.label.uppercase() }

internal fun parseGfmAlert(text: String): Pair<GfmAlertType, String>? {
    val regex = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*""", RegexOption.IGNORE_CASE)
    val match = regex.find(text) ?: return null
    val type = alertTypeMap[match.groupValues[1].uppercase()] ?: return null
    val content = text.substring(match.range.last + 1).trim()
    return type to content
}

@Composable
fun GfmAlertBlock(
    quoteContent: String,
    fontSize: Int = 13,
    modifier: Modifier = Modifier,
) {
    val parsed = parseGfmAlert(quoteContent) ?: return

    val (type, content) = parsed
    val accentColor = when (type) {
        GfmAlertType.NOTE -> MaterialTheme.infinityDomainColors.info
        GfmAlertType.TIP -> MaterialTheme.infinityDomainColors.success
        GfmAlertType.IMPORTANT -> MaterialTheme.colorScheme.primary
        GfmAlertType.WARNING -> MaterialTheme.infinityDomainColors.warning
        GfmAlertType.CAUTION -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(InfinityShapeTokens.Small)
            .background(accentColor.copy(alpha = 0.08f))
            .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = type.icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = type.label,
                fontWeight = FontWeight.SemiBold,
                fontSize = (fontSize - 1).sp,
                color = accentColor,
            )
        }
        if (content.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = content,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.5).sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
