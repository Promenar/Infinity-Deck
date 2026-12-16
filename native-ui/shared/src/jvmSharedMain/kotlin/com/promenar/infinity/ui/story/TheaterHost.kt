package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.story.catalog.StoryAvatarFiles
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.storage.StoryArtifactDao
import com.promenar.infinity.data.story.storage.StoryRoomDao
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * 剧场全量界面共享的跨平台后端依赖契约：
 * - Android 侧由 [rememberPlatformTheaterHost] 自动装配应用级剧场服务；
 * - Desktop 侧由 `DesktopTheaterWorkspaceHost(graph)` 经 [LocalTheaterHostDependencies] 注入桌面应用图真实后端，
 *   避免共享层与桌面层直接读取全局单例或硬编码路径。
 */
internal class TheaterHostDependencies(
    val catalog: StoryCatalogRepository,
    val roomManager: StoryRoomManager,
    val snapshotService: StoryRoomSnapshotService,
    val orchestrator: StoryRoomOrchestrator,
    val defaultModelStore: StoryDefaultModelStore,
    val externalKnowledgeService: StoryExternalKnowledgeService,
    val avatarFiles: StoryAvatarFiles,
    val providerManager: ProviderManager,
    val themePreferencesFlow: StateFlow<InfinityThemePreferences>,
    val readAloudBackend: () -> GeminiMediaGenerationBackend,
    val loadAgents: suspend () -> List<AgentEntity>,
    val roomDao: StoryRoomDao,
    val artifactDao: StoryArtifactDao,
    val backgroundStatusFlow: StateFlow<Map<String, StoryRoomBackgroundStatus>>,
    val onRetryBackgroundTasks: (String) -> Unit,
    val onEnsureLoreIndexed: (String, Boolean) -> Unit,
    val draftStore: TheaterComposerDraftStore,
    val draftPersistScope: CoroutineScope,
    val stagingCacheDir: File,
    val copyToClipboard: (String) -> Unit,
    val inspectorPreferenceStore: TheaterInspectorPreferenceStore? = null,
)

internal val LocalTheaterHostDependencies = staticCompositionLocalOf<TheaterHostDependencies?> { null }

@Composable
internal expect fun rememberPlatformTheaterHost(): TheaterHostDependencies

/** 有界流式读取，杜绝大文件一次性全量加载导致内存溢出。 */
internal fun readBoundedStreamBytes(
    input: InputStream,
    maxBytes: Int,
    tooLargeMessage: String = "文件超出大小限制",
    emptyMessage: String = "文件为空",
): ByteArray {
    require(maxBytes > 0) { "读取上限必须大于零" }
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { tooLargeMessage }
        output.write(buffer, 0, read)
    }
    require(total > 0) { emptyMessage }
    return output.toByteArray()
}

/** 有界流式复制到临时文件，用于立绘/媒体暂存与导入。 */
internal fun copyBoundedStreamToFile(
    input: InputStream,
    destination: File,
    maxBytes: Long,
    tooLargeMessage: String = "媒体文件超出大小限制",
    emptyMessage: String = "媒体文件为空",
) {
    require(maxBytes > 0L) { "写入上限必须大于零" }
    destination.parentFile?.mkdirs()
    destination.outputStream().use { out ->
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { tooLargeMessage }
            out.write(buffer, 0, read)
        }
        require(total > 0L) { emptyMessage }
    }
}
