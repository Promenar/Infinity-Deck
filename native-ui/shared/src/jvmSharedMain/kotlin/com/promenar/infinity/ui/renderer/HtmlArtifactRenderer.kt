package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_close
import com.promenar.infinity.resources.code_block_export_png
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val HTML_ARTIFACT_LANGUAGES = setOf("html", "htm", "svg", "xml")

internal fun isHtmlArtifact(language: String?): Boolean =
    language != null && language.lowercase() in HTML_ARTIFACT_LANGUAGES

/**
 * 智能判定 XML/HTML 内容是否为真正有意义的可渲染网页或图形。
 * 防止将 <tool_call> 等普通 XML 代码块误判为 HTML 并渲染大白底。
 */
internal fun isLikelyRenderableHtml(code: String): Boolean {
    val trimmed = code.trim()
    // SVG 图形必然是可渲染的
    if (trimmed.contains("<svg", ignoreCase = true)) return true

    // 典型的 HTML 标记
    val renderableTags = setOf(
        "html", "body", "div", "iframe", "canvas", "table", "form",
        "h1", "h2", "h3", "style", "section", "article", "p", "a",
        "video", "audio", "img", "figure",
    )
    val hasTag = renderableTags.any { tag ->
        trimmed.contains("<$tag", ignoreCase = true) || trimmed.contains("</$tag", ignoreCase = true)
    }

    // 排除工具调用标签
    val isToolCall = trimmed.contains("tool_call", ignoreCase = true) || trimmed.contains("function_call", ignoreCase = true)

    return hasTag && !isToolCall
}

@Composable
fun HtmlArtifactCard(
    htmlCode: String,
    language: String?,
    fontSize: Int = 13,
    onHandleCreated: (RichContentWebViewHandle) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!isHtmlArtifact(language)) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WorkspaceHtmlWebView(
                html = htmlCode,
                fontSize = fontSize,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 60,
                onHandleCreated = onHandleCreated,
            )
        }
    }
}

@Composable
fun HtmlArtifactsPopup(
    htmlCode: String,
    fontSize: Int = 13,
    onDismiss: () -> Unit,
) {
    var handle by remember { mutableStateOf<RichContentWebViewHandle?>(null) }
    val exporter = rememberPlatformRichContentExporter()
    val scope = rememberCoroutineScope()
    val exportBackground = MaterialTheme.colorScheme.background.toArgb()

    InfinityFullscreenDialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "HTML Preview",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = stringResource(Res.string.code_block_export_png),
                        onClick = {
                            val current = handle
                            if (current != null) {
                                scope.launch {
                                    exporter.exportPng(
                                        handle = current,
                                        filenamePrefix = "html_artifact",
                                        backgroundArgb = exportBackground,
                                    )
                                }
                            }
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.canvas_close),
                        onClick = onDismiss,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    WorkspaceHtmlWebView(
                        html = htmlCode,
                        fontSize = fontSize,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 200,
                        maxHeight = 10000,
                        onHandleCreated = { h -> handle = h },
                    )
                }
            }
        }
    }
}
