package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.network.AgentHttpRouting
import com.promenar.infinity.data.remote.ModelHttp
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.routeViaBuiltInProxy
import com.promenar.infinity.data.subagent.subagentRuntimePrompt
import com.promenar.infinity.data.tailnet.DisabledTailnetRouting
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.domain.network.AgentNetworkEndpoint
import com.promenar.infinity.domain.network.AgentNetworkTarget
import com.promenar.infinity.domain.network.NetworkTargetClass
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.ui.welcome.saveSharedProviderConfiguration
import com.sun.net.httpserver.HttpServer
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * 验证从 Android 跨设备同步到 macOS 桌面端后的双向无损兼容契约：
 * 持久化层完整保留移动端专有字段（useBuiltInProxy / SessionRunMode.LINUX），桌面运行态自动忽略并无缝降级。
 */
class DesktopSyncedConfigCompatibilityTest {

    @TempDir
    lateinit var tempDir: File

    @Test
    fun `桌面端 ModelHttp 运行时忽略同步过来的 useBuiltInProxy 且不抛内置代理不可用`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/models") { exchange ->
            val payload = """{"data":[{"id":"deepseek-v4.1-flash"}]}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()
        try {
            val port = server.address.port
            // 使用非回环语义下的公网判定路径：useBuiltInProxy = true 时在 Android 端会因 DisabledBuiltInProxyRouting 硬抛异常，
            // 在桌面端必须由 supportsBuiltInProxy = false 直接忽略并正常请求。
            val client = ModelHttp.client(useBuiltInProxy = true, providerId = "synced_mobile_provider")
            try {
                // 1. 回环地址直连成功
                val response = client.get("http://127.0.0.1:$port/v1/models") {
                    routeViaBuiltInProxy(true, "synced_mobile_provider")
                }
                assertEquals(200, response.status.value)
                assertTrue(response.bodyAsText().contains("deepseek-v4.1-flash"))

                // 2. 公网域名（非 LAN/Loopback/Tailnet）携带 useBuiltInProxy = true 时，
                // 在桌面端必须绕过 DisabledBuiltInProxyRouting（不抛 BuiltInProxyUnavailableException），直接进入系统网络解析。
                val publicFailure = runCatching {
                    client.get("https://nonexistent.infinity-desktop-test.invalid/v1/models") {
                        routeViaBuiltInProxy(true, "synced_mobile_provider")
                    }
                }.exceptionOrNull()
                assertFalse(
                    publicFailure is com.promenar.infinity.data.proxy.BuiltInProxyUnavailableException,
                    "桌面端公网请求不应因同步来的 useBuiltInProxy=true 触发 BuiltInProxyUnavailableException",
                )
            } finally {
                client.close()
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `桌面端编辑保存既有提供商传 null 时保留同步过来的 useBuiltInProxy 供回传手机`() = runBlocking {
        val prefs = DesktopKeyValueStoreFactory(tempDir.resolve("prefs"))
        val secrets = InMemoryEphemeralSecretStore()
        val pm = ProviderManager.create(prefs, secrets)
        try {
            val addedId = "extra_synced_opencode"
            pm.addProvider(
                ProviderListItem(
                    id = addedId,
                    name = "OpenCode Go",
                    baseUrl = "https://opencode.example/v1",
                    model = "deepseek-v4.1-flash",
                    protocolType = ProtocolType.Generic_OpenAI_Compat,
                    hasApiKey = true,
                    useBuiltInProxy = true,
                ),
                CredentialUpdate.Replace("sk-synthetic-test-0001"),
            )
            assertTrue(pm.getProviderSummary(addedId)?.useBuiltInProxy == true)

            // 模拟桌面端 ProviderFormScreen 修改名称保存（useBuiltInProxy = null）
            saveSharedProviderConfiguration(
                providerManager = pm,
                existingProviderId = addedId,
                protocolType = ProtocolType.Generic_OpenAI_Compat,
                baseUrl = "https://opencode.example/v1",
                credential = CredentialUpdate.Preserve,
                model = "deepseek-v4.1-flash",
                name = "OpenCode Go (Desktop Renamed)",
                useBuiltInProxy = null,
            )
            val after = checkNotNull(pm.getProviderSummary(addedId))
            assertEquals("OpenCode Go (Desktop Renamed)", after.name)
            assertTrue(after.useBuiltInProxy, "桌面端编辑不得抹掉原本用于手机端的 useBuiltInProxy=true")

            // 新建提供商在桌面端传 null 时仍默认为 false
            val createdId = saveSharedProviderConfiguration(
                providerManager = pm,
                existingProviderId = null,
                protocolType = ProtocolType.Generic_OpenAI_Compat,
                baseUrl = "https://api.example/v1",
                credential = CredentialUpdate.Replace("sk-synthetic-test-0002"),
                model = "gpt-5",
                name = "Desktop New",
                useBuiltInProxy = null,
            )
            assertFalse(checkNotNull(pm.getProviderSummary(createdId)).useBuiltInProxy)
        } finally {
            pm.close()
            prefs.flushPendingWrites()
        }
    }

    @Test
    fun `桌面端运行时将同步过来的 LINUX 会话映射为 BUILTIN 且保持数据库原值不被改写`() = runBlocking {
        assertEquals(SessionRunMode.BUILTIN, SessionRunMode.LINUX.effectiveForPlatform())
        assertEquals(SessionRunMode.LINUX, SessionRunMode.LINUX.effectiveForPlatform(supportsLocalLinuxRuntime = true))
        assertEquals(SessionRunMode.BUILTIN, SessionRunMode.BUILTIN.effectiveForPlatform())
        assertEquals(null, (null as SessionRunMode?).effectiveForPlatform())

        val prompt = subagentRuntimePrompt("deepseek-v4.1-flash", ExecutionMode.WORKSPACE, SessionRunMode.LINUX)
        assertTrue(prompt.contains("macOS"))

        val paths = DesktopAppPaths.fromBaseDir(tempDir.resolve("app-data"))
        DesktopAppGraph.createEphemeral(paths, router = null).use { graph ->
            val now = System.currentTimeMillis()
            graph.database.agentDao().insert(
                AgentEntity(id = "agent_sync", name = "Synced Coder", systemPrompt = "prompt", model = "model_x", createdAt = now),
            )
            graph.database.sessionDao().insert(
                SessionEntity(
                    id = "session_sync_linux",
                    agentId = "agent_sync",
                    title = "手机同步的 Linux 会话",
                    runMode = SessionRunMode.LINUX.name,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            val prepared = graph.wave2S2.prepareSession("session_sync_linux")
            // 持久化层与会话模型保留原值供反向同步回手机
            assertEquals(SessionRunMode.LINUX, prepared.runMode)
            assertEquals("LINUX", graph.database.sessionDao().getById("session_sync_linux")?.runMode)
            // 运行时执行服务看到的是 BUILTIN，不再拒绝执行
            val runtimeMode = graph.wave2S2.builtinExecService.runModeForSession("session_sync_linux")
            assertEquals(SessionRunMode.BUILTIN, runtimeMode)
        }
    }

    @Test
    fun `桌面端 AgentHttpRouting 访问 TAILNET 目标直接交由系统网络解析不抛内置 Tailscale 缺失`() {
        val base = OkHttpClient()
        try {
            val endpoint = AgentNetworkEndpoint(
                uri = URI("https://newapi.tailnet.ts.net/v1/models"),
                destination = AgentNetworkTarget(
                    host = "newapi.tailnet.ts.net",
                    target = NetworkTargetClass.TAILNET,
                    addresses = listOf(InetAddress.getByName("100.64.0.42")),
                ),
            )
            val route = AgentHttpRouting.route(base, endpoint, DisabledTailnetRouting)
            val built = route.request(Request.Builder().url("https://newapi.tailnet.ts.net/v1/models").build())
            assertEquals("https://newapi.tailnet.ts.net/v1/models", built.url.toString())
            assertEquals(
                listOf(InetAddress.getByName("100.64.0.42")),
                route.client.dns.lookup("newapi.tailnet.ts.net"),
            )
        } finally {
            base.dispatcher.executorService.shutdown()
            base.connectionPool.evictAll()
        }
    }
}
