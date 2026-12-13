package com.promenar.infinity.ui.chat

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.chat.components.ResourceExplorerViewModel

@Composable
internal actual fun rememberPlatformResourceExplorerViewModel(sessionId: String): ResourceExplorerViewModel {
    val application = LocalContext.current.applicationContext as Application
    return viewModel(factory = ResourceExplorerViewModel.factory(application))
}

@Composable
internal actual fun rememberPlatformResourceExplorerServices(sessionId: String): ResourceExplorerPlatformServices {
    val app = LocalContext.current.applicationContext as InfinityApplication
    return remember(app) {
        ResourceExplorerPlatformServices(
            fileManagerServices = app.fileManagerServices,
            externalFolderManager = app.externalFolderManager,
        )
    }
}
