package com.promenar.infinity.ui.document.external

import android.content.SharedPreferences
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.document.external.ExternalDocumentLibrarySaver
import com.promenar.infinity.data.document.external.ExternalDocumentSender
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.domain.usecase.newSessionDefaults
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.share.core.AndroidShareIndexScheduler
import com.promenar.infinity.share.core.ShareImportTargetProvider
import com.promenar.infinity.share.core.ShareKnowledgeFolder
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.hub.defaultNewSessionModelId
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Android 应用内的存储空间、会话与智能体数据（保留 SAF 与原生存储空间路由）。 */
class AppExternalDocumentTargets(
    private val app: InfinityApplication,
    private val shareTargets: ShareImportTargetProvider,
) : ExternalDocumentTargets {
    override suspend fun knowledgeRootUuid(): String = app.globalKnowledgeWorkspaceProvisioner.ensureRoot().uuid

    override suspend fun folders(parentUuid: String): List<ShareKnowledgeFolder> = shareTargets.knowledgeFolders(parentUuid)

    override suspend fun folderExists(uuid: String): Boolean = withContext(Dispatchers.IO) {
        val root = knowledgeRootUuid()
        app.workspaceRepository.getByUuid(root, uuid)?.let { it.isDirectory && !it.inRecycleBin } == true
    }

    override suspend fun sessions() = shareTargets.sessions(excludeSessionId = null)

    override suspend fun agents(): List<ExternalAgentChoice> =
        app.agentRepository.observeAll().first().map { ExternalAgentChoice(it.id, it.name) }

    override suspend fun createSession(agentId: String): String? {
        val agent = runCatching { app.agentRepository.observeById(agentId).first() }.getOrNull() ?: return null
        val ragConfig = runCatching {
            RagConfigPersistence(app.getSharedPreferences("rag_settings", 0)).loadFullConfig()
        }.getOrElse { RagConfiguration() }
        val sessionId = IdGenerator.session()
        val session = newSessionDefaults(sessionId, agentId, agent, defaultNewSessionModelId(), ragConfig, System.currentTimeMillis())
        SessionManager(app.chatStore, app.sessionRepository).addSession(session)
        return sessionId
    }
}

/** Android 兼容构造：通过跨端 KeyValueStore 适配器包装 SharedPreferences。 */
fun PreferencesExternalFolderMemory(preferences: SharedPreferences): PreferencesExternalFolderMemory =
    PreferencesExternalFolderMemory(preferences.asKeyValueStore(FOLDER_MEMORY_PREFS))

/** Android 主界面使用的外部文档查看器 ViewModel 工厂。 */
fun externalDocumentViewModelFactory(app: InfinityApplication, shareTargets: ShareImportTargetProvider): ViewModelProvider.Factory {
    val librarySaver = ExternalDocumentLibrarySaver(app.workspaceRepository, AndroidShareIndexScheduler(app))
    return externalDocumentViewModelFactory(
        stagingDirectory = File(app.noBackupFilesDir, EXTERNAL_DOCUMENT_DIRECTORY),
        librarySave = { document, workspaceRootUuid, folderUuid ->
            librarySaver.save(document, workspaceRootUuid, folderUuid).toExternalDocumentSaveResult()
        },
        sender = ExternalDocumentSender(app.composerDocumentInbox, app.documentWorkspaceSaver),
        targets = AppExternalDocumentTargets(app, shareTargets),
        folderMemory = PreferencesExternalFolderMemory(app.getSharedPreferences(FOLDER_MEMORY_PREFS, 0)),
    )
}
