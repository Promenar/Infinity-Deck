package com.promenar.infinity.desktop.shell

import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.service.DesktopTheaterCharacterCard
import com.promenar.infinity.desktop.service.DesktopTheaterLoreEntry
import com.promenar.infinity.desktop.service.DesktopTheaterLorebook
import com.promenar.infinity.desktop.service.DesktopTheaterPersona
import com.promenar.infinity.desktop.service.DesktopTheaterRoomCreateDraft
import com.promenar.infinity.desktop.service.DesktopTheaterStateField
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingSpeaker
import com.promenar.infinity.ui.welcome.saveSharedProviderConfiguration
import java.nio.file.Files
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 无头验收与 `--verification-fixture` 种子结果，仅指向已写入真实临时数据库的主实体。 */
data class DesktopVerificationSeedResult(
    val primarySessionId: String,
    val primaryTheaterRoomId: String,
)

/**
 * 仅供 `--render-prototypes` / `--verification-fixture` 模式使用：
 * 向隔离临时 Room 数据库与共享存储写入真实干净的演示实体（提供商、智能体、会话消息、剧场房间、
 * 资料库 Markdown 文档与离线录音记录），绝不覆盖任何真实生产 UI 组件，绝不注入任何假终端输出。
 */
object DesktopVerificationSeedSupport {

    suspend fun seed(graph: DesktopAppGraph): DesktopVerificationSeedResult {
        val now = System.currentTimeMillis()
        val workspaceDir = graph.paths.workspacesDir.resolve("InfinityDeckWorkspace").also {
            Files.createDirectories(it.toPath())
        }
        workspaceDir.resolve("README.md").writeText(
            "# Infinity Deck\n\nCompose Multiplatform 单代码库桌面端与移动端共享核心业务与界面。",
            Charsets.UTF_8,
        )

        // 1. 写入真实共享提供商与模型目录，并推进冷启动检查点至 COMPLETED
        val providerId = saveSharedProviderConfiguration(
            providerManager = graph.providerManager,
            existingProviderId = null,
            protocolType = ProtocolType.OpenAI_ChatCompletions,
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            credential = CredentialUpdate.Replace("verification-fixture-token"),
            model = "gemini-2.5-pro",
            name = "Google AI Studio",
            useBuiltInProxy = false,
        )
        graph.providerManager.addCustomModel(providerId, "gemini-2.5-pro", "Gemini 2.5 Pro")
        graph.providerManager.addCustomModel(providerId, "gemini-2.5-flash", "Gemini 2.5 Flash")
        val primaryModelId = graph.providerManager.providerModels.value
            .firstOrNull { it.providerId == providerId && it.remoteModelId == "gemini-2.5-pro" }
            ?.id
            ?: graph.providerManager.getMainConfiguredModelId()
            ?: "$providerId:gemini-2.5-pro"
        val flashModelId = graph.providerManager.providerModels.value
            .firstOrNull { it.providerId == providerId && it.remoteModelId == "gemini-2.5-flash" }
            ?.id
            ?: primaryModelId
        graph.providerManager.setPresetModel("summary", flashModelId)

        val onboarding = graph.onboardingStateStore
        onboarding.selectLanguage("zh")
        onboarding.recordProviderConnected(providerId)
        onboarding.selectModel(primaryModelId)
        onboarding.skipToCompleted()

        // 2. 写入真实智能体、会话与多轮 Markdown 消息
        val architectId = "agent-desktop-architect"
        val editorId = "agent-desktop-editor"
        val researcherId = "agent-desktop-researcher"
        listOf(
            Agent(
                id = architectId,
                name = "架构师助手",
                description = "负责 Compose Multiplatform 单代码库架构审阅与跨端组件对齐",
                systemPrompt = "你是严谨的跨端架构师，关注代码复用与状态一致性。",
                modelId = primaryModelId,
                isPinned = true,
            ),
            Agent(
                id = editorId,
                name = "技术编辑",
                description = "负责发布说明、变更日志与中英文术语一致性审校",
                systemPrompt = "你负责整理清晰准确的技术发布文档。",
                modelId = flashModelId,
            ),
            Agent(
                id = researcherId,
                name = "知识库研究员",
                description = "负责本地资料检索、知识图谱分析与长期记忆归档",
                systemPrompt = "你擅长基于本地资料库进行严谨引用分析。",
                modelId = primaryModelId,
            ),
        ).forEach { agent ->
            graph.agentRepository.create(agent)
        }

        val primarySessionId = "session-desktop-verify-main"
        val sessions = listOf(
            Session(
                id = primarySessionId,
                agentId = architectId,
                title = "macOS 单代码库总装验收",
                modelId = primaryModelId,
                isPinned = true,
                loopStatus = LoopStatus.COMPLETED,
                workspacePath = workspaceDir.absolutePath,
                createdAt = now - 600_000L,
                updatedAt = now - 60_000L,
            ),
            Session(
                id = "session-desktop-verify-release",
                agentId = editorId,
                title = "桌面端外观与交互核对清单",
                modelId = flashModelId,
                isPinned = true,
                loopStatus = LoopStatus.COMPLETED,
                workspacePath = workspaceDir.absolutePath,
                createdAt = now - 1_200_000L,
                updatedAt = now - 180_000L,
            ),
            Session(
                id = "session-desktop-verify-library",
                agentId = researcherId,
                title = "资料库检索与知识图谱验证",
                modelId = primaryModelId,
                isPinned = false,
                loopStatus = LoopStatus.COMPLETED,
                workspacePath = workspaceDir.absolutePath,
                createdAt = now - 3_600_000L,
                updatedAt = now - 600_000L,
            ),
        )
        for (session in sessions) {
            graph.sessionRepository.create(session)
        }

        val userMessage = Message(
            id = "msg-verify-user-1",
            role = MessageRole.USER,
            content = "帮我核对桌面端四主栏装配方案，确认对话、剧场、资料与设置都已经直接复用 `:shared` 生产组件。",
            createdAt = now - 120_000L,
        )
        val savedAt = System.currentTimeMillis()
        val summary = graph.sessionArtifacts.publishFile(
            primarySessionId, "README.md", title = "桌面工作区说明",
            origin = ArtifactOrigin.DECLARED, messageId = "msg-verify-assistant-1",
        )
        val finishedAt = System.currentTimeMillis()
        val assistantMessage = Message(
            id = "msg-verify-assistant-1",
            role = MessageRole.ASSISTANT,
            modelId = primaryModelId,
            reasoning = "已核对 `:desktopApp` 壳层与 `:shared` 跨端模块边界：主题由 `ThemePreferenceStore` 统一驱动，四大主工作区全部直接挂载共享生产 UI，终端检视器保持真实待机状态。",
            content = buildString {
                appendLine("### 桌面端单代码库总装核对结论")
                appendLine()
                appendLine("- **对话工作区**：直接挂载 `AgentHubScreen` + `HubThreePane` + `DesktopChatRoute` 与 `AgentEditScreen`，右侧检视器内置真实 `MacPtySession` 终端页签。")
                appendLine("- **剧场工作区**：直连 `DesktopTheaterWorkspaceHost`，完整保留角色、设定、状态板、分支与导演模式。")
                appendLine("- **资料工作区**：直连 `LibraryScreen`，内置四分组导航、问资料 RAG、知识图谱、长期记忆与离线录音入口。")
                appendLine("- **设置工作区**：直连 `SettingsTwoPane` 与全量共享二级设置路由，自动隐藏移动端专属条目。")
            },
            executionSteps = listOf(
                ExecutionStep("publish-note", "tool_call", toolName = "artifact_publish",
                    toolCallId = "verification-publish", timestamp = savedAt),
                ExecutionStep("publish-receipt", "tool_result", toolName = "artifact_publish",
                    toolCallId = "verification-publish", timestamp = finishedAt,
                    content = buildJsonObject {
                        put("artifactId", summary.id)
                        put("kind", "document")
                        put("version", summary.currentVersion)
                        put("title", summary.title)
                    }.toString()),
            ),
            tokens = TokenUsage(input = 340, output = 218, total = 558, cacheReadInput = 256),
            createdAt = now - 60_000L,
        )
        graph.messageRepository.insert(userMessage, primarySessionId)
        graph.messageRepository.insert(assistantMessage, primarySessionId)
        for (session in sessions) {
            graph.sessionRepository.getById(session.id)?.let(graph.wave2S2.store::upsertSession)
        }

        // 只在临时验收库中准备一份未完成计划；普通启动不创建任何演示内容。
        val plans = com.promenar.infinity.data.repository.TaskRepository(graph.database.taskNodeDao(), graph.database)
        plans.initializePlan(
            primarySessionId,
            "桌面工作区验收",
            listOf("核对共享会话入口", "检查独立数据目录", "验证任务面板固定与切换", "检查窄窗下的操作区域", "导出验收记录")
                .mapIndexed { index, title -> com.promenar.infinity.data.model.TaskStep(id = "review-$index", title = title) },
        )
        plans.updatePlan(primarySessionId, listOf("done", "done", "doing").mapIndexed { index, status ->
            com.promenar.infinity.domain.repository.PlanPatchOp(
                action = "set_status", stepId = "review-$index", payload = mapOf("status" to status),
            )
        })
        graph.wave2S2.inspectorPreferences.record(primarySessionId, true, com.promenar.infinity.ui.chat.ChatPage.Run)

        // 3. 写入真实剧场房间、角色、世界书与状态板（直接落盘 Room 剧场表）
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
            DesktopTheaterPersona(
                name = "陈默",
                description = "住在老小区 502 室的幸存者，负责统筹防线与补给。",
            ),
        )
        val lorebookId = graph.theaterService.upsertLorebook(
            DesktopTheaterLorebook(
                name = "极寒纪元设定",
                entries = listOf(
                    DesktopTheaterLoreEntry(
                        id = "cold",
                        content = "暴雪封锁已持续 14 天，夜间室外温度降至 -38℃。",
                        keys = listOf("极寒", "暴雪"),
                    ),
                ),
            ),
        )
        val primaryRoomId = graph.theaterService.createRoom(
            DesktopTheaterRoomCreateDraft(
                title = "极寒纪元 · 老小区 502",
                characterIds = listOf(suwanId, laozhaoId),
                personaId = personaId,
                lorebookIds = listOf(lorebookId),
                opening = "寒潮倒计时仅剩 18 小时。楼道里的感应灯闪烁了一下，门外传来轻缓却克制的敲门声。",
                directorMode = true,
                hostModelId = primaryModelId,
                chatModelId = flashModelId,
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
        graph.theaterService.selectRoom(primaryRoomId)
        repeat(20) {
            if (graph.theaterService.activeRoomDetail.value?.id == primaryRoomId) return@repeat
            delay(25)
        }
        graph.theaterService.upsertStateField(
            primaryRoomId,
            "shared",
            DesktopTheaterStateField(
                key = "blizzard_clock",
                label = "极寒暴雪封锁倒计时",
                type = "clock",
                value = buildJsonObject { put("current", 4); put("max", 6); put("status", "ACTIVE") },
            ),
        )
        graph.theaterService.upsertStateField(
            primaryRoomId,
            "PLAYER",
            DesktopTheaterStateField(
                key = "inventory_main",
                label = "主角物品栏 · 陈默",
                type = "inventory",
                visibility = "PLAYER_PRIVATE",
                value = Json.parseToJsonElement(
                    """[{"name":"广谱抗生素","note":"紧缺医疗物资","qty":2},{"name":"便携暖炉燃料罐","note":"每回合消耗 1","qty":5}]""",
                ),
            ),
        )

        // 4. 写入真实资料库文档（进入 Room file_entries 供真实 LibraryScreen 展示）
        seedLibraryDocument(
            graph = graph,
            fileName = "macOS 单代码库架构说明.md",
            content = buildString {
                appendLine("# macOS 单代码库架构说明")
                appendLine()
                appendLine("Infinity Deck 桌面端直接复用 `:shared` 的全部业务仓储与 Compose UI，包括对话、剧场、资料、离线录音与设置。")
            },
        )
        seedLibraryDocument(
            graph = graph,
            fileName = "桌面端视觉验收清单.md",
            content = buildString {
                appendLine("# 桌面端视觉验收清单")
                appendLine()
                appendLine("1. 76dp 毛玻璃导航轨与红绿灯水平居中对齐。")
                appendLine("2. 深色黑曜石与浅色云白通过共享 `ThemePreferenceStore` 双向同步。")
            },
        )

        // 5. 写入真实离线录音与热词样本（直接写入共享 RecordingStore 并重载 RecordingController）
        seedRecordingSession(graph, now)

        return DesktopVerificationSeedResult(
            primarySessionId = primarySessionId,
            primaryTheaterRoomId = primaryRoomId,
        )
    }

    private suspend fun seedLibraryDocument(
        graph: DesktopAppGraph,
        fileName: String,
        content: String,
    ) {
        val root = graph.ensureLibraryRoot()
        val id = UUID.randomUUID().toString()
        val bytes = content.toByteArray(Charsets.UTF_8)
        graph.indexedWorkspace.createFileInWorkspaceStreaming(
            workspaceRootUuid = root.uuid,
            uuid = id,
            name = fileName,
            mimeType = "text/markdown",
            parentUuid = root.uuid,
            materializedPath = "/$fileName",
            maxBytes = bytes.size.toLong().coerceAtLeast(1L),
        ) { output ->
            output.write(bytes)
        }
        graph.indexedWorkspace.confirmCreatedEntry(root.uuid, id)
    }

    private suspend fun seedRecordingSession(graph: DesktopAppGraph, now: Long) {
        val sessionId = UUID.randomUUID().toString()
        val session = RecordingSession(
            id = sessionId,
            createdAt = now - 3_600_000L,
            title = "macOS 跨端架构评审会",
            phase = RecordingPhase.Finished,
            audioBytes = 1_458_000L * 32L,
            segments = listOf(
                RecordingSegment(
                    startMs = 12_000L,
                    endMs = 44_000L,
                    text = "桌面端直接复用 Compose Multiplatform 共享源码，核心逻辑与 Android 共用同一套 Room 数据库与主题系统。",
                    speakerId = 1,
                ),
                RecordingSegment(
                    startMs = 46_000L,
                    endMs = 82_000L,
                    text = "离线录音继续共用 SenseVoice 与 Silero VAD 模型，所有识别与声纹分析均在本机完成。",
                    speakerId = 2,
                ),
            ),
            organized = buildString {
                appendLine("## 会议结论")
                appendLine("1. 锁定 `:shared` 单代码库共享架构，彻底移除桌面端平行简化页面。")
                appendLine("2. 离线录音复用统一模型与导出管线，支持 Markdown / TXT / WAV 导出。")
            },
            organizedThrough = 2,
            mode = RecordingMode.Auto,
            distinguishSpeakers = true,
            speakers = listOf(
                RecordingSpeaker(id = 1, name = "主讲人"),
                RecordingSpeaker(id = 2, name = "工程评审"),
            ),
            outputLanguage = RecordingLanguage.Chinese,
        )
        graph.recordingRuntime.controller.store.write(session)
        val hotwordsFile = graph.platformPaths.recordingsDir.resolve(RecordingHotwordStore.FILE_NAME)
        RecordingHotwordStore(hotwordsFile).write(
            listOf(
                RecordingHotword(id = UUID.randomUUID().toString(), text = "Infinity Deck"),
                RecordingHotword(id = UUID.randomUUID().toString(), text = "Seatbelt"),
                RecordingHotword(id = UUID.randomUUID().toString(), text = "Sherpa"),
            ),
        )
        graph.wave4StoryRecording.pauseRecordingForRestore()
        graph.wave4StoryRecording.reloadRecording()
    }
}
