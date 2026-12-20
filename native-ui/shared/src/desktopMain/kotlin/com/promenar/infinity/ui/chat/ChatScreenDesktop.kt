package com.promenar.infinity.ui.chat

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.data.generation.TailnetWaitState
import com.promenar.infinity.desktop.dragdrop.DesktopTransferableExtractor
import com.promenar.infinity.domain.generation.GenerationPhase

@Composable
internal actual fun BoxScope.PlatformTailnetConnectOverlaySlot(
    wait: TailnetWaitState?,
    onCancel: () -> Unit,
    bottomInset: Dp,
) = Unit

@Composable
internal actual fun rememberCanScheduleExact(): Boolean = true

@Composable
internal actual fun rememberChatPlatformToastFallback(): (String) -> Unit = {}

internal actual fun PlatformChatUri.toImageModel(): Any = resolveDesktopChatFile(value) ?: value

internal actual fun readPlatformClipboardImages(): List<PlatformChatUri> =
    DesktopTransferableExtractor
        .extractClipboardImageFiles(tempDirName = "infinity-clipboard-images")
        .map(::fileToPlatformChatUri)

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
) = Unit
