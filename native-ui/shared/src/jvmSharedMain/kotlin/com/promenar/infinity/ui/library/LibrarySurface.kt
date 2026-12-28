package com.promenar.infinity.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun LibraryLine(
    text: String,
    modifier: Modifier = Modifier,
    sp: Int = 14,
    weight: FontWeight = FontWeight.Normal,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text, modifier, color = color,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = sp.sp, lineHeight = (sp + 5).sp, fontWeight = weight, fontFeatureSettings = "tnum",
        ),
        maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
    )
}

@Composable
internal fun LibraryPanel(
    modifier: Modifier = Modifier,
    radius: Int = 15,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(radius.dp)
    Column(
        modifier.fillMaxWidth().shadow(2.dp, shape, ambientColor = colors.primary.copy(.16f), spotColor = colors.primary.copy(.19f))
            .background(colors.surfaceContainerLowest, shape).border(.75.dp, colors.outlineVariant.copy(.58f), shape).clip(shape),
        content = content,
    )
}
