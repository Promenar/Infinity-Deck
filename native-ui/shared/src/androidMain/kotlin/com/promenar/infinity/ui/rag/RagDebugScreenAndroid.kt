package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

/** Android NavGraph 兼容入口：自动从 [LocalContext] 装配 [RagViewModel]。 */
@Composable
fun RagDebugScreen(
    onNavigateBack: () -> Unit,
) {
    val viewModel: RagViewModel = viewModel(
        factory = RagViewModel.factory(LocalContext.current.applicationContext as Application),
    )
    RagDebugScreen(
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
    )
}
