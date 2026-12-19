package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mikepenz.markdown.compose.components.MarkdownComponentModel

/**
 * 将 Deck 既有 `MarkdownRichBlockRenderer`（含 32 个 `ui/renderer` 富媒体块与自定义表格）
 * 挂载到 `:core-design` 的 [MarkdownCoreRichBlockSlot]。
 */
class DeckMarkdownCoreRichBlockSlot(
    private val delegate: MarkdownRichBlockRenderer,
) : MarkdownCoreRichBlockSlot {
    @Composable
    override fun RenderSegment(segment: ContentSegment, fontSize: Int, modifier: Modifier) {
        when (segment) {
            is ContentSegment.Latex -> delegate.LatexBlock(latex = segment.content, fontSize = fontSize, modifier = modifier)
            is ContentSegment.InlineLatex -> delegate.InlineLatexSpan(latex = segment.content, fontSize = fontSize, modifier = modifier)
            is ContentSegment.Mermaid -> delegate.MermaidBlock(code = segment.content, fontSize = fontSize, modifier = modifier)
            is ContentSegment.ECharts -> delegate.EChartsBlock(optionJson = segment.content, fontSize = fontSize, modifier = modifier)
            is ContentSegment.PlantUml -> delegate.PlantUmlBlock(code = segment.content, fontSize = fontSize, modifier = modifier)
            is ContentSegment.Markdown -> Unit
        }
    }

    @Composable
    override fun RenderTable(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier) {
        delegate.TableBlock(model = model, fontSize = fontSize, modifier = modifier)
    }
}

/** 在 Deck 根宿主或会话区域提供富块桥接，使 [MarkdownCore] 自动复用 Deck 富媒体渲染体系。 */
@Composable
fun ProvideDeckMarkdownCoreRichBlocks(
    renderer: MarkdownRichBlockRenderer = LocalMarkdownRichBlockRenderer.current,
    content: @Composable () -> Unit,
) {
    val slot = remember(renderer) { DeckMarkdownCoreRichBlockSlot(renderer) }
    CompositionLocalProvider(LocalMarkdownCoreRichBlockSlot provides slot, content = content)
}
