package com.promenar.infinity.ui.renderer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Dp
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.promenar.infinity.ui.common.LocalMarkdownMediaSlot
import com.promenar.infinity.ui.common.LocalMarkdownRichBlockRenderer
import com.promenar.infinity.ui.common.MarkdownMeasuredTable
import com.promenar.infinity.ui.common.MarkdownMediaReference
import com.promenar.infinity.ui.common.MarkdownMediaSlot
import com.promenar.infinity.ui.common.MarkdownRichBlockRenderer
import com.promenar.infinity.ui.common.MarkdownTableMeasureAdapter
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.media.WorkspaceMediaCarousel
import com.promenar.infinity.ui.media.WorkspaceMediaGallery
import com.promenar.infinity.ui.media.WorkspaceMediaReference
import com.promenar.infinity.ui.media.WorkspaceMediaViewer
import dev.snipme.highlights.model.SyntaxTheme
import kotlinx.coroutines.launch
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes

private class SharedMeasuredTable(val layout: TableLayout) : MarkdownMeasuredTable {
    override val totalWidth: Dp get() = layout.totalWidth
}

private class SharedMarkdownTableMeasureAdapter(
    private val tableMeasurer: TableMeasurer,
) : MarkdownTableMeasureAdapter {
    override fun measureTable(content: String, node: ASTNode): MarkdownMeasuredTable? =
        parseMarkdownTable(content, node)?.let { SharedMeasuredTable(tableMeasurer.layout(it)) }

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
        val sharedTable = table as? SharedMeasuredTable ?: return
        InfinityTableWidget(
            layout = sharedTable.layout,
            measurer = tableMeasurer,
            modifier = modifier,
        )
    }
}

private object SharedMarkdownRichBlockRenderer : MarkdownRichBlockRenderer {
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

    override fun syntaxTheme(isDark: Boolean): SyntaxTheme = infinitySyntaxTheme(isDark)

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
            onHandleCreated = { handle -> onHandleReady(handle) },
            modifier = modifier,
        )
    }

    @Composable
    override fun HtmlArtifactFullscreen(code: String, fontSize: Int, onDismiss: () -> Unit) {
        HtmlArtifactsPopup(htmlCode = code, fontSize = fontSize, onDismiss = onDismiss)
    }

    @Composable
    override fun rememberHtmlArtifactExporter(): ((Any?) -> Unit)? {
        val exporter = rememberPlatformRichContentExporter()
        val scope = rememberCoroutineScope()
        val exportBackground = MaterialTheme.colorScheme.background.toArgb()
        return remember(exporter, scope, exportBackground) {
            { rawHandle ->
                val handle = rawHandle as? RichContentWebViewHandle
                if (handle != null) {
                    scope.launch {
                        exporter.exportPng(
                            handle = handle,
                            filenamePrefix = "html_artifact",
                            backgroundArgb = exportBackground,
                        )
                    }
                }
            }
        }
    }

    @Composable
    override fun LatexBlock(latex: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.LatexBlock(latex = latex, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun InlineLatexSpan(latex: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.InlineLatexSpan(latex = latex, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun MermaidBlock(code: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.MermaidBlock(code = code, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun EChartsBlock(optionJson: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.EChartsBlock(optionJson = optionJson, modifier = modifier, fontSize = fontSize)
    }

    @Composable
    override fun PlantUmlBlock(code: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.PlantUmlBlock(code = code, modifier = modifier, fontSize = fontSize)
    }

    override fun isGfmAlert(strippedQuote: String): Boolean = parseGfmAlert(strippedQuote) != null

    @Composable
    override fun GfmAlertBlock(quoteContent: String, fontSize: Int, modifier: Modifier) {
        com.promenar.infinity.ui.renderer.GfmAlertBlock(
            quoteContent = quoteContent,
            fontSize = fontSize,
            modifier = modifier,
        )
    }

    @Composable
    override fun ImageLightbox(imageUrl: String, onDismiss: () -> Unit) {
        com.promenar.infinity.ui.renderer.ImageLightbox(imageUrl = imageUrl, onDismiss = onDismiss)
    }

    @Composable
    override fun rememberTableMeasureAdapter(fontSize: Int): MarkdownTableMeasureAdapter {
        val tableMeasurer = rememberTableMeasurer(fontSize)
        return remember(tableMeasurer) { SharedMarkdownTableMeasureAdapter(tableMeasurer) }
    }

    @Composable
    override fun TableBlock(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier) {
        InfinityTableWidget(model = model, modifier = modifier, fontSize = fontSize)
    }
}

private class SharedMarkdownMediaSlot(
    private val legacyGeneratedRootsProvider: (@Composable () -> List<String>)?,
) : MarkdownMediaSlot {
    @Composable
    override fun isWorkspaceMediaAvailable(): Boolean = LocalWorkspaceMedia.current != null

    @Composable
    override fun rememberLegacyGeneratedRoots(): List<String> = if (legacyGeneratedRootsProvider != null) {
        legacyGeneratedRootsProvider()
    } else {
        rememberPlatformLegacyGeneratedRoots()
    }

    @Composable
    override fun MediaReference(path: String, alt: String?, asLink: Boolean, modifier: Modifier) {
        WorkspaceMediaReference(path = path, modifier = modifier, alt = alt, asLink = asLink)
    }

    @Composable
    override fun MediaGallery(items: List<MarkdownMediaReference>, modifier: Modifier) {
        WorkspaceMediaGallery(items = items, modifier = modifier)
    }

    @Composable
    override fun MediaCarousel(items: List<MarkdownMediaReference>, modifier: Modifier) {
        WorkspaceMediaCarousel(items = items, modifier = modifier)
    }

    @Composable
    override fun MediaViewer(path: String, onDismiss: () -> Unit) {
        WorkspaceMediaViewer(path = path, onDismiss = onDismiss)
    }
}

@Composable
internal expect fun rememberPlatformLegacyGeneratedRoots(): List<String>

/** 构建跨端真实富块渲染器，接入 Mermaid / ECharts / PlantUML / LaTeX / HTML 产物 / GFM 提示块 / 表格与灯箱。 */
fun createSharedMarkdownRichBlockRenderer(): MarkdownRichBlockRenderer = SharedMarkdownRichBlockRenderer

/** 构建跨端工作区媒体槽位，直接接入 `ui/media` 的卡片、矩阵、轮播与全屏查看器。 */
fun createSharedMarkdownMediaSlot(
    legacyGeneratedRootsProvider: (@Composable () -> List<String>)? = null,
): MarkdownMediaSlot = SharedMarkdownMediaSlot(legacyGeneratedRootsProvider)

/** 为宿主壳统一注入跨端真实富渲染器与工作区媒体槽位。 */
@Composable
fun ProvideSharedMarkdownRichRenderers(
    legacyGeneratedRootsProvider: (@Composable () -> List<String>)? = null,
    content: @Composable () -> Unit,
) {
    val richRenderer = remember { createSharedMarkdownRichBlockRenderer() }
    val mediaSlot = remember(legacyGeneratedRootsProvider) {
        createSharedMarkdownMediaSlot(legacyGeneratedRootsProvider)
    }
    CompositionLocalProvider(
        LocalMarkdownRichBlockRenderer provides richRenderer,
        LocalMarkdownMediaSlot provides mediaSlot,
        content = content,
    )
}
