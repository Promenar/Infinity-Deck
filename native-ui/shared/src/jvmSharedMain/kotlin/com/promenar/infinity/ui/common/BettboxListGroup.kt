package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.isSilver
import com.promenar.infinity.ui.theme.LocalInfinityPressCorner

/**
 * Bettbox `CommonCard` filled 变体的 Compose 对应实现。
 *
 * 页面只在具有共同语义的一组连续列表外使用该表面；列表行本身保持透明，避免退化为
 * 每行一个卡片。移动端通过容器填色和留白建立层级；桌面端额外收敛至 14dp 精密圆角与 0.5dp 微描边。
 */
@Composable
fun BettboxListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ThemedListGroup(modifier = modifier, content = content)
}

/** 内容保持在同一组合位置，切换表面时保留焦点、展开状态与分段滑块的位置。 */
@Composable
internal fun ThemedListGroup(
    modifier: Modifier,
    emphasized: Boolean = false,
    flat: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val shape = if (isDesktop) RoundedCornerShape(14.dp) else RoundedCornerShape(20.dp)
    val chrome = LocalFrostedChromeMaterial.current
    val silver = MaterialTheme.isSilver
    val base = chrome?.innerCard ?: MaterialTheme.colorScheme.surfaceContainerLow
    val skin = if (silver && !flat) Modifier.silverGroupSurface(shape, emphasized) else Modifier
    val defaultBorder = if (isDesktop) {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    } else {
        null
    }
    Surface(
        modifier = modifier.fillMaxWidth().then(skin),
        shape = shape,
        color = if (silver) Color.Transparent else base,
        contentColor = contentColorFor(base),
        border = if (silver) null else chrome?.innerCardBorder ?: defaultBorder,
    ) {
        // 组内行等高：有一行带副标题，其余单行项也取双行高。
        ProvideGroupedPress { ProvideUniformRowHeight { Column(content = content) } }
    }
}

/**
 * 分组内的行按压反馈铺满整行、不带圆角，外轮廓交给分组自身的裁剪。
 * [BettboxListGroup] 已自带；用 [bettboxListGroup] 修饰符拼出的分组需在可点击行外包一层。
 */
@Composable
fun ProvideGroupedPress(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalInfinityPressCorner provides 0.dp,
        LocalIndication provides InfinityIndication,
        content = content,
    )
}

/** 用于必须保持 LazyColumn 惰性或滑动手势的连续列表容器。 */
@Composable
fun Modifier.bettboxListGroup(): Modifier {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val shape = if (isDesktop) RoundedCornerShape(14.dp) else RoundedCornerShape(20.dp)
    if (MaterialTheme.isSilver) return silverGroupSurface(shape)
    val cardColor = LocalFrostedChromeMaterial.current?.innerCard ?: MaterialTheme.colorScheme.surfaceContainerLow
    return this
        .clip(shape)
        .background(cardColor)
}

/**
 * 惰性列表里逐项拼成一个连续分组：首项保留上圆角，末项保留下圆角，中间项为直角。
 * 用于条目较多、需要 LazyColumn 复用的分组（如模型列表），避免退化为每行一张卡片。
 */
@Composable
fun Modifier.bettboxListGroupItem(index: Int, count: Int): Modifier {
    val radius = if (LocalPlatformCapabilities.current.isDesktop) 14.dp else 20.dp
    val cardColor = LocalFrostedChromeMaterial.current?.innerCard ?: MaterialTheme.colorScheme.surfaceContainerLow
    val shape = RoundedCornerShape(
        topStart = if (index == 0) radius else 0.dp,
        topEnd = if (index == 0) radius else 0.dp,
        bottomStart = if (index == count - 1) radius else 0.dp,
        bottomEnd = if (index == count - 1) radius else 0.dp,
    )
    return this
        .clip(shape)
        .background(cardColor)
}
