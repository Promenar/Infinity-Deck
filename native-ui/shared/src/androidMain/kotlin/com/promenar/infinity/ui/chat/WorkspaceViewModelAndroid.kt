package com.promenar.infinity.ui.chat

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

/** Android 兼容构造：保留旧签名供既有调用方无感编译。 */
@Suppress("UNUSED_PARAMETER")
fun WorkspaceViewModel(application: Application): WorkspaceViewModel = WorkspaceViewModel()

internal actual fun platformWorkspaceViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WorkspaceViewModel(application) as T
    }
