package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.sharedPackageRoots
import org.junit.Test

/**
 * 标签与选项不再平铺换行：数量会增长的筛选用分段滑块或摘要行加面板，只读数据标签单行横向滚动，
 * 按钮组放不下时整组竖排。流式换行只保留给数量固定且只在极窄屏才换行的状态徽标、色条图例与对齐网格。
 */
class TagWrapContractTest {
    private val uiSourceRoots = sharedPackageRoots(findNativeUiRoot(), "ui")

    /** 允许保留流式换行的文件：每处只有 1–4 个固定徽标或图例，或是固定列数的对齐网格。 */
    private val allowedFlowRowFiles = setOf(
        // 卡片标题行仅含标题与 1 枚固定异步状态徽标，窄屏大字号下自动折行防挤压。
        "chat/AskUserCard.kt",
        // 命令标题与风险提示共两组，长标题时必须保留完整风险标签。
        "chat/ChatInlineComponents.kt",
        "chat/BranchViews.kt",
        // 任务日志弹窗副标题仅含状态、执行器、结束时间、耗时与范围 4–5 项固定元信息，窄屏大字号下自动折行防挤压。
        "chat/components/BackgroundJobLogDialog.kt",
        "common/CacheSegmentBar.kt",
        // 窄屏下仅允许固定的图表标题与总量、命中率与覆盖率、输入输出与命中图例折行。
        "library/LibraryWeekChart.kt",
        "settings/TokenUsageOverview.kt",
        "settings/TokenUsageTrend.kt",
        // 光学左渐隐雾带底栏仅含 1–4 项固定微动作按钮（如生成/微调/暂不、重试/详情/忽略），极窄屏与大字号下自动折行防挤压。
        "common/InfinityInlineFailureStrip.kt",
        "common/params/SamplingParamsEditor.kt",
        "linux/output/CommandOutputScreen.kt",
        "linux/settings/LinuxManageContent.kt",
        // 场头卡片仅含「场号 · 编号」与当前审核状态 2 枚固定徽标，窄屏大字号下自动折行防挤压。
        "production/ProductionManagement.kt",
        "settings/AgentSkillsSection.kt",
        // 模型编辑页仅含 9 项固定枚举类型（两行全可见防横向裁切）与至多 9 项固定能力微标摘要。
        "settings/ModelEditorScreen.kt",
        // 模型思考控制「可选档位」仅含至多 6 项固定枚举强度微标摘要，窄屏大字号下自动折行防裁切。
        "settings/ModelReasoningSettings.kt",
        // 提供商下拉预设行与已选摘要行仅含品牌名与至多 2 枚固定权益微标，窄屏大字号下自动折行防挤压。
        "settings/ProviderFormScreen.kt",
        // 内置代理状态卡仅含状态标题与至多 2 枚固定模式/计数徽标，窄屏大字号下自动折行防挤压。
        "settings/ProxySettingsScreen.kt",
        "settings/TailscalePeerPath.kt",
        "settings/ThemeScreen.kt",
        // 字段编辑器「可见范围」仅含 1–4 项固定权限枚举，两行全可见防窄屏大字号横向裁切。
        "story/TheaterStateBoardComponents.kt",
        // 跨设备同步配对确认卡仅含 1–5 项固定分层替换摘要微标，防窄屏大字号横向裁切。
        "sync/CrossDeviceSyncScreen.kt",
        // 新手引导下拉预设行与已选摘要行复用同等至多 2 枚固定权益微标。
        "welcome/OnboardingProviderStep.kt",
        "workspace/AgentReachSheet.kt",
        "workspace/WorkspaceKindTags.kt",
        "workspace/WorkspaceSwitchStatus.kt",
    )

    @Test
    fun `流式换行只出现在约定保留的固定徽标处`() {
        val offenders = uiSourceRoots.flatMap { sourceRoot ->
            sourceRoot.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { it.readText(Charsets.UTF_8).contains("FlowRow(") }
                .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
                .filter { it !in allowedFlowRowFiles }
                .toList()
        }
        assertWithMessage("新增的流式换行，改用分段滑块、摘要行加面板、单行横向滚动或整组竖排按钮").that(offenders).isEmpty()
    }

    @Test
    fun `已移除放不下就换行的选项标签组件`() {
        val users = uiSourceRoots.flatMap { sourceRoot ->
            sourceRoot.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { it.readText(Charsets.UTF_8).contains("InfinityChoiceChips") }
                .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
                .toList()
        }
        assertThat(users).isEmpty()
    }

    @Test
    fun `按钮横排宽度为自然宽度之和加间距`() {
        assertThat(buttonRowWidth(emptyList(), gap = 8)).isEqualTo(0)
        assertThat(buttonRowWidth(listOf(120), gap = 8)).isEqualTo(120)
        assertThat(buttonRowWidth(listOf(120, 90, 100), gap = 8)).isEqualTo(326)
    }

    @Test
    fun `摘要按选项顺序列出已选项，未选时为空`() {
        val choices = listOf(InfinityChoice("a", "视觉"), InfinityChoice("b", "工具"), InfinityChoice("c", "联网"))
        assertThat(selectedChoiceSummary(choices, setOf("c", "a"), "、")).isEqualTo("视觉、联网")
        assertThat(selectedChoiceSummary(choices, emptySet(), "、")).isNull()
        assertThat(selectedChoiceSummary(choices, setOf("x"), "、")).isNull()
    }
}
