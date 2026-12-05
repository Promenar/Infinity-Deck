package com.promenar.infinity.ui.chat

import android.content.Context
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModel
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.mediagen.cloud.SynthesizedAudioResult
import com.promenar.infinity.data.model.CloudMediaApi
import com.promenar.infinity.data.model.CloudMediaOptions
import com.promenar.infinity.data.model.MediaModelSettings
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.MediaCapabilities
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.media.MediaPlaybackCoordinator
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ChatReadAloudStoryTest {
    @Test fun `角色覆盖优先使用可用模型和音色`() = withController {
        controller.toggleStory("a", "**对白**", true, false, SpeechOverride(" actor ", " actor-alt "))
        awaitPlaying()
        assertThat(requests).containsExactly(Request(actor, "对白", "actor-alt"))
    }

    @Test fun `空覆盖和不可用模型回落到全局模型`() = withController {
        controller.toggleStory("a", "第一句", true, false, SpeechOverride(" ", " "))
        awaitPlaying()
        controller.toggleStory("b", "第二句", true, false, SpeechOverride("disabled", "私有音色"))
        awaitPlaying()
        controller.toggleStory("c", "第三句", true, false, SpeechOverride("unsupported"))
        awaitPlaying()
        controller.toggleStory("d", "第四句", true, false, SpeechOverride("actor"))
        awaitPlaying()
        assertThat(requests).containsExactly(
            Request(default, "第一句", "default-voice"),
            Request(default, "第二句", "私有音色"),
            Request(default, "第三句", "default-voice"),
            Request(actor, "第四句", "actor-voice"),
        ).inOrder()
    }

    @Test fun `同一句对白按音色隔离缓存且同音色可复用`() = withController {
        controller.toggleStory("a", "对白", true, false, SpeechOverride(voiceId = "a"))
        awaitPlaying()
        controller.toggleStory("b", "**对白**", true, false, SpeechOverride(voiceId = "b"))
        awaitPlaying()
        controller.toggleStory("c", "对白", true, false, SpeechOverride(voiceId = "a"))
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.PLAYING)
        assertThat(requests.map { it.voice }).containsExactly("a", "b").inOrder()
    }

    @Test fun `未授权及暗骰即使有缓存也会停播并提示`() = withController {
        controller.toggleStory("seed", "密谈", true, false, null)
        awaitPlaying()
        controller.toggleStory("denied", "密谈", false, false, null)
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.IDLE)
        assertThat(notice.current?.message).contains("无权查看")
        controller.toggleStory("visible", "密谈", true, false, null)
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.PLAYING)
        controller.toggleStory("dark-dice", "密谈", true, true, null)
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.IDLE)
        assertThat(requests).hasSize(1)
        verify(exactly = 2) { player.setMediaItem(any()) }
    }

    @Test fun `视角收窄同步停播并取消不可见消息的生成`() = withController {
        controller.toggleStory("secret", "密谈", true, false, null)
        awaitPlaying()
        controller.onVisibilityNarrowed(setOf("secret"))
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.PLAYING)
        controller.onVisibilityNarrowed(setOf("public"))
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.IDLE)
        verify { player.clearMediaItems() }

        var cancelled = false
        coEvery { backend.synthesizeSpeechDirect(any(), "下一句", any(), any(), any(), any()) } coAnswers {
            try { awaitCancellation() } finally { cancelled = true }
        }
        controller.toggleStory("loading", "下一句", true, false, null)
        yield()
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.LOADING)
        controller.onVisibilityNarrowed(emptySet())
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.IDLE)
        yield()
        assertThat(cancelled).isTrue()
    }

    @Test fun `单智能体入口保留默认参数旧缓存键与停止行为`() = withController {
        controller.toggle("single", "**单人朗读**")
        awaitPlaying()
        assertThat(requests).containsExactly(Request(default, "单人朗读", null))
        val legacyRaw = "${default.providerId}|${default.modelId}|default-voice|单人朗读"
        val legacyKey = java.security.MessageDigest.getInstance("SHA-256").digest(legacyRaw.encodeToByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }.take(24)
        assertThat(cache.list()).asList().containsExactly("$legacyKey.wav")
        controller.toggle("single", "单人朗读")
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.IDLE)
        controller.toggle("single-2", "单人朗读")
        assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.PLAYING)
        assertThat(requests).hasSize(1)
    }

    private data class Request(val model: CloudMediaModel, val text: String, val voice: String?)

    private class Fixture(scope: CoroutineScope) {
        private val root = Files.createTempDirectory("read-aloud").toFile()
        val cache = root.resolve("chat_read_aloud")
        private val context: Context = mockk {
            every { cacheDir } returns root
            every { getString(any<Int>()) } returns "未设置模型"
        }
        private val defaultInfo = info("default", "default-voice")
        private val actorInfo = info("actor", "actor-voice")
        val default = cloud(defaultInfo)
        val actor = cloud(actorInfo)
        private val manager: ProviderManager = mockk {
            every { speechModelId } returns MutableStateFlow(" default ")
            every { providerModels } returns MutableStateFlow(listOf(
                defaultInfo, actorInfo, info("disabled", "x").copy(enabled = false),
                info("unsupported", "x").copy(mediaSettingsInvalid = true),
            ))
        }
        private val cloudModels = CloudMediaModelSource { id -> mapOf("cloud:default" to default, "cloud:actor" to actor)[id] }
        val requests = mutableListOf<Request>()
        val notice = InfinityNoticeController()
        val player: ExoPlayer = mockk(relaxed = true)
        val backend: GeminiMediaGenerationBackend = mockk {
            coEvery { synthesizeSpeechDirect(any(), any(), any(), any(), any(), any()) } coAnswers {
                requests += Request(firstArg(), secondArg(), thirdArg())
                SynthesizedAudioResult(byteArrayOf(1, 2, 3), "audio/wav", "wav")
            }
        }
        val controller = ChatReadAloudController(
            context, scope, manager, cloudModels, { backend }, { notice }, {}, MediaPlaybackCoordinator(),
            playerFactory = { player },
        )

        suspend fun awaitPlaying() = withTimeout(5_000) {
            while (controller.uiState.phase == ReadAloudPhase.LOADING) delay(5)
            assertThat(controller.uiState.phase).isEqualTo(ReadAloudPhase.PLAYING)
        }

        fun close() {
            controller.release()
            root.deleteRecursively()
        }
    }

    private fun withController(block: suspend Fixture.() -> Unit) = runBlocking {
        val fixture = Fixture(this)
        try { fixture.block() } finally { fixture.close() }
    }

    private companion object {
        fun info(id: String, voice: String) = ModelInfo(id, id, "", enabled = true, mediaSettings = MediaModelSettings(
            MediaGroup.SPEECH, MediaCapabilities(setOf(GenerationMode.SPEECH)), CloudMediaApi.OPENAI_SPEECH,
            CloudMediaOptions(voiceId = voice),
        ))

        fun cloud(info: ModelInfo) = CloudMediaModel("provider", "remote-${info.id}", "https://example.invalid", info.mediaSettings!!)
    }
}
