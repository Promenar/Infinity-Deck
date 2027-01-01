package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalAppLocale
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion

internal val LocalSettingsObjectColumns = compositionLocalOf { false }
internal val LocalSettingsObjectSplit = compositionLocalOf { false }

internal fun splitSettingsObjects(
    width: Float, desktop: Boolean, previous: Boolean, fontScale: Float, english: Boolean,
): Boolean {
    val threshold = 933f + 360f * (fontScale - 1f).coerceAtLeast(0f) + if (english) 24f else 0f
    return desktop && width >= threshold - if (previous) 24f else 0f
}

internal fun settingsDirectoryWidth(width: Float, fontScale: Float): Float {
    val extra = 100f * (fontScale - 1f).coerceAtLeast(0f)
    return (width * .315f).coerceIn(310f + extra, 416f + extra)
}

@Composable
internal fun rememberSettingsObjectSplit(width: Dp): Boolean {
    val previous = remember { mutableStateOf(false) }
    val language = LocalAppLocale.current.let { if (it == "system") Locale.current.language else it }
    val wide = splitSettingsObjects(width.value, LocalPlatformCapabilities.current.isDesktop,
        previous.value, LocalDensity.current.fontScale, language.startsWith("en"))
    SideEffect { previous.value = wide }
    return wide
}

/** 在设置内容区内并排展示对象目录和详情。宽度变化只移动边界，编辑器保持同一实例。 */
@Composable
internal fun SettingsObjectLayout(
    detailVisible: Boolean,
    directory: @Composable (wide: Boolean) -> Unit,
    detail: @Composable (wide: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    allowSplit: Boolean = true,
) {
    val motion = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val wide = rememberSettingsObjectSplit(maxWidth) && allowSplit
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val rail = settingsDirectoryWidth(maxWidth.value, scale).dp
        val fraction = animateFloatAsState(if (wide) 1f else 0f, tween(if (motion) 210 else 0), label = "目录宽度")
        val moving by remember { derivedStateOf { fraction.value > 0f } }
        val keepRail = wide || detailVisible && moving
        val fullWidth = maxWidth
        AnimatedVisibility(
            visible = wide || !detailVisible,
            enter = InfinityMotion.sharedAxisXEnter(false),
            exit = InfinityMotion.sharedAxisXExit(true),
            modifier = Modifier.fillMaxHeight().width(if (keepRail) rail else fullWidth).clipToBounds(),
        ) {
            CompositionLocalProvider(LocalSettingsObjectSplit provides keepRail) { directory(keepRail) }
        }
        if (moving) VerticalDivider(
            modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset((rail * fraction.value).roundToPx(), 0) },
            thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f),
        )
        Box(Modifier.fillMaxSize().layout { measurable, constraints ->
            val start = ((rail + 1.dp) * fraction.value).roundToPx().coerceAtMost(constraints.maxWidth)
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth - start))
            layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(start, 0) }
        }.clipToBounds(), contentAlignment = Alignment.TopCenter) {
            AnimatedVisibility(
                visible = wide || detailVisible,
                enter = InfinityMotion.sharedAxisXEnter(true),
                exit = InfinityMotion.sharedAxisXExit(false),
                modifier = Modifier.widthIn(max = if (wide) 1040.dp else fullWidth).fillMaxSize(),
            ) {
                CompositionLocalProvider(
                    LocalInfinitySettingsPaneRoot provides false,
                    LocalInfinityPanePresentation provides if (wide) InfinityPanePresentation.Inspector else InfinityPanePresentation.Page,
                    LocalSettingsObjectSplit provides wide,
                    LocalSettingsObjectColumns provides (wide && fullWidth - rail - 1.dp >= 680.dp * scale),
                ) { detail(wide) }
            }
        }
    }
}

internal val LocalSettingsObjectId = compositionLocalOf<String?> { null }

@Composable
internal fun Modifier.settingsObjectMark(id: String): Modifier {
    val current = LocalSettingsObjectId.current ?: return this
    val active = current == id
    val color by androidx.compose.animation.animateColorAsState(
        MaterialTheme.colorScheme.primary.copy(alpha = if (active) .12f else 0f), label = "当前设置对象",
    )
    return background(color, RoundedCornerShape(12.dp)).semantics { selected = active }
}
