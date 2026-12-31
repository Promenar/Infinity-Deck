package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.comfy.ComfyAuthKind
import com.promenar.infinity.data.mediagen.comfy.ComfyHost
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.platform.KeyValueStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationMediaSettingsStoreTest {
    @Test fun `主机认证集合不变时模型与主机名称刷新不重复读取凭据`() = runBlocking {
        val calls = AtomicInteger()
        val image = MutableStateFlow("")
        val providerManager = mockk<ProviderManager> {
            every { providerModels } returns MutableStateFlow(emptyList<ModelInfo>())
            every { imageModelId } returns image
            every { speechModelId } returns MutableStateFlow("")
            every { musicModelId } returns MutableStateFlow("")
        }
        val auth = ComfyHost("auth", "认证", "https://example.invalid", ComfyAuthKind.BEARER)
        val openHost = ComfyHost("public", "公开", "https://example.invalid")
        val hosts = MutableStateFlow(listOf(auth, openHost))
        val repository = mockk<ComfyRepository> {
            every { observeHosts() } returns hosts
            every { observeTemplates() } returns flowOf(emptyList())
            every { observeSubmitters() } returns flowOf(emptyList())
            every { observeEffectiveWorkflows() } returns flowOf(emptyList())
            coEvery { hasHostCredential(any()) } coAnswers {
                assertEquals("auth", firstArg<String>())
                calls.incrementAndGet()
                true
            }
        }
        val registry = mockk<MediaChannelRegistry> {
            every { observeChannels() } returns flowOf(emptyList())
        }
        val store = ApplicationMediaSettingsStore(providerManager, repository, registry, mockk<KeyValueStore>())
        val updates = Channel<MediaSettingsSnapshot>(Channel.UNLIMITED)
        val observer = launch { store.observe().collect { updates.send(it) } }
        try {
            suspend fun next(predicate: (MediaSettingsSnapshot) -> Boolean): MediaSettingsSnapshot = withTimeout(5_000) {
                var snapshot = updates.receive()
                while (!predicate(snapshot)) snapshot = updates.receive()
                snapshot
            }
            assertEquals(setOf("auth"), next { it.hosts.size == 2 }.credentialHosts)
            assertEquals(1, calls.get())
            image.value = "new-model"
            next { it.defaultImageModelId == "new-model" }
            hosts.value = listOf(auth.copy(name = "改名"), openHost)
            next { it.hosts.first().name == "改名" }
            assertEquals(1, calls.get())
            hosts.value = listOf(auth.copy(authKind = ComfyAuthKind.NONE), openHost)
            next { it.credentialHosts.isEmpty() && it.hosts.all { host -> host.authKind == ComfyAuthKind.NONE } }
            assertEquals(1, calls.get())
        } finally {
            observer.cancel()
            updates.close()
        }
    }
}
