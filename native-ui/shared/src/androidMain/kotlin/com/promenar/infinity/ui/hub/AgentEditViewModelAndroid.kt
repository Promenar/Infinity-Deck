package com.promenar.infinity.ui.hub

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import com.promenar.infinity.ui.settings.AvatarStore
import java.io.File
import java.net.URLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android 兼容工厂：从 [InfinityApplication] 装配智能体仓库、头像存储、参数方案与 MCP 列表。 */
fun AgentEditViewModel.Companion.factory(application: Application): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return provideFactory(
        agentRepository = app.agentRepository,
        avatarImporter = { uri, slot ->
            withContext(Dispatchers.IO) {
                AvatarStore(
                    directory = File(app.filesDir, "avatars"),
                    mimeTypeOf = { source ->
                        app.contentResolver.getType(source)
                            ?: URLConnection.guessContentTypeFromName(source.path)
                    },
                    openInput = app.contentResolver::openInputStream,
                ).save(uri, slot)
            }
        },
        avatarCleaner = { uri ->
            AvatarCropFiles.deleteIfOwned(app.cacheDir, uri)
        },
        workspaces = app.database.workspaceDao().observeAll(),
        parameterSchemeRepository = app.parameterSchemeRepository,
        deleteAgentUseCase = app.deleteAgentUseCase,
        mcpServers = app.skillRepository.getAllMcpServers(),
        countAgentSessions = { agentId ->
            withContext(Dispatchers.IO) {
                app.sessionRepository.getAllSummaries().count { it.agentId == agentId }
            }
        },
    )
}
