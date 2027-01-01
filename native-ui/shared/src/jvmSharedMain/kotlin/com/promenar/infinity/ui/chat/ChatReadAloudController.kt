package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.CloudHttpException
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModel
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.model.CloudMediaApi
import com.promenar.infinity.data.model.MediaModelSettings
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_read_aloud_empty_body
import com.promenar.infinity.resources.chat_read_aloud_failed
import com.promenar.infinity.resources.chat_read_aloud_go_settings
import com.promenar.infinity.resources.chat_read_aloud_no_model
import com.promenar.infinity.resources.chat_read_aloud_playback_failed
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.media.MediaPlaybackCoordinator
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

internal data class SpeechOverride(val speechModelId: String? = null, val voiceId: String? = null)

/** 气泡朗读按钮状态。 */
enum class ReadAloudPhase { IDLE, LOADING, PLAYING }

/** 朗读控制器对外暴露的精简状态：只记录当前活跃气泡 ID 与阶段。 */
@Immutable
data class ChatReadAloudUiState(
    val activeMessageId: String? = null,
    val phase: ReadAloudPhase = ReadAloudPhase.IDLE,
) {
    fun phaseFor(messageId: String): ReadAloudPhase =
        if (activeMessageId == messageId) phase else ReadAloudPhase.IDLE
}

/** 朗读提示文案集：解耦平台资源加载，支持 Compose 多平台与测试注入。 */
internal class ReadAloudStrings(
    val emptyBody: () -> String,
    val noModel: () -> String,
    val goSettings: () -> String,
    val failed: (String) -> String,
    val playbackFailed: (String) -> String,
)

/** 跨平台朗读音频播放引擎抽象：Android 走 ExoPlayer，Desktop 走 DesktopAudioPlaybackPlayer + afconvert。 */
internal interface ReadAloudAudioEngine {
    fun play(
        file: File,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (String) -> Unit,
    )

    fun stop()

    fun release()
}

internal class PlatformReadAloudHost(
    val cacheDir: File,
    val engineFactory: () -> ReadAloudAudioEngine,
)

@Composable
internal expect fun rememberPlatformReadAloudHost(): PlatformReadAloudHost

/**
 * 将助手正文 Markdown 温和清洗为适合自然朗读的纯文本：
 * - 不包含思考过程或工具日志（调用方只传入最终正文）；
 * - 去除围栏代码块、Markdown 装饰符号、表格分隔行、裸 URL 与图片语法，保留链接可见文字与自然段落停顿；
 * - 若清洗后无有效朗读内容则返回空串，由调用方触发“无正文不朗读”门禁。
 */
internal fun speechReadableText(markdown: String): String {
    if (markdown.isBlank()) return ""
    var text = markdown.replace("\r\n", "\n")
    // 1. 去掉围栏代码块（代码符号极不利于语音朗读）。
    text = text.replace(Regex("""```[\s\S]*?```"""), " ")
    text = text.replace(Regex("""~~~[\s\S]*?~~~"""), " ")
    // 2. 去掉图片语法 ![alt](url)，避免读出路径或链接。
    text = text.replace(Regex("""!\[[^\]]*]\([^)]*\)"""), " ")
    // 3. 保留普通链接 [可见文案](url) 的可见文案。
    text = text.replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1")
    // 4. 去掉行内反引号但保留字面词。
    text = text.replace(Regex("""`([^`]+)`"""), "$1")
    // 5. 去掉裸 HTTP/HTTPS URL。
    text = text.replace(Regex("""https?://\S+"""), " ")
    // 6. 去掉简单 HTML 标签。
    text = text.replace(Regex("""</?[a-zA-Z][^>]*>"""), " ")
    // 7. 逐行清理标题井号、引用符、无序列表前缀和 Markdown 表格分隔行。
    val lines = text.lines().mapNotNull { rawLine ->
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return@mapNotNull null
        if (Regex("""^\|?[\s:\-|]+\|?$""").matches(trimmed) && '-' in trimmed) return@mapNotNull null
        if (Regex("""^[-*_]{3,}$""").matches(trimmed)) return@mapNotNull null
        val cleaned = trimmed
            .replace(Regex("""^#{1,6}\s+"""), "")
            .replace(Regex("""^>+\s*"""), "")
            .replace(Regex("""^[-*+]\s+"""), "")
            .replace(Regex("""^\d+[.)]\s+"""), "")
            .replace("|", "，")
            .replace(Regex("""\*\*\*([^*]+)\*\*\*"""), "$1")
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            .replace(Regex("""__([^_]+)__"""), "$1")
            .replace(Regex("""~~([^~]+)~~"""), "$1")
            .replace(Regex("""(?<!\w)\*([^*\n]+)\*(?!\w)"""), "$1")
            .replace(Regex("""\s+"""), " ")
            .trim()
        cleaned.takeIf { it.any { ch -> ch.isLetterOrDigit() } }
    }
    return lines.joinToString("\n").trim()
}

internal fun readAloudFailureMessage(error: Throwable): String {
    if (error is CloudHttpException) {
        return when (error.status) {
            401, 403 -> "提供商密钥无效或无权访问此语音模型"
            404 -> "提供商未找到该语音模型或接口不支持"
            429 -> "请求过于频繁或配额不足"
            in 500..599 -> "语音服务暂时不可用（HTTP ${error.status}）"
            else -> "语音接口返回 HTTP ${error.status}"
        }
    }
    return error.message?.takeIf { it.isNotBlank() } ?: "未知错误"
}

private val READ_ALOUD_APIS = setOf(
    CloudMediaApi.GEMINI_TTS,
    CloudMediaApi.MINIMAX_SPEECH,
    CloudMediaApi.OPENAI_SPEECH,
)

/**
 * 会话级朗读控制器：
 * - 强制前置检查：无正文不朗读、未设置默认语音模型不朗读，均通过全站顶部 [InfinityNoticeController] 提醒；
 * - 同一正文+模型+音色命中临时缓存时秒播不重复计费；
 * - 通过 [MediaPlaybackCoordinator.Shared] 保证与全局媒体播放器互斥，切出会话或退后台自动停止释放。
 */
@Stable
internal class ChatReadAloudController(
    private val cacheDir: File,
    private val scope: CoroutineScope,
    private val providerManager: ProviderManager,
    private val cloudModels: CloudMediaModelSource,
    private val backend: () -> GeminiMediaGenerationBackend,
    private val noticeController: () -> InfinityNoticeController?,
    private val onOpenDefaultModels: () -> Unit,
    private val strings: ReadAloudStrings,
    private val engineFactory: () -> ReadAloudAudioEngine,
    private val coordinator: MediaPlaybackCoordinator = MediaPlaybackCoordinator.Shared,
) {
    private val playbackId = "chat-read-aloud"
    private val cachedFiles = LinkedHashMap<String, File>(16, 0.75f, true)

    var uiState by mutableStateOf(ChatReadAloudUiState())
        private set

    private var activeJob: Job? = null
    private var engine: ReadAloudAudioEngine? = null

    fun toggle(messageId: String, rawBodyMarkdown: String) =
        toggle(messageId, rawBodyMarkdown, null)

    fun toggleStory(
        messageId: String,
        rawBodyMarkdown: String,
        authorized: Boolean,
        isSecretDiceOnly: Boolean,
        speechOverride: SpeechOverride?,
    ) {
        if (!authorized || isSecretDiceOnly) {
            stop()
            noticeController()?.show(InfinityNoticeSeverity.INFO, "无权查看该内容", source = InfinityNoticeSource.CHAT)
            return
        }
        toggle(messageId, rawBodyMarkdown, speechOverride ?: SpeechOverride())
    }

    fun onVisibilityNarrowed(visibleMessageIds: Set<String>) {
        val active = uiState.activeMessageId
        if (active != null && active !in visibleMessageIds) stop()
    }

    private fun toggle(messageId: String, rawBodyMarkdown: String, speechOverride: SpeechOverride?) {
        val current = uiState
        if (current.activeMessageId == messageId && current.phase != ReadAloudPhase.IDLE) {
            stop()
            return
        }
        stop()

        val cleanText = speechReadableText(rawBodyMarkdown)
        if (cleanText.isEmpty()) {
            noticeController()?.show(
                source = InfinityNoticeSource.CHAT,
                severity = InfinityNoticeSeverity.INFO,
                message = strings.emptyBody(),
            )
            return
        }

        val overrideModel = speechOverride?.speechModelId?.trim()?.takeIf(String::isNotEmpty)?.let(::speechModel)
        val defaultSpeechId = providerManager.speechModelId.value.trim()
        if (overrideModel == null && defaultSpeechId.isEmpty()) {
            noticeController()?.show(
                source = InfinityNoticeSource.CHAT,
                severity = InfinityNoticeSeverity.INFO,
                message = strings.noModel(),
                action = InfinityNoticeAction(
                    label = strings.goSettings(),
                    onClick = onOpenDefaultModels,
                ),
            )
            return
        }

        val selected = overrideModel ?: speechModel(defaultSpeechId)
        if (selected == null) {
            noticeController()?.show(
                source = InfinityNoticeSource.CHAT,
                severity = InfinityNoticeSeverity.ERROR,
                message = strings.failed("默认语音模型未启用或协议不受支持，请在默认模型中重新选择"),
                action = InfinityNoticeAction(
                    label = strings.goSettings(),
                    onClick = onOpenDefaultModels,
                ),
            )
            return
        }

        val (cloudModel, settings) = selected
        val voice = speechOverride?.voiceId?.trim()?.takeIf(String::isNotEmpty) ?: settings.options.voiceId.trim()
        val cacheKey = cacheKey(cleanText, cloudModel.providerId, cloudModel.modelId, voice, story = speechOverride != null)
        val hit = cachedFiles[cacheKey]?.takeIf { it.isFile && it.length() > 0L }
        if (hit != null) {
            playFile(messageId, hit)
            return
        }

        uiState = ChatReadAloudUiState(activeMessageId = messageId, phase = ReadAloudPhase.LOADING)
        activeJob = scope.launch {
            try {
                val result = backend().synthesizeSpeechDirect(
                    model = cloudModel,
                    text = cleanText,
                    voiceOverride = voice.takeIf { speechOverride != null },
                )
                val file = withContext(Dispatchers.IO) {
                    if (!cacheDir.exists()) cacheDir.mkdirs()
                    trimCache()
                    val target = File(cacheDir, "$cacheKey.${result.extension}")
                    target.writeBytes(result.bytes)
                    target
                }
                cachedFiles[cacheKey] = file
                if (uiState.activeMessageId == messageId && uiState.phase == ReadAloudPhase.LOADING) {
                    playFile(messageId, file)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (uiState.activeMessageId == messageId) {
                    uiState = ChatReadAloudUiState()
                }
                noticeController()?.show(
                    source = InfinityNoticeSource.CHAT,
                    severity = InfinityNoticeSeverity.ERROR,
                    message = strings.failed(readAloudFailureMessage(e)),
                )
            }
        }
    }

    private fun speechModel(id: String): Pair<CloudMediaModel, MediaModelSettings>? {
        val info = providerManager.providerModels.value.firstOrNull { it.id == id && it.enabled } ?: return null
        val settings = info.effectiveMediaSettings()
        val cloudModel = cloudModels.find("cloud:${info.id}")
        if (settings == null || cloudModel == null || settings.group != MediaGroup.SPEECH || settings.api !in READ_ALOUD_APIS) return null
        return cloudModel to settings
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        engine?.let { current -> runCatching { current.stop() } }
        coordinator.onStopped(playbackId)
        if (uiState.phase != ReadAloudPhase.IDLE) {
            uiState = ChatReadAloudUiState()
        }
    }

    fun release() {
        stop()
        coordinator.unregister(playbackId)
        engine?.let { current -> runCatching { current.release() } }
        engine = null
    }

    private fun playFile(messageId: String, file: File) {
        val current = ensureEngine()
        uiState = ChatReadAloudUiState(activeMessageId = messageId, phase = ReadAloudPhase.PLAYING)
        coordinator.onStarted(playbackId)
        current.play(
            file = file,
            onStarted = { coordinator.onStarted(playbackId) },
            onEnded = {
                coordinator.onStopped(playbackId)
                if (uiState.activeMessageId == messageId) {
                    uiState = ChatReadAloudUiState()
                }
            },
            onError = { detail ->
                coordinator.onStopped(playbackId)
                if (uiState.activeMessageId == messageId) {
                    uiState = ChatReadAloudUiState()
                }
                noticeController()?.show(
                    source = InfinityNoticeSource.CHAT,
                    severity = InfinityNoticeSeverity.ERROR,
                    message = strings.playbackFailed(detail),
                )
            },
        )
    }

    private fun ensureEngine(): ReadAloudAudioEngine = engine ?: engineFactory().also { created ->
        coordinator.register(playbackId) {
            scope.launch(Dispatchers.Main.immediate) { stop() }
        }
        engine = created
    }

    private fun cacheKey(text: String, providerId: String, modelId: String, voice: String, story: Boolean): String {
        // 剧场允许自定义音色 ID，以长度界定各字段，保留单智能体的既有缓存文件名。
        val raw = if (story) listOf(providerId, modelId, voice, text).joinToString("") { "${it.length}:$it" }
        else "$providerId|$modelId|$voice|$text"
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            .take(24)
        return if (story) "story-$hash" else hash
    }

    private fun trimCache() {
        val files = cacheDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(12).forEach { runCatching { it.delete() } }
    }
}

@Composable
internal fun rememberChatReadAloudController(
    sessionId: String,
    providerManager: ProviderManager,
    cloudModels: CloudMediaModelSource,
    backend: () -> GeminiMediaGenerationBackend,
    noticeController: () -> InfinityNoticeController?,
    onOpenDefaultModels: () -> Unit,
): ChatReadAloudController {
    val host = rememberPlatformReadAloudHost()
    val scope = rememberCoroutineScope()
    val emptyBodyText = stringResource(Res.string.chat_read_aloud_empty_body)
    val noModelText = stringResource(Res.string.chat_read_aloud_no_model)
    val goSettingsText = stringResource(Res.string.chat_read_aloud_go_settings)
    val failedTemplate = stringResource(Res.string.chat_read_aloud_failed, "%s")
    val playbackFailedTemplate = stringResource(Res.string.chat_read_aloud_playback_failed, "%s")
    val strings = remember(emptyBodyText, noModelText, goSettingsText, failedTemplate, playbackFailedTemplate) {
        ReadAloudStrings(
            emptyBody = { emptyBodyText },
            noModel = { noModelText },
            goSettings = { goSettingsText },
            failed = { detail -> failedTemplate.replace("%s", detail) },
            playbackFailed = { detail -> playbackFailedTemplate.replace("%s", detail) },
        )
    }
    val controller = remember(sessionId, host) {
        ChatReadAloudController(
            cacheDir = host.cacheDir,
            scope = scope,
            providerManager = providerManager,
            cloudModels = cloudModels,
            backend = backend,
            noticeController = noticeController,
            onOpenDefaultModels = onOpenDefaultModels,
            strings = strings,
            engineFactory = host.engineFactory,
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return controller
}
