package com.promenar.infinity.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineBreak

actual val InfinityMonospace: FontFamily = FontFamily(
    Font("fonts/jetbrains_mono_nl_regular.ttf", FontWeight.Normal),
    Font("fonts/jetbrains_mono_nl_bold.ttf", FontWeight.Bold),
)

actual val InfinityAvatarSymbolsFont: FontFamily = FontFamily(
    Font("fonts/infinity_avatar_symbols.ttf"),
)

// Skia 公开预设换行角色，界面使用 Heading，正文与输入分别使用 Paragraph 和 Simple。
actual val InfinityUiLineBreak: LineBreak = LineBreak.Heading
