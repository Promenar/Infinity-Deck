package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 视觉宪法 v1.4（§4.4 单行约束、跑马灯与文本溢出四档契约）核心原语契约测试。
 */
class SingleLineAndMarqueeContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, relativePath).readText(Charsets.UTF_8)

    @Test
    fun `T1 跑马灯原语尊重系统移除动画与预览模式，且允许手指拖拽接管`() {
        val src = source("ui/common/InfinitySingleLine.kt")
        assertThat(src).contains("fun InfinityMarqueeLine(")
        assertThat(src).contains("fun InfinityMarqueeText(")
        assertThat(src).contains("rememberAnimationsEnabled()")
        assertThat(src).contains("LocalInspectionMode.current")
        assertThat(src).contains("collectIsDraggedAsState()")
        assertThat(src).contains(".edgeFade(scroll, reversed = false, fadeWidth = fadeWidth)")
        assertThat(src).doesNotContain("basicMarquee(")
    }

    @Test
    fun `T2 设置行与选项行默认严格单行等高，取消窄宽与大字号无限行暗门`() {
        val itemSrc = source("ui/common/InfinitySettingsItem.kt")
        assertThat(itemSrc).contains("singleLineTitle: Boolean = true")
        assertThat(itemSrc).doesNotContain("expandTitle -> Int.MAX_VALUE")
        val segmentsBlock = itemSrc.substringAfter("} else if (segments != null) {").substringBefore("} else if (subtitle != null) {")
        assertThat(segmentsBlock).contains("if (subtitleMaxLines == 1)")
        assertThat(segmentsBlock).contains("InfinityScrollingLine(subtitleModifier.fillMaxWidth())")

        val metaSrc = source("ui/common/InfinityMetaLine.kt")
        assertThat(metaSrc).contains("val singleLine = maxLines == 1")
        assertThat(metaSrc).contains("maxLines = if (singleLine) 1 else Int.MAX_VALUE")
        assertThat(metaSrc).contains("overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip")
        // 禁止以 maxIntrinsicWidth 锁死 fixedWidth，避免含 Emoji/CJK 混排被低估裁切尾字。
        assertThat(metaSrc).doesNotContain("Constraints.fixedWidth(")
        assertThat(metaSrc).contains("if (maxWidth == Constraints.Infinity) Constraints() else Constraints(maxWidth = maxWidth)")

        val optionSrc = source("ui/common/InfinityOptionSheet.kt")
        assertThat(optionSrc).contains("subtitleMaxLines: Int = 1")
        assertThat(optionSrc).contains("titleMaxLines: Int? = null")
        assertThat(optionSrc).contains("Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center)")

        val stepperSrc = source("ui/common/InfinityStepperSetting.kt")
        assertThat(stepperSrc).contains("subtitleMaxLines = 1")
        assertThat(stepperSrc).doesNotContain("subtitleMaxLines = 2")

        val spacingSrc = source("ui/theme/Spacing.kt")
        assertThat(spacingSrc).contains("val RowMultiLineSubtitleHeight = 84.dp")

        val dialogSrc = source("ui/common/InfinityConfirmDialog.kt")
        assertThat(dialogSrc).contains("DialogProperties(usePlatformDefaultWidth = false)")
        assertThat(dialogSrc).contains(".padding(horizontal = if (narrow) 16.dp else 24.dp)")
        assertThat(dialogSrc).contains(".widthIn(max = 396.dp)")

        val choiceCardSrc = source("ui/common/InfinityChoiceOptionCard.kt")
        assertThat(choiceCardSrc).contains("fun InfinityChoiceOptionCard(")
        assertThat(choiceCardSrc).contains("InfinityScrollingLine(")
    }

    @Test
    fun `提供商内置代理与 Tailscale 状态行遵守 T1 焦点单行跑马灯与 10dp 呼吸留白`() {
        val src = source("ui/settings/ProviderApiSourceSection.kt")
        assertThat(src).contains("Box(Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp))")
        assertThat(src).doesNotContain("top = 4.dp, bottom = 4.dp")
        assertThat(src).contains("InfinityMarqueeText(")
        assertThat(src).contains("InfinityMarqueeLine(")
    }

    @Test
    fun `标识符与搜索输入占位原语默认安全省略`() {
        val idSrc = source("ui/common/InfinityIdentifierText.kt")
        assertThat(idSrc).contains("overflow: TextOverflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip")

        val searchSrc = source("ui/common/InfinitySearchBar.kt")
        assertThat(searchSrc).contains("text = placeholder")
        assertThat(searchSrc).contains("overflow = TextOverflow.Ellipsis")

        val fieldRowSrc = source("ui/common/InfinityFieldRow.kt")
        val placeholderBlock = fieldRowSrc.substringAfter("if (value.isEmpty() && placeholder != null)").substringBefore("inner()")
        assertThat(placeholderBlock).contains("maxLines = 1")
        assertThat(placeholderBlock).contains("overflow = TextOverflow.Ellipsis")
    }

    @Test
    fun `模型选择器长模型名溢出自动横向跑马灯，且遵循统一 T1 跑马灯原语`() {
        val pickerRowSrc = source("ui/common/ModelSelectionListItem.kt")
        assertThat(pickerRowSrc).contains("InfinityMarqueeText(")
        assertThat(pickerRowSrc).contains("text = model.displayName")
        assertThat(pickerRowSrc).doesNotContain("basicMarquee(")
    }
}
