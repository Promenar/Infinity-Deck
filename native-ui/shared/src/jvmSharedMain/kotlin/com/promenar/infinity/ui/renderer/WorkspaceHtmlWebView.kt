package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.promenar.infinity.ui.common.LocalLabSandbox
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import java.io.File

/** 桌面或宿主按需注入的会话主工作区根目录解析器（供 HTML 卡片安全读取会话主工作区媒体）。 */
val LocalWorkspaceHtmlMediaRootResolver = staticCompositionLocalOf<(suspend (String) -> File?)?> { null }

@Composable
internal expect fun rememberPlatformHtmlMediaRootResolver(): (suspend (String) -> File?)?

/** 保留通用富内容的安全门禁与测高逻辑，只为会话 HTML 卡片附加主工作区媒体来源。 */
@Composable
internal fun WorkspaceHtmlWebView(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    minHeight: Int = 40,
    maxHeight: Int = 600,
    onHandleCreated: ((RichContentWebViewHandle) -> Unit)? = null,
) {
    val environment = LocalWorkspaceMedia.current
    val sandboxed = LocalLabSandbox.current
    val platformResolver = rememberPlatformHtmlMediaRootResolver()
    val effectiveResolver = if (sandboxed) null else (LocalWorkspaceHtmlMediaRootResolver.current ?: platformResolver)
    val source = remember(environment?.sessionId, effectiveResolver) {
        val resolver = effectiveResolver
        if (environment == null || resolver == null) null
        else HtmlWorkspaceMediaSource({ resolver(environment.sessionId) })
    }
    // 会话切换时释放旧客户端；池归还流程清除全部绑定，不能复用上个会话的读取能力。
    val preparedHtml = remember(html) { ensureHtmlArtifactDocument(html) }
    key(source) {
        RichContentWebViewInternal(
            html = preparedHtml,
            modifier = modifier,
            fontSize = fontSize,
            minHeight = minHeight,
            maxHeight = maxHeight,
            workspaceMediaSource = source,
            onHandleCreated = onHandleCreated,
        )
    }
}

/**
 * 将独立 HTML 片段（如 `<video>`、`<audio>`、`<img>`、`<div>`）包装为完整 HTML5 文档，
 * 避免被通用安全容器当成纯文本转义显示。
 */
internal fun ensureHtmlArtifactDocument(html: String): String {
    val trimmed = html.trim()
    if (
        trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
        trimmed.contains("<html", ignoreCase = true) ||
        trimmed.contains("<body", ignoreCase = true)
    ) {
        return html
    }
    val videoPreviewScript = if (trimmed.contains("<video", ignoreCase = true)) {
        "<script>(function(){function seekPreview(v){if(!v.poster&&v.currentTime===0&&isFinite(v.duration)&&v.duration>0){try{v.currentTime=Math.min(0.05,v.duration/4);}catch(_){}}}document.querySelectorAll('video').forEach(function(v){if(!v.hasAttribute('preload'))v.preload='metadata';if(v.readyState>=1){seekPreview(v);}else{v.addEventListener('loadedmetadata',function onM(){v.removeEventListener('loadedmetadata',onM);seekPreview(v);});}});})();</script>"
    } else {
        ""
    }
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <style>
                html, body { margin: 0; padding: 6px; box-sizing: border-box; height: auto !important; overflow: hidden; }
                img, video, svg, canvas { max-width: 100%; height: auto; display: block; border-radius: 8px; }
                video { width: 100%; max-height: 560px; min-height: 180px; background: #000; object-fit: contain; }
                audio { width: 100%; display: block; }
            </style>
        </head>
        <body>$html$videoPreviewScript</body>
        </html>
    """.trimIndent()
}
