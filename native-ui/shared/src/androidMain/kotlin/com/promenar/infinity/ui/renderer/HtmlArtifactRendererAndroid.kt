package com.promenar.infinity.ui.renderer

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Android 兼容重载：供 `MarkdownTextAndroid` 直接接收 `android.webkit.WebView`。 */
@Composable
fun HtmlArtifactCard(
    htmlCode: String,
    language: String?,
    fontSize: Int = 13,
    onWebViewCreated: (WebView) -> Unit,
    modifier: Modifier = Modifier,
) {
    HtmlArtifactCard(
        htmlCode = htmlCode,
        language = language,
        fontSize = fontSize,
        onHandleCreated = { handle ->
            (handle.platformView as? WebView)?.let(onWebViewCreated)
        },
        modifier = modifier,
    )
}

internal fun exportHtmlArtifactPng(webView: WebView, context: Context) {
    exportHtmlArtifactPng(webView, context, Color.TRANSPARENT)
}

private fun exportHtmlArtifactPng(
    webView: WebView,
    context: Context,
    backgroundColor: Int,
) {
    if (webView.width <= 0 || webView.height <= 0) return
    val bitmap = Bitmap.createBitmap(
        webView.width,
        webView.height,
        Bitmap.Config.ARGB_8888,
    )
    val canvas = Canvas(bitmap)
    canvas.drawColor(backgroundColor)
    webView.draw(canvas)

    val filename = "html_artifact_${System.currentTimeMillis()}.png"
    val contentValues = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        ?: return

    resolver.openOutputStream(uri)?.use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        contentValues.clear()
        contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, contentValues, null, null)
    }

    bitmap.recycle()
}
