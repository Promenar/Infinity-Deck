package com.promenar.infinity.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.LocalPrecisionActions
import com.promenar.infinity.ui.common.obsidianTopGlint

internal val PrecisionDetailShape = RoundedCornerShape(9.dp)
private val QuietDetailShape = RoundedCornerShape(5.dp)

/** 只为需要一起核对的证据和选项提供底面。标题、决策线和操作区留在消息流里。 */
@Composable
internal fun DecisionDetail(
    modifier: Modifier = Modifier,
    inset: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val precision = LocalPrecisionActions.current
    val surface = if (precision) chatCardChipColor().copy(alpha = .60f) else colors.onSurface.copy(alpha = .035f)
    val edge = colors.onSurface.copy(alpha = .15f)
    val glint = if (precision && isChatDarkSurface()) Modifier.obsidianTopGlint(edge, 9.dp) else Modifier
    Surface(
        modifier = modifier.fillMaxWidth().then(glint),
        color = surface, contentColor = colors.onSurface,
        shape = if (precision) PrecisionDetailShape else QuietDetailShape,
        border = if (precision) BorderStroke(.5.dp, edge) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(inset), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun DetailRule(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = .5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .10f))
}
