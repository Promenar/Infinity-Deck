package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** 仅在回复正文启用，文档、剧场和文件预览保留各自的排版。 */
internal val LocalMessageReading = staticCompositionLocalOf { false }
internal val LocalMessageFontFamily = staticCompositionLocalOf<FontFamily?> { null }

/** 会话回复和对应预览共用的正文入口。字号来自会话，字体继承宿主。 */
@Composable
fun MessageMarkdownText(
    markdown: String,
    fontSize: Int,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    showCursor: Boolean = false,
    onContentChange: ((String) -> Unit)? = null,
) {
    CompositionLocalProvider(
        LocalMessageReading provides true,
        LocalMessageFontFamily provides (LocalMessageFontFamily.current ?: MaterialTheme.typography.bodyMedium.fontFamily),
    ) {
        MarkdownText(
            markdown = markdown,
            isStreaming = isStreaming,
            showCursor = showCursor,
            fontSize = fontSize,
            onContentChange = onContentChange,
            modifier = modifier,
        )
    }
}

internal fun TextStyle.messageBodyStyle(size: Int, family: FontFamily?): TextStyle {
    val body = size * 1.025f
    return copy(
        fontFamily = family ?: fontFamily,
        fontSize = body.sp,
        lineHeight = (body * 1.66f).sp,
        letterSpacing = 0.012.em,
    )
}

internal fun TextStyle.messageHeadingStyle(size: Int, level: Int, family: FontFamily?): TextStyle {
    val heading = size * when (level) {
        1 -> 1.43f
        2 -> 1.20f
        else -> 1.06f
    }
    return copy(
        fontFamily = family ?: fontFamily,
        fontSize = heading.sp,
        lineHeight = (heading * 1.4f).sp,
        letterSpacing = 0.005.em,
    )
}

@Composable
internal fun Modifier.messageHeadingRule(major: Boolean): Modifier {
    if (!LocalMessageReading.current) return this
    val colors = MaterialTheme.colorScheme
    val color = lerp(colors.onSurface, colors.primary, 0.67f).copy(alpha = if (major) 0.56f else 0.36f)
    return drawWithCache {
        val stroke = if (major) 1.dp.toPx() else maxOf(1f, 0.75.dp.toPx())
        val y = size.height - stroke / 2
        onDrawBehind { drawLine(color, Offset(0f, y), Offset(size.width, y), stroke) }
    }.padding(bottom = 6.dp)
}

internal fun messageQuoteScale(fontSize: Int, fontScale: Float) =
    (fontSize * fontScale / 15f).coerceIn(0.78f, 1.85f)

internal fun messageNestedInset(fontSize: Int, fontScale: Float) =
    maxOf(48.dp, 24.dp * messageQuoteScale(fontSize, fontScale) + 8.dp)

@Composable
internal fun Modifier.messageQuote(fontSize: Int): Modifier {
    val ratio = messageQuoteScale(fontSize, LocalDensity.current.fontScale)
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
    return drawWithCache {
        val unit = 1.dp.toPx() * ratio
        val stroke = Stroke(1.7f * unit, cap = StrokeCap.Round)
        val arc = Size(10f * unit, 15f * unit)
        onDrawBehind {
            repeat(2) { i ->
                val x = (3f + 7f * i) * unit
                drawArc(color, 182f, 90f, false, Offset(x, unit), arc, style = stroke)
                drawCircle(color, 2.2f * unit, Offset(x + unit, 8f * unit))
            }
        }
    }.padding(start = 24.dp * ratio, end = 8.dp)
}

@Composable
internal fun Modifier.messageCodeSurface(): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    return clip(shape).background(colors.surfaceContainerLow)
        .border(0.7.dp, colors.primary.copy(alpha = 0.32f), shape)
}

@Composable
internal fun Modifier.messageCodeHeader(): Modifier {
    val colors = MaterialTheme.colorScheme
    return background(
        Brush.horizontalGradient(
            listOf(colors.primary.copy(alpha = 0.12f), colors.tertiary.copy(alpha = 0.04f), Color.Transparent),
        ),
    )
}

private val messageFence = Regex("(?m)^`{3}([^\\n]*)")
private val diagramLanguages = setOf("echarts", "plantuml", "mermaid")
private val pendingLink = Regex("""!?\[[^\]\n]{0,256}(?:\]\([^\n)]{0,512}|\])?$""")
private val tableSeparator = Regex("""^\|(?: *:?-+:? *\|)+ *$""")
private val pendingTailTokens = setOf("`", "``", "!", "$", "#", "##", "###", ">")

/** 只延迟放出尚未成形的图表、表格和链接。保存、复制和完成态始终使用完整原文。 */
internal fun stableMessagePrefix(text: String): String {
    val start = text.lastIndexOf('\n') + 1
    val tail = text.substring(start)
    if ("```" in text) {
        var open: MatchResult? = null
        for (match in messageFence.findAll(text)) open = if (open == null) match else null
        if (open != null) {
            val language = open.groupValues[1].trim().lowercase()
            return if (open.range.first == start || language in diagramLanguages) text.take(open.range.first) else text
        }
    }
    if (tail in pendingTailTokens) return text.take(start)
    if ('|' in text) {
        val split = text.lastIndexOf("\n\n")
        val paragraph = if (split < 0) 0 else split + 2
        if (text.getOrNull(paragraph) == '|') {
            val first = text.indexOf('\n', paragraph)
            if (first < 0) return text.take(paragraph)
            val second = text.indexOf('\n', first + 1)
            // 表头与分隔行一起出现。只有换行才能确定单元格右侧没有下一列。
            if (second < 0 && tail.all { it in "|- :" }) return text.take(paragraph)
            if (second >= 0 && tail.startsWith('|') && tableSeparator.matches(text.substring(first + 1, second))) {
                return text.take(start)
            }
        }
    }
    val partial = pendingLink.find(tail) ?: return text
    if (tail.take(partial.range.first).count { it == '`' } % 2 != 0) return text
    return text.take(start + partial.range.first)
}

/** 保持原始消息和放出器的来源一致，未闭合结构只影响显示，不影响代码编辑回写。 */
internal fun prepareReadingContent(markdown: String, streaming: Boolean, message: Boolean): PreparedMarkdownContent {
    val visible = if (message && streaming) stableMessagePrefix(markdown) else markdown
    return PreparedMarkdownContent(markdown, prepareMarkdownForRendering(visible, streaming))
}
