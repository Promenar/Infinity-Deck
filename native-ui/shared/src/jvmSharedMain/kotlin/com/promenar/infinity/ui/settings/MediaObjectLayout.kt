@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.promenar.infinity.data.mediagen.cloud.MediaTariff
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.SettingsObjectLayout
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.rememberLastNonNull
import com.promenar.infinity.ui.theme.selectionIndicator

/** 直达对象不存在时仍展示原对象的缺失提示，普通目录则按当前宽度重新定位。 */
internal fun mediaObjectId(ids: List<String>, requested: String?, deepLink: String?, wide: Boolean): String? =
    when {
        requested != null && (requested == deepLink || requested in ids) -> requested
        wide -> ids.firstOrNull()
        else -> null
    }

/** 桌面按页面进入检查一次，等待首次快照，后续选择和缩放均不参与触发。移动端详情另按主机恢复。 */
internal fun mediaProbeOnEntry(desktop: Boolean, loaded: Boolean, directHost: Boolean) =
    if (desktop) loaded else !directHost

/** 只在当前页面的存活期内共享模型草稿，身份与保存过的基准分别校验。 */
internal class MediaModelDrafts {
    internal class Draft(val baseTariff: MediaTariff?, val baseVoice: String) {
        var tariff by mutableStateOf(MediaTariffDraft.from(baseTariff))
        var voice by mutableStateOf(baseVoice)
        var editing by mutableStateOf(false)
    }

    private val byId = mutableMapOf<String, Draft>()

    fun forModel(id: String, tariff: MediaTariff?, voice: String): Draft {
        val last = byId[id]
        if (last != null && last.baseTariff == tariff && last.baseVoice == voice) return last
        return Draft(tariff, voice).also { draft ->
            if (last != null && last.baseTariff == tariff) {
                draft.tariff = last.tariff
                draft.editing = last.editing
            }
            if (last != null && last.baseVoice == voice) draft.voice = last.voice
            byId[id] = draft
        }
    }
}

@Composable
internal fun Modifier.mediaObjectSelection(active: Boolean?): Modifier {
    if (active == null) return this
    val motion = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    val color by animateColorAsState(
        if (active) MaterialTheme.colorScheme.selectionIndicator() else Color.Transparent,
        tween(if (motion) 145 else 0), label = "媒体目录选中",
    )
    return clip(MaterialTheme.shapes.medium).background(color).semantics { selected = active }
}

/** 移动端仍用原导航栈，桌面在同一内容区切换目录与详情，缩放时不重新创建编辑器。 */
@Composable
internal fun MediaObjectLayout(
    ids: List<String>,
    deepLink: String?,
    onBack: () -> Unit,
    openMobile: (String) -> Unit,
    directory: @Composable (selected: String?, select: (String) -> Unit) -> Unit,
    detail: @Composable (id: String, back: () -> Unit) -> Unit,
) {
    if (!LocalPlatformCapabilities.current.isDesktop) {
        if (deepLink == null) directory(null, openMobile) else detail(deepLink, onBack)
        return
    }
    val motion = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    val holder = rememberSaveableStateHolder()
    var requested by rememberSaveable(deepLink) { mutableStateOf(deepLink) }
    val selected = mediaObjectId(ids, requested, deepLink, wide = false)
    val leave: () -> Unit = {
        if (deepLink == null) requested = null else onBack()
    }
    SettingsObjectLayout(
        detailVisible = selected != null,
        allowSplit = ids.isNotEmpty(),
        directory = { wide ->
            directory(mediaObjectId(ids, requested, deepLink, wide).takeIf { wide }) { requested = it }
        },
        detail = { wide ->
            val current = mediaObjectId(ids, requested, deepLink, wide)
            val active = rememberLastNonNull(current)
            if (wide && current != null && requested != current) SideEffect { requested = current }
            BackHandler(enabled = !wide && selected != null && deepLink == null, onBack = leave)
            if (active != null) CompositionLocalProvider(LocalInfinitySettingsPaneRoot provides wide) {
                Crossfade(active, animationSpec = tween(if (motion) 165 else 0), label = "媒体对象详情") { id ->
                    holder.SaveableStateProvider(id) { detail(id, leave) }
                }
            }
        },
    )
}
