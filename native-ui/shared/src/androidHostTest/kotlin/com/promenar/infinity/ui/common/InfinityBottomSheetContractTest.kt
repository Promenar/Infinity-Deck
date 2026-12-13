package com.promenar.infinity.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class InfinityBottomSheetContractTest {

    private val moduleRoot: Path = Path.of(System.getProperty("user.dir") ?: ".").let { root ->
        if (Files.isDirectory(root.resolve("src/androidMain"))) root else root.resolve("shared")
    }

    @Test
    fun `未指定高度策略时按内容高度显示`() {
        // 大内容面板须显式声明 Large；短选择列表默认按内容高度，避免出现大片空白。
        assertThat(INFINITY_BOTTOM_SHEET_DEFAULT_HEIGHT).isEqualTo(InfinitySheetHeight.Content)
    }

    @Test
    fun `取消全屏模式且大上滑面板统一收口为93占比高度`() {
        assertThat(InfinitySheetHeight.entries).containsExactly(
            InfinitySheetHeight.Large,
            InfinitySheetHeight.Content,
        )
        assertThat(INFINITY_LARGE_SHEET_HEIGHT_FRACTION).isWithin(0.0001f).of(0.93f)
        assertThat(INFINITY_CENTERED_SHEET_HEIGHT_FRACTION).isWithin(0.0001f).of(0.88f)
    }

    @Test
    fun `窄屏底部面板高度约束仅施加于内容槽，避免截断ModalBottomSheet外层高度导致顶对齐悬空`() {
        // 典型折叠屏外屏（947dp 高、16dp 底部导航栏、32dp 拖动条）：总表面高度严格等于 93%。
        val contentHeight = infinityNarrowSheetContentHeight(
            windowHeightDp = 947.dp,
            bottomInsetDp = 16.dp,
            dragHandleHeightDp = 32.dp,
        )
        assertThat((contentHeight + 16.dp + 32.dp).value).isWithin(0.05f).of(947f * 0.93f)
        // 极小分屏窗口下保持保底可读高度。
        assertThat(infinityNarrowSheetContentHeight(windowHeightDp = 200.dp, bottomInsetDp = 48.dp)).isEqualTo(160.dp)

        // 契约守卫：ModalBottomSheet(...) 外层 modifier 绝不能携带 fillMaxHeight / heightIn。
        val source = Files.readString(moduleRoot.resolve("src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityBottomSheet.kt"))
        val modalCall = source.substringAfter("ModalBottomSheet(").substringBefore("sheetState = sheetState")
        assertThat(modalCall).doesNotContain("fillMaxHeight(")
        assertThat(modalCall).doesNotContain("heightIn(")
        assertThat(source).contains("infinityNarrowSheetContentHeight(")
    }

    @Test
    fun `宽窗口居中弹窗支持自定义最大宽度且制作选项弹层收窄至440dp`() {
        val sheetSource = Files.readString(moduleRoot.resolve("src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityBottomSheet.kt"))
        assertThat(sheetSource.split("centeredMaxWidth: Dp = 640.dp").size - 1).isEqualTo(3)
        assertThat(sheetSource).contains(".widthIn(max = centeredMaxWidth)")
        assertThat(sheetSource).doesNotContain(".widthIn(max = 640.dp)")
        assertThat(sheetSource).contains("centeredMaxWidth = centeredMaxWidth,")

        val productionDesign = Files.readString(moduleRoot.resolve("src/androidMain/kotlin/com/promenar/infinity/ui/production/ProductionDesign.kt"))
        val choiceSheetBody = productionDesign.substringAfter("internal fun <T> ProductionChoiceSheet(")
        assertThat(choiceSheetBody).contains("centeredMaxWidth = 440.dp")
    }

    @Test
    fun `窄屏高度扣除顶部状态栏留空且ModalBottomSheet仅消费静态底部inset防止锚点振荡`() {
        // 常规竖屏（872dp 高、40dp 状态栏）：7% 留空 61.04dp > 40dp，维持精确 93% 高度。
        val normalHeight = infinityNarrowSheetContentHeight(
            windowHeightDp = 872.dp,
            bottomInsetDp = 16.dp,
            dragHandleHeightDp = 32.dp,
            topInsetDp = 40.dp,
        )
        assertThat((normalHeight + 16.dp + 32.dp).value).isWithin(0.05f).of(872f * 0.93f)

        // 矮屏/横屏（400dp 高、44dp 状态栏）：7% 仅 28dp < 44dp，按状态栏留空保底避免顶撞状态栏。
        val shortHeight = infinityNarrowSheetContentHeight(
            windowHeightDp = 400.dp,
            bottomInsetDp = 16.dp,
            dragHandleHeightDp = 32.dp,
            topInsetDp = 44.dp,
        )
        assertThat((shortHeight + 16.dp + 32.dp + 44.dp).value).isWithin(0.05f).of(400f)

        // 契约守卫：必须显式收口为仅静态底部 inset，切断 consumeWindowInsets(top = offset) 的锚点重算环路。
        val source = Files.readString(moduleRoot.resolve("src/androidMain/kotlin/com/promenar/infinity/ui/common/InfinityBottomSheet.kt"))
        assertThat(source).contains("contentWindowInsets = { BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Bottom) }")
    }

    @Test
    fun `边界嵌套滚动拦截向上残余惯性与未下拉甩动并保留顶部主动下拉关闭`() = runBlocking {
        val connection = SheetBoundaryNestedScrollConnection()

        // 1. 列表滚到底后的快速上滑与残余负向惯性必须被全量吞掉，禁止推给已展开的 ModalBottomSheet。
        assertThat(
            connection.onPostScroll(
                consumed = Offset(0f, -120f),
                available = Offset(0f, -80f),
                source = NestedScrollSource.UserInput,
            ),
        ).isEqualTo(Offset(0f, -80f))
        assertThat(
            connection.onPostFling(
                consumed = Velocity(0f, -1200f),
                available = Velocity(0f, -8000f),
            ),
        ).isEqualTo(Velocity(0f, -8000f))

        // 2. 列表中段向下甩回顶部（未曾由 UserInput 触发向下拉面板）时，触顶残余惯性也应被吞掉避免整面板颠簸。
        assertThat(
            connection.onPostFling(
                consumed = Velocity(0f, 3000f),
                available = Velocity(0f, 4000f),
            ),
        ).isEqualTo(Velocity(0f, 4000f))

        // 3. 在列表顶部由用户主动下拉面板时，位移与随后释放惯性正常放行给 ModalBottomSheet 关闭/回弹。
        assertThat(
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, 48f),
                source = NestedScrollSource.UserInput,
            ),
        ).isEqualTo(Offset.Zero)
        assertThat(
            connection.onPostFling(
                consumed = Velocity.Zero,
                available = Velocity(0f, 1500f),
            ),
        ).isEqualTo(Velocity.Zero)

        // 4. 下拉后再向上滚入列表（consumed.y < 0），状态重置：随后再触底猛甩上滑依然被吞掉。
        assertThat(
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, 24f),
                source = NestedScrollSource.UserInput,
            ),
        ).isEqualTo(Offset.Zero)
        assertThat(
            connection.onPostScroll(
                consumed = Offset(0f, -60f),
                available = Offset(0f, -40f),
                source = NestedScrollSource.UserInput,
            ),
        ).isEqualTo(Offset(0f, -40f))
        assertThat(
            connection.onPostFling(
                consumed = Velocity(0f, -500f),
                available = Velocity(0f, -6000f),
            ),
        ).isEqualTo(Velocity(0f, -6000f))

        // 5. contentDragsSheet = false 使用 NoSheetHandoff 全量吞掉双向残余位移与惯性。
        assertThat(
            NoSheetHandoff.onPostScroll(Offset.Zero, Offset(0f, 60f), NestedScrollSource.UserInput),
        ).isEqualTo(Offset(0f, 60f))
        assertThat(
            NoSheetHandoff.onPostFling(Velocity.Zero, Velocity(0f, 2000f)),
        ).isEqualTo(Velocity(0f, 2000f))
    }
}
