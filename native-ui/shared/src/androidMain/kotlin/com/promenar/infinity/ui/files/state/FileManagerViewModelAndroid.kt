package com.promenar.infinity.ui.files.state

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.files.FileRef

/** Android 端便捷工厂：直接从 [InfinityApplication] 取跨端文件服务装配 [FileManagerViewModel]。 */
fun FileManagerViewModel.Companion.factory(
    application: Application,
    scope: FileManagerScope,
    initial: FileRef? = null,
): ViewModelProvider.Factory = factory(
    services = (application as InfinityApplication).fileManagerServices,
    scope = scope,
    initial = initial,
)
