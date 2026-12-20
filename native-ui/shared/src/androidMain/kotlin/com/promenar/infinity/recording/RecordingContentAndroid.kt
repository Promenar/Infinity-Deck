package com.promenar.infinity.recording

import android.content.Context
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.core.recording.R
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_add_tile
import com.promenar.infinity.recording.resources.recording_pin_shortcut
import com.promenar.infinity.recording.resources.recording_play
import com.promenar.infinity.recording.resources.recording_shortcuts
import com.promenar.infinity.recording.resources.recording_tile_manual
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import org.jetbrains.compose.resources.stringResource

private fun Context.recordingShortcut() = ShortcutInfo.Builder(this, "open_recording")
    .setShortLabel(getString(R.string.recording_start))
    .setIcon(AndroidIcon.createWithResource(this, R.drawable.ic_recording_mic))
    .setIntent(recordingIntent(this, autoStart = true))
    .build()

internal fun registerRecordingShortcut(context: Context) {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return
    runCatching {
        if (manager.dynamicShortcuts.none { it.id == "open_recording" }) {
            manager.addDynamicShortcuts(listOf(context.recordingShortcut()))
        }
    }
}

/** 兼容既有 Android 导航与 Activity 调用签名，透传至共享 [RecordingSetupPage]。 */
@Composable
internal fun RecordingSetupPage(onFinish: () -> Unit, firstRun: Boolean = true) {
    DeckRecordingMarkdownBridge.install()
    val app = LocalContext.current.applicationContext as InfinityApplication
    val catalogRecommendations by ModelCatalogRuntime.localRecommendationsFlow.collectAsStateWithLifecycle()
    RecordingSetupPage(
        controller = app.recordings,
        onFinish = onFinish,
        firstRun = firstRun,
        supportsLocalInference = app.localInferenceRuntimeGate.isAvailable,
        recommendations = catalogRecommendations,
    )
}

/** 兼容既有 Android 导航调用签名，保留快捷磁贴与桌面固定快捷方式分区。 */
@Composable
internal fun RecordingSettingsScreen(
    onBack: () -> Unit,
    onQuickModels: () -> Unit,
    onLocalModels: () -> Unit,
) {
    DeckRecordingMarkdownBridge.install()
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val shortcuts = context.getSystemService(ShortcutManager::class.java)
    val catalogRecommendations by ModelCatalogRuntime.localRecommendationsFlow.collectAsStateWithLifecycle()
    val hostConfig = LocalRecordingUiHostConfig.current.copy(
        localInferenceAvailable = app.localInferenceRuntimeGate.isAvailable,
        localRecommendations = catalogRecommendations,
    )
    CompositionLocalProvider(LocalRecordingUiHostConfig provides hostConfig) {
        RecordingSettingsScreen(
            controller = app.recordings,
            onBack = onBack,
            onQuickModels = onQuickModels,
            onLocalModels = onLocalModels,
            localInferenceAvailable = app.localInferenceRuntimeGate.isAvailable,
            shortcutsSection = {
                InfinitySettingsSection(title = stringResource(Res.string.recording_shortcuts)) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.recording_add_tile),
                            onClick = { requestAddRecordingTile(context) },
                        )
                    } else {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.recording_add_tile),
                            subtitle = stringResource(Res.string.recording_tile_manual),
                            onClick = {},
                            enabled = false,
                        )
                    }
                    if (shortcuts?.isRequestPinShortcutSupported == true) {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.recording_pin_shortcut),
                            onClick = {
                                runCatching { shortcuts.requestPinShortcut(context.recordingShortcut(), null) }
                            },
                        )
                    }
                }
            },
        )
    }
}

@Composable
internal fun LibraryRecordingPlayback(documentId: String) {
    val context = LocalContext.current
    val controller = (context.applicationContext as? InfinityApplication)?.recordings ?: return
    val state by controller.state.collectAsStateWithLifecycle()
    if (state.sessions.none { it.id == documentId && it.durationMs > 0 }) return
    InfinityIconButton(
        icon = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(Res.string.recording_play),
        onClick = {
            context.startActivity(recordingIntent(context).putExtra("viewSession", documentId))
        },
    )
}
