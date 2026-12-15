package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.SessionHeaderMode
import com.promenar.infinity.data.model.catalog.CatalogEnvelope
import com.promenar.infinity.data.model.catalog.CatalogEnvelopeVerifier
import com.promenar.infinity.data.model.catalog.CatalogManifest
import com.promenar.infinity.data.model.catalog.CatalogTransport
import com.promenar.infinity.data.model.catalog.CatalogUpdatePhase
import com.promenar.infinity.data.model.catalog.catalogSha256
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopPlatformServices
import com.promenar.infinity.desktop.InMemoryEphemeralSecretStore
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopProviderParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `启动自动检查安装已签名目录并刷新提供商模型`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory).also { it.ensureCreated() }
        val key = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val keyId = "desktop-parity"
        val modelId = "desktop-startup-fixture"
        val generatedAt = "2026-12-15T00:00:00Z"
        val now = 1_800_000_000_000L
        val catalog = """
            {"schemaVersion":3,"generatedAt":"$generatedAt","sources":[],"records":[
              {"canonicalModelId":"fixture/$modelId","exactAliases":["$modelId"],
               "displayName":"启动检查模型","contextTokens":8192,"source":"MODELS_DEV"}
            ]}
        """.trimIndent().encodeToByteArray()
        val hash = catalogSha256(catalog)
        val catalogFile = "catalog-$hash.json"
        val payload = Json.encodeToString(
            CatalogManifest(1, 21, generatedAt, catalogFile, catalog.size, hash, 1),
        ).encodeToByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(key.private)
            update(payload)
            sign()
        }
        val base64 = Base64.getEncoder()
        val manifest = Json.encodeToString(
            CatalogEnvelope(keyId, base64.encodeToString(payload), base64.encodeToString(signature)),
        ).encodeToByteArray()

        val manifestRequested = CompletableDeferred<Unit>()
        val allowInstall = CompletableDeferred<Unit>()
        val transport = CatalogTransport { file, maxBytes ->
            when (file) {
                "manifest.json" -> {
                    manifestRequested.complete(Unit)
                    withTimeout(5_000) { allowInstall.await() }
                    manifest
                }
                catalogFile -> catalog
                else -> error("未安排的目录请求：$file")
            }.also { assertTrue(it.size <= maxBytes) }
        }
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            DesktopPlatformServices(
                paths, handle.database, InMemoryEphemeralSecretStore(),
                installGlobalTimeouts = false,
                autoCheckModelCatalog = true,
                catalogTransport = transport,
                catalogVerifier = CatalogEnvelopeVerifier(mapOf(keyId to key.public.encoded)),
                catalogClock = { now },
            ).use { services ->
                withTimeout(5_000) { manifestRequested.await() }
                val manager = services.providerManager
                manager.updateMainProvider(
                    ProtocolType.OpenAI_ChatCompletions, "https://api.openai.com/v1", CredentialUpdate.Clear, modelId,
                )
                assertNull(manager.previewModelCatalogMatch("default", modelId))
                allowInstall.complete(Unit)
                val status = withTimeout(5_000) {
                    services.modelCatalogUpdater.status.first {
                        it.phase in setOf(CatalogUpdatePhase.CURRENT, CatalogUpdatePhase.FAILED, CatalogUpdatePhase.APPLY_FAILED)
                    }
                }
                assertEquals(CatalogUpdatePhase.CURRENT, status.phase)
                assertEquals(21L, status.version)
                assertEquals(8192, manager.previewModelCatalogMatch("default", modelId)?.contextTokens)
                assertEquals(8192, manager.providerModels.value.single { it.id == "default::$modelId" }.contextLength)
                assertEquals(now, services.preferences.open("catalog_update_schedule").getLong("checkedAt"))
                services.preferences.awaitPendingWrites()
            }
        }
    }

    @Test
    fun `桌面实际路由按会话分配匿名标识且同一安装重启后不变`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        val secrets = InMemoryEphemeralSecretStore()
        val provider = ProviderListItem(
            id = "fixture-provider",
            name = "测试提供商",
            protocolType = ProtocolType.OpenAI_ChatCompletions,
            baseUrl = "https://fixture.example.test/v1",
            model = "chat",
            enabled = true,
        )
        val modelId = "${provider.id}::chat"
        val firstIdentifier = DesktopAppGraph.create(paths, secrets).use { graph ->
            graph.providerManager.addProvider(provider, CredentialUpdate.Replace("fixture"))
            graph.platformServices.sessionHeaders.saveProvider(provider.id, true, "x-fixture-session")
            val router = graph.providerRouter
            val route = (router.resolve(modelId) as ProviderResolution.Success).value
            val first = requireNotNull(router.sessionHeaders(route, "会话甲"))
            val second = requireNotNull(router.sessionHeaders(route, "会话乙"))
            assertEquals("x-fixture-session", route.config.sessionHeaderName)
            assertEquals(first.identifier, router.sessionHeaders(route, "会话甲")?.identifier)
            assertNotEquals(first.identifier, second.identifier)
            assertNull(router.sessionHeaders(route, null))
            graph.preferences.awaitPendingWrites()
            first.identifier
        }

        DesktopAppGraph.create(paths, secrets).use { graph ->
            val router = graph.providerRouter
            val route = (router.resolve(modelId) as ProviderResolution.Success).value
            assertEquals(firstIdentifier, router.sessionHeaders(route, "会话甲")?.identifier)
            graph.platformServices.sessionHeaders.saveModel(modelId, SessionHeaderMode.OFF)
            val disabled = (router.resolve(modelId) as ProviderResolution.Success).value
            assertNull(router.sessionHeaders(disabled, "会话甲"))
            graph.preferences.awaitPendingWrites()
        }
    }
}
