package com.promenar.infinity.ui.common

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.promenar.infinity.ui.renderer.EChartsBlock as RendererEChartsBlock
import com.promenar.infinity.ui.renderer.GfmAlertBlock as RendererGfmAlertBlock
import com.promenar.infinity.ui.renderer.HtmlArtifactCard
import com.promenar.infinity.ui.renderer.HtmlArtifactsPopup
import com.promenar.infinity.ui.renderer.ImageLightbox as RendererImageLightbox
import com.promenar.infinity.ui.renderer.InfinityTableWidget
import com.promenar.infinity.ui.renderer.InlineLatexSpan as RendererInlineLatexSpan
import com.promenar.infinity.ui.renderer.LatexBlock as RendererLatexBlock
import com.promenar.infinity.ui.renderer.MermaidBlock as RendererMermaidBlock
import com.promenar.infinity.ui.renderer.PlantUmlBlock as RendererPlantUmlBlock
import com.promenar.infinity.ui.renderer.TableLayout
import com.promenar.infinity.ui.renderer.TableMeasurer
import com.promenar.infinity.ui.renderer.exportHtmlArtifactPng
import com.promenar.infinity.ui.renderer.infinityMarkdownColors
import com.promenar.infinity.ui.renderer.infinityMarkdownTypography
import com.promenar.infinity.ui.renderer.infinitySyntaxTheme
import com.promenar.infinity.ui.renderer.isHtmlArtifact
import com.promenar.infinity.ui.renderer.isLikelyRenderableHtml
import com.promenar.infinity.ui.renderer.parseGfmAlert
import com.promenar.infinity.ui.renderer.parseMarkdownTable
import com.promenar.infinity.ui.renderer.rememberTableMeasurer
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityMonospaceTypeface
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes

private class AndroidMeasuredTable(val layout: TableLayout) : MarkdownMeasuredTable {
    override val totalWidth: Dp get() = layout.totalWidth
}

private class AndroidMarkdownTableMeasureAdapter(
    private val tableMeasurer: TableMeasurer,
) : MarkdownTableMeasureAdapter {
    override fun measureTable(content: String, node: ASTNode): MarkdownMeasuredTable? =
        parseMarkdownTable(content, node)?.let { AndroidMeasuredTable(tableMeasurer.layout(it)) }

    override fun nestedTableMinimumWidth(content: String, root: ASTNode, chromePerLevel: Dp): Dp? {
        fun visit(node: ASTNode, depth: Int): Dp? {
            if (node.type == GFMElementTypes.TABLE) {
                return parseMarkdownTable(content, node)
                    ?.let { tableMeasurer.layout(it).totalWidth }
                    ?.plus(chromePerLevel * depth)
            }
            return node.children.mapNotNull { child -> visit(child, depth + 1) }.maxOrNull()
        }
        return visit(root, depth = 0)
    }

    @Composable
    override fun RenderMeasuredTable(table: MarkdownMeasuredTable, modifier: Modifier) {
        val androidTable = table as? AndroidMeasuredTable ?: return
        InfinityTableWidget(
            layout = androidTable.layout,
            measurer = tableMeasurer,
            modifier = modifier,
        )
    }
}

/** Android 默认富渲染槽位实现，直接桥接既有 `ui/renderer` 全套渲染器，保证 Android 零改动零回归。 */
private object AndroidMarkdownRichBlockRenderer : MarkdownRichBlockRenderer {
    @Composable
    override fun markdownColors(textColor: Color): MarkdownColors =
        infinityMarkdownColors(textColor = textColor)

    @Composable
    override fun markdownTypography(
        baseFontSize: Int,
        fontStyle: FontStyle?,
        headingColor: Color,
    ): MarkdownTypography = infinityMarkdownTypography(
        baseFontSize = baseFontSize,
        fontStyle = fontStyle,
        headingColor = headingColor,
    )

    override fun syntaxTheme(isDark: Boolean): dev.snipme.highlights.model.SyntaxTheme =
        infinitySyntaxTheme(isDark)

    override fun isRenderableHtml(language: String?, code: String): Boolean =
        isHtmlArtifact(language) && isLikelyRenderableHtml(code)

    @Composable
    override fun HtmlArtifactPreview(
        code: String,
        language: String?,
        fontSize: Int,
        onHandleReady: (Any?) -> Unit,
        modifier: Modifier,
    ) {
        HtmlArtifactCard(
            htmlCode = code,
            language = language,
            fontSize = fontSize,
            onWebViewCreated = { onHandleReady(it) },
            modifier = modifier,
        )
    }

    @Composable
    override fun HtmlArtifactFullscreen(code: String, fontSize: Int, onDismiss: () -> Unit) {
        HtmlArtifactsPopup(htmlCode = code, fontSize = fontSize, onDismiss = onDismiss)
    }

    @Composable
    override fun rememberHtmlArtifactExporter(): ((Any?) -> Unit)? {
        val context = LocalContext.current
        return remember(context) {
            { handle -> (handle as? WebView)?.let { exportHtmlArtifactPng(it, context) } }
        }
    }

    @Composable
    override fun LatexBlock(latex: String, fontSize: Int, modifier: Modifier) {
        RendererLatexBlock(latex = latex, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun InlineLatexSpan(latex: String, fontSize: Int, modifier: Modifier) {
        RendererInlineLatexSpan(latex = latex, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun MermaidBlock(code: String, fontSize: Int, modifier: Modifier) {
        RendererMermaidBlock(code = code, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun EChartsBlock(optionJson: String, fontSize: Int, modifier: Modifier) {
        RendererEChartsBlock(optionJson = optionJson, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun PlantUmlBlock(code: String, fontSize: Int, modifier: Modifier) {
        RendererPlantUmlBlock(code = code, modifier = modifier, fontSize = fontSize)
    }

    override fun isGfmAlert(strippedQuote: String): Boolean = parseGfmAlert(strippedQuote) != null

    @Composable
    override fun GfmAlertBlock(quoteContent: String, fontSize: Int, modifier: Modifier) {
        RendererGfmAlertBlock(quoteContent = quoteContent, fontSize = fontSize, modifier = modifier)
    }

    @Composable
    override fun ImageLightbox(imageUrl: String, onDismiss: () -> Unit) {
        RendererImageLightbox(imageUrl = imageUrl, onDismiss = onDismiss)
    }

    @Composable
    override fun rememberTableMeasureAdapter(fontSize: Int): MarkdownTableMeasureAdapter {
        val tableMeasurer = rememberTableMeasurer(fontSize)
        return remember(tableMeasurer) { AndroidMarkdownTableMeasureAdapter(tableMeasurer) }
    }

    @Composable
    override fun TableBlock(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier) {
        InfinityTableWidget(model = model, modifier = modifier, fontSize = fontSize)
    }
}

internal actual fun defaultMarkdownRichBlockRenderer(): MarkdownRichBlockRenderer =
    AndroidMarkdownRichBlockRenderer

@Composable
internal actual fun rememberPlatformInkMeasurer(style: TextStyle): PlatformInkMeasurer {
    val density = LocalDensity.current
    val context = LocalContext.current
    return remember(style, density.density, density.fontScale) {
        val family = if (style.fontFamily == InfinityMonospace) infinityMonospaceTypeface(context) else Typeface.SANS_SERIF
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = with(density) { style.fontSize.toPx() }
            typeface = if (Build.VERSION.SDK_INT >= 28) {
                Typeface.create(family, (style.fontWeight ?: FontWeight.Normal).weight, style.fontStyle == FontStyle.Italic)
            } else {
                Typeface.create(family, if ((style.fontWeight ?: FontWeight.Normal).weight >= 600) Typeface.BOLD else Typeface.NORMAL)
            }
        }
        object : PlatformInkMeasurer {
            override fun measureBounds(text: String): PlatformInkBounds {
                val rect = Rect()
                paint.getTextBounds(text, 0, text.length, rect)
                return PlatformInkBounds(top = rect.top, bottom = rect.bottom, isEmpty = rect.isEmpty)
            }
        }
    }
}
