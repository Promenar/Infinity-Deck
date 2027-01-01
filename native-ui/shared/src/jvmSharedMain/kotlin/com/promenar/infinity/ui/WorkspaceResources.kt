package com.promenar.infinity.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.model_editor_type_pending
import com.promenar.infinity.resources.model_spec_context_label
import com.promenar.infinity.resources.recording_actions
import com.promenar.infinity.resources.recording_default_language
import com.promenar.infinity.resources.recording_finish_question
import com.promenar.infinity.resources.recording_organize_failed
import com.promenar.infinity.resources.recording_pause
import com.promenar.infinity.resources.recording_start
import com.promenar.infinity.resources.token_pricing_saved
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

// 仅触发共享资源索引初始化，不读取翻译、业务数据或创建页面。语言变化继续由 stringResource 处理。
suspend fun prepareRecordingResources() {
    Res.string.recording_actions
    Res.string.recording_default_language
    yield()
    Res.string.recording_pause
    Res.string.recording_start
    yield()
    Res.string.recording_finish_question
    Res.string.recording_organize_failed
}

internal fun prepareEditorResources() {
    Res.string.model_spec_context_label
    Res.string.model_editor_type_pending
    Res.string.token_pricing_saved
}

@Composable
internal fun PrepareWorkspaceResources(editor: Boolean) {
    if (LocalInspectionMode.current) return
    LaunchedEffect(editor) {
        delay(if (editor) 180L else 950L)
        withContext(Dispatchers.Default) {
            if (editor) prepareEditorResources() else prepareRecordingResources()
        }
    }
}
