package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_close
import com.promenar.infinity.resources.code_block_export_png
import com.promenar.infinity.resources.code_block_full_screen
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Base64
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
    val html = remember(code, fontSize, palette) {
        buildMermaidHtml(code, fontSize, palette)
    }
    var showFullScreen by remember { mutableStateOf(false) }
    var webViewHandle by remember { mutableStateOf<RichContentWebViewHandle?>(null) }

    Column(
        modifier = modifier.semantics {
            contentDescription = "Diagram: ${code.take(60)}"
        },
    ) {
        RichContentWebView(
            html = html,
            fontSize = fontSize,
            minHeight = 100,
            maxHeight = 600,
            onHandleCreated = { webViewHandle = it },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            InfinityIconButton(
                icon = Icons.Rounded.ZoomIn,
                contentDescription = stringResource(Res.string.code_block_full_screen),
                onClick = { showFullScreen = true },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.95f)),
        ) {
            RichContentWebView(
                html = html,
                fontSize = fontSize,
                minHeight = 200,
                maxHeight = Int.MAX_VALUE,
                onHandleCreated = { fullScreenHandle = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp, start = 8.dp, end = 8.dp, bottom = 8.dp)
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

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            ) {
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
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.canvas_close),
                    onClick = onDismiss,
                    tint = MaterialTheme.infinityDomainColors.overlayContent,
                )
            }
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
    <html>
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
            var bytes = Uint8Array.from(atob("$encoded"), function(c) { return c.charCodeAt(0); });
            var diagramCode = new TextDecoder('utf-8').decode(bytes);
            document.getElementById('mermaid-diagram').textContent = diagramCode;
            mermaid.initialize({
                startOnLoad: true,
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
            mermaid.run();
        </script>
    </body>
    </html>
    """.trimIndent()
}
