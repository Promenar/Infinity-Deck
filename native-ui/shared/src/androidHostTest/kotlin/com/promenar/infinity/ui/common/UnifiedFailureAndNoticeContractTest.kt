package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 统一失败、警示、建议与状态提示三层视觉架构契约（Obsidian Optical Veil · 光学左渐隐雾带）：
 * - Tier 1 瞬时反馈优先走根级微光胶囊（LocalInfinityNoticeController / InfinityNoticeHost）；
 * - Tier 2 全站 5 大类内联条（InfinityStatusStrip / InfinityInlineFailureStrip / 剧场画室提示条 /
 *   草稿预算条 / 启动与冲突警示条）统一复用 InfinityOpticalVeilContainer（左侧 2dp 柔化语义光柱 +
 *   向右渐隐雾带、零封闭外框、零孤立右侧「×」，统一用 6dp 柔角微动作 + 左滑忽略）；
 * - Tier 3 整页错误态统一复用 InfinityEmptyErrorState 与紧凑 InfinityRetryButton；
 * - 消息操作行统一复用 AssistantActionRow 48dp 无底纹 Ghost 图标栅格，禁止在外部前置胶囊按钮与负出血重叠。
 */
class UnifiedFailureAndNoticeContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relativePath").readText()

    @Test
    fun `会话与剧场流内失败条统一使用光学左渐隐雾带与低存在感微动作`() {
        val bubble = source("chat/PipelineBubble.kt")
        assertWithMessage("PipelineBubble").that(bubble).contains("InfinityInlineFailureStrip(")
        assertWithMessage("PipelineBubble").that(bubble).contains("InfinityStripActionButton(")
        assertWithMessage("PipelineBubble").that(bubble).doesNotContain("errorContainer")

        val theater = source("story/TheaterStageChrome.kt")
        val recoveryBanner = theater.substringAfter("internal fun TheaterRecoveryBanner(")
            .substringBefore("@Composable\nprivate fun TheaterComposerToolControl(")
        assertWithMessage("TheaterStageChrome").that(recoveryBanner).contains("InfinityInlineFailureStrip(")
        assertWithMessage("TheaterStageChrome").that(recoveryBanner).contains("InfinityStripActionButton(")
        assertWithMessage("TheaterStageChrome").that(recoveryBanner).contains("InfinityStripActionTone.QuietDismiss")
        assertWithMessage("TheaterStageChrome").that(recoveryBanner).contains("onSwipeDismiss = onDismiss")
        assertWithMessage("TheaterStageChrome").that(recoveryBanner).doesNotContain("Icons.Rounded.Close")
        assertWithMessage("TheaterStageChrome").that(theater).doesNotContain("errorContainer")
    }

    @Test
    fun `共享状态条与全站内联提示条统一使用光学左渐隐雾带且清除封闭框与孤立关闭图标`() {
        val statusStrip = source("common/InfinityStatusStrip.kt")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).contains("InfinityStripActionTone.QuietDismiss")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("BorderStroke(")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("Icons.Rounded.Close")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("errorContainer")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("warningContainer")

        val disclosure = source("common/InfinityDisclosureRow.kt")
        assertWithMessage("InfinityDisclosureRow").that(disclosure).contains("InfinityButtonSize.Compact")
        assertWithMessage("InfinityDisclosureRow").that(disclosure).doesNotContain("InfinityPillButton(")

        val inlineFailure = source("common/InfinityInlineFailureStrip.kt")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityOpticalVeilContainer(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("Brush.horizontalGradient(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("enum class InfinityStripActionTone")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityInlineFailureStrip(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityStripActionButton(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityEmptyErrorState(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).doesNotContain("Icons.Rounded.Close")

        val studioUi = source("story/TheaterStudioStageUi.kt")
        val studioStrips = studioUi.substringAfter("private fun StageWaitingApprovalStrip(")
            .substringBefore("internal fun TheaterGenerateMediaSheet(")
        assertWithMessage("TheaterStudioStageUi strips").that(studioStrips).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("TheaterStudioStageUi strips").that(studioStrips).contains("InfinityStripActionTone.QuietDismiss")
        assertWithMessage("TheaterStudioStageUi strips").that(studioStrips).doesNotContain("BorderStroke(")
        assertWithMessage("TheaterStudioStageUi strips").that(studioStrips).doesNotContain("Icons.Rounded.Close")

        val chatScreen = source("chat/ChatScreen.kt")
        val budgetBar = chatScreen.substringAfter("private fun DraftBudgetNoticeBar(")
            .substringBefore("internal fun draftDocumentSaveFailureText(")
        assertWithMessage("DraftBudgetNoticeBar").that(budgetBar).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("DraftBudgetNoticeBar").that(budgetBar).doesNotContain("BorderStroke(")

        val startupUi = source("startup/StartupIssuesUi.kt")
        val startupNotice = startupUi.substringAfter("internal fun StartupNotice(")
            .substringBefore("private fun StartupIconBadge(")
        assertWithMessage("StartupNotice").that(startupNotice).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("StartupNotice").that(startupNotice).doesNotContain(".border(")

        val conflictViews = source("hub/AgentEditConflictViews.kt")
        val conflictBanner = conflictViews.substringAfter("internal fun AgentConflictBanner(")
            .substringBefore("internal fun AgentFieldConflictBanner(")
        assertWithMessage("AgentConflictBanner").that(conflictBanner).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("AgentConflictBanner").that(conflictBanner).doesNotContain("BorderStroke(")

        val tokenUsage = source("settings/TokenUsageScreen.kt")
        val tokenBanner = tokenUsage.substringAfter("private fun TokenUsageErrorBanner(")
            .substringBefore("private fun GlobalStatsCard(")
        assertWithMessage("TokenUsageErrorBanner").that(tokenBanner).contains("InfinityOpticalVeilContainer(")
        assertWithMessage("TokenUsageErrorBanner").that(tokenBanner).contains("InfinityStripActionButton(")
    }

    @Test
    fun `剧场消息操作行收归统一无底纹图标栅格且戏外私聊隐藏行内绘制入口`() {
        val pipeline = source("chat/PipelineBubble.kt")
        val actionRow = pipeline.substringAfter("internal fun AssistantActionRow(")
            .substringBefore("private class StatsAnchorHolder")
        assertWithMessage("AssistantActionRow").that(actionRow).contains("onVisualize: (() -> Unit)? = null")
        assertWithMessage("AssistantActionRow").that(actionRow).contains("THEATER_ASSISTANT_VISUALIZE")

        val timeline = source("story/TheaterStageTimeline.kt")
        assertWithMessage("TheaterStageTimeline").that(timeline).contains("onVisualize = onRequestDrawMedia")
        assertWithMessage("TheaterStageTimeline").that(timeline).contains("val inlineDrawMedia = onRequestDrawMedia.takeUnless { isGm && isPrivate }")
        assertWithMessage("TheaterStageTimeline").that(timeline).contains("onVisualize = inlineDrawMedia")
        assertWithMessage("TheaterStageTimeline").that(timeline).doesNotContain("text = drawMediaLabel,\n                                        icon = Icons.Rounded.AutoAwesome")
        assertWithMessage("TheaterStageTimeline").that(timeline).doesNotContain("text = drawMediaLabel,\n                                            icon = Icons.Rounded.AutoAwesome")
    }

    @Test
    fun `全站非录音状态横幅已清除高饱和实底错误与警示色块`() {
        listOf(
            "chat/BranchViews.kt",
            "chat/SecretInputCard.kt",
            "files/FileTextEditorDialog.kt",
            "files/FileManagerPreview.kt",
            "workspace/WorkspaceSwitchStatus.kt",
            "library/LibraryPagesContent.kt",
            "library/SftpMountSheet.kt",
            "library/RemoteTransferManagerScreen.kt",
            "chat/components/ExternalFoldersPanel.kt",
            "rag/RagSearchResults.kt",
            "rag/components/IndexingProgressBar.kt",
            "rag/KnowledgeGraphScreen.kt",
            "rag/KnowledgeDebugSettingsScreen.kt",
            "linux/files/LinuxFilesComponents.kt",
            "linux/output/CommandOutputScreen.kt",
            "linux/settings/LinuxEnvironmentScreen.kt",
            "settings/ProxySettingsScreen.kt",
            "ssh/SshTerminalScreen.kt",
            "hub/AgentEditScreen.kt",
            "hub/AgentEditConflictViews.kt",
            "rag/DocEditorScreen.kt",
            "keychain/KeychainDetailScreen.kt",
            "production/ProductionShotPlanning.kt",
            "production/ProductionManagement.kt",
            "sync/RealtimeLanSyncComponents.kt",
        ).forEach { file ->
            val text = source(file)
            assertWithMessage("$file errorContainer").that(text).doesNotContain("errorContainer")
            assertWithMessage("$file warningContainer").that(text).doesNotContain("warningContainer")
        }
    }

    @Test
    fun `全站瞬时反馈已收敛至统一微光胶囊控制器`() {
        listOf(
            "hub/AgentHubScreen.kt",
            "hub/AgentEditScreen.kt",
            "rag/DocEditorScreen.kt",
            "chat/components/RagDetailsSheet.kt",
            "memory/LongTermMemoryScreen.kt",
            "files/FileManagerPane.kt",
            "avatar/AvatarEditorScreen.kt",
            "linux/settings/LinuxEnvironmentScreen.kt",
            "linux/settings/LinuxPackagesScreen.kt",
            "settings/ProxySettingsScreen.kt",
            "settings/TailscaleSettingsScreen.kt",
            "settings/TermuxSettingsScreen.kt",
            "skills/store/SkillStoreScreen.kt",
            "keychain/KeychainListScreen.kt",
            "keychain/KeychainDetailScreen.kt",
            "keychain/KeychainEditorScreen.kt",
            "keychain/KeychainSshKeyScreen.kt",
            "media/WorkspaceMediaViewer.kt",
            "chat/PipelineBubbleAndroid.kt",
            "chat/ChatScreenAndroid.kt",
            "keychain/KeychainListScreenAndroid.kt",
            "media/MediaActionsUiAndroid.kt",
            "canvas/FileArtifactViewerAndroid.kt",
            "canvas/CanvasSessionHostAndroid.kt",
            "hub/UserSettingsHomeScreenAndroid.kt",
            "settings/WallpaperSettingsScreenAndroid.kt",
        ).forEach { file ->
            val text = source(file)
            assertWithMessage("$file notice controller").that(text).contains("InfinityNotice")
        }
    }
}
