package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.layout.safeDrawingPadding
import com.promenar.infinity.ui.common.mobileFullscreenExitPadding
import com.promenar.infinity.ui.common.FullscreenExitButton
import com.promenar.infinity.platform.LocalPlatformCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_close
import com.promenar.infinity.resources.code_block_export_png
import com.promenar.infinity.resources.code_block_full_screen
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Base64
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.stringResource

@Composable
fun EChartsBlock(
    optionJson: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 13,
) {
    val palette = rememberRichContentPalette()
    val exporter = rememberPlatformRichContentExporter()
    val scope = rememberCoroutineScope()
    var showFullScreen by remember { mutableStateOf(false) }
    var webViewHandle by remember { mutableStateOf<RichContentWebViewHandle?>(null) }
    val html = remember(optionJson, fontSize, palette) {
        buildEChartsHtml(optionJson, fullScreen = false, fontSize = fontSize, palette = palette)
    }
    val fullScreenHtml = remember(optionJson, fontSize, palette) {
        buildEChartsHtml(optionJson, fullScreen = true, fontSize = fontSize, palette = palette)
    }

    Column(modifier = modifier.semantics { contentDescription = "Interactive chart" }) {
        RichContentWebView(
            html = html,
            fontSize = fontSize,
            minHeight = 200,
            maxHeight = 500,
            onHandleCreated = { webViewHandle = it },
            modifier = Modifier
                .fillMaxWidth()
                .clip(InfinityShapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = Icons.Rounded.Fullscreen,
                contentDescription = stringResource(Res.string.code_block_full_screen),
                onClick = { showFullScreen = true },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InfinityIconButton(
                icon = Icons.Rounded.TableChart,
                contentDescription = "Export CSV",
                onClick = {
                    val csv = extractEChartsCsv(optionJson)
                    if (csv.isNotBlank()) {
                        scope.launch { exporter.exportCsv(csv, "Export CSV") }
                    }
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                filenamePrefix = "echarts",
                                backgroundArgb = 0,
                                showFeedback = false,
                                saveToAppAlbum = false,
                            )
                        }
                    }
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showFullScreen) {
        InfinityFullscreenDialog(
            onDismissRequest = { showFullScreen = false },
            systemBarColor = MaterialTheme.colorScheme.scrim,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.95f)),
            ) {
                RichContentWebView(
                    html = fullScreenHtml,
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    fontSize = fontSize,
                    minHeight = 40,
                    maxHeight = Int.MAX_VALUE,
                )
                val desktop = LocalPlatformCapabilities.current.isDesktop
                FullscreenExitButton(
                    onClick = { showFullScreen = false },
                    contentDescription = stringResource(Res.string.canvas_close),
                    modifier = if (desktop) Modifier.align(Alignment.TopEnd).padding(8.dp)
                        else Modifier.align(Alignment.TopStart).mobileFullscreenExitPadding(),
                )
            }
        }
    }
}

private fun buildEChartsHtml(
    optionJson: String,
    fullScreen: Boolean,
    fontSize: Int = 13,
    palette: RichContentPalette,
): String {
    val encoded = Base64.getEncoder().encodeToString(optionJson.toByteArray(Charsets.UTF_8))
    val height = if (fullScreen) "100vh" else "350px"
    return """
    <!DOCTYPE html>
    <html>
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <script src="echarts/echarts.min.js"></script>
        <style>
            body { margin: 0; padding: 0; background: ${palette.background}; color: ${palette.foreground}; font-size: ${fontSize}px; }
            #chart { width: 100%; height: $height; }
        </style>
    </head>
    <body>
        <div id="chart"></div>
        <script>
            try {
                var chart = echarts.init(
                    document.getElementById('chart'),
                    ${if (palette.isDark) "'dark'" else "null"}
                );
                var bytes = Uint8Array.from(atob("$encoded"), function(c) { return c.charCodeAt(0); });
                var raw = new TextDecoder('utf-8').decode(bytes);
                var option = JSON.parse(raw);
                option.backgroundColor = '${palette.background}';
                option.color = option.color || ['${palette.primary}'];
                option.textStyle = option.textStyle || {};
                option.textStyle.fontSize = $fontSize;
                option.textStyle.color = option.textStyle.color || '${palette.foreground}';
                option.tooltip = option.tooltip || {};
                option.tooltip.backgroundColor = option.tooltip.backgroundColor || '${palette.surface}';
                option.tooltip.borderColor = option.tooltip.borderColor || '${palette.outline}';
                option.tooltip.textStyle = option.tooltip.textStyle || {};
                option.tooltip.textStyle.color = option.tooltip.textStyle.color || '${palette.foreground}';
                option.toolbox = { show: false };
                option.dataZoom = [{ type: 'inside' }, {
                    type: 'slider',
                    borderColor: '${palette.outline}',
                    backgroundColor: '${palette.codeBackground}',
                    textStyle: { color: '${palette.foreground}' }
                }];
                chart.setOption(option);
                window.addEventListener('resize', function() { chart.resize(); });
            } catch(e) {
                document.getElementById('chart').innerHTML =
                    '<p style="color:${palette.error};font-size:${fontSize}px;">ECharts Error: ' + e.message + '</p>';
            }
        </script>
    </body>
    </html>
    """.trimIndent()
}

internal fun extractEChartsCsv(optionJson: String): String = buildString {
    try {
        val option = Json.parseToJsonElement(optionJson).jsonObject
        val series = option["series"]?.jsonArray ?: return@buildString
        series.forEach { s ->
            val data = s.jsonObject["data"]?.jsonArray ?: return@forEach
            data.forEach { point ->
                val line = when (point) {
                    is JsonArray -> point.joinToString(",") { it.jsonPrimitive.content }
                    else -> point.jsonPrimitive.content
                }
                appendLine(line)
            }
        }
    } catch (_: Exception) {
        return ""
    }
}
