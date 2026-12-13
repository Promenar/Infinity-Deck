package com.promenar.infinity.ui.renderer

import androidx.compose.ui.text.PlatformTextStyle

@Suppress("DEPRECATION")
internal actual fun infinityMarkdownPlatformTextStyle(): PlatformTextStyle? =
    PlatformTextStyle(includeFontPadding = false)
