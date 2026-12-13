package com.promenar.infinity.ui.git

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication

/** Android 端从 [InfinityApplication] 自动装配 Git 变更面板 ViewModel 工厂。 */
internal fun GitPanelViewModel.Companion.factory(
    application: Application,
    sessionId: String,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return factory(
        sessionId = sessionId,
        service = app.gitChangesService,
        listWorktrees = app.branchControls::listWorktrees,
        statusCache = app.gitStatusCache,
    )
}

@Composable
internal actual fun rememberPlatformGitPanelViewModelFactory(sessionId: String): ViewModelProvider.Factory? {
    val application = LocalContext.current.applicationContext as? InfinityApplication ?: return null
    return remember(application, sessionId) {
        GitPanelViewModel.factory(
            sessionId = sessionId,
            service = application.gitChangesService,
            listWorktrees = application.branchControls::listWorktrees,
            statusCache = application.gitStatusCache,
        )
    }
}
