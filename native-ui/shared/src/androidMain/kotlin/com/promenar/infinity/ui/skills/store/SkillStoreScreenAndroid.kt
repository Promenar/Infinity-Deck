package com.promenar.infinity.ui.skills.store

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

/** Android NavGraph 入口薄壳：经 [SkillStoreViewModel.factory] 装配 ViewModel 后委托跨端技能商店。 */
@Composable
fun SkillStoreScreen(onBack: () -> Unit, onOpenSources: () -> Unit) {
    val context = LocalContext.current
    val viewModel: SkillStoreViewModel = viewModel(
        factory = SkillStoreViewModel.factory(context.applicationContext as Application),
    )
    SkillStoreScreen(
        viewModel = viewModel,
        onBack = onBack,
        onOpenSources = onOpenSources,
    )
}
