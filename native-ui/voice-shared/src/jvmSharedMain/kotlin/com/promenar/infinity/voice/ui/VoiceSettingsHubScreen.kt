@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.recording.RecordingHotwordLibrary
import com.promenar.infinity.recording.RecordingSettingsScreen
import com.promenar.infinity.recording.RecordingVoiceLibrary
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_settings_local_backup_subtitle
import com.promenar.infinity.voice.resources.voice_settings_local_backup_title
import com.promenar.infinity.voice.resources.voice_settings_model_center_subtitle
import com.promenar.infinity.voice.resources.voice_settings_model_center_title
import com.promenar.infinity.voice.resources.voice_settings_p1_section
import com.promenar.infinity.voice.resources.voice_settings_pin_shortcut_subtitle
import com.promenar.infinity.voice.resources.voice_settings_pin_shortcut_title
import com.promenar.infinity.voice.resources.voice_settings_quick_tile_subtitle
import com.promenar.infinity.voice.resources.voice_settings_quick_tile_title
import com.promenar.infinity.voice.resources.voice_settings_system_section
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import org.jetbrains.compose.resources.stringResource

/**
 * Infinity Voice 设置中心与子页栈：
 * - 直接复用 `:feature-recording-ui` 的 [RecordingSettingsScreen]、[RecordingHotwordLibrary]、[RecordingVoiceLibrary]；
 * - 接入「离线模型中心」[VoiceModelCenterScreen] 与「本地加密备份与迁移」[VoiceBackupScreen]。
 */
@Composable
internal fun VoiceSettingsHubScreen(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    initialSubRoute: VoiceSettingsSubRoute? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSubRouteName by rememberSaveable(initialSubRoute) {
        mutableStateOf(initialSubRoute?.name)
    }
    LaunchedEffect(initialSubRoute) {
        if (initialSubRoute != null) {
            activeSubRouteName = initialSubRoute.name
        }
    }
    val activeSubRoute = activeSubRouteName?.let { raw ->
        VoiceSettingsSubRoute.entries.firstOrNull { it.name == raw }
    }

    val popSubRoute: () -> Unit = {
        if (activeSubRoute != null) {
            if (initialSubRoute != null && activeSubRoute == initialSubRoute) {
                activeSubRouteName = null
                onBack()
            } else {
                activeSubRouteName = null
            }
        } else {
            onBack()
        }
    }

    BackHandler(enabled = true, onBack = popSubRoute)

    InfinityPageStack(
        pages = listOfNotNull(activeSubRoute),
        popped = activeSubRoute?.let { emptyList() },
        onPop = { activeSubRouteName = null },
        modifier = modifier.fillMaxSize(),
    ) { stack ->
        when (stack.lastOrNull()?.let(::resolveVoiceSettingsDestination)) {
            VoiceSettingsSubRouteDestination.HOTWORD_LIBRARY -> CompositionLocalProvider(
                LocalInfinitySettingsPaneRoot provides false,
            ) {
                RecordingHotwordLibrary(
                    controller = runtime.controller,
                    onBack = popSubRoute,
                )
            }
            VoiceSettingsSubRouteDestination.VOICE_LIBRARY -> CompositionLocalProvider(
                LocalInfinitySettingsPaneRoot provides false,
            ) {
                RecordingVoiceLibrary(
                    controller = runtime.controller,
                    onBack = popSubRoute,
                )
            }
            VoiceSettingsSubRouteDestination.OFFLINE_MODEL_CENTER -> CompositionLocalProvider(
                LocalInfinitySettingsPaneRoot provides false,
            ) {
                VoiceModelCenterScreen(
                    runtime = runtime,
                    platformHost = platformHost,
                    onBack = popSubRoute,
                )
            }
            VoiceSettingsSubRouteDestination.LOCAL_BACKUP -> CompositionLocalProvider(
                LocalInfinitySettingsPaneRoot provides false,
            ) {
                VoiceBackupScreen(
                    runtime = runtime,
                    platformHost = platformHost,
                    onBack = popSubRoute,
                )
            }
            null -> RecordingSettingsScreen(
                controller = runtime.controller,
                onBack = onBack,
                onQuickModels = {
                    activeSubRouteName = VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER.name
                },
                onLocalModels = {
                    activeSubRouteName = VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER.name
                },
                localInferenceAvailable = true,
                shortcutsSection = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProvideUniformRowHeight(twoLine = true) {
                            InfinitySettingsSection(
                                title = stringResource(Res.string.voice_settings_p1_section),
                            ) {
                                InfinitySettingsItem(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = stringResource(Res.string.voice_settings_model_center_title),
                                    subtitle = stringResource(Res.string.voice_settings_model_center_subtitle),
                                    showChevron = true,
                                    onClick = {
                                        activeSubRouteName = VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER.name
                                    },
                                )
                                InfinityGroupDivider()
                                InfinitySettingsItem(
                                    icon = Icons.Rounded.FolderZip,
                                    title = stringResource(Res.string.voice_settings_local_backup_title),
                                    subtitle = stringResource(Res.string.voice_settings_local_backup_subtitle),
                                    showChevron = true,
                                    onClick = {
                                        activeSubRouteName = VoiceSettingsSubRoute.P1_LOCAL_BACKUP.name
                                    },
                                )
                            }
                        }

                        val addTile = platformHost.onAddQuickTile
                        val pinShortcut = platformHost.onPinShortcut
                        if (addTile != null || pinShortcut != null) {
                            ProvideUniformRowHeight(twoLine = true) {
                                InfinitySettingsSection(
                                    title = stringResource(Res.string.voice_settings_system_section),
                                ) {
                                    if (addTile != null) {
                                        InfinitySettingsItem(
                                            icon = Icons.Rounded.Widgets,
                                            title = stringResource(Res.string.voice_settings_quick_tile_title),
                                            subtitle = stringResource(Res.string.voice_settings_quick_tile_subtitle),
                                            showChevron = true,
                                            onClick = addTile,
                                        )
                                    }
                                    if (addTile != null && pinShortcut != null) {
                                        InfinityGroupDivider()
                                    }
                                    if (pinShortcut != null) {
                                        InfinitySettingsItem(
                                            icon = Icons.Rounded.PushPin,
                                            title = stringResource(Res.string.voice_settings_pin_shortcut_title),
                                            subtitle = stringResource(Res.string.voice_settings_pin_shortcut_subtitle),
                                            showChevron = true,
                                            onClick = pinShortcut,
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
}
