package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.cut.CutExportController
import com.promenar.infinity.data.cut.CutExportState
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.ProductionMediaRuntime
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.data.mediagen.comfy.ComfyWorkflowExecutionEngine
import com.promenar.infinity.data.mediagen.comfy.StatefulChainStore
import com.promenar.infinity.data.production.CutVersion
import com.promenar.infinity.data.production.ProductionFileAudit
import com.promenar.infinity.data.production.ProductionPanelSource
import com.promenar.infinity.data.production.ProductionPrevisStore
import com.promenar.infinity.data.production.ProductionReviewDispatcher
import com.promenar.infinity.data.production.ShotGenerationPlanner
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.domain.mediagen.MediaGenerationQueue
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.PanelSendResult
import com.promenar.infinity.ui.chat.ProductionChatBridge
import com.promenar.infinity.ui.chat.ProductionChatSendOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

@Composable
internal actual fun rememberDefaultProductionPanelRuntimeHost(): ProductionPanelRuntimeHost? {
    val app = LocalContext.current.applicationContext as? InfinityApplication ?: return null
    return remember(app) { AndroidProductionPanelRuntimeHost(app) }
}

/**
 * Android 兼容重载：保留既有 `sendPanelMessage` / `sendSessionPrompt` 回调签名（供 `ChatScreen` 零改动调用）。
 * 第 4 参数不设默认值，与跨端 `chatBridge` 重载严格区分，避免 3 参调用歧义。
 */
@Composable
fun rememberProductionPanelServices(
    sessionId: String,
    source: ProductionPanelSource,
    openRoute: ((String) -> Unit)?,
    sendPanelMessage: (suspend (String, PanelMessageOrigin) -> PanelSendResult)?,
    sendSessionPrompt: (suspend (String) -> PanelSendResult)? = null,
): ProductionPanelServices {
    val adaptedSendPanelMessage: (suspend (String, PanelMessageOrigin) -> ProductionChatSendOutcome)? =
        if (sendPanelMessage != null) {
            { text, origin -> sendPanelMessage(text, origin).toProductionChatSendOutcome() }
        } else {
            null
        }
    val adaptedSendSessionPrompt: (suspend (String) -> ProductionChatSendOutcome)? =
        if (sendSessionPrompt != null) {
            { text -> sendSessionPrompt(text).toProductionChatSendOutcome() }
        } else {
            null
        }
    return rememberProductionPanelServicesInternal(
        sessionId = sessionId,
        source = source,
        openRoute = openRoute,
        sendPanelMessage = adaptedSendPanelMessage,
        sendSessionPrompt = adaptedSendSessionPrompt,
    )
}

/** Android 兼容重载：直接接收 [ChatViewModel]，内部经 [ProductionChatBridge] 委托跨端装配实现。 */
@Composable
fun rememberProductionPanelServices(
    sessionId: String,
    source: ProductionPanelSource,
    openRoute: ((String) -> Unit)?,
    chatViewModel: ChatViewModel,
): ProductionPanelServices {
    val bridge = remember(chatViewModel) {
        object : ProductionChatBridge {
            override suspend fun sendPanelMessage(
                sessionId: String,
                text: String,
                origin: PanelMessageOrigin,
            ): ProductionChatSendOutcome =
                chatViewModel.sendPanelMessage(sessionId, text, origin).toProductionChatSendOutcome()

            override suspend fun sendSessionPrompt(
                sessionId: String,
                text: String,
            ): ProductionChatSendOutcome =
                chatViewModel.sendPanelMessage(sessionId, text, null).toProductionChatSendOutcome()
        }
    }
    return rememberProductionPanelServices(
        sessionId = sessionId,
        source = source,
        openRoute = openRoute,
        chatBridge = bridge,
    )
}

private fun PanelSendResult.toProductionChatSendOutcome(): ProductionChatSendOutcome = when (this) {
    PanelSendResult.STARTED -> ProductionChatSendOutcome.STARTED
    PanelSendResult.QUEUED -> ProductionChatSendOutcome.QUEUED
    PanelSendResult.IMPORTING -> ProductionChatSendOutcome.IMPORTING
    PanelSendResult.APPROVAL_PENDING -> ProductionChatSendOutcome.APPROVAL_PENDING
    PanelSendResult.UNAVAILABLE -> ProductionChatSendOutcome.UNAVAILABLE
}

private class AndroidProductionPanelRuntimeHost(
    private val app: InfinityApplication,
) : ProductionPanelRuntimeHost {
    override val installedRuntime: StateFlow<ProductionMediaRuntime?>
        get() = app.installedProductionMediaRuntime
    override val providers: ProviderManager
        get() = ProviderManager.getInstance()
    override val comfyRepository: ComfyRepository
        get() = app.comfyMedia.repository
    override val comfyChainStore: StatefulChainStore
        get() = app.comfyMedia.chainStore
    override val comfyExecutionEngine: ComfyWorkflowExecutionEngine
        get() = app.comfyMedia.executionEngine
    override val reviewDispatcher: ProductionReviewDispatcher
        get() = app.productionReviewDispatcher
    override val fileAudit: ProductionFileAudit
        get() = app.productionFileAudit
    override val cutExport: ProductionCutExportPort by lazy {
        AndroidCutExportPortAdapter(app.productionCutRuntime.controller)
    }
    override val shotGenerationPlanner: ShotGenerationPlanner
        get() = app.shotGenerationPlanner
    override val mediaGenerationQueue: MediaGenerationQueue
        get() = app.mediaGenerationQueue
    override val mediaChannelRegistry: MediaChannelRegistry
        get() = app.mediaChannelRegistry
    override val previsStore: ProductionPrevisStore
        get() = app.productionPrevisStore
}

private class AndroidCutExportPortAdapter(
    private val delegate: CutExportController,
) : ProductionCutExportPort {
    override suspend fun createVersion(sessionId: String, episodeId: String): CutVersion =
        delegate.createVersion(sessionId, episodeId)

    override suspend fun deleteVersion(sessionId: String, versionId: String) =
        delegate.deleteVersion(sessionId, versionId)

    override suspend fun setBurnSubtitles(sessionId: String, versionId: String, burn: Boolean) =
        delegate.setBurnSubtitles(sessionId, versionId, burn)

    override suspend fun export(sessionId: String, versionId: String, burnSubtitles: Boolean?) =
        delegate.export(sessionId, versionId, burnSubtitles)

    override suspend fun cancel(versionId: String) =
        delegate.cancel(versionId)

    override val currentStates: Map<String, ProductionCutExportState>
        get() = delegate.observe().value.mapValues { (_, state) -> state.toProductionCutExportState() }

    override fun observe(): Flow<Map<String, ProductionCutExportState>> =
        delegate.observe().map { map -> map.mapValues { (_, state) -> state.toProductionCutExportState() } }
}

private fun CutExportState.toProductionCutExportState(): ProductionCutExportState = when (this) {
    CutExportState.Idle -> ProductionCutExportState.Idle
    is CutExportState.Running -> ProductionCutExportState.Running(progress)
    is CutExportState.Succeeded -> ProductionCutExportState.Succeeded(record)
    is CutExportState.Failed -> ProductionCutExportState.Failed(reason, recoveryReference)
}
