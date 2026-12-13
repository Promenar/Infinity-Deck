package com.promenar.infinity.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val InfinitySans = FontFamily.SansSerif

/**
 * 终端、命令输出、代码块与标识符统一使用打包的 JetBrains Mono NL（无连字，SIL OFL 1.1）。
 * 厂商字体主题会替换系统 monospace，导致列宽不齐；CJK 等缺失字形仍回落系统字体。
 */
val InfinityMonospace = FontFamily(
    Font("fonts/jetbrains_mono_nl_regular.ttf", FontWeight.Normal),
    Font("fonts/jetbrains_mono_nl_bold.ttf", FontWeight.Bold),
)

val InfinityAvatarSymbolsFont = FontFamily(Font("fonts/infinity_avatar_symbols.ttf"))

// Skia 公开预设换行角色，界面使用 Heading，正文与输入分别使用 Paragraph 和 Simple。
val InfinityUiLineBreak: LineBreak = LineBreak.Heading
val InfinityReadingLineBreak: LineBreak = LineBreak.Paragraph
val InfinityInputLineBreak: LineBreak = LineBreak.Simple

/** 阅读场景样式：保留字体与行高，仅切换为段落换行策略。 */
fun TextStyle.forReading(): TextStyle = copy(lineBreak = InfinityReadingLineBreak)

/** 输入框样式：保留字体与行高，仅切换为输入换行策略。 */
fun TextStyle.forInput(): TextStyle = copy(lineBreak = InfinityInputLineBreak)

private val MaterialDefaults = Typography()

private fun TextStyle.ui(): TextStyle = copy(lineBreak = InfinityUiLineBreak)

val InfinityTypography = Typography(
    displayLarge = MaterialDefaults.displayLarge.ui(),
    displayMedium = MaterialDefaults.displayMedium.ui(),
    displaySmall = MaterialDefaults.displaySmall.ui(),
    headlineLarge = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 24.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        lineBreak = InfinityUiLineBreak,
    ),
    headlineMedium = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 20.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        lineBreak = InfinityUiLineBreak,
    ),
    headlineSmall = MaterialDefaults.headlineSmall.ui(),
    titleLarge = MaterialDefaults.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal).ui(),
    titleMedium = MaterialDefaults.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium).ui(),
    titleSmall = MaterialDefaults.titleSmall.ui(),
    bodyLarge = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        lineBreak = InfinityUiLineBreak,
    ),
    bodyMedium = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.01.em,
        fontWeight = FontWeight.Normal,
        lineBreak = InfinityUiLineBreak,
    ),
    bodySmall = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        lineBreak = InfinityUiLineBreak,
    ),
    labelLarge = MaterialDefaults.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium).ui(),
    labelMedium = TextStyle(
        fontFamily = InfinitySans,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.02.sp,
        fontWeight = FontWeight.Medium,
        lineBreak = InfinityUiLineBreak,
    ),
    labelSmall = MaterialDefaults.labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium).ui(),
)

val bodyMediumCJK = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 15.sp,
    lineHeight = 26.sp,
    letterSpacing = 0.01.em,
    fontWeight = FontWeight.Normal,
    lineBreak = InfinityReadingLineBreak,
)

@Composable
fun chatTypography(fontSize: Int): Typography {
    val base = fontSize.sp
    // 聊天正文属于阅读场景：正文角色使用段落换行，标签类仍沿用界面换行。
    return InfinityTypography.copy(
        bodyLarge = InfinityTypography.bodyLarge.forReading(),
        bodyMedium = InfinityTypography.bodyMedium.copy(
            fontSize = base,
            lineHeight = (fontSize * 1.5).sp,
            lineBreak = InfinityReadingLineBreak,
        ),
        bodySmall = InfinityTypography.bodySmall.copy(
            fontSize = (fontSize - 1).sp,
            lineHeight = ((fontSize - 1) * 1.4).sp,
            lineBreak = InfinityReadingLineBreak,
        ),
        labelSmall = InfinityTypography.labelSmall.copy(
            fontSize = (fontSize - 2).sp
        ),
        labelMedium = InfinityTypography.labelMedium.copy(
            fontSize = (fontSize - 1).sp
        ),
    )
}

/**
 * 标识符可断点：在 `/` 之后，以及 `- _ . : ? & = @` 后紧跟字母时插入零宽空格，换行只发生在分隔符处；
 * 版本号（如 `3.1`、`v2-5`）内部不插入断点。仅用于显示，不用于复制或比较。
 */
fun String.breakableIdentifier(): String = buildString(length + length / 4) {
    val source = this@breakableIdentifier
    source.forEachIndexed { index, char ->
        append(char)
        val next = source.getOrNull(index + 1)
        if (next != null && (char == '/' || char in IDENTIFIER_BREAK_BEFORE_LETTER && next.isLetter())) {
            append('\u200B')
        }
    }
}

private const val IDENTIFIER_BREAK_BEFORE_LETTER = "-_.:?&=@"
