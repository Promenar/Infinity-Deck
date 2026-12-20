package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 统一失败、警示与轻提示三层视觉架构契约（unified-failure-notice-v1）：
 * - Tier 1 瞬时反馈优先走根级微光胶囊（LocalInfinityNoticeController / InfinityNoticeHost）；
 * - Tier 2 会话/剧场流内失败条统一复用 InfinityInlineFailureStrip + 紧凑圆角 InfinityStripActionButton；
 *   页内状态横幅统一复用克制低饱和底 + 细描边的 InfinityStatusStrip，杜绝高饱和实底 errorContainer/warningContainer 砖块；
 * - Tier 3 整页错误态统一复用 InfinityEmptyErrorState 与紧凑 InfinityRetryButton。
 */
class UnifiedFailureAndNoticeContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relativePath").readText()

    @Test
    fun `会话与剧场流内失败条统一使用紧凑内联失败条而非宽胶囊双按钮卡片`() {
        val bubble = source("chat/PipelineBubble.kt")
        assertWithMessage("PipelineBubble").that(bubble).contains("InfinityInlineFailureStrip(")
        assertWithMessage("PipelineBubble").that(bubble).contains("InfinityStripActionButton(")
        assertWithMessage("PipelineBubble").that(bubble).doesNotContain("errorContainer")

        val theater = source("story/TheaterStageChrome.kt")
        assertWithMessage("TheaterStageChrome").that(theater).contains("InfinityInlineFailureStrip(")
        assertWithMessage("TheaterStageChrome").that(theater).contains("InfinityStripActionButton(")
        assertWithMessage("TheaterStageChrome").that(theater).doesNotContain("errorContainer")
    }

    @Test
    fun `共享状态条与重试按钮保持低饱和克制底色和紧凑尺寸`() {
        val statusStrip = source("common/InfinityStatusStrip.kt")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("errorContainer")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).doesNotContain("warningContainer")
        assertWithMessage("InfinityStatusStrip").that(statusStrip).contains("BorderStroke(0.75.dp")

        val disclosure = source("common/InfinityDisclosureRow.kt")
        assertWithMessage("InfinityDisclosureRow").that(disclosure).contains("InfinityButtonSize.Compact")
        assertWithMessage("InfinityDisclosureRow").that(disclosure).doesNotContain("InfinityPillButton(")

        val inlineFailure = source("common/InfinityInlineFailureStrip.kt")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityInlineFailureStrip(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityStripActionButton(")
        assertWithMessage("InfinityInlineFailureStrip").that(inlineFailure).contains("fun InfinityEmptyErrorState(")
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
