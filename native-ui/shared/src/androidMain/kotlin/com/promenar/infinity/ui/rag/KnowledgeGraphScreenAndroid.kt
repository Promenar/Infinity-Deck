package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R

/** Android 兼容入口：自动经 [LocalContext] 装配 [KnowledgeGraphViewModel]。 */
@Composable
fun KnowledgeGraphScreen(
    initialQuery: String? = null,
    onNavigateBack: () -> Unit,
    onOpenSession: (String) -> Unit = {},
) {
    val viewModel: KnowledgeGraphViewModel = viewModel(
        factory = KnowledgeGraphViewModel.factory(LocalContext.current.applicationContext as Application),
    )
    KnowledgeGraphScreen(
        viewModel = viewModel,
        initialQuery = initialQuery,
        onNavigateBack = onNavigateBack,
        onOpenSession = onOpenSession,
    )
}

/** Android 兼容资源 ID 映射；跨端代码请改用 [kgLoadErrorMessageResource]。 */
@StringRes
internal fun kgLoadErrorMessageRes(isStale: Boolean): Int =
    if (isStale) R.string.kg_load_failed_stale else R.string.kg_load_failed
