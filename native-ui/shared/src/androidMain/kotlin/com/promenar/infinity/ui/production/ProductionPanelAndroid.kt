package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable
import com.promenar.infinity.ui.settings.MediaSettingsPanelHost

/** Android 端默认媒体设置子页：自动接入现有 [MediaSettingsPanelHost]。 */
internal actual fun defaultProductionMediaSettingsSlot(
    openRoute: ((String) -> Unit)?,
): (@Composable (onDismiss: () -> Unit) -> Unit)? {
    if (openRoute == null) return null
    val slot: @Composable (onDismiss: () -> Unit) -> Unit = { onDismiss ->
        MediaSettingsPanelHost(
            onClose = onDismiss,
            openOutside = { route ->
                onDismiss()
                openRoute(route)
            },
        )
    }
    return slot
}
