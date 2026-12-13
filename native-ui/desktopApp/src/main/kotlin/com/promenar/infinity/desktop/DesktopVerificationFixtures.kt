package com.promenar.infinity.desktop

import com.promenar.infinity.desktop.service.DesktopChatGenerationState
import com.promenar.infinity.desktop.service.DesktopModelEntry
import com.promenar.infinity.desktop.service.DesktopPendingApproval
import com.promenar.infinity.desktop.service.DesktopProtocolType
import com.promenar.infinity.desktop.service.DesktopProviderDraft
import com.promenar.infinity.desktop.service.DesktopTheaterCharacterCard
import com.promenar.infinity.desktop.service.DesktopTheaterLoreEntry
import com.promenar.infinity.desktop.service.DesktopTheaterLorebook
import com.promenar.infinity.desktop.service.DesktopTheaterPersona
import com.promenar.infinity.desktop.service.DesktopTheaterRoomCreateDraft
import com.promenar.infinity.desktop.service.DesktopTheaterStateField
import com.promenar.infinity.desktop.service.DesktopToolCallCard
import com.promenar.infinity.desktop.service.MacSeatbeltTier
import com.promenar.infinity.desktop.ui.DesktopChatVerificationOverlay
import com.promenar.infinity.desktop.ui.DesktopSyncVerificationOverlay
import com.promenar.infinity.desktop.ui.DesktopVerificationOverrides
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 为无头 Retina 2x 生产验收渲染装配真实 Room v41、真实服务与样本数据。
 * 绝不使用脱离真实服务的独立假界面，渲染结果即正式 `DesktopAppRoot` 生产视图。
 */
internal object DesktopVerificationSeeder {

    fun seedAndRun(baseDir: File, block: (DesktopAppGraph, DesktopVerificationOverrides) -> Unit) {
        val paths = DesktopAppPaths.fromBaseDir(baseDir)
        val mockServer = startLoopbackSseServer()
        try {
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                val overrides = runBlocking { seedGraph(graph, paths, mockServer.address.port) }
                block(graph, overrides)
            }
        } finally {
            mockServer.stop(0)
        }
    }

    private suspend fun seedGraph(
        graph: DesktopAppGraph,
        paths: DesktopAppPaths,
        mockPort: Int,
    ): DesktopVerificationOverrides {
        val workspaceDir = paths.workspacesDir.resolve("Nexara").also { Files.createDirectories(it.toPath()) }
        workspaceDir.resolve("README.md").writeText("# Infinity Deck macOS\n\nCompose Multiplatform 1.12.2 · Room v41 · Seatbelt 沙箱。")

        // 1. 提供商与设置（通过本地回环 SSE 模拟一次真实模型流式落盘）
        graph.providerStore.upsertProvider(
            draft = DesktopProviderDraft(
                id = "google-studio",
                name = "Google AI Studio",
                protocolType = DesktopProtocolType.OPENAI_COMPATIBLE,
                baseUrl = "http://127.0.0.1:$mockPort/v1",
                models = listOf(
                    DesktopModelEntry("gemini-3.8-pro", "gemini-3.8-pro", "Gemini 3.8 Pro", contextLength = 1_000_000),
                    DesktopModelEntry("gemini-3.5-flash", "gemini-3.5-flash", "Gemini 3.5 Flash", contextLength = 1_000_000),
                ),
            ),
            apiKeyUpdate = "verification-loopback-token",
        )
        graph.providerStore.setDefaultModel("gemini-3.8-pro")
        graph.settingsStore.update {
            it.copy(
                darkMode = true,
                pureBlack = true,
                workspaceRootPath = workspaceDir.absolutePath,
                defaultSeatbeltTier = MacSeatbeltTier.WORKSPACE_WRITE,
                theaterDefaultHostModelId = "gemini-3.8-pro",
                theaterDefaultChatModelId = "gemini-3.5-flash",
            )
        }

        // 2. 真实 Room 对话会话与流式消息落盘
        val mainSession = graph.chatService.createSession("macOS 架构与着色器移植", "架构师助手", workspaceDir.absolutePath)
        graph.chatService.togglePin(mainSession)
        val s2 = graph.chatService.createSession("v0.117 发布说明审校", "技术编辑", workspaceDir.absolutePath)
        graph.chatService.togglePin(s2)
        graph.chatService.createSession("Sherpa 声纹基准分析", "语音实验助手", workspaceDir.absolutePath)
        graph.chatService.createSession("生产集群 SSH 巡检", "运维助手", workspaceDir.absolutePath)
        graph.chatService.createSession("季度资料库问答", "知识库研究员", workspaceDir.absolutePath)
        graph.chatService.selectSession(mainSession)
        graph.chatService.sendMessage(mainSession, "检查当前工作区的桌面端着色器编译状态，并用 Seatbelt 沙盒确认本地测试全部通过。", MacSeatbeltTier.WORKSPACE_WRITE)
        repeat(60) {
            if (graph.chatService.sessions.value.firstOrNull { it.id == mainSession }?.isGenerating != true) return@repeat
            delay(50)
        }

        // 3. 真实剧场房间（「房间 / 角色 / 设定」1:1 架构）
        val suwanId = graph.theaterService.upsertCharacter(
            DesktopTheaterCharacterCard(
                name = "苏晚",
                description = "前疾控中心物资协调员，随身携带帆布医药包。",
                personality = "警觉克制、重承诺",
            ),
        )
        val laozhaoId = graph.theaterService.upsertCharacter(
            DesktopTheaterCharacterCard(
                name = "老赵",
                description = "退休物业电工，熟悉老小区楼道电路与防盗门结构。",
                personality = "沉稳务实",
            ),
        )
        val personaId = graph.theaterService.upsertPersona(
            DesktopTheaterPersona(name = "陈默", description = "住在老小区 502 室的幸存者，负责统筹防线与补给。"),
        )
        val lorebookId = graph.theaterService.upsertLorebook(
            DesktopTheaterLorebook(
                name = "极寒纪元设定",
                entries = listOf(DesktopTheaterLoreEntry("cold", "暴雪封锁已持续 14 天，夜间室外温度降至 -38℃。", listOf("极寒", "暴雪"))),
            ),
        )
        val room1 = graph.theaterService.createRoom(
            DesktopTheaterRoomCreateDraft(
                title = "极寒纪元 · 老小区 502",
                characterIds = listOf(suwanId, laozhaoId),
                personaId = personaId,
                lorebookIds = listOf(lorebookId),
                opening = "寒潮倒计时仅剩 18 小时。楼道里的感应灯闪烁了一下，门外传来轻缓却克制的敲门声。",
                directorMode = true,
                hostModelId = "gemini-3.8-pro",
                chatModelId = "gemini-3.5-flash",
            ),
        )
        graph.theaterService.createRoom(
            DesktopTheaterRoomCreateDraft(
                title = "雾港灯塔 · 试演草稿",
                characterIds = listOf(suwanId),
                personaId = personaId,
                opening = "雾气漫过石堤，灯塔主灯在午夜前骤然熄灭。",
                directorMode = false,
            ),
        )
        graph.theaterService.selectRoom(room1)
        repeat(40) {
            if (graph.theaterService.activeRoomDetail.value?.id == room1) return@repeat
            delay(25)
        }
        val detail = graph.theaterService.activeRoomDetail.value
        if (detail != null) {
            graph.theaterService.upsertStateField(
                room1,
                "shared",
                DesktopTheaterStateField(
                    key = "blizzard_clock",
                    label = "极寒暴雪封锁倒计时",
                    type = "clock",
                    value = buildJsonObject { put("current", 4); put("max", 6); put("status", "ACTIVE") },
                ),
            )
            graph.theaterService.upsertStateField(
                room1,
                "PLAYER",
                DesktopTheaterStateField(
                    key = "inventory_main",
                    label = "主角物品栏 · 陈默",
                    type = "inventory",
                    visibility = "PLAYER_PRIVATE",
                    value = Json.parseToJsonElement(
                        """[{"name":"广谱抗生素","note":"紧缺医疗物资","qty":2},{"name":"便携暖炉燃料罐","note":"每回合自动消耗 1","qty":5}]""",
                    ),
                ),
            )
            val actors = detail.participants.filter { it.kind == "CHARACTER" }
            if (actors.isNotEmpty()) {
                graph.theaterService.upsertStateField(
                    room1,
                    actors.first().id,
                    DesktopTheaterStateField(
                        key = "dark_conspiracy",
                        label = "西侧铁门渗透进度",
                        type = "clock",
                        visibility = "GM_ONLY",
                        value = buildJsonObject { put("current", 2); put("max", 4); put("status", "ACTIVE") },
                    ),
                )
                graph.theaterService.updateRelation(room1, "PLAYER", actors.first().id, "信任", 45)
                graph.theaterService.updateRelation(room1, actors.first().id, "PLAYER", "警惕协作", 30)
                if (actors.size > 1) {
                    graph.theaterService.updateRelation(room1, "PLAYER", actors[1].id, "可靠搭档", 55)
                    graph.theaterService.updateRelation(room1, actors[1].id, "PLAYER", "守望相助", 50)
                }
            }
            graph.theaterService.rollDice(room1, "1d100", "察觉检定", skillValue = 55)
            detail.timeline.firstOrNull()?.let { firstMsg ->
                graph.theaterService.createBookmark(room1, firstMsg.id, "敲门声响起之前", "已清点抗生素与燃料罐")
            }
            // 触发两次真实角色回合（苏晚、老赵）以在舞台展示真实 Room v41 卡片映影气泡
            var expectedTimeline = graph.theaterService.activeRoomDetail.value?.timeline?.size ?: 1
            actors.take(2).forEach { actor ->
                expectedTimeline += 1
                runCatching { graph.theaterService.triggerSpeaker(room1, actor.id) }
                repeat(120) {
                    delay(50)
                    val cur = graph.theaterService.activeRoomDetail.value
                    if (cur != null && cur.runningStage == null && cur.timeline.size >= expectedTimeline) return@repeat
                }
            }
        }

        // 4. 真实离线录音与热词样本
        val rec1Id = graph.recordingService.importSampleRecording(
            title = "macOS 移植架构评审会",
            durationMs = 1_458_000L,
            lines = listOf(
                12_000L to "[00:12 · 主讲人（已登记声纹）] 桌面端直接沿用 Compose Multiplatform 1.12.2，核心逻辑和 Android 保持同一份 Room v41 数据库与着色器源码。",
                46_000L to "[00:46 · 工程评审] 离线录音直接复用 Android 同一套 SenseVoice 与 Silero VAD 模型文件，无需重新转换。",
            ),
            summary = "1. 锁定 Compose Multiplatform 1.12.2 与 Room v41 跨端共享，保持深浅双主题与浮岛流光着色器一致。\n2. 离线录音共用 ONNX 模型权重，macOS 端通过官方 Sherpa-ONNX arm64 与 16 kHz 采集实现全本地零上传。",
        )
        graph.recordingService.importSampleRecording(
            title = "周度研发同步",
            durationMs = 904_000L,
            lines = emptyList(),
            summary = "",
        )
        graph.recordingService.addHotword("Infinity Deck")
        graph.recordingService.addHotword("Seatbelt")
        graph.recordingService.addHotword("Sherpa")
        graph.recordingService.addHotword("Room")
        graph.recordingService.selectRecording(rec1Id)
        graph.syncService.refreshEstimates()

        // 为无头截图叠加实时流光生成态 + Seatbelt 审批卡 + 展码态势（真实生产组件直接渲染）
        return DesktopVerificationOverrides(
            chat = DesktopChatVerificationOverlay(
                generation = DesktopChatGenerationState(
                    sessionId = mainSession,
                    stage = "GENERATING",
                    step = 2,
                    elapsedMs = 14_000L,
                    tokensPerSecond = 68.0,
                    toolCalls = listOf(
                        DesktopToolCallCard(
                            id = "tc-1",
                            name = "shell_exec",
                            arguments = "./gradlew :shared:desktopTest",
                            status = "COMPLETED",
                            output = "$ ./gradlew :shared:desktopTest\n> Task :shared:desktopTest\nDesktopShaderAndThemeParityTest   PASS (3/3)\nDesktopDatabaseTest               PASS (10/10)\nDesktopM4ServicesTest             PASS (8/8)",
                            elapsedMs = 3800,
                        ),
                    ),
                ),
                pendingApproval = DesktopPendingApproval(
                    id = "approval-verify",
                    sessionId = mainSession,
                    toolName = "shell_exec",
                    arguments = "codesign --verify --verbose=2 native-ui/shared/build/generated/macosNative/native/macos-arm64/libmacchrome.dylib",
                    workspacePath = workspaceDir.absolutePath,
                    tier = MacSeatbeltTier.WORKSPACE_WRITE,
                ),
                terminalLines = listOf(
                    "\u001B[38;5;214mpromenar@mac ~/Codex/Nexara (main)\u001B[0m",
                    "$ ls -lh build/macosNative/",
                    "libmacchrome.dylib   64K  arm64",
                    "libwkbridge.dylib    78K  arm64",
                    "libmacpty.dylib      36K  arm64",
                    "$ cat ~/.ssh/id_ed25519",
                    "\u001B[38;5;203m~/.ssh/id_ed25519: EPERM (Seatbelt)\u001B[0m",
                    "promenar@mac ~/Codex/Nexara $ ",
                ),
            ),
            sync = DesktopSyncVerificationOverlay(),
        )
    }

    private fun startLoopbackSseServer(): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val theaterTurnIndex = java.util.concurrent.atomic.AtomicInteger(0)
        server.createContext("/v1/chat/completions") { exchange ->
            val reqText = exchange.requestBody.use { it.readBytes().decodeToString() }
            val isChatVerify = reqText.contains("着色器编译状态")
            val (reasoning, content) = when {
                isChatVerify -> "已核对 HaloShaders.kt 与 Skia 离屏渲染管线 1.4s" to
                    "桌面端 Skia 着色器已与 Android 端共用同一份 `HaloShaders.kt` 源码，深浅双主题下的流光环与高光边界均通过像素级验收，并由 `MacSeatbeltExecutor` 拦截工作区外的敏感路径写入。\n\n下一步将执行原生库签名核验，需要你确认是否放行本次沙盒命令。"
                theaterTurnIndex.getAndIncrement() % 2 == 0 -> "" to
                    "苏晚把刚清点好的两盒抗生素推回帆布包夹层，抬眼看向门镜，压低了声音：“老赵在楼梯口守了半小时，这次敲门的节奏不对——你先别直接拉门栓。”"
                else -> "" to
                    "老赵侧耳贴近防盗门边缘，手里紧握着那根改装过的扳手。“门外只有一个人，呼吸很急，像刚从西侧铁门翻过来的。”"
            }
            val deltaObj = buildJsonObject {
                if (reasoning.isNotEmpty()) put("reasoning_content", reasoning)
                put("content", content)
            }
            val chunk1 = """{"id":"chatcmpl-verify","object":"chat.completion.chunk","choices":[{"index":0,"delta":$deltaObj,"finish_reason":null}]}"""
            val chunk2 = """{"id":"chatcmpl-verify","object":"chat.completion.chunk","choices":[{"index":0,"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":420,"completion_tokens":86,"prompt_tokens_details":{"cached_tokens":360}}}"""
            val body = "data: $chunk1\n\ndata: $chunk2\n\ndata: [DONE]\n\n".encodeToByteArray()
            exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        return server
    }
}
