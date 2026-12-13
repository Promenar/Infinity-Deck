package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable

/** 桌面端默认不内置媒体设置子页，待 Wave 4 合入后由宿主经 `mediaSettingsSlot` 接入。 */
internal actual fun defaultProductionMediaSettingsSlot(
    openRoute: ((String) -> Unit)?,
): (@Composable (onDismiss: () -> Unit) -> Unit)? = null
