package com.promenar.infinity.ui.renderer

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.InfinityMonospace

@Composable
fun InlineLatexSpan(
    latex: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
) {
    val palette = rememberRichContentPalette()
    val html = remember(latex, fontSize, palette) {
        buildInlineLatexHtml(latex, fontSize, palette)
    }
    if (LocalInspectionMode.current) {
        Text(
            text = latex,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InfinityMonospace,
                fontSize = fontSize.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = modifier.semantics { contentDescription = "Math: $latex" },
        )
        return
    }
    PlatformInlineLatexSpan(
        latex = latex,
        html = html,
        fontSize = fontSize,
        palette = palette,
        modifier = modifier,
    )
}

@Composable
internal expect fun PlatformInlineLatexSpan(
    latex: String,
    html: String,
    fontSize: Int,
    palette: RichContentPalette,
    modifier: Modifier,
)
