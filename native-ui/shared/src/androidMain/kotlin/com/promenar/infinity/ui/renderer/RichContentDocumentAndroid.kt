package com.promenar.infinity.ui.renderer

import android.webkit.WebView

internal fun WebView.loadRichContent(html: String) {
    val client = checkNotNull(webViewClient as? RichContentWebViewClient) { "富内容必须使用安全客户端" }
    client.loadDocument(this, html)
}
