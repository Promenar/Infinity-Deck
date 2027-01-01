package com.promenar.infinity.ui.settings

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.navigation.composablePage
import com.promenar.infinity.navigation.encodeRouteComponent
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_settings_missing
import com.promenar.infinity.resources.media_settings_title
import org.jetbrains.compose.resources.stringResource
import java.util.UUID

/** 制作面板与设置首页通过此组路由进入 ComfyUI 与媒体明细页面。 */
object MediaSettingsRoutes {
    const val MODELS = "media_models"
    const val MODEL = "media_model/{modelId}"
    const val COMFY_HUB = NavDestinations.COMFY_HUB
    const val HOST = "comfy_host/{hostId}"
    const val HOST_FORM = "comfy_host_form?hostId={hostId}"
    const val TEMPLATE = "comfy_template/{templateId}"
    const val WORKFLOW_EDITOR = "comfy_workflow_editor?hostId={hostId}&workflowId={workflowId}"

    fun model(id: String) = "media_model/${encodeRouteComponent(id)}"
    fun host(id: String) = "comfy_host/${encodeRouteComponent(id)}"
    fun hostForm(id: String? = null) = if (id == null) "comfy_host_form" else "comfy_host_form?hostId=${encodeRouteComponent(id)}"
    fun template(id: String) = "comfy_template/${encodeRouteComponent(id)}"
    fun workflowEditor(hostId: String, workflowId: String? = null): String =
        if (workflowId == null) "comfy_workflow_editor?hostId=${encodeRouteComponent(hostId)}"
        else "comfy_workflow_editor?hostId=${encodeRouteComponent(hostId)}&workflowId=${encodeRouteComponent(workflowId)}"
}

/** 桌面端壳或测试可通过此 CompositionLocal 注入 [MediaSettingsViewModel] 工厂。 */
val LocalMediaSettingsViewModelFactory = staticCompositionLocalOf<ViewModelProvider.Factory?> { null }

@Composable
internal expect fun rememberPlatformMediaSettingsViewModelFactory(): ViewModelProvider.Factory?

@Composable
internal expect fun MediaSettingsResumeEffect(key: Any?, onResume: () -> Unit)

@Composable
internal fun mediaSettingsViewModel(): MediaSettingsViewModel {
    val factory = LocalMediaSettingsViewModelFactory.current
        ?: rememberPlatformMediaSettingsViewModelFactory()
        ?: error("未提供 MediaSettingsViewModel 工厂，请通过 LocalMediaSettingsViewModelFactory 注入")
    return viewModel(factory = factory)
}

@Composable
private fun MediaModelsDestination(navigator: SettingsNavigator, initialId: String? = null) {
    val vm = mediaSettingsViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val drafts = remember(vm) { MediaModelDrafts() }
    val modelIds = remember(state.snapshot) {
        state.groups.values.flatten().mapNotNull { it.modelId }.distinct()
    }
    MediaObjectLayout(
        ids = modelIds,
        deepLink = initialId,
        onBack = navigator::back,
        openMobile = { navigator.open(MediaSettingsRoutes.model(it)) },
        directory = { selected, select ->
            MediaModelsScreenContent(
                state = state,
                selectedModelId = selected,
                onBack = navigator::back,
                onMoveUp = vm::moveChannelUp,
                onOpen = { row ->
                    when {
                        row.modelId != null -> select(row.modelId)
                        row.workflowHostId != null && row.workflowId != null && row.templateId == null ->
                            navigator.open(MediaSettingsRoutes.workflowEditor(row.workflowHostId, row.workflowId))
                        row.templateId != null -> navigator.open(MediaSettingsRoutes.template(row.templateId))
                    }
                },
                onProviders = { navigator.open(NavDestinations.PROVIDER_LIST) },
                onRetry = vm::reload,
            )
        },
        detail = { id, back ->
            val model = state.snapshot.models.firstOrNull { it.id == id && it.effectiveMediaSettings() != null }
            if (model == null) MediaMissingScreen(state, back, vm::reload) else {
                MediaModelDetailScreenContent(
                    model,
                    state,
                    onBack = back,
                    onMode = { vm.setReferenceMode(id, it) },
                    onReferenceUp = { vm.moveReferenceUp(id, it) },
                    onSaveVoice = { voice, saved -> vm.saveVoiceId(id, voice, saved) },
                    onSaveTariff = { draft, saved -> vm.saveTariff(id, draft, saved) },
                    onRetry = vm::reload,
                    drafts = drafts,
                )
            }
        },
    )
}

@Composable
private fun ComfyHostsDestination(navigator: SettingsNavigator, initialId: String? = null) {
    val vm = mediaSettingsViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val desktop = LocalPlatformCapabilities.current.isDesktop
    if (mediaProbeOnEntry(desktop, state.loaded, directHost = initialId != null)) {
        MediaSettingsResumeEffect(vm, vm::checkConnections)
    }
    MediaObjectLayout(
        ids = remember(state.snapshot.hosts) { state.snapshot.hosts.map { it.id } },
        deepLink = initialId,
        onBack = navigator::back,
        openMobile = { navigator.open(MediaSettingsRoutes.host(it)) },
        directory = { selected, select ->
            ComfyHubScreenContent(
                state = state,
                selectedHostId = selected,
                onBack = navigator::back,
                onOpenHost = select,
                onAddHost = { navigator.open(MediaSettingsRoutes.hostForm()) },
                onCheckAll = vm::checkConnections,
                onRetry = vm::reload,
            )
        },
        detail = { id, back ->
            val host = state.snapshot.hosts.firstOrNull { it.id == id }
            if (host == null) MediaMissingScreen(state, back, vm::reload) else {
                if (!desktop) MediaSettingsResumeEffect(host, vm::checkConnections)
                ComfyHostScreenContent(
                    host = host,
                    state = state,
                    onBack = back,
                    onEdit = { navigator.open(MediaSettingsRoutes.hostForm(id)) },
                    onDelete = { vm.removeHost(id, back) },
                    onOpenTemplate = { navigator.open(MediaSettingsRoutes.template(it)) },
                    onOpenWorkflowEditor = { wfId -> navigator.open(MediaSettingsRoutes.workflowEditor(id, wfId)) },
                    onNewWorkflow = { navigator.open(MediaSettingsRoutes.workflowEditor(id)) },
                    onPreflightWorkflow = vm::preflightWorkflow,
                    onDeleteWorkflow = { wfId -> vm.deleteWorkflow(wfId) },
                    onSaveSubmitter = { scriptId, fileName, displayName, description, sourceKind, protocol, sourceText, supportFiles, runDryRun, onDone ->
                        vm.saveSubmitter(
                            hostId = id,
                            scriptId = scriptId,
                            fileName = fileName,
                            displayName = displayName,
                            description = description,
                            sourceKind = sourceKind,
                            protocol = protocol,
                            sourceText = sourceText,
                            supportFiles = supportFiles,
                            runDryRun = runDryRun,
                            onSaved = onDone,
                        )
                    },
                    onDryRunSubmitter = { scriptId -> vm.dryRunSubmitter(id, scriptId) },
                    onDryRunAllSubmitters = { vm.dryRunAllSubmitters(id) },
                    onDeleteSubmitter = { scriptId -> vm.deleteSubmitter(id, scriptId) },
                    onReadSubmitterSource = { scriptId -> vm.readSubmitterSource(id, scriptId) },
                    onPreflight = { vm.preflightHost(id) },
                    onCheck = vm::checkConnections,
                    onRetry = vm::reload,
                )
            }
        },
    )
}

fun NavGraphBuilder.mediaSettingsDestinations(navigator: SettingsNavigator) {
    composablePage(MediaSettingsRoutes.MODELS) { entry ->
        navigator.Page(entry) { MediaModelsDestination(navigator) }
    }
    composablePage(MediaSettingsRoutes.COMFY_HUB) { entry ->
        navigator.Page(entry) { ComfyHostsDestination(navigator) }
    }
    composablePage(MediaSettingsRoutes.MODEL, arguments = listOf(navArgument("modelId") { type = NavType.StringType })) { entry ->
        navigator.Page(entry) {
            MediaModelsDestination(navigator, entry.arguments?.read { getStringOrNull("modelId") }.orEmpty())
        }
    }
    composablePage(MediaSettingsRoutes.HOST, arguments = listOf(navArgument("hostId") { type = NavType.StringType })) { entry ->
        navigator.Page(entry) {
            ComfyHostsDestination(navigator, entry.arguments?.read { getStringOrNull("hostId") }.orEmpty())
        }
    }
    composablePage(
        MediaSettingsRoutes.WORKFLOW_EDITOR,
        arguments = listOf(
            navArgument("hostId") { type = NavType.StringType },
            navArgument("workflowId") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { entry ->
        navigator.Page(entry) {
            val vm = mediaSettingsViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val hostId = entry.arguments?.read { getStringOrNull("hostId") }.orEmpty()
            val wfId = entry.arguments?.read { getStringOrNull("workflowId") }
            val host = state.snapshot.hosts.firstOrNull { it.id == hostId }
            val existing = wfId?.let { target -> state.snapshot.workflows.firstOrNull { it.workflow.workflowId == target }?.workflow }
            if (host == null || (wfId != null && state.loaded && existing == null)) {
                MediaMissingScreen(state, { navigator.back() }, vm::reload)
            } else {
                ComfyWorkflowEditorScreenContent(
                    host = host,
                    existingWorkflow = existing,
                    submitters = state.snapshot.submitters,
                    state = state,
                    onBack = { navigator.back() },
                    onSave = { wf -> vm.saveWorkflow(wf) { navigator.back() } },
                    onRetry = vm::reload,
                )
            }
        }
    }
    composablePage(
        MediaSettingsRoutes.HOST_FORM,
        arguments = listOf(navArgument("hostId") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        navigator.Page(entry) {
            val vm = mediaSettingsViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val id = entry.arguments?.read { getStringOrNull("hostId") }
            val newId = remember { UUID.randomUUID().toString() }
            val host = state.snapshot.hosts.firstOrNull { it.id == id }
            if (!state.loaded || (id != null && host == null)) MediaMissingScreen(state, { navigator.back() }, vm::reload) else {
                ComfyHostFormScreenContent(
                    host,
                    id != null && id in state.snapshot.credentialHosts,
                    state,
                    onBack = { navigator.back() },
                    onSave = { draft, credential ->
                        vm.saveHost(draft.toHost(id ?: newId, host), credential) { navigator.back() }
                    },
                    onRetry = vm::reload,
                )
            }
        }
    }
    composablePage(MediaSettingsRoutes.TEMPLATE, arguments = listOf(navArgument("templateId") { type = NavType.StringType })) { entry ->
        navigator.Page(entry) {
            val vm = mediaSettingsViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val id = entry.arguments?.read { getStringOrNull("templateId") }.orEmpty()
            val template = state.snapshot.templates.firstOrNull { it.template.id == id }
            if (template == null) MediaMissingScreen(state, { navigator.back() }, vm::reload) else {
                ComfyTemplateScreenContent(
                    template,
                    state,
                    onBack = { navigator.back() },
                    onLock = { vm.lockTemplate(id, it) },
                    onPreflight = { vm.preflight(id) },
                    onRetry = vm::reload,
                )
            }
        }
    }
}

@Composable
private fun MediaMissingScreen(state: MediaSettingsUiState, onBack: () -> Unit, onRetry: () -> Unit) {
    MediaSettingsPage(stringResource(Res.string.media_settings_title), onBack) {
        MediaOperationState(state, onRetry)
        if (state.loaded) MediaNotice(stringResource(Res.string.media_settings_missing))
    }
}
