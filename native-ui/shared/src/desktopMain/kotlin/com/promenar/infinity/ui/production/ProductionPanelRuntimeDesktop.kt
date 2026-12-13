package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable

/** 桌面端运行时宿主由窗口根经 [LocalProductionPanelRuntimeHost] 或入参注入。 */
@Composable
internal actual fun rememberDefaultProductionPanelRuntimeHost(): ProductionPanelRuntimeHost? = null
