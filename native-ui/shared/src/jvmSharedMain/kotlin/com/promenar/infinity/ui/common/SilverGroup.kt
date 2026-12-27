package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors

/** 一个连续分组只绘制一次边光与投影，内部行沿用原来的按压区域。 */
@Composable
internal fun Modifier.silverGroupSurface(shape: Shape, emphasized: Boolean = false): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val chrome = LocalFrostedChromeMaterial.current
    val base = chrome?.innerCard ?: scheme.surfaceContainerLow
    val fill = remember(scheme, dark, base, emphasized, chrome) {
        val start = if (emphasized) lerp(base, scheme.primary, if (dark) .125f else .015f) else base
        val end = when {
            emphasized -> lerp(base, scheme.primary, if (dark) .035f else .075f)
            chrome != null -> base
            else -> scheme.surface
        }
        Brush.linearGradient(listOf(start, end))
    }
    val edge = remember(scheme, dark) {
        val rim = if (dark) InfinityPureWhite.copy(alpha = .11f) else scheme.outlineVariant.copy(alpha = .62f)
        Brush.verticalGradient(listOf(InfinityPureWhite.copy(alpha = if (dark) .18f else 1f), rim, rim))
    }
    val lift = if (chrome == null) {
        Modifier.shadow(
            elevation = if (dark) 1.dp else 3.dp,
            shape = shape,
            clip = false,
            ambientColor = scheme.primary.copy(alpha = .18f),
            spotColor = scheme.primary.copy(alpha = .13f),
        )
    } else Modifier
    return then(lift).clip(shape).background(fill).border(.65.dp, edge, shape)
}
