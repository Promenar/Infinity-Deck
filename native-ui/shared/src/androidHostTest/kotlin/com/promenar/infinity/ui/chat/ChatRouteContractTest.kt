package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class ChatRouteContractTest {
    private val nativeUiRoot = findNativeUiRoot()
    private val chatSource = resolveSharedSource(nativeUiRoot, "ui/chat/ChatScreen.kt")
    private val routeSource = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRoute.kt")
    private val routeAndroidSource = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRouteAndroid.kt")
    private val keepScreenOnAndroidSource = resolveSharedSource(nativeUiRoot, "platform/PlatformUiEffectsAndroid.kt")
    private val navSource = resolveSharedSource(nativeUiRoot, "navigation/NavGraphAndroid.kt")
    private val navDestinationsSource = resolveSharedSource(nativeUiRoot, "navigation/NavGraph.kt")
    private val pipelineSource = resolveSharedSource(nativeUiRoot, "ui/chat/PipelineBubble.kt")

    @Test
    fun `route owns injected dependencies and content does not resolve application or view model`() {
        val source = routeSource.readText()
        val androidSource = routeAndroidSource.readText()
        val content = chatSource.readText().substringAfter("fun ChatScreenContent(")

        assertThat(androidSource).contains("data class ChatRouteDependencies")
        assertThat(androidSource).contains("fun ChatRoute(")
        assertThat(androidSource).contains("SharedChatRoute(")
        assertThat(source).contains("class ChatRouteHost(")
        assertThat(source).contains("fun SharedChatRoute(")
        assertThat(content).doesNotContain("viewModel(")
        assertThat(content).doesNotContain("InfinityApplication")
        assertThat(content).doesNotContain("rememberLauncherForActivityResult")
        assertThat(content).doesNotContain("copyToClipboard(")
    }

    @Test
    fun `session settings receives the route view model instance`() {
        val source = resolveSharedSource(nativeUiRoot, "ui/chat/SessionSettingsSheet.kt").readText()

        assertThat(source).contains("chatViewModel: ChatViewModel")
        assertThat(source.substringAfter("fun SessionSettingsSheet(")).doesNotContain(
            "ChatViewModel.factory",
        )
    }

    @Test
    fun `chat destination is injectable without mutable registry`() {
        val source = navSource.readText()

        assertThat(source).contains("chatDestination: ChatDestination")
        assertThat(source).contains("chatDestination(")
        assertThat(source).contains("onNavigateToSession")
        assertThat(source).doesNotContain("ChatDestinationRegistry")
        assertThat(navDestinationsSource.readText()).doesNotContain("ChatDestinationRegistry")
    }

    @Test
    fun `文档选择与消息分支通过 route 显式接线`() {
        val route = routeSource.readText()
        val routeAndroid = routeAndroidSource.readText()
        val screen = chatSource.readText()
        val pipeline = pipelineSource.readText()

        assertThat(routeAndroid).contains("ActivityResultContracts.OpenMultipleDocuments()")
        assertThat(route).contains("host.rememberDocumentPicker")
        assertThat(route).contains("chatViewModel.importFullContextDocuments(pickedUris)")
        assertThat(route).contains("onBranchMessage = { messageId ->")
        assertThat(screen).contains("ChatComposerAttachments(")
        assertThat(screen).contains("onRemoveDocument = actions.onRemoveDocument")
        assertThat(screen).contains("onPickDocument = actions.onPickDocuments")
        assertThat(pipeline).contains("MessageDocumentSummary(message.userDocuments.orEmpty())")
        assertThat(pipeline).contains("stringResource(Res.string.chat_action_branch)")
    }

    @Test
    fun `route离开时释放常亮标志且权限流程可跨重建`() {
        val route = routeSource.readText()
        val routeAndroid = routeAndroidSource.readText()
        val keepScreenOnAndroid = keepScreenOnAndroidSource.readText()

        assertThat(route).contains("PlatformKeepScreenOnEffect(uiState.isGenerating)")
        assertThat(keepScreenOnAndroid).contains("DisposableEffect(view, enabled)")
        assertThat(keepScreenOnAndroid).contains("view.keepScreenOn = enabled")
        assertThat(keepScreenOnAndroid).contains("onDispose { view.keepScreenOn = previous }")
        assertThat(routeAndroid).contains("permissionInFlightTaskId by rememberSaveable")
        assertThat(routeAndroid).contains("NotificationPermissionDisposition.WAIT_FOR_SYSTEM_RESULT")
        assertThat(routeAndroid).contains("notificationPermissionResultTaskId(")
    }

    @Test
    fun `overlay和图片使用可保存表示且不保存Uri对象`() {
        val source = routeSource.readText()

        assertThat(source).contains("selectedImageUriStrings by rememberSaveable")
        assertThat(source).contains("activeOverlayToken by rememberSaveable")
        assertThat(source).contains("queuedOverlayToken by rememberSaveable")
        assertThat(source).doesNotContain("selectedImageUris by rememberSaveable")
        assertThat(source).contains("draftConsumptionEpoch by chatViewModel.draftConsumptionEpoch")
        val sendBlock = source.substringAfter("onSend = { text, images ->")
            .substringBefore("onStop =")
        assertThat(sendBlock).doesNotContain("selectedImageUriStrings = emptyList()")
    }

    @Test
    fun `route统一构造显示名 map 并注入 screen state`() {
        val route = routeSource.readText()
        val routeAndroid = routeAndroidSource.readText()
        val screen = chatSource.readText()
        val mapConstruction = route
            .substringAfter("val modelDisplayNames = remember(")
            .substringBefore("val snackbarHostState")

        assertThat(route).contains(
            "host.providerManager.providerModels.collectAsStateWithLifecycle()",
        )
        assertThat(routeAndroid).contains("providerManager = ProviderManager.getInstance()")
        assertThat(mapConstruction).contains(
            "providerModels, uiState.session?.modelId, uiState.messages",
        )
        assertThat(mapConstruction).contains("resolveModelDisplayNames(")
        assertThat(mapConstruction).contains("sessionModelId = uiState.session?.modelId")
        assertThat(mapConstruction).contains(
            "messageModelIds = uiState.messages.map { it.modelId }",
        )
        val screenState = route.substringAfter("state = ChatScreenState(")
            .substringBefore("actions = ChatScreenActions(")
        assertThat(screenState).contains("modelDisplayNames = modelDisplayNames")
        assertThat(screen).contains("val modelDisplayNames: Map<String, String> = emptyMap()")
    }

    @Test
    fun `输入区与历史尾注只消费 route 注入的同一显示名 map`() {
        val screen = chatSource.readText()
        val pipeline = pipelineSource.readText()
        val content = screen.substringAfter("fun ChatScreenContent(")
        val pipelineFunction = pipeline.substringAfter("fun PipelineBubble(")
        val pipelineCall = content.substringAfter("PipelineBubble(")
            .substringBefore("if (compressionState.isCompressing")
        val inputModel = content.substringAfter("val modelDisplayName =")
            .substringBefore("if (selectedImageUris.isNotEmpty())")
        val pipelineLookup = pipelineFunction
            .substringAfter("val modelDisplayName = if (lastMsg.modelId.isNullOrBlank())")
            .substringBefore("AssistantActionRow(")
        val compactInputModel = inputModel.replace(Regex("\\s+"), "")
        val compactPipelineLookup = pipelineLookup.replace(Regex("\\s+"), "")

        assertThat(pipelineCall).contains("modelDisplayNames = state.modelDisplayNames")
        assertThat(compactInputModel).contains(
            "uiState.session?.modelId?.let(state.modelDisplayNames::get).orEmpty()",
        )
        assertThat(inputModel).contains("ChatInputBar(")
        assertThat(inputModel).contains("modelName = modelDisplayName")
        assertThat(pipelineFunction).contains(
            "modelDisplayNames: Map<String, String> = emptyMap()",
        )
        assertThat(compactPipelineLookup).contains("modelDisplayNames[lastMsg.modelId]")
        assertThat(compactPipelineLookup).contains(
            "?:lastMsg.modelId.substringAfter(\"::\",lastMsg.modelId)",
        )
        assertThat(content).doesNotContain("findModelSpec(")
        assertThat(content).doesNotContain("resolveModelDisplayName(")
        assertThat(pipelineFunction).doesNotContain("findModelSpec(")
        assertThat(pipelineFunction).doesNotContain("resolveModelDisplayName(")
    }

    @Test
    fun `末轮重生成免二次确认且用户消息编辑与分支通过 route 完整接线`() {
        val route = routeSource.readText()
        val screen = chatSource.readText()
        val pipeline = pipelineSource.readText()

        val regenerateBlock = route
            .substringAfter("onRegenerateMessage = { messageId ->")
            .substringBefore("onRetryLastMessage =")
        assertThat(regenerateBlock).contains("chatViewModel.countSubsequentUserTurns(messageId) > 0")
        assertThat(regenerateBlock).contains("requestOverlay(ChatOverlay.Truncate(messageId))")
        assertThat(regenerateBlock).contains("chatViewModel.regenerateMessage(messageId)")

        assertThat(route).contains("onEditUserMessage = { messageId, payload ->")
        assertThat(route).contains("chatViewModel.editAndRegenerateMessage(")
        assertThat(route).contains("onBranchWithEditMessage = { messageId, payload -> launchBranch(messageId, payload) }")
        assertThat(screen).contains("onEditUserMessage = actions.onEditUserMessage")
        assertThat(screen).contains("onBranchWithEdit = actions.onBranchWithEditMessage")
        assertThat(screen).contains("subsequentUserTurns =")

        assertThat(pipeline).contains("UiTags.CHAT_MESSAGE_EDIT")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_CARD")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_ADD_ATTACHMENT")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_INPUT")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_CANCEL")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_BRANCH")
        assertThat(pipeline).contains("UiTags.CHAT_USER_EDIT_SUBMIT")
        assertThat(pipeline).doesNotContain("chat_edit_subsequent_turns_hint")
    }
}
