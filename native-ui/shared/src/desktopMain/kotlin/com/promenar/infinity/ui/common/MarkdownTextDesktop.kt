package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_dismiss
import com.promenar.infinity.ui.theme.InfinityInputLineBreak
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityReadingLineBreak
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.net.URLEncoder
import org.intellij.markdown.ast.ASTNode
import org.jetbrains.compose.resources.stringResource

private val desktopHtmlLanguages = setOf("html", "htm", "svg", "xml")
private val desktopRenderableHtmlTags = setOf(
    "html", "body", "div", "iframe", "canvas", "table", "form",
    "h1", "h2", "h3", "style", "section", "article", "p", "a",
    "video", "audio", "img", "figure",
)
private val desktopGfmAlertRegex = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*""", RegexOption.IGNORE_CASE)

private object NoopTableMeasureAdapter : MarkdownTableMeasureAdapter {
    override fun measureTable(content: String, node: ASTNode): MarkdownMeasuredTable? = null
    override fun nestedTableMinimumWidth(content: String, root: ASTNode, chromePerLevel: Dp): Dp? = null
    @Composable override fun RenderMeasuredTable(table: MarkdownMeasuredTable, modifier: Modifier) = Unit
}

private fun desktopBodyStyle(baseFontSize: Int, fontStyle: FontStyle? = null): TextStyle =
    InfinityTypography.bodyMedium.copy(
        fontSize = baseFontSize.sp,
        lineHeight = (baseFontSize * 1.6).sp,
        letterSpacing = 0.01.em,
        fontStyle = fontStyle,
        lineBreak = InfinityReadingLineBreak,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )

private fun desktopHeadingStyle(level: Int, baseFontSize: Int, fontStyle: FontStyle? = null): TextStyle {
    val multiplier = when (level) { 1 -> 1.35; 2 -> 1.2; 3 -> 1.1; else -> 1.0 }
    val size = (baseFontSize * multiplier).sp
    return InfinityTypography.titleMedium.copy(
        fontSize = size,
        fontWeight = FontWeight.SemiBold,
        lineHeight = (size.value * 1.35).sp,
        fontStyle = fontStyle,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
}

private fun desktopCodeStyle(fontStyle: FontStyle? = null): TextStyle =
    InfinityTypography.bodySmall.copy(
        fontSize = 13.sp,
        fontFamily = InfinityMonospace,
        lineHeight = 20.sp,
        fontStyle = fontStyle,
        lineBreak = InfinityInputLineBreak,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )

private fun encodeDataHtmlUrl(html: String): String =
    "data:text/html;charset=utf-8," + URLEncoder.encode(html, Charsets.UTF_8.name()).replace("+", "%20")

private fun escapeHtmlText(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")

@Composable
private fun DesktopRichFallbackCard(
    badge: String,
    content: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = badge,
            style = InfinityTypography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = content,
            style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 桌面端默认富渲染槽位：优先经 [LocalMarkdownWebHost]（`PlatformWebHost`）承载 HTML/图表内容，
 * 未提供 WebHost 时平滑降级为样式化文本块；Wave 2 U5 上浮渲染器后可无缝替换。
 */
private object DesktopMarkdownRichBlockRenderer : MarkdownRichBlockRenderer {
    @Composable
    override fun markdownColors(textColor: Color): MarkdownColors = markdownColor(
        text = textColor,
        codeBackground = MaterialTheme.colorScheme.surfaceContainerLow,
        inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerHigh,
        dividerColor = MaterialTheme.colorScheme.outlineVariant,
        tableBackground = MaterialTheme.colorScheme.surfaceContainer,
    )

    @Composable
    override fun markdownTypography(
        baseFontSize: Int,
        fontStyle: FontStyle?,
        headingColor: Color,
    ): MarkdownTypography {
        val body = desktopBodyStyle(baseFontSize, fontStyle)
        fun heading(level: Int) = desktopHeadingStyle(level, baseFontSize, fontStyle).copy(color = headingColor)
        return markdownTypography(
            h1 = heading(1),
            h2 = heading(2),
            h3 = heading(3),
            h4 = heading(4),
            h5 = heading(5),
            h6 = heading(6),
            text = body,
            code = desktopCodeStyle(fontStyle),
            inlineCode = body.copy(fontFamily = InfinityMonospace),
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body,
            quote = body,
        )
    }

    override fun syntaxTheme(isDark: Boolean): dev.snipme.highlights.model.SyntaxTheme {
        val base = dev.snipme.highlights.model.SyntaxThemes.atom(isDark)
        return if (isDark) base.copy(punctuation = 0xFFCBD5E1.toInt()) else base
    }

    override fun isRenderableHtml(language: String?, code: String): Boolean {
        if (language == null || language.lowercase() !in desktopHtmlLanguages) return false
        val trimmed = code.trim()
        if (trimmed.contains("<svg", ignoreCase = true)) return true
        return desktopRenderableHtmlTags.any { tag ->
            trimmed.contains("<$tag", ignoreCase = true) || trimmed.contains("</$tag", ignoreCase = true)
        }
    }

    @Composable
    override fun HtmlArtifactPreview(
        code: String,
        language: String?,
        fontSize: Int,
        onHandleReady: (Any?) -> Unit,
        modifier: Modifier,
    ) {
        val webHost = LocalMarkdownWebHost.current
        if (webHost != null) {
            val url = remember(code) { encodeDataHtmlUrl(code) }
            webHost.Content(url = url, modifier = modifier.fillMaxWidth().height(260.dp))
        } else {
            DesktopRichFallbackCard(badge = language?.uppercase() ?: "HTML", content = code, modifier = modifier)
        }
    }

    @Composable
    override fun HtmlArtifactFullscreen(code: String, fontSize: Int, onDismiss: () -> Unit) {
        val webHost = LocalMarkdownWebHost.current
        InfinityFullscreenDialog(onDismissRequest = onDismiss) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                if (webHost != null) {
                    val url = remember(code) { encodeDataHtmlUrl(code) }
                    webHost.Content(url = url, modifier = Modifier.fillMaxSize())
                } else {
                    DesktopRichFallbackCard(badge = "HTML", content = code, modifier = Modifier.padding(24.dp))
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_dismiss),
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            }
        }
    }

    @Composable
    override fun LatexBlock(latex: String, fontSize: Int, modifier: Modifier) {
        DesktopRichFallbackCard(badge = "LaTeX", content = latex, modifier = modifier)
    }

    @Composable
    override fun InlineLatexSpan(latex: String, fontSize: Int, modifier: Modifier) {
        Text(
            text = latex,
            style = InfinityTypography.bodyMedium.copy(fontSize = fontSize.sp, fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = modifier
                .clip(InfinityShapeTokens.XSmall)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }

    @Composable
    override fun MermaidBlock(code: String, fontSize: Int, modifier: Modifier) {
        val webHost = LocalMarkdownWebHost.current
        if (webHost != null) {
            val url = remember(code) {
                encodeDataHtmlUrl("<!doctype html><html><body><pre>${escapeHtmlText(code)}</pre></body></html>")
            }
            webHost.Content(url = url, modifier = modifier.fillMaxWidth().height(220.dp))
        } else {
            DesktopRichFallbackCard(badge = "Mermaid", content = code, modifier = modifier)
        }
    }

    @Composable
    override fun EChartsBlock(optionJson: String, fontSize: Int, modifier: Modifier) {
        val webHost = LocalMarkdownWebHost.current
        if (webHost != null) {
            val url = remember(optionJson) {
                encodeDataHtmlUrl("<!doctype html><html><body><pre>${escapeHtmlText(optionJson)}</pre></body></html>")
            }
            webHost.Content(url = url, modifier = modifier.fillMaxWidth().height(220.dp))
        } else {
            DesktopRichFallbackCard(badge = "ECharts", content = optionJson, modifier = modifier)
        }
    }

    @Composable
    override fun PlantUmlBlock(code: String, fontSize: Int, modifier: Modifier) {
        val webHost = LocalMarkdownWebHost.current
        if (webHost != null) {
            val url = remember(code) {
                encodeDataHtmlUrl("<!doctype html><html><body><pre>${escapeHtmlText(code)}</pre></body></html>")
            }
            webHost.Content(url = url, modifier = modifier.fillMaxWidth().height(220.dp))
        } else {
            DesktopRichFallbackCard(badge = "PlantUML", content = code, modifier = modifier)
        }
    }

    override fun isGfmAlert(strippedQuote: String): Boolean =
        desktopGfmAlertRegex.containsMatchIn(strippedQuote)

    @Composable
    override fun GfmAlertBlock(quoteContent: String, fontSize: Int, modifier: Modifier) {
        val match = desktopGfmAlertRegex.find(quoteContent) ?: return
        val kind = match.groupValues[1].uppercase()
        val body = quoteContent.substring(match.range.last + 1).trim()
        val domain = MaterialTheme.infinityDomainColors
        val (accent, icon) = when (kind) {
            "NOTE" -> domain.info to Icons.Rounded.Info
            "TIP" -> domain.success to Icons.Rounded.Lightbulb
            "IMPORTANT" -> MaterialTheme.colorScheme.primary to Icons.Rounded.PriorityHigh
            "WARNING" -> domain.warning to Icons.Rounded.Warning
            else -> MaterialTheme.colorScheme.error to Icons.Rounded.ErrorOutline
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(InfinityShapeTokens.Small)
                .background(accent.copy(alpha = 0.08f))
                .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = kind,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (fontSize - 1).sp,
                    color = accent,
                )
            }
            if (body.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = InfinityTypography.bodyMedium.copy(fontSize = fontSize.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    @Composable
    override fun ImageLightbox(imageUrl: String, onDismiss: () -> Unit) {
        InfinityFullscreenDialog(onDismissRequest = onDismiss) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_dismiss),
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            }
        }
    }

    @Composable
    override fun rememberTableMeasureAdapter(fontSize: Int): MarkdownTableMeasureAdapter =
        NoopTableMeasureAdapter

    @Composable
    override fun TableBlock(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier) {
        MarkdownTable(
            content = model.content,
            node = model.node,
            style = model.typography.table,
        )
    }
}

internal actual fun defaultMarkdownRichBlockRenderer(): MarkdownRichBlockRenderer =
    DesktopMarkdownRichBlockRenderer

private object EmptyPlatformInkMeasurer : PlatformInkMeasurer {
    override fun measureBounds(text: String): PlatformInkBounds = PlatformInkBounds(0, 0, isEmpty = true)
}

@Composable
internal actual fun rememberPlatformInkMeasurer(style: TextStyle): PlatformInkMeasurer =
    EmptyPlatformInkMeasurer
