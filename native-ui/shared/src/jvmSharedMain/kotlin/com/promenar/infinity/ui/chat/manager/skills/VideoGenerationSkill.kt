package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.jobs.BackgroundJobManager
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModelSource
import com.promenar.infinity.data.mediagen.validateCloudShotPlan
import com.promenar.infinity.data.mediagen.validateComfyShotPlan
import com.promenar.infinity.data.model.CloudMediaApi
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.production.productionRelativePathSyntax
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.domain.tool.ExecToolArguments
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*

/** 独立会话视频生成工具，复用媒体通道、持久队列和工作区媒体引用。 */
class VideoGenerationSkill(
    private val registry: suspend () -> MediaChannelRegistry,
    private val queue: () -> MediaGenerationQueue,
    private val mediaResolver: WorkspaceMediaResolver,
    private val jobs: BackgroundJobManager,
    scope: CoroutineScope,
    private val models: () -> List<ModelInfo> = { emptyList() },
    private val cloudModels: CloudMediaModelSource? = null,
    private val comfyTemplate: (suspend (String) -> ComfyTemplate)? = null,
    private val normalizePath: suspend (String, String) -> String = { _, path -> productionRelativePathSyntax(path) },
) : SkillDefinition {
    override val id = "video_generation"
    override val name = "generate_video"
    override val description = "按文本、首帧、尾帧、首尾帧或参考图生成短视频，保存到当前会话工作区。" +
        "可选用已配置的视频通道，无需先创建影视制作项目。"
    override val mcpServerId: String? = null
    override val risk = ToolRisk.EXTERNAL_WRITE

    // 可用性是同步属性，订阅通道快照避免在工具筛选时阻塞主线程。
    private val channels = flow { emitAll(registry().observeChannels()) }
        .catch { emit(emptyList()) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())
    override val isAvailable: Boolean
        get() = channels.value.any(::isVideoChannel)

    override val parametersSchema = """
        {
            "type":"object",
            "properties":{
                "prompt":{"type":"string","description":"必填，1–8000 字符。描述镜头画面、主体动作、运镜与氛围。"},
                "mode":{"type":"string","enum":["auto","text","first_frame","last_frame","first_last_frame","reference"],"default":"auto","description":"默认 auto，按参考图种类推断模式。"},
                "first_frame":{"type":"string","description":"工作区首帧图片路径。"},
                "last_frame":{"type":"string","description":"工作区尾帧图片路径。"},
                "reference_images":{"type":"array","items":{"type":"string"},"description":"1–8 张工作区角色、场景或风格参考图路径。"},
                "channel_id":{"type":"string","description":"已配置的视频通道 ID 或模型名，省略时按默认通道顺序选择。"},
                "aspect_ratio":{"type":"string","description":"画面比例，例如 16:9、9:16、1:1、3:2、4:3、21:9；以通道支持为准。"},
                "resolution":{"type":"string","description":"分辨率，例如 720p、1080p、480p；以通道支持为准。"},
                "duration_seconds":{"type":"integer","description":"2–15 秒；省略时使用通道默认时长。"},
                "generate_audio":{"type":"boolean","description":"是否生成原生音频，以通道支持为准。"},
                "seed":{"type":"integer","description":"随机种子，以通道支持为准。"},
                "yield_after_seconds":{"type":"integer","default":30,"description":"默认 30 秒让出；0 不让出。"},
                "run_in_background":{"type":"boolean","default":false,"description":"是否立即转后台执行，默认 false。"},
                "on_exit":{"type":"string","enum":["none","notify","wake"],"default":"wake","description":"后台结束处理，默认 wake。"},
                "max_runtime_minutes":{"type":"integer","default":15,"description":"最长运行 1–60 分钟，默认 15。"}
            },
            "required":["prompt"],
            "additionalProperties":false
        }
    """.trimIndent()

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        val resultId = "video_${UUID.randomUUID()}"
        val (request, channelLabel) = try {
            val parsed = parse(args)
            val available = withTimeoutOrNull(5_000) {
                val current = registry()
                val channels = current.observeChannels().first()
                val order = current.observeOrder(MediaGroup.VIDEO).first()
                val byId = channels.associateBy { it.id }
                order.mapNotNull(byId::get) + channels.filter { it.id !in order }
            } ?: return failure(resultId, "视频通道尚未就绪，请稍后重试或检查「设置 → 媒体通道」。")
            withContext(Dispatchers.IO) {
                val channel = selectChannel(available, parsed)
                val template = findComfyTemplate(channel)
                val duration = parsed.specs.durationSeconds ?: defaultRequiredDuration(channel)
                val inputs = parsed.inputs.map { input ->
                    input.copy(location = verifiedImagePath(context.sessionId, input.location))
                }
                val resolution = parsed.specs.resolution?.let { wanted ->
                    channel.capabilities.resolutions.firstOrNull { it.equals(wanted, ignoreCase = true) } ?: wanted
                }
                val req = MediaGenerationRequest(
                    channelId = channel.id,
                    mode = parsed.mode,
                    prompt = parsed.prompt,
                    inputs = inputs,
                    sourceRef = "chat-video/${context.sessionId}/$resultId",
                    specs = parsed.specs.copy(
                        resolution = resolution,
                        durationSeconds = duration,
                        frames = duration?.let { seconds ->
                            template?.takeIf { it.slots.any { slot -> slot.kind == SlotKind.FRAMES } }
                                ?.snapFramesForDuration(seconds.toDouble())
                        },
                    ),
                    sessionId = context.sessionId,
                    outputDir = "media/${LocalDate.now()}",
                    params = parsed.params,
                )
                validateChannel(channel, req, template)
                val label = template?.name ?: models().firstOrNull { "cloud:${it.id}" == channel.id }?.name ?: channel.id
                req to label
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: IllegalArgumentException) {
            return failure(resultId, invalid.message ?: "视频生成参数无效。")
        } catch (_: Exception) {
            return failure(resultId, "无法准备视频生成，请检查工作区与媒体通道配置。")
        }

        // 公共媒体任务助手的默认时限为 10 分钟，视频单独使用 15 分钟。
        val jobArgs = JsonObject(mapOf("max_runtime_minutes" to JsonPrimitive(15)) + args)
        return runMediaJob(id, jobArgs, context, jobs, 30, "wake", "run_in_background", "生成视频") { output ->
            generate(request, resultId, channelLabel, output)
        }
    }

    private suspend fun generate(
        request: MediaGenerationRequest, resultId: String, channelLabel: String, output: ToolLiveOutputSink,
    ): ToolResult {
        var submittedId: String? = null
        var terminal = false
        val mediaQueue = queue()
        return try {
            output.emit(ToolOutputStream.STDOUT, "正在提交视频生成任务（$channelLabel）\n")
            currentCoroutineContext().ensureActive()
            // 先拿到已持久化的任务编号，再响应取消，避免提交成功与协程取消竞态造成孤立任务。
            withContext(NonCancellable) {
                submittedId = mediaQueue.submit(request).id
            }
            val taskId = checkNotNull(submittedId)
            val task = mediaQueue.observeTasks()
                .map { list -> list.firstOrNull { it.id == taskId } }
                .filterNotNull()
                .distinctUntilChanged()
                .first { task ->
                    val progress = task.progress?.let { " ${(it * 100).toInt()}%" }.orEmpty()
                    output.emit(ToolOutputStream.STDOUT, "${stateLabel(task.state)}$progress\n")
                    (task.state in terminalStates).also { terminal = it }
                }
            if (task.state == MediaTaskState.COMPLETED) {
                completedResult(resultId, request, task, channelLabel)
            } else {
                val reason = task.error?.takeIf(String::isNotBlank) ?: stateLabel(task.state)
                failure(resultId, "视频任务 $taskId：$reason。请检查媒体通道配置与任务状态。")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure(resultId, "视频生成或产物读取失败，请检查媒体通道与工作区。")
        } finally {
            if (!terminal) submittedId?.let { taskId ->
                withContext(NonCancellable) { runCatching { mediaQueue.cancel(taskId) } }
            }
        }
    }

    private suspend fun completedResult(
        resultId: String, request: MediaGenerationRequest, task: MediaTask, channelLabel: String,
    ): ToolResult = withContext(Dispatchers.IO) {
        val videos = task.outputPaths.mapNotNull { relative ->
            require(relative.startsWith("${request.outputDir}/") && productionRelativePathSyntax(relative) == relative) {
                "视频产物路径不属于本次生成目录。"
            }
            val available = mediaResolver.resolve(
                request.sessionId, mediaResolver.productionPath(request.sessionId, relative),
            ) as? MediaResolution.Available ?: error("视频产物无法读取。")
            available.ref.takeIf { it.kind == MediaKind.VIDEO && it.mimeType.startsWith("video/") && it.sizeBytes > 0 }
                ?.also { mediaResolver.open(available).use { stream -> require(stream.read() >= 0) { "视频产物为空。" } } }
        }
        if (videos.isEmpty()) return@withContext failure(resultId, "视频任务已完成，但工作区内没有可读的视频产物。")
        val first = videos.first()
        val data = buildJsonObject {
            put("path", first.path)
            put("channel_id", request.channelId)
            put("task_id", task.id)
            put("mode", request.mode.name.lowercase(Locale.ROOT))
            put("duration_seconds", first.durationMs?.let { JsonPrimitive(it / 1000.0) }
                ?: request.specs.durationSeconds?.let(::JsonPrimitive) ?: JsonNull)
            put("paths", JsonArray(videos.map { JsonPrimitive(it.path) }))
        }
        ToolResult(
            id = resultId,
            status = "success",
            content = buildString {
                appendLine("视频生成完成（通道：$channelLabel）")
                videos.forEach { ref ->
                    val duration = ref.durationMs?.let { "${it / 1000.0} 秒" } ?: "时长未知"
                    val size = if (ref.width != null && ref.height != null) "${ref.width}×${ref.height}" else "尺寸未知"
                    appendLine("${ref.path}（$duration，$size，${ref.sizeBytes} 字节）")
                    appendLine("回复中用 [生成的视频](${ref.path}) 引用供用户播放。")
                }
            }.trimEnd(),
            media = videos,
            data = data.toString(),
        )
    }

    /** Seedance 与 MiniMax H3 必须提交整数秒数，缺省时优先沿用模型设置。 */
    private fun defaultRequiredDuration(channel: MediaChannel): Int? {
        val settings = cloudModels?.find(channel.id)?.settings ?: return null
        if (settings.options.defaultDurationSeconds != null) return settings.options.defaultDurationSeconds
        if (settings.api !in setOf(CloudMediaApi.SEEDANCE, CloudMediaApi.MINIMAX_VIDEO_V2)) return null
        val min = maxOf(2, channel.capabilities.minDurationSeconds ?: 2)
        val max = minOf(15, channel.capabilities.maxDurationSeconds ?: 15)
        require(min <= max) { "当前视频通道的时长范围与工具规格不兼容。" }
        return 6.coerceIn(min, max)
    }

    private suspend fun selectChannel(channels: List<MediaChannel>, parsed: ParsedArgs): MediaChannel {
        val videos = channels.filter(::isVideoChannel)
        require(videos.isNotEmpty()) {
            "未配置可用的视频通道。请在「设置 → 默认模型 / 媒体通道」启用视频模型，或配置 ComfyUI 视频工作流。"
        }
        val requested = parsed.channelId
        if (requested == null) {
            val compatible = videos.filter { parsed.mode in it.capabilities.modes }
            require(compatible.isNotEmpty()) { "当前视频通道均不支持所选生成模式，请调整参考图或配置支持该模式的通道。" }
            return compatible.firstOrNull { channel ->
                if (!channel.id.startsWith("comfy:") || comfyTemplate == null) true
                else findComfyTemplate(channel, required = false) != null
            } ?: throw IllegalArgumentException("没有可通过媒体队列执行的视频通道，请配置视频模型或使用 comfy_run_workflow。")
        }
        videos.firstOrNull { it.id == requested }?.let { return it }
        val configured = models()
        val matches = videos.filter { channel ->
            channel.id.substringAfter(':').equals(requested, ignoreCase = true) ||
                configured.any { model ->
                    "cloud:${model.id}" == channel.id &&
                        (model.name.equals(requested, true) || model.remoteModelId.equals(requested, true))
                }
        }
        require(matches.size <= 1) { "视频模型名称对应多个通道，请使用明确的 channel_id。" }
        return matches.singleOrNull()
            ?: throw IllegalArgumentException("指定的视频通道不可用，请检查 channel_id 或媒体通道设置。")
    }

    private suspend fun findComfyTemplate(channel: MediaChannel, required: Boolean = true): ComfyTemplate? {
        if (!channel.id.startsWith("comfy:") || comfyTemplate == null) return null
        val template = try {
            comfyTemplate.invoke(channel.id).takeIf { it.locked && it.channel() == channel }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        require(!required || template != null) {
            "当前 ComfyUI 工作流无法通过媒体队列执行，请使用 comfy_run_workflow 或选择其它视频通道。"
        }
        return template
    }

    private fun validateChannel(channel: MediaChannel, request: MediaGenerationRequest, template: ComfyTemplate?) {
        val validation = validateRequest(channel, request)
        require(validation.valid) {
            val errors = validation.specErrors.map(::localizeMediaSpecError).toMutableList()
            if (validation.unsupportedMode) errors += "当前通道不支持该生成模式"
            if (validation.excessInputs.isNotEmpty()) errors += "参考图数量超出当前通道上限"
            if (validation.invalidInputs.isNotEmpty()) errors += "参考图与生成模式不匹配"
            "视频生成参数不符合通道能力：${errors.distinct().joinToString("；")}"
        }
        require(request.params["generate_audio"]?.booleanOrNull != true || channel.capabilities.nativeAudio) {
            "当前视频通道不支持原生音频，请关闭 generate_audio 或选择其它通道。"
        }
        val errors = if (channel.id.startsWith("comfy:")) {
            template?.let { validateComfyShotPlan(it, request) }.orEmpty()
        } else {
            cloudModels?.find(channel.id)?.let { validateCloudShotPlan(it, channel, request) }.orEmpty()
        }
        require(errors.isEmpty()) { "视频通道参数无效：${errors.joinToString("；")}" }
    }

    private suspend fun verifiedImagePath(sessionId: String, path: String): String {
        // 同时核验调用方路径和后端相对路径映射，防止两个命名空间同名文件造成误引用。
        require(':' !in path && '\\' !in path) { "参考图只接受当前会话工作区图片路径。" }
        productionRelativePathSyntax(path)
        val direct = mediaResolver.resolve(sessionId, path) as? MediaResolution.Available
            ?: throw IllegalArgumentException("参考图路径无效或不可读，请使用当前会话工作区内的图片。")
        require(direct.ref.kind == MediaKind.IMAGE && direct.ref.mimeType.startsWith("image/") && direct.ref.sizeBytes > 0) {
            "参考图必须是有效的非空图片文件。"
        }
        val relative = productionRelativePathSyntax(normalizePath(sessionId, path))
        val mapped = mediaResolver.resolve(sessionId, mediaResolver.productionPath(sessionId, relative)) as? MediaResolution.Available
        require(mapped != null && mapped.source == direct.source && mapped.ref.kind == MediaKind.IMAGE) {
            "参考图无法映射到当前会话工作区，请使用工作区相对路径或挂载虚拟路径。"
        }
        mediaResolver.open(mapped).use { require(it.read() >= 0) { "参考图文件为空。" } }
        return relative
    }

    private data class ParsedArgs(
        val prompt: String,
        val mode: GenerationMode,
        val inputs: List<MediaInput>,
        val channelId: String?,
        val specs: GenerationSpecs,
        val params: Map<String, JsonPrimitive>,
    )

    private fun parse(args: JsonObject): ParsedArgs {
        val unknown = args.keys - allowedKeys
        require(unknown.isEmpty()) { "generate_video 含未知参数：${unknown.joinToString()}" }
        fun string(key: String): String? = args[key]?.let { value ->
            (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
                ?: throw IllegalArgumentException("$key 必须是非空字符串。")
        }
        fun boolean(key: String): Boolean? = args[key]?.let { value ->
            (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
                ?: throw IllegalArgumentException("$key 必须是布尔值。")
        }
        val prompt = string("prompt").orEmpty()
        require(prompt.length in 1..8000) { "prompt 必须是 1–8000 字符的非空描述。" }
        val first = string("first_frame")
        val last = string("last_frame")
        val references = args["reference_images"]?.let { value ->
            val array = value as? JsonArray ?: throw IllegalArgumentException("reference_images 必须是图片路径字符串数组。")
            require(array.size in 1..8) { "reference_images 需要 1–8 张图片。" }
            array.map { item ->
                (item as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
                    ?: throw IllegalArgumentException("reference_images 必须是图片路径字符串数组。")
            }
        }.orEmpty()
        require(references.isEmpty() || first == null && last == null) {
            "reference_images 不能与 first_frame 或 last_frame 混用。"
        }
        val inferred = when {
            first != null && last != null -> GenerationMode.FIRST_LAST_FRAME
            first != null -> GenerationMode.FIRST_FRAME
            last != null -> GenerationMode.LAST_FRAME
            references.isNotEmpty() -> GenerationMode.REFERENCE
            else -> GenerationMode.TEXT
        }
        val mode = string("mode") ?: "auto"
        require(mode == "auto" || mode == inferred.name.lowercase(Locale.ROOT)) {
            "mode 与参考图输入不匹配，请按所选模式提供对应的首帧、尾帧或参考图。"
        }
        val inputs = buildList {
            first?.let { add(MediaInput(it, InputKind.IMAGE, InputRole.FIRST_FRAME)) }
            last?.let { add(MediaInput(it, InputKind.IMAGE, InputRole.LAST_FRAME)) }
            references.forEach { add(MediaInput(it, InputKind.IMAGE, InputRole.REFERENCE)) }
        }
        val duration = if ("duration_seconds" in args) ExecToolArguments.integer(args, "duration_seconds", 6, 2..15) else null
        val seed = args["seed"]?.let { value ->
            (value as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
                ?: throw IllegalArgumentException("seed 必须是整数。")
        }
        val ratio = string("aspect_ratio")
        require(ratio == null || ratio.matches(Regex("[1-9][0-9]*:[1-9][0-9]*"))) { "aspect_ratio 必须为正整数比例，例如 16:9。" }
        val audio = boolean("generate_audio")
        val minutes = ExecToolArguments.integer(args, "max_runtime_minutes", 15, 1..60)
        ExecToolArguments.integer(args, "yield_after_seconds", 30, 0..minutes * 60)
        boolean("run_in_background")
        require((string("on_exit") ?: "wake") in setOf("none", "notify", "wake")) { "on_exit 必须为 none、notify 或 wake。" }
        return ParsedArgs(prompt, inferred, inputs, string("channel_id"), GenerationSpecs(
            resolution = string("resolution"), durationSeconds = duration, seed = seed,
        ), buildMap {
            ratio?.let { put("aspect_ratio", JsonPrimitive(it)) }
            audio?.let { put("generate_audio", JsonPrimitive(it)) }
        })
    }

    private fun failure(resultId: String, message: String) = ToolResult(resultId, message, "error")

    private companion object {
        val allowedKeys = setOf(
            "prompt", "mode", "first_frame", "last_frame", "reference_images", "channel_id",
            "aspect_ratio", "resolution", "duration_seconds", "generate_audio", "seed",
            "yield_after_seconds", "run_in_background", "on_exit", "max_runtime_minutes",
        )
        val terminalStates = setOf(
            MediaTaskState.COMPLETED, MediaTaskState.FAILED, MediaTaskState.CANCELED,
            MediaTaskState.DOWNLOAD_FAILED, MediaTaskState.RESULT_UNKNOWN,
        )

        fun isVideoChannel(channel: MediaChannel) = channel.group == MediaGroup.VIDEO &&
            !channel.capabilities.deriveOnly && channel.capabilities.modes.any {
                it in setOf(GenerationMode.TEXT, GenerationMode.FIRST_FRAME, GenerationMode.LAST_FRAME,
                    GenerationMode.FIRST_LAST_FRAME, GenerationMode.REFERENCE)
            }

        fun stateLabel(state: MediaTaskState) = when (state) {
            MediaTaskState.AWAITING_APPROVAL, MediaTaskState.QUEUED -> "视频任务排队中"
            MediaTaskState.SUBMITTING -> "正在提交视频任务"
            MediaTaskState.RUNNING -> "正在生成视频"
            MediaTaskState.DOWNLOADING -> "正在下载视频产物"
            MediaTaskState.COMPLETED -> "视频生成完成"
            MediaTaskState.FAILED -> "视频生成失败"
            MediaTaskState.DOWNLOAD_FAILED -> "视频生成完成，下载失败"
            MediaTaskState.RESULT_UNKNOWN -> "远端任务结果未知，请先核对提供商任务记录"
            MediaTaskState.CANCELED -> "视频任务已取消"
        }
    }
}
