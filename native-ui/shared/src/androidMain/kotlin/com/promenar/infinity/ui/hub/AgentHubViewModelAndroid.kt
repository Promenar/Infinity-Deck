package com.promenar.infinity.ui.hub

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication

/** Android 兼容工厂：从 [InfinityApplication] 装配共享智能体仓库与用例。 */
fun AgentHubViewModel.Companion.factory(application: Application): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return provideFactory(
        agentRepository = app.agentRepository,
        createAgentUseCase = app.createAgentUseCase,
        defaultAgents = app.defaultAgents,
        deleteAgentUseCase = app.deleteAgentUseCase,
        directorySessions = app.database.sessionDao().observeAll(),
    )
}
