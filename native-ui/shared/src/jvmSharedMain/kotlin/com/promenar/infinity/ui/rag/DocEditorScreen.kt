@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.rag

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.common_cd_back
import com.promenar.infinity.resources.common_cd_save
import com.promenar.infinity.resources.doc_editor_conflict_description
import com.promenar.infinity.resources.doc_editor_conflict_title
import com.promenar.infinity.resources.doc_editor_copy_full_content
import com.promenar.infinity.resources.doc_editor_copy_local
import com.promenar.infinity.resources.doc_editor_discard_confirm
import com.promenar.infinity.resources.doc_editor_discard_description
import com.promenar.infinity.resources.doc_editor_discard_title
import com.promenar.infinity.resources.doc_editor_document_type
import com.promenar.infinity.resources.doc_editor_editing
import com.promenar.infinity.resources.doc_editor_large_file_read_only_description
import com.promenar.infinity.resources.doc_editor_large_file_read_only_title
import com.promenar.infinity.resources.doc_editor_large_file_status
import com.promenar.infinity.resources.doc_editor_load_failed_title
import com.promenar.infinity.resources.doc_editor_loading
import com.promenar.infinity.resources.doc_editor_missing_after_save_description
import com.promenar.infinity.resources.doc_editor_missing_after_save_title
import com.promenar.infinity.resources.doc_editor_not_found_description
import com.promenar.infinity.resources.doc_editor_not_found_title
import com.promenar.infinity.resources.doc_editor_readonly
import com.promenar.infinity.resources.doc_editor_reload_confirm
import com.promenar.infinity.resources.doc_editor_reload_description
import com.promenar.infinity.resources.doc_editor_reload_latest
import com.promenar.infinity.resources.doc_editor_reload_title
import com.promenar.infinity.resources.doc_editor_retry_load
import com.promenar.infinity.resources.doc_editor_retry_my_title
import com.promenar.infinity.resources.doc_editor_retry_save
import com.promenar.infinity.resources.doc_editor_save_cancelled_description
import com.promenar.infinity.resources.doc_editor_save_failed_description
import com.promenar.infinity.resources.doc_editor_save_failed_title
import com.promenar.infinity.resources.doc_editor_saving
import com.promenar.infinity.resources.doc_editor_saving_back_feedback
import com.promenar.infinity.resources.doc_editor_screen_title
import com.promenar.infinity.resources.doc_editor_title_conflict_description
import com.promenar.infinity.resources.doc_editor_title_conflict_title
import com.promenar.infinity.resources.doc_editor_title_rename_failed
import com.promenar.infinity.resources.doc_editor_unsupported_content_warning
import com.promenar.infinity.resources.doc_editor_use_workspace_title
import com.promenar.infinity.resources.doc_editor_word_char_stats
import com.promenar.infinity.resources.rag_index_retry_hint
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import java.util.Locale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.promenar.infinity.resources.doc_flow_protected
import com.promenar.infinity.resources.doc_flow_updated
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

enum class DocEditorViewMode { EDIT, PREVIEW, SPLIT }

private val DOC_EDITOR_BACK_ICON: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack

enum class DocEditorBackDecision { NavigateBack, ConfirmDiscard, StaySaving }

enum class DocEditorConfirmation { DiscardChanges, ReloadLatest }

enum class DocEditorVisibleState {
    Loading,
    LoadError,
    NotFoundOnLoad,
    Ready,
    Saving,
    SaveError,
    SaveConflict,
    NotFoundAfterSave,
    MetadataOnly,
    PerformanceProtected,
}

data class DocEditorScreenState(
    val editorState: DocEditorUiState,
    val viewMode: DocEditorViewMode = DocEditorViewMode.EDIT,
    val confirmation: DocEditorConfirmation? = null,
)

data class DocEditorScreenActions(
    val onRequestBack: () -> Unit = {},
    val onTitleChange: (String) -> Unit = {},
    val onContentChange: (String) -> Unit = {},
    val onViewModeChange: (DocEditorViewMode) -> Unit = {},
    val onSave: () -> Unit = {},
    val onRetryLoad: () -> Unit = {},
    val onRetrySave: () -> Unit = {},
    val onCopyLocalContent: () -> Unit = {},
    val onRequestReload: () -> Unit = {},
    val onDismissWarning: () -> Unit = {},
    val onDismissConfirmation: () -> Unit = {},
    val onConfirmDiscard: () -> Unit = {},
    val onConfirmReload: () -> Unit = {},
    val onUseWorkspaceTitle: () -> Unit = {},
    val onRetryMyTitle: () -> Unit = {},
    val onRetryPendingIndex: () -> Unit = {},
)

fun docEditorBackDecision(
    isDirty: Boolean,
    phase: DocEditorPhase = DocEditorPhase.Ready,
): DocEditorBackDecision = when {
    phase == DocEditorPhase.Saving -> DocEditorBackDecision.StaySaving
    isDirty -> DocEditorBackDecision.ConfirmDiscard
    else -> DocEditorBackDecision.NavigateBack
}

fun isDocEditorSplitAvailable(availableWidthDp: Float): Boolean =
    availableWidthDp >= SPLIT_MIN_WIDTH_DP

internal fun shouldStackDocEditorNoticeActions(
    availableWidthDp: Float,
    fontScale: Float,
): Boolean = availableWidthDp < NOTICE_ACTIONS_STACK_MIN_WIDTH_DP || fontScale >= 1.5f

fun DocEditorUiState.toVisibleState(): DocEditorVisibleState {
    return when (phase) {
        DocEditorPhase.Loading -> DocEditorVisibleState.Loading
        DocEditorPhase.LoadError -> DocEditorVisibleState.LoadError
        DocEditorPhase.Ready -> when (contentAccess) {
            DocEditorContentAccess.Editable -> DocEditorVisibleState.Ready
            DocEditorContentAccess.PerformanceProtected -> {
                DocEditorVisibleState.PerformanceProtected
            }
            DocEditorContentAccess.MetadataOnly -> DocEditorVisibleState.MetadataOnly
        }
        DocEditorPhase.Saving -> DocEditorVisibleState.Saving
        DocEditorPhase.SaveError -> DocEditorVisibleState.SaveError
        DocEditorPhase.SaveConflict -> DocEditorVisibleState.SaveConflict
        DocEditorPhase.NotFound -> if (hasLoadedDocument || isDirty) {
            DocEditorVisibleState.NotFoundAfterSave
        } else {
            DocEditorVisibleState.NotFoundOnLoad
        }
    }
}

internal fun shouldShowDocEditorPendingIndexNotice(editor: DocEditorUiState): Boolean =
    editor.indexQueueFailed && editor.indexPendingTargets.isNotEmpty()

@Composable
fun DocEditorScreen(
    workspaceRootUuid: String,
    docId: String,
    viewModel: DocEditorViewModel,
    onNavigateBack: () -> Unit,
    onCopyToClipboard: ((String) -> Unit)? = null,
) {
    val editorState by viewModel.uiState.collectAsStateWithLifecycle()
    val platformUiActions = LocalPlatformUiActions.current

    LaunchedEffect(workspaceRootUuid, docId) {
        viewModel.loadDocument(workspaceRootUuid, docId)
    }

    DocEditorRouteContent(
        editorState = editorState,
        onNavigateBack = onNavigateBack,
        stateKey = workspaceRootUuid to docId,
        actions = DocEditorScreenActions(
            onTitleChange = viewModel::updateTitle,
            onContentChange = viewModel::onContentChanged,
            onSave = viewModel::saveDocument,
            onRetryLoad = viewModel::reload,
            onRetrySave = viewModel::saveDocument,
            onCopyLocalContent = {
                val copyHandler = onCopyToClipboard
                if (copyHandler != null) {
                    copyHandler(editorState.content)
                } else {
                    platformUiActions.copyToClipboard(editorState.content)
                }
            },
            onDismissWarning = viewModel::dismissWarning,
            onConfirmReload = viewModel::reload,
            onUseWorkspaceTitle = viewModel::useWorkspaceTitle,
            onRetryMyTitle = viewModel::retryMyTitle,
            onRetryPendingIndex = viewModel::retryPendingIndex,
        ),
    )
}

/**
 * 生产 Route/back-guard seam。真实页面与交互测试共用本层，避免返回保护接线被测试替身绕过。
 */
@Composable
fun DocEditorRouteContent(
    editorState: DocEditorUiState,
    onNavigateBack: () -> Unit,
    actions: DocEditorScreenActions,
    modifier: Modifier = Modifier,
    stateKey: Any? = editorState.workspaceRootUuid to editorState.documentId,
) {
    var viewMode by rememberSaveable(stateKey) { mutableStateOf(DocEditorViewMode.EDIT) }
    var confirmation by rememberSaveable(stateKey) {
        mutableStateOf<DocEditorConfirmation?>(null)
    }
    val noticeController = LocalInfinityNoticeController.current
    val snackbarHostState = remember(stateKey) { SnackbarHostState() }
    val activeNoticeIdState = remember(stateKey) { mutableStateOf<Long?>(null) }
    val savingFeedbackJobState = remember(stateKey) { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val savingBackFeedback = stringResource(Res.string.doc_editor_saving_back_feedback)
    LaunchedEffect(stateKey, editorState.phase, noticeController) {
        if (editorState.phase != DocEditorPhase.Saving) {
            savingFeedbackJobState.value?.cancel()
            savingFeedbackJobState.value = null
            activeNoticeIdState.value?.let { noticeController?.dismiss(it) }
            activeNoticeIdState.value = null
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }
    DisposableEffect(stateKey, snackbarHostState, noticeController) {
        onDispose {
            savingFeedbackJobState.value?.cancel()
            activeNoticeIdState.value?.let { noticeController?.dismiss(it) }
            activeNoticeIdState.value = null
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }
    val requestBack: () -> Unit = {
        when (docEditorBackDecision(editorState.isDirty, editorState.phase)) {
            DocEditorBackDecision.NavigateBack -> onNavigateBack()
            DocEditorBackDecision.ConfirmDiscard -> {
                confirmation = DocEditorConfirmation.DiscardChanges
            }
            DocEditorBackDecision.StaySaving -> {
                if (noticeController != null) {
                    activeNoticeIdState.value = noticeController.show(
                        severity = InfinityNoticeSeverity.INFO,
                        message = savingBackFeedback,
                        source = InfinityNoticeSource.DOCUMENT,
                    )
                } else if (savingFeedbackJobState.value?.isActive != true) {
                    val feedbackJob = coroutineScope.launch(start = CoroutineStart.LAZY) {
                        try {
                            snackbarHostState.showSnackbar(savingBackFeedback)
                        } finally {
                            if (savingFeedbackJobState.value === coroutineContext[Job]) {
                                savingFeedbackJobState.value = null
                            }
                        }
                    }
                    savingFeedbackJobState.value = feedbackJob
                    feedbackJob.start()
                }
            }
        }
    }
    BackHandler(onBack = requestBack)

    DocEditorScreenContent(
        state = DocEditorScreenState(
            editorState = editorState,
            viewMode = viewMode,
            confirmation = confirmation,
        ),
        snackbarHostState = snackbarHostState,
        actions = actions.copy(
            onRequestBack = requestBack,
            onViewModeChange = { viewMode = it },
            onRequestReload = {
                confirmation = DocEditorConfirmation.ReloadLatest
            },
            onDismissConfirmation = { confirmation = null },
            onConfirmDiscard = {
                confirmation = null
                onNavigateBack()
            },
            onConfirmReload = {
                confirmation = null
                actions.onConfirmReload()
            },
        ),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditorScreenContent(
    state: DocEditorScreenState,
    actions: DocEditorScreenActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    val editor = state.editorState
    val visibleState = editor.toVisibleState()
    val isRecoveryState = when (visibleState) {
        DocEditorVisibleState.SaveError,
        DocEditorVisibleState.SaveConflict,
        DocEditorVisibleState.NotFoundAfterSave,
        -> true
        else -> false
    }
    val shouldPrioritizeRecoveryFeedback =
        isRecoveryState || shouldShowDocEditorPendingIndexNotice(editor)
    if (shouldPrioritizeRecoveryFeedback) {
        val focusManager = LocalFocusManager.current
        val softwareKeyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            // 异步保存终态与索引失败的恢复操作比继续输入更紧急。
            // 先主动释放焦点与 IME，同时下方布局优先级确保关闭动画期间也不隐藏反馈。
            focusManager.clearFocus(force = true)
            softwareKeyboardController?.hide()
        }
    }
    val savingContentDescription = stringResource(Res.string.doc_editor_saving)
    val canSave = editor.hasLoadedDocument &&
        editor.contentAccess != DocEditorContentAccess.MetadataOnly &&
        editor.isDirty &&
        editor.phase !in setOf(
            DocEditorPhase.Saving,
            DocEditorPhase.SaveConflict,
            DocEditorPhase.NotFound,
        )

    val hasBody = visibleState.docEditorPhase == 4
    Scaffold(
        modifier = modifier.testTagCompat(UiTags.DOC_EDITOR_ROOT),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null && LocalInfinityNoticeController.current == null) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        topBar = {
            if (!hasBody) TopAppBar(
                title = {
                    InfinityHeaderTitle(
                        text = stringResource(Res.string.doc_editor_screen_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                navigationIcon = {
                    InfinityIconButton(
                        onClick = actions.onRequestBack,
                        modifier = Modifier
                            .size(InfinitySpacing.MinimumTouchTarget)
                            .zIndex(1f)
                            .testTagCompat(UiTags.DOC_EDITOR_BACK),
                    ) {
                        Icon(
                            imageVector = DOC_EDITOR_BACK_ICON,
                            contentDescription = stringResource(Res.string.common_cd_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(InfinitySpacing.XLarge),
                        )
                    }
                },
                actions = {
                    if (editor.hasLoadedDocument &&
                        editor.contentAccess != DocEditorContentAccess.MetadataOnly
                    ) {
                        if (editor.phase == DocEditorPhase.Saving) {
                            Box(
                                modifier = Modifier
                                    .size(InfinitySpacing.MinimumTouchTarget)
                                    .testTagCompat(UiTags.DOC_EDITOR_STATE_SAVING)
                                    .semantics {
                                        contentDescription = savingContentDescription
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                InfinityCircularProgressIndicator(
                                    modifier = Modifier.size(InfinitySpacing.XLarge),
                                    strokeWidth = 2.dp,
                                )
                            }
                        } else {
                            InfinityIconButton(
                                icon = Icons.Rounded.Save,
                                contentDescription = stringResource(Res.string.common_cd_save),
                                onClick = actions.onSave,
                                enabled = canSave,
                                tint = if (canSave) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .size(InfinitySpacing.MinimumTouchTarget)
                                    .testTagCompat(UiTags.DOC_EDITOR_SAVE),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            val splitAvailable = isDocEditorSplitAvailable(maxWidth.value)
            val documentForm = if (maxWidth >= 1120.dp) 2 else if (splitAvailable) 1 else 0
            val density = LocalDensity.current
            // 放大字体时，原本「正常高度」的手机窗口也会被标题、模式和状态区占满。
            // 这里及早切换到紧凑结构，把正文/故障操作保留在可见区域，而不是让
            // 可点击的恢复操作被零高度编辑区挤出窗口。
            val compactVertical = maxHeight < 480.dp || (
                maxHeight < 680.dp && density.fontScale >= 1.3f
            )
            // imePadding() 只会在测量阶段收缩 Column；这里直接读取真实 IME inset，
            // 在收缩后已不足以同时容纳输入面板与辅助 chrome 时，优先保留可编辑内容。
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val imeVisible = imeBottomPx > 0
            val imeBottomDp = with(density) { imeBottomPx.toDp() }
            val prioritizeEditorSurface = imeVisible &&
                !shouldPrioritizeRecoveryFeedback &&
                maxHeight - imeBottomDp < DOC_EDITOR_IME_MIN_EDITABLE_HEIGHT_DP.dp
            // 索引待重试也可能在保存完成后异步出现。IME 关闭动画期间先让出
            // 身份、模式与状态栏高度，确保失败提示和 48dp 重试操作立即可达。
            val prioritizeImeFeedbackActions = compactVertical && imeVisible &&
                shouldPrioritizeRecoveryFeedback
            // 保存终态没有继续编辑的收益，紧凑窗口应先确保恢复操作而不是文档身份和模式。
            val prioritizeRecoveryActions = compactVertical && isRecoveryState
            val showEditorChrome = !prioritizeEditorSurface &&
                !prioritizeImeFeedbackActions &&
                !prioritizeRecoveryActions
            val effectiveMode = if (!splitAvailable && state.viewMode == DocEditorViewMode.SPLIT) {
                DocEditorViewMode.EDIT
            } else {
                state.viewMode
            }
            val horizontalPadding = when {
                maxWidth >= 840.dp -> InfinitySpacing.XXLarge
                maxWidth >= 600.dp -> InfinitySpacing.XLarge
                else -> InfinitySpacing.Large
            }
            Column(
                modifier = Modifier
                    .widthIn(max = if (hasBody) 1800.dp else 960.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .imePadding()
                    .padding(
                        horizontal = if (hasBody) 0.dp else horizontalPadding,
                        // 紧凑保存终态把全部纵向预算交给恢复操作与待索引重试。
                        vertical = if (hasBody || prioritizeRecoveryActions) 0.dp else InfinitySpacing.Small,
                    ),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                // 加载、失败、不存在、仅元数据与正文之间交叉淡入；正文内保存态变化不算切换，编辑面板保持原组合。
                AnimatedContent(
                    targetState = visibleState,
                    contentKey = { it.docEditorPhase },
                    transitionSpec = { InfinityMotion.fadeThrough() },
                    modifier = Modifier.weight(1f),
                    label = "doc_editor_state",
                ) { shownState ->
                    when (shownState) {
                        DocEditorVisibleState.Loading -> LoadingState(Modifier.fillMaxSize())
                        DocEditorVisibleState.LoadError -> LoadErrorState(
                            onRetry = actions.onRetryLoad,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DocEditorVisibleState.NotFoundOnLoad -> NotFoundState(
                            onRetry = actions.onRetryLoad,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DocEditorVisibleState.MetadataOnly -> MetadataOnlyState(
                            editor = editor,
                            onDismissWarning = actions.onDismissWarning,
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> LoadedDocumentContent(
                            editor = editor,
                            visibleState = shownState,
                            viewMode = effectiveMode,
                            form = documentForm,
                            canSave = canSave,
                            compactVertical = compactVertical,
                            showEditorChrome = showEditorChrome,
                            showRecoveryNotice = !prioritizeEditorSurface,
                            actions = actions,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = shouldShowDocEditorPendingIndexNotice(editor) && !prioritizeEditorSurface,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    PendingIndexNotice(onRetry = actions.onRetryPendingIndex)
                }

                if (!hasBody && editor.hasLoadedDocument &&
                    !isRecoveryState &&
                    !prioritizeEditorSurface &&
                    !prioritizeImeFeedbackActions
                ) {
                    EditorStatusBar(
                        editor = editor,
                        viewMode = effectiveMode,
                        compactVertical = compactVertical,
                    )
                }
            }
        }
    }

    DocEditorConfirmationDialog(
        confirmation = state.confirmation,
        actions = actions,
    )
}

@Composable
private fun LoadedDocumentContent(
    editor: DocEditorUiState,
    visibleState: DocEditorVisibleState,
    viewMode: DocEditorViewMode,
    form: Int,
    canSave: Boolean,
    compactVertical: Boolean,
    showEditorChrome: Boolean,
    showRecoveryNotice: Boolean,
    actions: DocEditorScreenActions,
    modifier: Modifier = Modifier,
) = key(editor.workspaceRootUuid, editor.documentId, editor.documentEpoch) {
    val protected = editor.contentAccess == DocEditorContentAccess.PerformanceProtected
    val mode = when {
        protected || viewMode == DocEditorViewMode.PREVIEW -> 0
        viewMode == DocEditorViewMode.SPLIT -> 2
        else -> 1
    }
    val offset = rememberSaveable { mutableIntStateOf(takeReadingPosition(editor)) }
    val numbers = rememberSaveable { mutableStateOf(true) }
    val scale = (LocalDensity.current.fontScale * 100).roundToInt()
    val d = remember {
        DocFlowState(editor, actions).apply {
            this.form = form
            this.mode = mode
            this.scale = scale
            this.canSave = canSave
            this.numbers = numbers.value
            tight = !showEditorChrome
            jump(offset.intValue)
        }
    }
    SideEffect {
        d.actions = actions
        if (d.editor.content != editor.content) d.receive(editor.content)
        if (d.editor.phase == DocEditorPhase.Saving && editor.phase == DocEditorPhase.Ready && !editor.isDirty) d.savedFlash++
        d.editor = editor
        d.canSave = canSave
        d.scale = scale
        d.tight = !showEditorChrome
        if (d.form != form || d.mode != mode) {
            d.lens.clear()
            d.form = form
            d.mode = mode
            d.compact = false
            d.request++
        }
    }
    LaunchedEffect(d) {
        androidx.compose.runtime.snapshotFlow { d.point to d.numbers }.collect { (at, show) ->
            offset.intValue = at
            numbers.value = show
        }
    }
    // 单段渲染预算不随全文增长。双栏只消费停笔后的快照，定位与切换直接使用新原文。
    LaunchedEffect(editor.content, mode) {
        if (d.previewText == editor.content) return@LaunchedEffect
        if (mode != 0) delay(DocEditorPreviewSnapshotController.DEFAULT_PREVIEW_DEBOUNCE_MILLIS)
        if (d.raw == editor.content) d.previewText = editor.content
    }
    Column(modifier.fillMaxWidth()) {
        DocFlowHeader(d)
        AnimatedVisibility(visible = d.info && showEditorChrome,
            enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            Column(Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large)) {
                DocumentMetadata(editor)
                if (editor.lastModified > 0) {
                    val date = remember(editor.lastModified) {
                        java.text.DateFormat.getDateTimeInstance().format(java.util.Date(editor.lastModified))
                    }
                    Text(stringResource(Res.string.doc_flow_updated, date), style = MaterialTheme.typography.bodySmall)
                }
                EditorStatusBar(editor, viewMode, compactVertical)
            }
        }
        if (showRecoveryNotice) Box(Modifier.padding(horizontal = InfinitySpacing.Large)) { when (visibleState) {
            DocEditorVisibleState.SaveError -> SaveNotice(
                title = stringResource(Res.string.doc_editor_save_failed_title),
                description = failureDescription(editor.failureCode),
                primaryLabel = stringResource(Res.string.doc_editor_retry_save),
                primaryTag = UiTags.DOC_EDITOR_RETRY_SAVE,
                primaryIcon = Icons.Rounded.Refresh,
                onPrimary = actions.onRetrySave,
                tag = UiTags.DOC_EDITOR_STATE_SAVE_ERROR,
                compact = compactVertical,
            )
            DocEditorVisibleState.SaveConflict -> if (
                editor.failureCode == DocEditorFailureCode.TitleConflict
            ) {
                SaveNotice(
                    title = stringResource(Res.string.doc_editor_title_conflict_title),
                    description = stringResource(
                        Res.string.doc_editor_title_conflict_description,
                        editor.titleConflictCurrentName.orEmpty(),
                    ),
                    primaryLabel = stringResource(Res.string.doc_editor_use_workspace_title),
                    primaryTag = UiTags.DOC_EDITOR_USE_WORKSPACE_TITLE,
                    primaryIcon = Icons.Rounded.Refresh,
                    onPrimary = actions.onUseWorkspaceTitle,
                    secondaryLabel = stringResource(Res.string.doc_editor_retry_my_title),
                    secondaryTag = UiTags.DOC_EDITOR_RETRY_MY_TITLE,
                    onSecondary = actions.onRetryMyTitle,
                    tag = UiTags.DOC_EDITOR_STATE_CONFLICT,
                    compact = compactVertical,
                )
            } else {
                SaveNotice(
                    title = stringResource(Res.string.doc_editor_conflict_title),
                    description = stringResource(Res.string.doc_editor_conflict_description),
                    primaryLabel = stringResource(Res.string.doc_editor_copy_local),
                    primaryTag = UiTags.DOC_EDITOR_COPY_LOCAL,
                    onPrimary = actions.onCopyLocalContent,
                    secondaryLabel = stringResource(Res.string.doc_editor_reload_latest),
                    secondaryTag = UiTags.DOC_EDITOR_REQUEST_RELOAD,
                    onSecondary = actions.onRequestReload,
                    tag = UiTags.DOC_EDITOR_STATE_CONFLICT,
                    compact = compactVertical,
                )
            }
            DocEditorVisibleState.NotFoundAfterSave -> SaveNotice(
                title = stringResource(Res.string.doc_editor_missing_after_save_title),
                description = stringResource(Res.string.doc_editor_missing_after_save_description),
                primaryLabel = stringResource(Res.string.doc_editor_copy_local),
                primaryTag = UiTags.DOC_EDITOR_COPY_LOCAL,
                onPrimary = actions.onCopyLocalContent,
                secondaryLabel = stringResource(Res.string.doc_editor_reload_latest),
                secondaryTag = UiTags.DOC_EDITOR_REQUEST_RELOAD,
                onSecondary = actions.onRequestReload,
                tag = UiTags.DOC_EDITOR_STATE_NOT_FOUND,
                compact = compactVertical,
            )
            else -> Unit
        }

        }
        val suppressEditorSurfaceForCompactRecovery = compactVertical && showRecoveryNotice &&
            visibleState in setOf(
                DocEditorVisibleState.SaveError,
                DocEditorVisibleState.SaveConflict,
                DocEditorVisibleState.NotFoundAfterSave,
            )
        // 保存终态的正文不能与恢复操作竞争 weight；否则第二个冲突操作会被压缩到
        // 小于触控目标。IME 路径会传入 showRecoveryNotice=false，因此仍保留编辑面板。
        if (!suppressEditorSurfaceForCompactRecovery) {
            if (protected) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large)
                        .testTagCompat(UiTags.DOC_EDITOR_STATE_PERFORMANCE_PROTECTED),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.doc_flow_protected), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    InfinityButton(
                        text = stringResource(Res.string.doc_editor_copy_full_content),
                        onClick = actions.onCopyLocalContent,
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.ContentCopy,
                        modifier = Modifier.testTagCompat(UiTags.DOC_EDITOR_COPY_PROTECTED_FULL),
                    )
                }
            }
            DocFlowSurface(d, Modifier.weight(1f).testTagCompat(UiTags.DOC_EDITOR_MAIN_PANE))
        }
    }
}

/** 正文相关的各种保存态共用一个阶段，切换保存态时不重建编辑面板。 */
private val DocEditorVisibleState.docEditorPhase: Int
    get() = when (this) {
        DocEditorVisibleState.Loading -> 0
        DocEditorVisibleState.LoadError -> 1
        DocEditorVisibleState.NotFoundOnLoad -> 2
        DocEditorVisibleState.MetadataOnly -> 3
        else -> 4
    }

@Composable
private fun DocumentMetadata(
    editor: DocEditorUiState,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    val segments = listOf(formatFileSize(editor.sizeBytes), stringResource(Res.string.doc_editor_document_type))
    if (maxLines == 1) {
        InfinityScrollingLine(modifier = modifier.testTagCompat(UiTags.DOC_EDITOR_METADATA)) {
            InfinityMetaLine(
                segments = segments,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    } else {
        InfinityMetaLine(
            segments = segments,
            modifier = modifier.testTagCompat(UiTags.DOC_EDITOR_METADATA),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
        )
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    StatePanel(
        icon = null,
        title = stringResource(Res.string.doc_editor_loading),
        description = null,
        tag = UiTags.DOC_EDITOR_STATE_LOADING,
        modifier = modifier,
    ) {
        InfinityCircularProgressIndicator(Modifier.size(InfinitySpacing.XXLarge), strokeWidth = 3.dp)
    }
}

@Composable
private fun LoadErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StatePanel(
        icon = Icons.Rounded.ErrorOutline,
        title = stringResource(Res.string.doc_editor_load_failed_title),
        description = null,
        tag = UiTags.DOC_EDITOR_STATE_LOAD_ERROR,
        modifier = modifier,
    ) {
        InfinityButton(
            text = stringResource(Res.string.doc_editor_retry_load),
            onClick = onRetry,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.Refresh,
            modifier = Modifier
                .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget)
                .testTagCompat(UiTags.DOC_EDITOR_RETRY_LOAD),
        )
    }
}

@Composable
private fun NotFoundState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StatePanel(
        icon = Icons.Rounded.ErrorOutline,
        title = stringResource(Res.string.doc_editor_not_found_title),
        description = stringResource(Res.string.doc_editor_not_found_description),
        tag = UiTags.DOC_EDITOR_STATE_NOT_FOUND,
        modifier = modifier,
    ) {
        InfinityButton(
            text = stringResource(Res.string.doc_editor_retry_load),
            onClick = onRetry,
            variant = InfinityButtonVariant.Outline,
            size = InfinityButtonSize.Standard,
            modifier = Modifier
                .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget)
                .testTagCompat(UiTags.DOC_EDITOR_RETRY_LOAD),
        )
    }
}

@Composable
private fun MetadataOnlyState(
    editor: DocEditorUiState,
    onDismissWarning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        DocumentIdentityReadOnly(editor)
        if (!editor.warningDismissed && editor.readonlyReason == DocEditorReadonlyReason.UnsupportedContent) {
            InfinityStatusStrip(
                kind = InfinityStatusKind.Warning,
                message = stringResource(Res.string.doc_editor_unsupported_content_warning),
                onDismiss = onDismissWarning,
                dismissModifier = Modifier.testTagCompat(UiTags.DOC_EDITOR_WARNING_DISMISS),
            )
        }
        StatePanel(
            icon = Icons.Rounded.Description,
            title = stringResource(Res.string.doc_editor_large_file_read_only_title),
            description = stringResource(
                Res.string.doc_editor_large_file_read_only_description,
                formatFileSize(editor.sizeBytes),
            ),
            tag = UiTags.DOC_EDITOR_STATE_LARGE_FILE,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DocumentIdentityReadOnly(editor: DocEditorUiState) {
    Column(
        Modifier
            .fillMaxWidth()
            .testTagCompat(UiTags.DOC_EDITOR_IDENTITY),
    ) {
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            Text(
                text = editor.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinityScrollingLine(Modifier.fillMaxWidth().testTagCompat(UiTags.DOC_EDITOR_METADATA)) {
            InfinityMetaLine(
                segments = listOf(formatFileSize(editor.sizeBytes), stringResource(Res.string.doc_editor_document_type)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatePanel(
    icon: ImageVector?,
    title: String,
    description: String?,
    tag: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // 加载/错误信息在短高窗口或 2x 字体下可以完整滚动到行动按钮。
            .verticalScroll(rememberScrollState())
            .testTagCompat(tag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(InfinitySpacing.XLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(InfinitySpacing.XXLarge),
                )
                Spacer(Modifier.height(InfinitySpacing.Medium))
            }
            Text(
                text = title,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (description != null) {
                Spacer(Modifier.height(InfinitySpacing.Small))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(InfinitySpacing.Large))
                action()
            }
        }
    }
}

@Composable
private fun SaveNotice(
    title: String,
    description: String,
    primaryLabel: String,
    primaryTag: String,
    primaryIcon: ImageVector = Icons.Rounded.ContentCopy,
    onPrimary: () -> Unit,
    tag: String,
    secondaryLabel: String? = null,
    secondaryTag: String? = null,
    onSecondary: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val hasSecondary = secondaryLabel != null && secondaryTag != null && onSecondary != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTagCompat(tag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = InfinitySpacing.Medium,
                    vertical = if (compact) InfinitySpacing.Small else InfinitySpacing.Medium,
                ),
        ) {
            val fontScale = LocalDensity.current.fontScale
            val availableWidthDp = maxWidth.value
            val inlineSingleAction = !hasSecondary && fontScale < 1.3f && maxWidth >= 320.dp
            val primaryButton: @Composable (Modifier, InfinityButtonSize) -> Unit = { buttonModifier, size ->
                InfinityButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    variant = InfinityButtonVariant.Primary,
                    size = size,
                    icon = primaryIcon,
                    modifier = buttonModifier
                        .testTagCompat(primaryTag)
                        .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget),
                )
            }
            if (inlineSingleAction) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Assertive
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    primaryButton(Modifier, InfinityButtonSize.Compact)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    // 紧凑恢复态只压缩标题/说明/操作组之间的间隔；两个恢复按钮仍保留 8dp 间隔。
                    verticalArrangement = Arrangement.spacedBy(
                        if (compact) InfinitySpacing.XSmall else InfinitySpacing.Small,
                    ),
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Assertive
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val secondaryButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                        if (secondaryLabel != null && secondaryTag != null && onSecondary != null) {
                            InfinityButton(
                                text = secondaryLabel,
                                onClick = onSecondary,
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Standard,
                                icon = Icons.Rounded.Refresh,
                                modifier = buttonModifier
                                    .testTagCompat(secondaryTag)
                                    .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget),
                            )
                        }
                    }
                    val stackActions = shouldStackDocEditorNoticeActions(
                        availableWidthDp = availableWidthDp,
                        fontScale = fontScale,
                    )
                    if (stackActions) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                        ) {
                            primaryButton(Modifier.fillMaxWidth(), InfinityButtonSize.Standard)
                            secondaryButton(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                        ) {
                            primaryButton(Modifier, InfinityButtonSize.Standard)
                            secondaryButton(Modifier)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorStatusBar(
    editor: DocEditorUiState,
    viewMode: DocEditorViewMode,
    compactVertical: Boolean,
) {
    val modeLabel = when {
        editor.phase == DocEditorPhase.Saving -> stringResource(Res.string.doc_editor_saving)
        editor.contentAccess == DocEditorContentAccess.MetadataOnly -> {
            stringResource(Res.string.doc_editor_large_file_status)
        }
        editor.contentAccess == DocEditorContentAccess.PerformanceProtected -> {
            stringResource(Res.string.doc_flow_protected)
        }
        viewMode == DocEditorViewMode.PREVIEW -> stringResource(Res.string.doc_editor_readonly)
        else -> stringResource(Res.string.doc_editor_editing)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTagCompat(UiTags.DOC_EDITOR_STATUS),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val statistics = stringResource(
            Res.string.doc_editor_word_char_stats,
            editor.wordCount,
            editor.content.length,
        )
        if (compactVertical) {
            Row(
                modifier = Modifier.padding(horizontal = InfinitySpacing.XSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                Text(
                    text = statistics,
                    modifier = Modifier
                        .weight(1f)
                        .testTagCompat(UiTags.DOC_EDITOR_STATISTICS),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                EditorStatusIndicator(editor = editor, modeLabel = modeLabel)
            }
        } else {
            Text(
                text = statistics,
                modifier = Modifier
                    .padding(horizontal = InfinitySpacing.XSmall)
                    .testTagCompat(UiTags.DOC_EDITOR_STATISTICS),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.padding(horizontal = InfinitySpacing.XSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                EditorStatusIndicator(editor = editor, modeLabel = modeLabel)
            }
        }
    }
}

@Composable
private fun EditorStatusIndicator(
    editor: DocEditorUiState,
    modeLabel: String,
) {
    Icon(
        imageVector = if (editor.isDirty) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = if (editor.isDirty) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        },
        modifier = Modifier.size(18.dp),
    )
    Text(
        text = modeLabel,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PendingIndexNotice(onRetry: () -> Unit) {
    val retryPendingIndexDescription = "${stringResource(Res.string.shared_btn_retry)}：" +
        stringResource(Res.string.rag_index_retry_hint)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = InfinitySpacing.Medium,
                vertical = InfinitySpacing.Small,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(Res.string.rag_index_retry_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            InfinityIconButton(
                icon = Icons.Rounded.Refresh,
                // 明确这一个“重试”对应的是索引队列，而不是保存/加载重试；
                // 该描述也是辅助功能与测试稳定定位的唯一可操作节点。
                contentDescription = retryPendingIndexDescription,
                onClick = onRetry,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
            )
        }
    }
}

@Composable
private fun DocEditorConfirmationDialog(
    confirmation: DocEditorConfirmation?,
    actions: DocEditorScreenActions,
) {
    if (confirmation == null) return
    val isDiscard = confirmation == DocEditorConfirmation.DiscardChanges
    InfinityConfirmDialog(
        onDismissRequest = actions.onDismissConfirmation,
        modifier = Modifier.testTagCompat(
            if (isDiscard) UiTags.DOC_EDITOR_DISCARD_DIALOG else UiTags.DOC_EDITOR_RELOAD_DIALOG,
        ),
        title = stringResource(
            if (isDiscard) {
                Res.string.doc_editor_discard_title
            } else {
                Res.string.doc_editor_reload_title
            },
        ),
        message = stringResource(
            if (isDiscard) {
                Res.string.doc_editor_discard_description
            } else {
                Res.string.doc_editor_reload_description
            },
        ),
        confirmText = stringResource(
            if (isDiscard) {
                Res.string.doc_editor_discard_confirm
            } else {
                Res.string.doc_editor_reload_confirm
            },
        ),
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = if (isDiscard) actions.onConfirmDiscard else actions.onConfirmReload,
        onCancel = actions.onDismissConfirmation,
        isDestructive = true,
        confirmButtonModifier = Modifier
            .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget)
            .testTagCompat(
                if (isDiscard) {
                    UiTags.DOC_EDITOR_DISCARD_CONFIRM
                } else {
                    UiTags.DOC_EDITOR_RELOAD_CONFIRM
                },
            ),
        cancelButtonModifier = Modifier
            .defaultMinSize(minHeight = InfinitySpacing.MinimumTouchTarget)
            .testTagCompat(
                if (isDiscard) {
                    UiTags.DOC_EDITOR_DISCARD_CANCEL
                } else {
                    UiTags.DOC_EDITOR_RELOAD_CANCEL
                },
            ),
    )
}

@Composable
private fun failureDescription(code: DocEditorFailureCode?): String = when (code) {
    DocEditorFailureCode.TitleRenameFailed -> stringResource(Res.string.doc_editor_title_rename_failed)
    DocEditorFailureCode.SaveNotFound -> stringResource(Res.string.doc_editor_missing_after_save_description)
    DocEditorFailureCode.SaveCancelled -> stringResource(Res.string.doc_editor_save_cancelled_description)
    else -> stringResource(Res.string.doc_editor_save_failed_description)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return String.format(Locale.ROOT, "%.1f %s", value, units[unitIndex])
}

private fun Modifier.testTagCompat(tag: String): Modifier =
    testTag(tag)

private const val SPLIT_MIN_WIDTH_DP = 720f
private const val NOTICE_ACTIONS_STACK_MIN_WIDTH_DP = 480f
private const val DOC_EDITOR_IME_MIN_EDITABLE_HEIGHT_DP = 300f
