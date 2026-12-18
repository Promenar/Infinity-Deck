package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.BundledModelCatalog
import com.promenar.infinity.data.model.catalog.CatalogEnvelope
import com.promenar.infinity.data.model.catalog.CatalogEnvelopeVerifier
import com.promenar.infinity.data.model.catalog.CatalogManifest
import com.promenar.infinity.data.model.catalog.CatalogTransport
import com.promenar.infinity.data.model.catalog.CatalogUpdatePhase
import com.promenar.infinity.data.model.catalog.ModelCatalogCache
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelCatalogUpdater
import com.promenar.infinity.data.model.catalog.catalogSha256
import com.promenar.infinity.data.rag.KgTokenUsage
import com.promenar.infinity.data.rag.KgUsageRecord
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.oauth.OpenRouterCallbackResult
import com.promenar.infinity.data.remote.oauth.OpenRouterLoopbackServer
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.desktop.service.DesktopModelEntry
import com.promenar.infinity.desktop.service.DesktopProviderDraft
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.settleOnboardingRestore
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import java.util.UUID
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave1BackendTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `真实提供商配置和五字段定价可跨应用图重开`() {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        val provider = ProviderListItem(
            id = "wave1-provider",
            name = "Wave 1",
            protocolType = ProtocolType.OpenAI_ChatCompletions,
            baseUrl = "https://provider.invalid/v1",
            model = "first",
            enabled = true,
        )
        val modelId = "${provider.id}::first"
        val pricing = ModelPricing(1.0, 2.0, 0.1, 0.2, 0.3)
        val secrets = InMemoryEphemeralSecretStore()
        val credential = UUID.randomUUID().toString()
        DesktopAppGraph.create(paths, secrets).use { graph ->
            val manager = graph.providerManager
            manager.addProvider(provider, CredentialUpdate.Replace(credential))
            assertTrue(secrets.contains(SecretCatalog.providerApiKey(provider.id)))
            assertFalse(graph.platformServices.preferences.open("infinity_settings").all().containsValue(credential))
            manager.updateExtraProvider(provider.id, provider.copy(name = "已更新"))
            assertTrue(manager.addCustomModel(provider.id, "second", "第二个模型"))
            manager.disableAllModels(provider.id)
            val first = manager.providerModels.value.single { it.id == modelId }
            manager.applyUserModelUpdate(first.copy(type = "chat", userEditedFields = first.userEditedFields + "type"))
            manager.toggleModel(modelId)
            manager.setCustomModelPricing(modelId, pricing)
            manager.setPresetModel("summary", modelId)
            manager.setModelTimeout(ModelTimeoutKind.LLM, 95)
        }
        DesktopAppGraph.create(paths, secrets).use { graph ->
            val manager = graph.providerManager
            assertTrue(manager.providers.value.single { it.id == provider.id }.hasApiKey)
            assertEquals("已更新", manager.providers.value.single { it.id == provider.id }.name)
            assertEquals(pricing, manager.allCustomModelPricings()[modelId])
            val models = manager.providerModels.value.filter { it.providerId == provider.id }
            assertEquals(2, models.size)
            assertTrue(models.single { it.id == modelId }.enabled)
            assertFalse(models.single { it.id != modelId }.enabled)
            assertEquals(modelId, manager.summaryModelId.value)
            assertEquals(95, manager.modelTimeouts.value.llmSeconds)
            manager.deleteProvider(provider.id)
            assertFalse(secrets.contains(SecretCatalog.providerApiKey(provider.id)))
            assertTrue(manager.providers.value.none { it.id == provider.id })
        }
    }

    @Test
    fun `桌面聊天路由拒绝未分类模型并在自动回退时跳过它`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(directory)).use { graph ->
            graph.providerStore.upsertProvider(
                DesktopProviderDraft(
                    id = "routing-fixture",
                    name = "路由测试提供商",
                    baseUrl = "https://provider.invalid/v1",
                    models = listOf(
                        DesktopModelEntry("unknown-model", "unknown-model", type = "unknown"),
                        DesktopModelEntry("chat-model", "chat-model", type = "chat"),
                        DesktopModelEntry("reasoning-model", "reasoning-model", type = "reasoning"),
                    ),
                ),
            )

            assertThrows(IllegalStateException::class.java) { graph.llmRouter.resolve("unknown-model") }
            assertEquals("chat-model", graph.llmRouter.resolve(null).second.id)
            assertEquals("reasoning-model", graph.llmRouter.resolve("reasoning-model").second.id)

            graph.providerStore.setDefaultModel("unknown-model")
            assertThrows(IllegalStateException::class.java) { graph.llmRouter.resolve(null) }
        }
    }

    @Test
    fun `首次引导跳过 Linux 并在重开后完成恢复结算`() {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val state = graph.onboardingStateStore
            assertFalse(state.linuxOffered)
            assertTrue(state.selectLanguage("en"))
            assertEquals(OnboardingStep.PROVIDER, state.state.value.step)
            assertTrue(state.recordProviderConnected("first"))
            assertTrue(state.selectModel("first::model"))
            assertTrue(state.recordRestoreStaged("restore-wave1"))
        }
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val state = graph.onboardingStateStore
            assertEquals("restore-wave1", state.stagedRestoreTxId)
            assertTrue(settleOnboardingRestore(state, committed = true, persistLanguage = {
                graph.localeStore.persist(it)
            }))
            assertEquals(OnboardingStep.COMPLETED, state.state.value.step)
            assertEquals(null, state.stagedRestoreTxId)
            assertEquals("en", graph.localeStore.read())
        }
    }

    @Test
    fun `首次引导的普通完成路径写回旧版欢迎标记`() {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(directory)).use { graph ->
            val store = graph.onboardingStateStore
            assertTrue(store.selectLanguage("zh"))
            assertFalse(store.completeLinuxStep())
            assertTrue(store.recordProviderConnected("first"))
            assertTrue(store.selectModel("first::model"))
            assertTrue(store.recordAgentCreated("agent", "session"))
            assertFalse(store.recordFirstChatResult("session", assistantSucceeded = false))
            assertTrue(store.recordFirstChatResult("session", assistantSucceeded = true))
            assertTrue(store.completeRecordingSetup())
            assertEquals(OnboardingStep.COMPLETED, store.state.value.step)
            val legacy = graph.platformServices.preferences.open("infinity_prefs")
            assertTrue(legacy.getBoolean("has_shown_welcome"))
        }
    }

    @Test
    fun `桌面资产包含真实内置目录并可经真实管理器匹配模型`() {
        val catalog = BundledModelCatalog.load(DesktopPlatformAssets())
        assertTrue(catalog.records.size > 100)
        assertTrue(catalog.records.any { it.canonicalModelId == "openai/gpt-4o" })
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(directory)).use { graph ->
            graph.providerManager.updateMainProvider(
                ProtocolType.OpenAI_ChatCompletions, "https://api.openai.com/v1", CredentialUpdate.Clear, "gpt-4o",
            )
            assertEquals("default::gpt-4o", graph.providerManager.getMainConfiguredModelId())
            assertEquals("openai/gpt-4o", graph.providerManager.previewModelCatalogMatch("default", "gpt-4o")?.canonicalModelId)
            val persisted = graph.platformServices.preferences.open("infinity_provider")
            assertEquals("gpt-4o", persisted.getString("model"))
        }
    }

    @Test
    fun `签名目录刷新后持久化回执并可离线重启匹配发布元数据`() = runBlocking<Unit> {
        val schedule = DesktopKeyValueStoreFactory(directory.resolve("preferences")).open("catalog_update_schedule")
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val verifier = CatalogEnvelopeVerifier(mapOf("wave1-test" to keys.public.encoded))
        val fixture = signedCatalog(keys)
        val cacheDirectory = directory.resolve("catalog")
        val now = 1_700_000_000_000L
        var resolver = ModelCatalogRuntime.resolverFor(null)
        fun createUpdater(transport: CatalogTransport) = ModelCatalogUpdater(
            cache = ModelCatalogCache(cacheDirectory, verifier),
            verifier = verifier,
            transport = transport,
            lastCheckedAt = { schedule.getLong("checkedAt") },
            markCheckedAt = { schedule.edit().putLong("checkedAt", it).apply() },
            onInstalled = { resolver = ModelCatalogRuntime.resolverForPublished(it) },
            clock = { now },
        )

        val updater = createUpdater(CatalogTransport { file, _ -> if (file == "manifest.json") fixture.first else fixture.second })
        updater.refresh(force = true)
        assertEquals(CatalogUpdatePhase.CURRENT, updater.status.value.phase)
        assertEquals(now, schedule.getLong("checkedAt"))
        resolver = ModelCatalogRuntime.resolverFor(null)
        val reopened = createUpdater(CatalogTransport { _, _ -> error("加载缓存时不应请求网络") })
        assertTrue(reopened.loadCached())
        assertEquals(12L, reopened.status.value.version)
        ProviderManager.create(DesktopKeyValueStoreFactory(directory.resolve("provider")), InMemoryEphemeralSecretStore()) { resolver }.use { manager ->
            val matched = requireNotNull(manager.previewModelCatalogMatch("default", "wave1-model"))
            assertEquals("Wave 1 Catalog Model", matched.displayName)
            assertEquals(8192, matched.contextTokens)
        }
    }

    @Test
    fun `Room 和知识图谱用量按提供商聚合并导出脱敏 NDJSON`() = runBlocking<Unit> {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        val providerId = "wave1-usage"
        val modelId = "$providerId::priced"
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            graph.providerManager.addProvider(ProviderListItem(
                id = providerId, name = "用量提供商", baseUrl = "https://provider.invalid/v1",
                model = "priced", protocolType = ProtocolType.OpenAI_ChatCompletions,
            ))
            graph.providerManager.setCustomModelPricing(modelId, ModelPricing(1.0, 2.0))
            graph.database.agentDao().insert(AgentEntity("agent", "Agent", createdAt = 1))
            graph.database.sessionDao().insert(SessionEntity("session", "agent", createdAt = 1, updatedAt = 1))
            graph.database.messageDao().insert(MessageEntity(
                id = "message", sessionId = "session", role = "assistant", modelId = modelId,
                content = "跨端诊断正文检查", createdAt = 2,
                tokens = """{"input":100,"output":20}""",
            ))
            graph.platformServices.knowledgeUsageStore.record(KgUsageRecord(modelId, KgTokenUsage(7, 3)))

            val total = graph.tokenStatsRepository.getTotalUsage()
            assertEquals(107L, total.inputTokens)
            assertEquals(23L, total.outputTokens)
            val aggregate = graph.usageMonitorAggregator.aggregate(graph.tokenStatsRepository.getUsageByModel())
            val row = aggregate.providers.single()
            assertEquals(providerId, row.providerId)
            assertEquals(130L, row.totalTokens)
            assertEquals(0.000153, row.costUSD, 0.000000001)
            val ndjson = requireNotNull(graph.platformServices.diagnosticsExporter.exportNdjson("session"))
            assertFalse("跨端诊断正文检查" in ndjson)
            val lines = ndjson.lineSequence().filter(String::isNotBlank).toList()
            assertTrue(lines.first().contains("trace.header"))
            assertTrue(lines.last().contains("trace.end"))
            lines.forEach { Json.parseToJsonElement(it) }
        }
    }

    @Test
    fun `壁纸可导入取色生成缓存及安全删除`() = runBlocking<Unit> {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        val picture = directory.resolve("fixture.png")
        val image = BufferedImage(32, 24, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, 32, 24, IntArray(32 * 24) { 0xff4477aa.toInt() }, 0, 32)
        assertTrue(ImageIO.write(image, "png", picture))
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val wallpapers = graph.platformServices.wallpaperAssetStore
            val entry = wallpapers.importFromFile(picture).getOrThrow()
            assertEquals(entry.fileName, wallpapers.listImportedWallpapers().single().fileName)
            assertEquals(entry.extractedAccentArgb, wallpapers.extractAccentForFile(entry.fileName))
            val original = requireNotNull(wallpapers.resolveOriginalFile(entry.fileName))
            val blurred = requireNotNull(wallpapers.resolveDisplayFile(entry.fileName, 8))
            assertTrue(blurred.isFile && blurred != original)
            assertTrue(wallpapers.deleteImportedWallpaper(entry.fileName))
            assertFalse(blurred.exists())
        }
    }

    @Test
    fun `OpenRouter 回调只监听 IPv4 回环并校验状态`() = runBlocking<Unit> {
        OpenRouterLoopbackServer.bind().use { server ->
            val callback = URI(server.callbackUrl)
            assertEquals("127.0.0.1", callback.host)
            assertEquals("/callback", callback.path)
            val state = UUID.randomUUID().toString()
            val authorization = async(Dispatchers.IO) { server.awaitAuthorizationCode(state, timeoutMillis = 5_000) }
            val connection = URI("${server.callbackUrl}?state=invalid&code=fixture").toURL().openConnection()
            connection.connectTimeout = 2_000
            connection.readTimeout = 2_000
            val http = connection as java.net.HttpURLConnection
            try {
                assertEquals(400, http.responseCode)
                assertEquals(OpenRouterCallbackResult.StateMismatch, authorization.await())
            } finally {
                http.disconnect()
            }
        }
    }

    private fun signedCatalog(keys: java.security.KeyPair): Pair<ByteArray, ByteArray> {
        val generatedAt = "2026-12-13T00:00:00Z"
        val catalog = """
            {"schemaVersion":3,"generatedAt":"$generatedAt","sources":[],"records":[
              {"canonicalModelId":"fixture/wave1-model","exactAliases":["wave1-model"],
              "displayName":"Wave 1 Catalog Model","contextTokens":8192,"source":"MODELS_DEV"}
            ]}
        """.trimIndent().encodeToByteArray()
        val hash = catalogSha256(catalog)
        val payload = Json.encodeToString(
            CatalogManifest(1, 12, generatedAt, "catalog-$hash.json", catalog.size, hash, 1),
        ).encodeToByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(keys.private)
            update(payload)
        }.sign()
        val base64 = Base64.getEncoder()
        val envelope = CatalogEnvelope(
            "wave1-test", base64.encodeToString(payload), base64.encodeToString(signature),
        )
        return Json.encodeToString(envelope).encodeToByteArray() to catalog
    }
}
