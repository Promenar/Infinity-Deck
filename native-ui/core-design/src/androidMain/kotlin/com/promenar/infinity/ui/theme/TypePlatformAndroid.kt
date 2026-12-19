package com.promenar.infinity.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.core.content.res.ResourcesCompat
import com.promenar.infinity.core.design.R

actual val InfinityMonospace: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono_nl_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_nl_bold, FontWeight.Bold),
)

actual val InfinityAvatarSymbolsFont: FontFamily = FontFamily(
    Font(R.font.infinity_avatar_symbols, FontWeight.Normal),
)

actual val InfinityUiLineBreak: LineBreak = LineBreak(
    strategy = LineBreak.Strategy.HighQuality,
    // 严格 CJK 规则：问号、句号、右引号等不得出现在行首（Heading 预设为 Loose，会放宽避头点）。
    strictness = LineBreak.Strictness.Strict,
    wordBreak = LineBreak.WordBreak.Default,
)

/** View 与 Paint 绘制（终端渲染器、文字墨迹测量）使用的同一字体；粗体由渲染器合成。 */
fun infinityMonospaceTypeface(context: Context): Typeface =
    ResourcesCompat.getFont(context, R.font.jetbrains_mono_nl_regular) ?: Typeface.MONOSPACE
