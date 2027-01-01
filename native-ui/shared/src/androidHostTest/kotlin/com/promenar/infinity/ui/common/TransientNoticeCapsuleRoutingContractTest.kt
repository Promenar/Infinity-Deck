package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 方案 A 契约回归：确保五处一次性操作反馈在具备全局通知宿主时全部路由至顶部悬浮胶囊、
 * 零页面高度侵入，且在无宿主预览/独立弹窗窗口中保留安全兜底。
 */
class TransientNoticeCapsuleRoutingContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun readSource(relative: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relative").readText()

    @Test
    fun `模型管理页同步反馈与规格库完成提示均接入全局悬浮胶囊且保留空列表错误态`() {
        val source = readSource("settings/ProviderModelsScreen.kt")
        val content = source.substringAfter("internal fun ProviderModelsScreenContent(")
            .substringBefore("private fun ProviderModelsListPage(")
        val listPage = source.substringAfter("private fun ProviderModelsListPage(")
            .substringBefore("internal fun ProviderModelsTopActions(")

        assertThat(content).contains("val globalNotice = LocalInfinityNoticeController.current")
        assertThat(content).contains("globalNotice.show(InfinityNoticeSeverity.SUCCESS, message, source = InfinityNoticeSource.MODEL)")
        assertThat(content).contains("if (globalNotice == null)")

        assertThat(listPage).contains("val globalNotice = LocalInfinityNoticeController.current")
        assertThat(listPage).contains("host.showStatus(active.severity.statusKind(), message, source = InfinityNoticeSource.MODEL)")
        assertThat(listPage).contains("reducedState != ProviderModelsListState.Error")
        assertThat(listPage).contains("if (globalNotice == null && effectiveSyncNotice != null)")
    }

    @Test
    fun `模型编辑页测速仅在状态跃迁后发往顶部悬浮胶囊且无宿主时退回内联条`() {
        val source = readSource("settings/ModelEditorScreen.kt")
        assertThat(source).contains("var lastObservedTestState by remember(model.id) { mutableStateOf(testState) }")
        assertThat(source).contains("if (previous == testState) return@LaunchedEffect")
        val success = source.substringAfter("is ModelTestState.Success -> {").substringBefore("is ModelTestState.Error ->")
        assertThat(success).contains("host.history.recover(InfinityNoticeSource.MODEL, model.id)")
        assertThat(success).contains("host.show(InfinityNoticeSeverity.SUCCESS, text, source = InfinityNoticeSource.MODEL, eventId = model.id)")
        assertThat(source.substringAfter("is ModelTestState.Error -> host.show(").substringBefore(")"))
            .contains("InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.MODEL, eventId = model.id")
        assertThat(source).contains("if (noticeHost == null)")
    }

    @Test
    fun `提供商表单底栏测试与保存失败终态改走顶部悬浮胶囊并保持测试按钮独立加载态`() {
        val source = readSource("settings/ProviderFormScreen.kt")
        val route = source.substringBefore("fun ProviderFormContent(")
        val actions = source.substringAfter("private fun ProviderFormActionsSection(")
            .substringBefore("private fun ProviderFormNotice(")

        assertThat(route).contains("val routeGlobalNotice = LocalInfinityNoticeController.current")
        assertThat(route).contains("host.showStatus(kind, message, source = InfinityNoticeSource.MODEL)")
        assertThat(actions).contains("val globalNotice = LocalInfinityNoticeController.current")
        assertThat(actions).contains("state.connectionTestState == ProviderConnectionTestState.Testing")
        assertThat(actions).contains("if (globalNotice == null)")
        assertThat(actions).contains("InfinityStatusStrip(")
    }

    @Test
    fun `空制作面板与 Linux 文件页一次性提示均接入顶部悬浮胶囊且目录选择弹窗内保留内联兜底`() {
        val production = readSource("production/ProductionPanel.kt")
            .substringAfter("fun ProductionPanelEmpty(")
            .substringBefore("internal sealed interface ProductionPage")
        assertThat(production).contains("val globalNotice = LocalInfinityNoticeController.current")
        assertThat(production).contains("host.show(InfinityNoticeSeverity.ERROR, active, source = InfinityNoticeSource.STUDIO)")
        assertThat(production).contains("if (globalNotice == null && !error.isNullOrBlank())")

        val linux = readSource("linux/files/LinuxFilesScreen.kt")
        assertThat(linux).contains("LinuxFilesMessages(state, actions, allowGlobalNotice = picker == null)")
        val messages = linux.substringAfter("private fun LinuxFilesMessages(")
            .substringBefore("private fun LinuxEntriesList(")
        assertThat(messages).contains("val globalNotice = if (allowGlobalNotice) LocalInfinityNoticeController.current else null")
        assertThat(messages).contains("if (globalNotice != null) return")
    }

    @Test
    fun `宽屏设置双栏向全局悬浮通知上报右列起始避让确保胶囊在详情列居中`() {
        val twoPane = readSource("settings/SettingsTwoPane.kt")
        assertThat(twoPane).contains("ReportInfinityNoticeHorizontalClearance(")
        assertThat(twoPane).contains("coordinates.positionInRoot().x")
    }

    @Test
    fun `悬浮胶囊按内容紧凑收束且光晕高光层铺满整个胶囊不留右缘暗缝`() {
        val host = readSource("common/InfinityNoticeHost.kt")
        val capsule = host.substringAfter("private fun InfinityNoticeCapsule(")
        assertThat(host).contains("modifier = Modifier.widthIn(max = maxCapsuleWidth)")
        assertThat(capsule).contains(".matchParentSize()\n                    .drawWithCache")
        assertThat(capsule).contains("Modifier.weight(1f, fill = message.action != null)")
        assertThat(capsule).contains("InfinityMarqueeLine(")
        assertThat(capsule).doesNotContain("maxLines = 2")
    }

    @Test
    fun `会话页保密回执、上下文压缩终态、异步交互确认与零散轻提示统一走顶部悬浮胶囊不再钉底`() {
        val secretIo = readSource("chat/ChatSecretIo.kt")
        val secretGrouping = secretIo.substringAfter("internal fun secretItemsByGroup(")
        assertThat(secretGrouping).doesNotContain("groupMessageIds.lastIndex")
        assertThat(secretIo).contains("val settledReceipts: SharedFlow<SecretInputReceipt>")

        val chatScreen = readSource("chat/ChatScreen.kt")
        assertThat(chatScreen).doesNotContain("secrets.receipts.filterNot")
        assertThat(chatScreen).doesNotContain("secrets.cards.filterNot")
        assertThat(chatScreen).contains("val showCompressionFeedback = compressionState.isCompressing ||")
        assertThat(chatScreen).contains("globalNotice == null")
        assertThat(chatScreen).contains("globalNotice.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.INFO, selectModelHintText, source = InfinityNoticeSource.CHAT)")
        assertThat(chatScreen).contains("latestGlobalNotice?.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.INFO, quoteSourceMissing, source = InfinityNoticeSource.CHAT)")

        val chatRoute = readSource("chat/ChatRoute.kt")
        val chatRouteAndroid = readSource("chat/ChatRouteAndroid.kt")
        assertThat(chatRoute).contains("chatViewModel.secretInputNoticeEvents.collect")
        assertThat(chatRoute).contains("chatViewModel.asyncInteractiveNotices.collect")
        assertThat(chatRoute).contains("chatViewModel.dismissCompressionResult()")
        assertThat(chatRoute).contains("showNotice(InfinityNoticeSeverity.ERROR, errorMessage, null, null, null)")
        assertThat(chatRouteAndroid).contains("showError(runModeSwitchFailed)")

        val inlineComponents = readSource("chat/ChatInlineComponents.kt")
        assertThat(inlineComponents).contains("task.status == PostProcessStatus.DONE || task.status == PostProcessStatus.ERROR")

        val sessionSettings = readSource("chat/SessionSettingsSheet.kt")
        val sessionSettingsAndroid = readSource("chat/SessionSettingsSheetAndroid.kt")
        assertThat(sessionSettings).contains("InfinityNoticeHost(")
        assertThat(sessionSettingsAndroid).contains("localNotice?.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.CHAT)")

        val externalFolders = readSource("chat/components/ExternalFoldersPanel.kt")
        assertThat(externalFolders).contains("InfinityNoticeHost(")
        assertThat(externalFolders).contains("if (localNotice == null)")
    }
}
