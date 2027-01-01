package com.promenar.infinity.ui.avatar

import com.promenar.infinity.ui.common.rememberChildNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.avatar_editor_replace_failed
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * 头像编辑器通用组合路由：串联 [AvatarEditorViewModel]、失败提示与 [AvatarEditorContent]，
 * 由 Android Activity 与桌面端全屏对话框共用。
 */
@Composable
internal fun AvatarEditorRoute(
    viewModel: AvatarEditorViewModel,
    destination: LegacyImageUri,
    onPickReplacement: () -> Unit,
    onSaved: () -> Unit,
    onFailed: () -> Unit,
    onCancelled: () -> Unit,
) {
    val currentOnPickReplacement by rememberUpdatedState(onPickReplacement)
    val currentOnSaved by rememberUpdatedState(onSaved)
    val currentOnFailed by rememberUpdatedState(onFailed)
    val currentOnCancelled by rememberUpdatedState(onCancelled)
    val editorNotice = rememberChildNoticeController()
    val replaceFailedMessage = stringResource(Res.string.avatar_editor_replace_failed)

    LaunchedEffect(viewModel.outcome) {
        when (viewModel.outcome) {
            AvatarEditorOutcome.SAVED -> currentOnSaved()
            AvatarEditorOutcome.FAILED -> currentOnFailed()
            null -> Unit
        }
    }
    LaunchedEffect(viewModel, editorNotice, replaceFailedMessage) {
        viewModel.replaceFailed.collect {
            editorNotice.show(InfinityNoticeSeverity.ERROR, replaceFailedMessage, source = InfinityNoticeSource.SETTINGS)
        }
    }

    val source = viewModel.image
    val image = remember(source) { source?.toEditorImage() }
    AvatarEditorContent(
        image = image,
        state = viewModel.cropState,
        saving = viewModel.saving,
        editorNotice = editorNotice,
        actions = remember(viewModel, destination) {
            AvatarEditorActions(
                onClose = { currentOnCancelled() },
                onDone = { viewModel.save(destination) },
                onChange = viewModel::update,
                onReplace = { currentOnPickReplacement() },
            )
        },
    )
}

/** 跨平台全屏头像裁切对话框，供桌面端等无独立 Activity 宿主复用。 */
@Composable
internal fun AvatarEditorFullscreenDialog(
    request: AvatarEditorRequest,
    imageIO: AvatarImagePlatformIO,
    onPickReplacement: suspend () -> LegacyImageUri?,
    onResult: (AvatarEditorResult) -> Unit,
) {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnPickReplacement by rememberUpdatedState(onPickReplacement)
    val scope = rememberCoroutineScope()
    val viewModel = remember(request, imageIO) { AvatarEditorViewModel(imageIO) }

    LaunchedEffect(viewModel, request.source) {
        viewModel.start(request.source)
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelActiveJobs() }
    }

    InfinityFullscreenDialog(
        onDismissRequest = { currentOnResult(AvatarEditorResult.Cancelled(request.destination)) },
        systemBarColor = MaterialTheme.colorScheme.surface,
    ) {
        AvatarEditorRoute(
            viewModel = viewModel,
            destination = request.destination,
            onPickReplacement = {
                scope.launch {
                    currentOnPickReplacement()?.let(viewModel::replace)
                }
            },
            onSaved = { currentOnResult(AvatarEditorResult.Saved(request.destination)) },
            onFailed = { currentOnResult(AvatarEditorResult.Failed(request.destination)) },
            onCancelled = { currentOnResult(AvatarEditorResult.Cancelled(request.destination)) },
        )
    }
}
