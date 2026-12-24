package com.promenar.infinity.ui.renderer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_close
import com.promenar.infinity.resources.code_block_export_png
import com.promenar.infinity.resources.code_block_full_screen
import com.promenar.infinity.resources.mermaid_render_copied
import com.promenar.infinity.resources.mermaid_render_copy_source
import com.promenar.infinity.resources.mermaid_render_hide_source
import com.promenar.infinity.resources.mermaid_render_syntax_error
import com.promenar.infinity.resources.mermaid_render_toggle_source
import com.promenar.infinity.ui.common.FullscreenHeader
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.fullscreenBodyInsets
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Base64
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun MermaidBlock(
    code: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
) {
    val palette = rememberRichContentPalette()
    val exporter = rememberPlatformRichContentExporter()
    val scope = rememberCoroutineScope()
    val exportBackground = MaterialTheme.colorScheme.background.toArgb()
    val repairedCode = remember(code) { repairMermaidSyntax(code) }
    val html = remember(repairedCode, fontSize, palette) {
        buildMermaidHtml(repairedCode, fontSize, palette)
    }
    var renderFailed by remember(repairedCode) { mutableStateOf(repairedCode.isBlank()) }
    var showFullScreen by remember { mutableStateOf(false) }
    var webViewHandle by remember { mutableStateOf<RichContentWebViewHandle?>(null) }

    if (renderFailed) {
        MermaidSyntaxFallbackStrip(
            sourceCode = code,
            modifier = modifier,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.semantics {
            contentDescription = "Diagram: ${repairedCode.take(60)}"
        },
    ) {
        RichContentWebView(
            html = html,
            fontSize = fontSize,
            minHeight = 100,
            maxHeight = 600,
            onHandleCreated = { webViewHandle = it },
            onRenderFailed = { renderFailed = true },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, end = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.Rounded.ZoomIn,
                        contentDescription = stringResource(Res.string.code_block_full_screen),
                        onClick = { showFullScreen = true },
                        size = InfinityIconButtonSize.Compact,
                        tint = scheme.onSurfaceVariant,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = stringResource(Res.string.code_block_export_png),
                        onClick = {
                            val handle = webViewHandle
                            if (handle != null) {
                                scope.launch {
                                    exporter.exportPng(
                                        handle = handle,
                                        filenamePrefix = "infinity_mermaid",
                                        backgroundArgb = exportBackground,
                                        showFeedback = true,
                                        saveToAppAlbum = true,
                                    )
                                }
                            }
                        },
                        size = InfinityIconButtonSize.Compact,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showFullScreen) {
        MermaidFullScreenDialog(
            html = html,
            fontSize = fontSize,
            onDismiss = { showFullScreen = false },
        )
    }
}

/**
 * 无法自动修复的坏 Mermaid 块零炸弹降级条：
 * 复用全站「光学左渐隐雾带（Optical Veil）」，隐藏无效的放大/导出按钮，
 * 标题与微动作按钮左对齐收于左侧光晕区，支持就地展开查看源码与一键复制。
 */
@Composable
private fun MermaidSyntaxFallbackStrip(
    sourceCode: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val clipboard = LocalClipboardManager.current
    var showSource by remember(sourceCode) { mutableStateOf(false) }
    var copied by remember(sourceCode) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    InfinityOpticalVeilContainer(
        accent = domain.warning,
        modifier = modifier,
        contentPadding = PaddingValues(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(Res.string.mermaid_render_syntax_error),
                style = InfinityTypography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(
                    if (showSource) Res.string.mermaid_render_hide_source else Res.string.mermaid_render_toggle_source,
                ),
                icon = Icons.Rounded.Code,
                tone = InfinityStripActionTone.Secondary,
                onClick = { showSource = !showSource },
            )
            InfinityStripActionButton(
                text = stringResource(
                    if (copied) Res.string.mermaid_render_copied else Res.string.mermaid_render_copy_source,
                ),
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                tone = InfinityStripActionTone.QuietDismiss,
                onClick = {
                    clipboard.setText(AnnotatedString(sourceCode))
                    copied = true
                },
            )
        }
        AnimatedVisibility(
            visible = showSource,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, top = 2.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = sourceCode.trim(),
                        style = InfinityTypography.bodySmall.copy(
                            fontFamily = InfinityMonospace,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MermaidFullScreenDialog(
    html: String,
    fontSize: Int,
    onDismiss: () -> Unit,
) {
    val exporter = rememberPlatformRichContentExporter()
    val scope = rememberCoroutineScope()
    val exportBackground = MaterialTheme.colorScheme.background.toArgb()
    var fullScreenHandle by remember { mutableStateOf<RichContentWebViewHandle?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    InfinityFullscreenDialog(
        onDismissRequest = onDismiss,
        systemBarColor = MaterialTheme.colorScheme.scrim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.95f)),
        ) {
            FullscreenHeader(
                onClose = onDismiss,
                closeLabel = stringResource(Res.string.canvas_close),
                immersive = true,
            ) {
                Spacer(Modifier.weight(1f))
                InfinityIconButton(
                    icon = Icons.Rounded.Download,
                    contentDescription = stringResource(Res.string.code_block_export_png),
                    onClick = {
                        val handle = fullScreenHandle
                        if (handle != null) {
                            scope.launch {
                                exporter.exportPng(
                                    handle = handle,
                                    filenamePrefix = "infinity_mermaid",
                                    backgroundArgb = exportBackground,
                                    showFeedback = true,
                                    saveToAppAlbum = true,
                                )
                            }
                        }
                    },
                    tint = MaterialTheme.infinityDomainColors.overlayContent,
                )
            }
            RichContentWebView(
                html = html,
                fontSize = fontSize,
                minHeight = 200,
                maxHeight = Int.MAX_VALUE,
                onHandleCreated = { fullScreenHandle = it },
                modifier = Modifier
                    .weight(1f).fillMaxWidth().fullscreenBodyInsets()
                    .padding(8.dp)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.5f, 5f)
                            offset = Offset(offset.x + pan.x, offset.y + pan.y)
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        }
    }
}

private fun buildMermaidHtml(
    code: String,
    fontSize: Int,
    palette: RichContentPalette,
): String {
    val encoded = Base64.getEncoder().encodeToString(code.toByteArray(Charsets.UTF_8))
    return """
    <!DOCTYPE html>
    <html data-infinity-async-render="mermaid">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <script src="mermaid/mermaid.min.js"></script>
        <style>
            body { margin: 0; padding: 12px; background: ${palette.background}; color: ${palette.foreground}; font-size: ${fontSize}px; }
            .mermaid { display: flex; justify-content: center; }
            .mermaid svg { max-width: 100%; height: auto; }
            #mermaid-diagram { transition: transform 0.2s; transform-origin: top left; }
            .node rect, .node circle, .node polygon { fill: ${palette.surface} !important; stroke: ${palette.outline} !important; }
            .nodeLabel, .edgeLabel { color: ${palette.foreground} !important; fill: ${palette.foreground} !important; }
            .edgePath .path { stroke: ${palette.outline} !important; }
            .cluster rect { fill: ${palette.codeBackground} !important; stroke: ${palette.outline} !important; }
        </style>
    </head>
    <body>
        <div class="mermaid" id="mermaid-diagram"></div>
        <script>
            (async function() {
                var container = document.getElementById('mermaid-diagram');
                try {
                    var bytes = Uint8Array.from(atob("$encoded"), function(c) { return c.charCodeAt(0); });
                    var diagramCode = new TextDecoder('utf-8').decode(bytes);
                    mermaid.initialize({
                        startOnLoad: false,
                        suppressErrorRendering: true,
                        theme: 'base',
                        themeVariables: {
                            darkMode: ${palette.isDark},
                            background: '${palette.background}',
                            primaryColor: '${palette.primary}',
                            primaryTextColor: '${palette.foreground}',
                            lineColor: '${palette.outline}',
                            secondaryColor: '${palette.surface}',
                            tertiaryColor: '${palette.codeBackground}'
                        }
                    });
                    await mermaid.parse(diagramCode);
                    var rendered = await mermaid.render('mermaid-svg-0', diagramCode);
                    container.innerHTML = rendered.svg;
                    document.documentElement.dataset.infinityRenderState = 'ok';
                } catch (err) {
                    container.innerHTML = '';
                    document.documentElement.dataset.infinityRenderState = 'error';
                    document.documentElement.dataset.infinityRenderError = String((err && err.message) || err || 'Mermaid syntax error');
                }
            })();
        </script>
    </body>
    </html>
    """.trimIndent()
}
