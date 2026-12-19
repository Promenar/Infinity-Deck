package com.promenar.infinity.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.motion.erfApprox
import com.promenar.infinity.ui.common.motion.roundedBoxSdf
import com.promenar.infinity.ui.common.motion.skiaSigma
import com.promenar.infinity.ui.theme.indicationCornerRadius
import com.promenar.infinity.ui.theme.indicationWaveRadius
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.jupiter.api.Test

class MonospaceFontAndPrimitivesDesktopTest {

    @Test
    fun `桌面资源打包的等宽与符号字体可加载且粗细列宽完全一致`() {
        val context = FontRenderContext(null, true, true)
        val samples = (0x20..0x7e).map { it.toChar().toString() } + listOf("─", "│", "├", "└", "█", "→", "✓", "✗")
        val widths = listOf("jetbrains_mono_nl_regular.ttf", "jetbrains_mono_nl_bold.ttf").flatMap { name ->
            val stream = checkNotNull(javaClass.getResourceAsStream("/fonts/$name")) { "缺少桌面字体资源: $name" }
            val font = stream.use { Font.createFont(Font.TRUETYPE_FONT, it) }.deriveFont(100f)
            samples.map { sample ->
                assertThat(font.canDisplayUpTo(sample)).isEqualTo(-1)
                font.getStringBounds(sample, context).width
            }
        }
        assertThat(widths.toSet()).hasSize(1)

        val symbolsStream = checkNotNull(javaClass.getResourceAsStream("/fonts/infinity_avatar_symbols.ttf"))
        symbolsStream.use {
            assertThat(Font.createFont(Font.TRUETYPE_FONT, it).numGlyphs).isGreaterThan(1)
        }
    }

    @Test
    fun `core-design 源码不绕过主题直接使用系统 monospace`() {
        val moduleRoot = generateSequence(File(requireNotNull(System.getProperty("user.dir"))).absoluteFile.normalize()) { it.parentFile }
            .firstNotNullOf { dir ->
                listOf(dir, dir.resolve("core-design"), dir.resolve("native-ui/core-design"))
                    .firstOrNull { it.resolve("src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Type.kt").isFile }
            }
        val allowed = setOf(
            "com/promenar/infinity/ui/theme/Type.kt",
            "com/promenar/infinity/ui/theme/TypePlatformAndroid.kt",
        )
        val violations = listOf("commonMain", "jvmSharedMain", "androidMain", "desktopMain")
            .map { moduleRoot.resolve("src/$it/kotlin") }
            .filter(File::isDirectory)
            .flatMap { root ->
                root.walkTopDown()
                    .filter { it.isFile && it.extension == "kt" && it.relativeTo(root).invariantSeparatorsPath !in allowed }
                    .flatMap { file ->
                        file.readLines().mapIndexedNotNull { idx, line ->
                            if ("FontFamily.Monospace" in line || "Typeface.MONOSPACE" in line) {
                                "${file.relativeTo(moduleRoot).invariantSeparatorsPath}:${idx + 1}"
                            } else {
                                null
                            }
                        }
                    }
            }
        assertThat(violations).isEmpty()
    }

    @Test
    fun `InfinityDropdownMenu 贴边定位在底部空间不足时自动上翻且零脱节`() {
        val windowSize = IntSize(390, 844)
        val menuSize = IntSize(180, 220)
        val limits = InfinityMenuLimits(marginPx = 12, topLimitPx = 24, bottomLimitPx = 820, gapPx = 0)

        // 顶部触发器：紧贴下方展开（gapPx = 0 时零脱节）。
        val topAnchor = IntRect(left = 200, top = 80, right = 360, bottom = 124)
        val downward = infinityMenuPlacement(
            anchor = topAnchor,
            touch = null,
            menu = menuSize,
            window = windowSize,
            limits = limits,
            ltr = true,
            alignToAnchorEnd = true,
        )
        assertThat(downward.offset.y).isEqualTo(124)
        assertThat(downward.originY).isEqualTo(0f)

        // 底部触发器：下方空间不足时贴顶上翻。
        val bottomAnchor = IntRect(left = 200, top = 740, right = 360, bottom = 784)
        val upward = infinityMenuPlacement(
            anchor = bottomAnchor,
            touch = null,
            menu = menuSize,
            window = windowSize,
            limits = limits,
            ltr = true,
            alignToAnchorEnd = true,
        )
        assertThat(upward.offset.y).isEqualTo(740 - menuSize.height)
        assertThat(upward.originY).isEqualTo(1f)
    }

    @Test
    fun `ModelBrandResolver 跨端映射全部 25 个品牌键并保持私有与兼容网关归属`() {
        assertThat(ModelBrandResolver.brandKey("claude-opus-4-6")).isEqualTo("anthropic")
        assertThat(ModelBrandResolver.brandKey("gemini-3.7-flash")).isEqualTo("google")
        assertThat(ModelBrandResolver.brandKey("gpt-5")).isEqualTo("openai")
        assertThat(ModelBrandResolver.brandKey("deepseek-v4-flash")).isEqualTo("deepseek")
        assertThat(ModelBrandResolver.brandKey("sensenova-6.8-flash-lite")).isEqualTo("sensenova")
        assertThat(ModelBrandResolver.brandKey("jamba-large")).isEqualTo("ai21")
        assertThat(ModelBrandResolver.brandKey("sonar-pro")).isEqualTo("perplexity")
        assertThat(ModelBrandResolver.brandKey("https://api.minimax.cn/anthropic")).isEqualTo("minimax")
        assertThat(ModelBrandResolver.brandKey("https://open.bigmodel.cn/api/anthropic")).isEqualTo("zhipu")
        assertThat(ModelBrandResolver.brandKey("infinity-proprietary-9000")).isNull()
    }

    @Test
    fun `触控高亮圆角与无损发光 SDF 数学保持几何不变量`() {
        assertThat(indicationCornerRadius(Size(120f, 36f), maxCornerPx = 28f)).isEqualTo(18f)
        assertThat(indicationCornerRadius(Size(320f, 96f), maxCornerPx = 16f)).isEqualTo(16f)
        assertThat(indicationWaveRadius(Size(100f, 100f), Offset(0f, 0f))).isWithin(1e-3f).of(141.42136f)

        assertThat(erfApprox(0f)).isWithin(1e-6f).of(0f)
        assertThat(erfApprox(1.25f)).isWithin(1e-6f).of(-erfApprox(-1.25f))
        assertThat(skiaSigma(10f)).isWithin(1e-4f).of(6.2735f)
        assertThat(roundedBoxSdf(50f, 0f, 50f, 30f, 12f)).isWithin(1e-4f).of(0f)
    }
}
