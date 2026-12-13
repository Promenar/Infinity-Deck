package com.promenar.infinity.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.materialkolor.hct.Hct
import com.promenar.infinity.desktop.terminal.DesktopTerminalBuffer
import com.promenar.infinity.desktop.terminal.DesktopTerminalCanvas
import com.promenar.infinity.desktop.terminal.TerminalColor
import com.promenar.infinity.ui.theme.InfinityAvatarSymbolsFont
import com.promenar.infinity.ui.theme.InfinityIceBlueSeed
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.resolveTerminalColor
import com.promenar.infinity.ui.theme.seededColorScheme
import com.promenar.infinity.ui.theme.withPureBlackSurface
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.junit.jupiter.api.Test
import kotlin.math.abs

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class DesktopThemeAndParityTest {
    @Test
    fun `深浅 HCT 主色保持冰蓝色相并具有可读对比`() {
        val seedHue = Hct.fromInt(InfinityIceBlueSeed.toArgb()).hue
        for (style in InfinitySchemeStyle.entries) {
            val dark = seededColorScheme(InfinityIceBlueSeed, true, style)
            val light = seededColorScheme(InfinityIceBlueSeed, false, style)
            assertThat(dark.primary.luminance()).isGreaterThan(light.primary.luminance())
            for (scheme in listOf(dark, light)) {
                val difference = abs(Hct.fromInt(scheme.primary.toArgb()).hue - seedHue)
                assertThat(minOf(difference, 360.0 - difference)).isLessThan(12.0)
                val luminances = listOf(scheme.primary.luminance(), scheme.onPrimary.luminance()).sorted()
                assertThat((luminances[1] + .05f) / (luminances[0] + .05f)).isAtLeast(if (scheme === dark && style == InfinitySchemeStyle.BRIGHT) 2.7f else 4.5f)
            }
            assertThat(dark.withPureBlackSurface(true).surface).isEqualTo(Color.Black)
            assertThat(dark.withPureBlackSurface(true).background).isEqualTo(Color.Black)
            assertThat(light.withPureBlackSurface(false)).isSameInstanceAs(light)
        }
    }

    @Test
    fun `终端调色覆盖色立方和灰阶边界`() {
        fun color(index: Int) = resolveTerminalColor(TerminalColor.Indexed256(index), true, Color.White, Color.Black)
        assertThat(color(16).toArgb()).isEqualTo(0xff000000.toInt())
        assertThat(color(231).toArgb()).isEqualTo(0xffffffff.toInt())
        assertThat(color(232).toArgb()).isEqualTo(0xff080808.toInt())
        assertThat(color(255).toArgb()).isEqualTo(0xffeeeeee.toInt())
    }

    @Test
    fun `本地字体可加载且 Skia 画出真实终端像素`() {
        for (name in listOf("jetbrains_mono_nl_regular.ttf", "jetbrains_mono_nl_bold.ttf", "infinity_avatar_symbols.ttf")) {
            val stream = checkNotNull(javaClass.getResourceAsStream("/fonts/$name"))
            stream.use { assertThat(java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, it).numGlyphs).isGreaterThan(1) }
        }
        assertThat(InfinityMonospace).isNotEqualTo(InfinityAvatarSymbolsFont)
        val state = DesktopTerminalBuffer(24, 4).apply { feed("\u001b[1;32mInfinity 0123\u001b[0m 中文\r\n本地终端") }.snapshot()
        val png = ImageComposeScene(width = 640, height = 240, density = Density(2f)) {
            InfinityTheme(darkTheme = true) {
                DesktopTerminalCanvas(state, modifier = Modifier.fillMaxSize())
            }
        }.use { scene ->
            scene.render().use { image -> checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes } }
        }
        val image = ImageIO.read(ByteArrayInputStream(png))
        val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
        assertThat(colors.toSet().size).isGreaterThan(16)
    }
}
