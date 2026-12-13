package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

/** Android NavGraph 入口薄壳：通过 [TokenUsageViewModel.factory] 构造 ViewModel 后委托跨端实现。 */
@Composable
fun TokenUsageScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: TokenUsageViewModel = viewModel(
        factory = TokenUsageViewModel.factory(context.applicationContext as Application),
    )
    TokenUsageScreen(
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
    )
}
