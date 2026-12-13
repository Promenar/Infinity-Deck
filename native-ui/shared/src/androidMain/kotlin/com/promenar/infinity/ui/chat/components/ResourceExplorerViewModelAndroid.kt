package com.promenar.infinity.ui.chat.components

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Android 兼容构造：支持直接传入 [Application] 并按原逻辑回退到 [InfinityApplication] 依赖。 */
fun ResourceExplorerViewModel(
    application: Application,
    injectedWorkspaceRepository: IWorkspaceRepository? = null,
    injectedWorkspaceAccess: ResourceExplorerWorkspaceAccess? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
): ResourceExplorerViewModel {
    val workspaceRepo = injectedWorkspaceRepository
        ?: (application as InfinityApplication).workspaceRepository
    val workspaceAccess = injectedWorkspaceAccess ?: if (injectedWorkspaceRepository == null) {
        (application as? InfinityApplication)?.sessionWorkspaceResolver?.let(::ResolverWorkspaceAccess)
    } else null
    return ResourceExplorerViewModel(
        workspaceRepo = workspaceRepo,
        workspaceAccess = workspaceAccess,
        io = io,
    )
}

/** Android 兼容 ViewModelProvider.Factory 扩展。 */
fun ResourceExplorerViewModel.Companion.factory(application: Application): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ResourceExplorerViewModel(application) as T
    }
