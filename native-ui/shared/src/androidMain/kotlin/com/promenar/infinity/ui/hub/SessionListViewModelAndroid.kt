package com.promenar.infinity.ui.hub

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.workspace.announceKeptFiles
import com.promenar.infinity.utils.InfinityLogger

/** Android 兼容工厂：挂载可恢复会话删除协调器、全局 RAG 偏好与保留文件提示。 */
fun SessionListViewModel.Companion.factory(application: Application): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return provideFactory(
        store = app.chatStore,
        sessionRepository = app.sessionRepository,
        agentRepository = app.agentRepository,
        globalRagConfig = { RagConfigPersistence(app.getSharedPreferences("rag_settings", 0)).loadFullConfig() },
        deleteSessionAction = { id, retentionMode ->
            val sessionManager = SessionManager(
                store = app.chatStore,
                sessionRepository = app.sessionRepository,
                coordinatedDelete = { sessionId, keepFiles -> app.deleteSessionRecoverably(sessionId, keepFiles) },
                coordinatedRetentionDelete = { sessionId, mode -> app.deleteSessionRecoverably(sessionId, mode) },
            )
            sessionManager.deleteSession(id, retentionMode).also { deleted ->
                announceKeptFiles(app, deleted)
                InfinityLogger.diagnostic(
                    "session.delete",
                    mapOf("sessionId" to id, "retentionMode" to retentionMode.name, "deleted" to deleted::class.simpleName),
                )
            }
        },
        boundStudioSessionIdsFlow = app.storyCatalogRepository.observeBoundStudioSessionIds(),
    )
}
