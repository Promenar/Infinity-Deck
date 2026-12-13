package com.promenar.infinity.ui.chat.manager.registry

import com.promenar.infinity.data.local.db.entity.McpToolSnapshotEntity
import com.promenar.infinity.data.local.db.dao.McpDiscoveryRow
import com.promenar.infinity.data.remote.mcp.McpClient
import com.promenar.infinity.data.remote.mcp.McpConnectionSettings
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.remote.mcp.McpInputSchemaPolicy
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.repository.SkillRepository
import com.promenar.infinity.ui.chat.manager.skills.McpSkill
import io.ktor.client.HttpClient
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

fun McpSkillRegistry(
    repository: SkillRepository,
    httpClient: HttpClient,
    scope: CoroutineScope,
    now: () -> Long = System::currentTimeMillis,
    connectionSettings: McpConnectionSettings? = null,
    mediaStore: com.promenar.infinity.domain.media.WorkspaceMediaStore? = null,
): McpSkillRegistry = McpSkillRegistry(
    repository = repository,
    scope = scope,
    now = now,
    connection = object : McpRegistryConnection {
        override val revision get() = connectionSettings?.revision
        override fun isSupported(id: String, type: String, url: String) =
            connectionSettings?.isAllowed(id, type, url) ?: McpEndpointPolicy.isAllowed(type, url)
        override fun connect(url: String, id: String, allowed: () -> Boolean) =
            McpClient(httpClient, url, connectionSettings, id, allowed)
        override fun parseSchema(raw: String): McpPublishedSchema =
            McpInputSchemaPolicy.parse(raw).let { McpPublishedSchema(it.schema.toString(), it.headerParameters) }
    },
    mediaStore = mediaStore,
)
