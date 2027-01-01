package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.SettingsObjectLayout
import com.promenar.infinity.ui.common.rememberSettingsObjectSplit
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.welcome.saveSharedProviderConfiguration

/** 对象切换只替换详情。表单额外记录返回目标，跨对象切换不会积累历史层级。 */
internal sealed interface ProviderPage {
    data object Directory : ProviderPage
    data object Local : ProviderPage
    data class Models(val id: String) : ProviderPage
    data class Form(val id: String?, val back: ProviderPage) : ProviderPage

    val storageKey: String
        get() = when (this) {
            Directory -> "directory"
            Local -> "local"
            is Models -> "models:$id"
            is Form -> id?.let { "edit:$it" } ?: "create"
        }

    fun save(): List<String> = listOf(storageKey, (this as? Form)?.back?.storageKey.orEmpty())

    fun withDefault(split: Boolean, first: String?): ProviderPage =
        if (split && this == Directory && first != null) Models(first) else this

    fun duringExit(previous: ProviderPage): ProviderPage = if (this == Directory) previous else this

    fun edit(id: String?, split: Boolean, supported: Boolean = true): Form {
        val previous = when {
            split && id != null && supported -> Models(id)
            this is Form -> back
            else -> this
        }
        return Form(id, previous)
    }

    fun afterRemoval(id: String, first: String?, split: Boolean): ProviderPage = when (this) {
        is Form -> if (this.id == id) Directory.withDefault(split, first) else copy(back = back.afterRemoval(id, first, split))
        is Models -> if (this.id == id) Directory.withDefault(split, first) else this
        else -> this
    }

    companion object {
        private fun base(key: String): ProviderPage = when {
            key == "local" -> Local
            key.startsWith("models:") -> Models(key.removePrefix("models:"))
            else -> Directory
        }

        fun restore(saved: List<String>): ProviderPage {
            val key = saved.first()
            return when {
                key == "create" -> Form(null, base(saved.last()))
                key.startsWith("edit:") -> Form(key.removePrefix("edit:"), base(saved.last()))
                else -> base(key)
            }
        }
    }
}

private val providerPageSaver = listSaver<ProviderPage, String>(save = { it.save() }, restore = { ProviderPage.restore(it) })

private class LastProviderPageHolder(var value: ProviderPage)

/** 对外仍由设置导航图承载旧路由。目录、模型与表单共用原有管理器和设置层视图模型。 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopProviderWorkspace(
    graph: DesktopAppGraph,
    viewModel: ProviderSettingsViewModel,
    localEntry: ProviderLocalEntryState?,
    initial: ProviderPage = ProviderPage.Directory,
    onExit: () -> Unit,
    onOpenMediaModel: (String) -> Unit,
) {
    val providers by viewModel.providers.collectAsState()
    val unsupported by viewModel.unsupportedProviders.collectAsState()
    val ids = remember(providers) { providers.map { it.id }.toSet() }
    val allIds = remember(ids, unsupported) { ids + unsupported.map { it.id } }
    val first = providers.firstOrNull()?.id
    val holder = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val requests = remember(scope) { ProviderSyncRequests(scope) }
    val drafts = remember { mutableMapOf<String, ProviderFormDraft>() }
    var previousIds by remember { mutableStateOf(allIds) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 宽屏首帧直接按当前可用宽度派生初始分栏与默认选中页，消除首帧 Directory -> Models 二次重组。
        val initialWide = rememberSettingsObjectSplit(maxWidth) && first != null
        var page by rememberSaveable(stateSaver = providerPageSaver) {
            mutableStateOf(initial.withDefault(initialWide, first))
        }
        var split by remember { mutableStateOf(initialWide) }

        LaunchedEffect(allIds) {
            for (removed in previousIds - allIds) {
                requests.remove(removed)
                holder.removeState(ProviderPage.Models(removed).storageKey)
                holder.removeState(ProviderPage.Form(removed, ProviderPage.Directory).storageKey)
                drafts.remove(ProviderPage.Form(removed, ProviderPage.Directory).storageKey)
                page = page.afterRemoval(removed, first, split)
            }
            previousIds = allIds
        }

        fun backFrom(shown: ProviderPage) {
            if (shown != page) return
            if (shown is ProviderPage.Form) drafts.remove(shown.storageKey)
            when {
                shown == initial -> onExit()
                shown is ProviderPage.Form -> page = shown.back
                initial != ProviderPage.Directory -> onExit()
                else -> page = ProviderPage.Directory
            }
        }

        BackHandler(enabled = page != ProviderPage.Directory && (!split || page is ProviderPage.Form || initial != ProviderPage.Directory)) {
            backFrom(page)
        }

        SettingsObjectLayout(
            detailVisible = page != ProviderPage.Directory,
            allowSplit = first != null,
            directory = { wide ->
                holder.SaveableStateProvider(ProviderPage.Directory.storageKey) {
                    val visible = page.withDefault(wide, first)
                    val marked = if (wide) when (visible) {
                        is ProviderPage.Form -> ProviderDirectorySelection(providerId = visible.id)
                        is ProviderPage.Models -> ProviderDirectorySelection(providerId = visible.id)
                        ProviderPage.Local -> ProviderDirectorySelection(local = true)
                        ProviderPage.Directory -> null
                    } else null
                    CompositionLocalProvider(LocalProviderDirectorySelection provides marked) {
                        ProviderListScreen(
                            viewModel = viewModel,
                            onNavigateBack = onExit,
                            onAddProvider = { page = visible.edit(null, wide) },
                            onEditProvider = { page = visible.edit(it, wide, supported = it in ids) },
                            onProviderModels = { page = ProviderPage.Models(it) },
                            localEntry = localEntry,
                            onOpenLocalModels = { page = ProviderPage.Local },
                        )
                    }
                }
            },
            detail = { wide ->
                val selected = page.withDefault(wide, first)
                // 窄窗返回时外层正同时展示目录和退场详情，详情不能抢占目录的保存键；非状态引用避免触发额外重组。
                val previous = remember { LastProviderPageHolder(selected) }
                if (selected != ProviderPage.Directory) previous.value = selected
                LaunchedEffect(wide, selected) {
                    if (split != wide) split = wide
                    if (page == ProviderPage.Directory && wide && selected != ProviderPage.Directory) {
                        page = selected
                    }
                }
                AnimatedContent(
                    targetState = selected.duringExit(previous.value),
                    contentKey = { it.storageKey },
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if ((initialState is ProviderPage.Form) != (targetState is ProviderPage.Form)) {
                            InfinityMotion.sharedAxisX(targetState is ProviderPage.Form)
                        } else InfinityMotion.fadeThrough()
                    },
                    label = "provider-detail",
                ) { shown ->
                    if (shown == ProviderPage.Directory) return@AnimatedContent
                    holder.SaveableStateProvider(shown.storageKey) {
                        when (shown) {
                            ProviderPage.Directory -> Unit
                            ProviderPage.Local -> CompositionLocalProvider(
                                LocalInfinitySettingsPaneRoot provides (wide && localEntry != null),
                            ) {
                                LocalModelsDesktopEntry(graph = graph, onNavigateBack = { backFrom(shown) })
                            }
                            is ProviderPage.Models -> CompositionLocalProvider(LocalProviderSyncRequests provides requests) {
                                ProviderModelsScreen(
                                    viewModel = viewModel,
                                    providerId = shown.id,
                                    onNavigateBack = { backFrom(shown) },
                                    onEditProvider = { page = shown.edit(shown.id, wide) },
                                    onOpenMediaModel = onOpenMediaModel,
                                )
                            }
                            is ProviderPage.Form -> {
                                val draft = remember(shown.storageKey) {
                                    drafts.getOrPut(shown.storageKey) { ProviderFormDraft() }
                                }
                                fun finish(destination: ProviderPage) {
                                    if (page == shown) {
                                        drafts.remove(shown.storageKey)
                                        page = destination
                                    }
                                }
                                CompositionLocalProvider(LocalProviderFormDraft provides draft) {
                                    ProviderFormScreen(
                                        viewModel = viewModel,
                                        providerId = shown.id,
                                        onNavigateBack = { backFrom(shown) },
                                        onNavigateToModels = { shown.id?.let { finish(ProviderPage.Models(it)) } },
                                        onNavigateToLocalModels = { finish(ProviderPage.Local) },
                                        onProviderCreated = { id ->
                                            if (wide) finish(ProviderPage.Models(id)) else backFrom(shown)
                                        },
                                        localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
                                        onSave = { protocol, url, credential, model, name, _ ->
                                            saveSharedProviderConfiguration(
                                                providerManager = graph.providerManager,
                                                existingProviderId = shown.id,
                                                protocolType = protocol,
                                                baseUrl = url,
                                                credential = credential,
                                                model = model,
                                                name = name,
                                                // 桌面没有内置代理开关，沿用手机上传的值。
                                                useBuiltInProxy = null,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
