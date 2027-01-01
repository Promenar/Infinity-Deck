package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.settings.SettingsViewModel
import com.promenar.infinity.ui.skills.SkillCatalogViewModel

@Composable
internal actual fun rememberVisibleProviderModels(): List<ModelInfo> {
    val context = LocalContext.current
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(context.applicationContext as Application),
    )
    val providerModels by settingsViewModel.providerModels.collectAsStateWithLifecycle()
    val providers by settingsViewModel.providers.collectAsStateWithLifecycle()
    val visibleLocalModels = LocalSessionModelBridge.rememberVisibleLocalModels()
    return remember(providerModels, providers, visibleLocalModels) {
        val localProviderIds = providers.filter { it.protocolType is ProtocolType.Local }.mapTo(mutableSetOf()) { it.id }
        val filtered = filterLocalInferenceModels(
            models = providerModels,
            localProviderIds = localProviderIds,
            localInferenceAvailable = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        )
        LocalSessionModelBridge.mergeVisibleModels(
            persistedModels = filtered,
            visibleLocalModels = visibleLocalModels,
            localProviderIds = localProviderIds,
            localInferenceAvailable = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        )
    }
}

@Composable
internal actual fun rememberVisibleLocalModels(): List<ModelInfo> =
    LocalSessionModelBridge.rememberVisibleLocalModels()

@Composable
internal actual fun rememberSessionActiveLocalModel(): SessionSettingsActiveLocalModel? {
    val loaded = LocalSessionModelBridge.rememberActiveLocalModelInfo() ?: return null
    return remember(loaded) {
        SessionSettingsActiveLocalModel(
            model = loaded,
            providerId = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID,
            providerName = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
        )
    }
}

@Composable
internal actual fun rememberSessionToolsHost(sessionId: String?): SessionToolsHostState {
    val context = LocalContext.current
    val skillsViewModel: SkillCatalogViewModel = viewModel(
        factory = SkillCatalogViewModel.factory(context.applicationContext as Application),
    )
    LaunchedEffect(sessionId) { skillsViewModel.bind(sessionId) }
    val skillsState by skillsViewModel.state.collectAsStateWithLifecycle()
    val skillsError by skillsViewModel.error.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val localNotice = LocalInfinityNoticeController.current
    LaunchedEffect(skillsError, localNotice) {
        skillsError?.let { message ->
            val text = resources.getString(R.string.skills_runtime_error, message)
            localNotice?.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.CHAT)
                ?: Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            skillsViewModel.consumeError()
        }
    }
    val mcpSettings = (context.applicationContext as? InfinityApplication)?.mcpConnectionSettings
    return SessionToolsHostState(
        skillsSummary = sessionSkillsSummary(skillsState),
        mcpConnectionSettings = mcpSettings,
    )
}

@Composable
internal actual fun rememberSessionProviderManager(): ProviderManager? =
    remember { runCatching { ProviderManager.getInstance() }.getOrNull() }
