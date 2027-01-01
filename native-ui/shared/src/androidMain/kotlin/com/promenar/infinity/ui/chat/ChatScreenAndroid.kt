package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.widget.Toast
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.background.schedule.canScheduleExact
import com.promenar.infinity.data.generation.TailnetWaitState
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.pet.PetOverlay
import com.promenar.infinity.ui.pet.petLineData

@Composable
internal actual fun BoxScope.PlatformTailnetConnectOverlaySlot(
    wait: TailnetWaitState?,
    onCancel: () -> Unit,
    bottomInset: Dp,
) {
    TailnetConnectOverlay(
        wait = wait,
        onCancel = onCancel,
        bottomInset = bottomInset,
    )
}

@Composable
internal actual fun rememberCanScheduleExact(): Boolean {
    val context = LocalContext.current
    return remember(context) { canScheduleExact(context) }
}

@Composable
internal actual fun rememberChatPlatformToastFallback(): (String) -> Unit {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(context, noticeController) {
        { message ->
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.CHAT)
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

internal actual fun PlatformChatUri.toImageModel(): Any = this

internal actual fun readPlatformClipboardImages(): List<PlatformChatUri> = emptyList()

@Composable
internal actual fun PlatformChatPetOverlay(
    islandBounds: Rect,
    phase: GenerationPhase?,
    awaitingApproval: Boolean,
    awaitingAnswer: Boolean,
    contentLength: Int,
    reasoningLength: Int,
    modelId: String?,
    toolName: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    modelName: String?,
    outputChars: Int,
    startedAt: Long?,
    question: String?,
) {
    PetOverlay(
        islandBounds = islandBounds,
        phase = phase,
        awaitingApproval = awaitingApproval,
        awaitingAnswer = awaitingAnswer,
        contentLength = contentLength,
        reasoningLength = reasoningLength,
        modelId = modelId,
        toolName = toolName,
        sessionId = sessionId,
        emptySession = emptySession,
        lineData = petLineData(
            sessionTitle = sessionTitle,
            modelName = modelName,
            outputChars = outputChars,
            startedAt = startedAt,
            question = question,
        ),
    )
}
