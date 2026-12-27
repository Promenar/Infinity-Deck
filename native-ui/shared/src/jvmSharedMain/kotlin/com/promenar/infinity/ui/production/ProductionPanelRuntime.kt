package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.ProductionMediaRuntime
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.data.mediagen.comfy.ComfyWorkflowExecutionEngine
import com.promenar.infinity.data.mediagen.comfy.StatefulChainStore
import com.promenar.infinity.data.production.ProductionFileAudit
import com.promenar.infinity.data.production.ProductionPanelSource
import com.promenar.infinity.data.production.ProductionPrevisStore
import com.promenar.infinity.data.production.ProductionReviewDispatcher
import com.promenar.infinity.data.production.ProductionSourceRef
import com.promenar.infinity.data.production.ReviewDispatch
import com.promenar.infinity.data.production.ShotGenerationPlanner
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.domain.mediagen.MediaGenerationQueue
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_empty_create_prompt_queued
import com.promenar.infinity.resources.p2_empty_create_prompt_sent
import com.promenar.infinity.resources.p2_empty_create_prompt_text
import com.promenar.infinity.resources.p2_empty_create_prompt_unavailable
import com.promenar.infinity.resources.production_panel_action_failed
import com.promenar.infinity.resources.production_wire_conflict
import com.promenar.infinity.resources.production_wire_invalid_content
import com.promenar.infinity.ui.chat.ProductionChatBridge
import com.promenar.infinity.ui.chat.ProductionChatSendOutcome
import com.promenar.infinity.ui.common.InfinityStatusKind
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.jetbrains.compose.resources.stringResource

/**
 * 制作面板所需的跨端运行时依赖宿主。
 * Android 通过默认宿主桥接应用单例；桌面端通过 [LocalProductionPanelRuntimeHost] 或入参注入。
 */
interface ProductionPanelRuntimeHost {
    val installedRuntime: StateFlow<ProductionMediaRuntime?>
    val providers: ProviderManager
    val comfyRepository: ComfyRepository
    val comfyChainStore: StatefulChainStore
    val comfyExecutionEngine: ComfyWorkflowExecutionEngine
    val reviewDispatcher: ProductionReviewDispatcher
    val fileAudit: ProductionFileAudit
    val cutExport: ProductionCutExportPort? get() = null
    val shotGenerationPlanner: ShotGenerationPlanner?
    val mediaGenerationQueue: MediaGenerationQueue?
    val mediaChannelRegistry: MediaChannelRegistry?
    val previsStore: ProductionPrevisStore?
}

val LocalProductionPanelRuntimeHost = staticCompositionLocalOf<ProductionPanelRuntimeHost?> { null }

@Composable
internal expect fun rememberDefaultProductionPanelRuntimeHost(): ProductionPanelRuntimeHost?

/** 两种会话面板宿主共用装配；安装状态初始为空，首帧无需等待启动恢复。 */
@Composable
fun rememberProductionPanelServices(
    sessionId: String,
    source: ProductionPanelSource,
    openRoute: ((String) -> Unit)?,
    chatBridge: ProductionChatBridge? = null,
    host: ProductionPanelRuntimeHost? = null,
): ProductionPanelServices {
    val currentBridge by rememberUpdatedState(chatBridge)
    val hasBridge = chatBridge != null
    val sendPanelMessage: (suspend (String, PanelMessageOrigin) -> ProductionChatSendOutcome)? =
        remember(sessionId, hasBridge) {
            if (hasBridge) {
                { text, origin ->
                    currentBridge?.sendPanelMessage(sessionId, text, origin) ?: ProductionChatSendOutcome.UNAVAILABLE
                }
            } else {
                null
            }
        }
    val sendSessionPrompt: (suspend (String) -> ProductionChatSendOutcome)? =
        remember(sessionId, hasBridge) {
            if (hasBridge) {
                { text ->
                    currentBridge?.sendSessionPrompt(sessionId, text) ?: ProductionChatSendOutcome.UNAVAILABLE
                }
            } else {
                null
            }
        }
    return rememberProductionPanelServicesInternal(
        sessionId = sessionId,
        source = source,
        openRoute = openRoute,
        sendPanelMessage = sendPanelMessage,
        sendSessionPrompt = sendSessionPrompt,
        host = host,
    )
}

@Composable
fun rememberProductionPanelServices(
    sessionId: String,
    source: ProductionPanelSource,
    openRoute: ((String) -> Unit)?,
    sendPanelMessage: (suspend (String, PanelMessageOrigin) -> com.promenar.infinity.ui.chat.PanelSendResult)?,
    sendSessionPrompt: (suspend (String) -> com.promenar.infinity.ui.chat.PanelSendResult)? = null,
    host: ProductionPanelRuntimeHost? = null,
): ProductionPanelServices {
    val currentSendPanelMessage by rememberUpdatedState(sendPanelMessage)
    val currentSendSessionPrompt by rememberUpdatedState(sendSessionPrompt)
    val hasSendPanelMessage = sendPanelMessage != null
    val hasSendSessionPrompt = sendSessionPrompt != null
    val adaptedSendPanelMessage: (suspend (String, PanelMessageOrigin) -> ProductionChatSendOutcome)? =
        remember(hasSendPanelMessage) {
            if (hasSendPanelMessage) {
                { text, origin ->
                    currentSendPanelMessage?.invoke(text, origin)?.toProductionChatSendOutcome()
                        ?: ProductionChatSendOutcome.UNAVAILABLE
                }
            } else {
                null
            }
        }
    val adaptedSendSessionPrompt: (suspend (String) -> ProductionChatSendOutcome)? =
        remember(hasSendSessionPrompt) {
            if (hasSendSessionPrompt) {
                { text ->
                    currentSendSessionPrompt?.invoke(text)?.toProductionChatSendOutcome()
                        ?: ProductionChatSendOutcome.UNAVAILABLE
                }
            } else {
                null
            }
        }
    return rememberProductionPanelServicesInternal(
        sessionId = sessionId,
        source = source,
        openRoute = openRoute,
        sendPanelMessage = adaptedSendPanelMessage,
        sendSessionPrompt = adaptedSendSessionPrompt,
        host = host,
    )
}

internal fun com.promenar.infinity.ui.chat.PanelSendResult.toProductionChatSendOutcome(): ProductionChatSendOutcome = when (this) {
    com.promenar.infinity.ui.chat.PanelSendResult.STARTED -> ProductionChatSendOutcome.STARTED
    com.promenar.infinity.ui.chat.PanelSendResult.QUEUED -> ProductionChatSendOutcome.QUEUED
    com.promenar.infinity.ui.chat.PanelSendResult.IMPORTING -> ProductionChatSendOutcome.IMPORTING
    com.promenar.infinity.ui.chat.PanelSendResult.APPROVAL_PENDING -> ProductionChatSendOutcome.APPROVAL_PENDING
    com.promenar.infinity.ui.chat.PanelSendResult.UNAVAILABLE -> ProductionChatSendOutcome.UNAVAILABLE
}

@Composable
internal fun rememberProductionPanelServicesInternal(
    sessionId: String,
    source: ProductionPanelSource,
    openRoute: ((String) -> Unit)?,
    sendPanelMessage: (suspend (String, PanelMessageOrigin) -> ProductionChatSendOutcome)? = null,
    sendSessionPrompt: (suspend (String) -> ProductionChatSendOutcome)? = null,
    host: ProductionPanelRuntimeHost? = null,
): ProductionPanelServices {
    val resolvedHost = host
        ?: LocalProductionPanelRuntimeHost.current
        ?: rememberDefaultProductionPanelRuntimeHost()
        ?: return ProductionPanelServices()
    val runtime by resolvedHost.installedRuntime.collectAsStateWithLifecycle()
    val conflict = stringResource(Res.string.production_wire_conflict)
    val invalid = stringResource(Res.string.production_wire_invalid_content)
    val failed = stringResource(Res.string.production_panel_action_failed)
    val createPromptText = stringResource(Res.string.p2_empty_create_prompt_text)
    val createSentText = stringResource(Res.string.p2_empty_create_prompt_sent)
    val createQueuedText = stringResource(Res.string.p2_empty_create_prompt_queued)
    val createUnavailableText = stringResource(Res.string.p2_empty_create_prompt_unavailable)
    val labels by produceState<Map<String, List<String>>>(emptyMap(), runtime, resolvedHost) {
        value = emptyMap()
        val installed = runtime
        if (installed != null) {
            combine(
                installed.registry.observeChannels(),
                resolvedHost.providers.providerModels,
                resolvedHost.comfyRepository.observeTemplates(),
                resolvedHost.comfyRepository.observeEffectiveWorkflows(),
                resolvedHost.comfyRepository.observeHosts(),
            ) { channels, models, templates, workflows, hosts ->
                val hostNames = hosts.associate { it.id to it.name }
                val names = models.associate { "cloud:${it.id}" to listOf(it.name, it.providerName) } +
                    templates.associate { it.template.channelId to listOfNotNull(it.template.name, hostNames[it.template.hostId]) } +
                    workflows.associate { it.workflow.channelId to listOfNotNull(it.workflow.name, hostNames[it.workflow.hostId]) }
                channels.associate { it.id to (names[it.id] ?: listOf(it.id)) } + names
            }.collect { value = it }
        }
    }
    val pending by produceState<Set<String>>(emptySet(), runtime) {
        value = emptySet()
        runtime?.pendingRegistrations?.collect { value = it }
    }
    return remember(
        resolvedHost, runtime, labels, pending, sessionId, source, openRoute, sendPanelMessage, sendSessionPrompt,
        conflict, invalid, failed, createPromptText, createSentText, createQueuedText, createUnavailableText,
    ) {
        val dispatcher = resolvedHost.reviewDispatcher
        val sendReview: (suspend () -> ReviewDispatch)? = if (sendPanelMessage != null) {
            suspend { dispatcher.send(sessionId) { text, origin -> sendPanelMessage(text, origin) } }
        } else {
            null
        }
        val requestCreate: (suspend () -> Pair<InfinityStatusKind, String>)? = if (sendSessionPrompt != null) {
            suspend {
                when (sendSessionPrompt(createPromptText)) {
                    ProductionChatSendOutcome.STARTED -> InfinityStatusKind.Success to createSentText
                    ProductionChatSendOutcome.QUEUED -> InfinityStatusKind.Info to createQueuedText
                    else -> InfinityStatusKind.Error to createUnavailableText
                }
            }
        } else {
            null
        }
        ProductionPanelServices(
            sendReview = sendReview,
            reconcileReviews = { dispatcher.reconcile(sessionId) },
            auditFiles = { resolvedHost.fileAudit.scan(sessionId) },
            cutExport = resolvedHost.cutExport,
            planner = if (runtime != null) resolvedHost.shotGenerationPlanner else null,
            queue = if (runtime != null) resolvedHost.mediaGenerationQueue else null,
            registry = if (runtime != null) resolvedHost.mediaChannelRegistry else null,
            projectSourcePrefix = { ProductionSourceRef.projectPrefix(it.id) },
            shotSourceRef = { production, location ->
                ProductionSourceRef(production.id, location.episode.id, location.shot.code).encode()
            },
            channelLabel = { labels[it]?.formatChannelLabel() ?: it },
            channelLabelSegments = { labels[it] ?: listOf(it) },
            openRoute = openRoute,
            requestContentChange = { revision, location, proposed ->
                requestShotContentChange(source, sessionId, revision, location, proposed, conflict, invalid, failed)
            },
            pendingRegistrations = pending,
            previsStore = resolvedHost.previsStore,
            comfyRepository = resolvedHost.comfyRepository,
            comfyChainStore = resolvedHost.comfyChainStore,
            comfyExecutionEngine = resolvedHost.comfyExecutionEngine,
            requestCreateProduction = requestCreate,
        )
    }
}
