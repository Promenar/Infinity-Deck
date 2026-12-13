package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication

/** Android NavGraph 入口薄壳：读取 [InfinityApplication.agentNetworkAccess] 后委托跨端网络访问页。 */
@Composable
fun NetworkAccessSettingsScreen(
    onBack: () -> Unit,
    onOpenTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)? = null,
) {
    val access = (LocalContext.current.applicationContext as InfinityApplication).agentNetworkAccess
    val snapshot by access.snapshot.collectAsStateWithLifecycle()
    NetworkAccessSettingsHost(
        snapshot = snapshot,
        onBack = onBack,
        onOpenTailscale = onOpenTailscale,
        onOpenBuiltInProxy = onOpenBuiltInProxy,
    )
}
