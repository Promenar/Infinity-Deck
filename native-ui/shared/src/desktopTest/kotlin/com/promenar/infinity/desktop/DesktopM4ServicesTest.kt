package com.promenar.infinity.desktop

import com.promenar.infinity.data.backup.DefaultBackupPackageCodec
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.*
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.data.sync.protocol.*
import com.promenar.infinity.data.sync.transport.SyncNetworkDialer
import com.promenar.infinity.desktop.service.*
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.recording.*
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS

/** 本套件只使用临时目录、合成凭据、确定性协议和回环网络。由主控统一执行。 */
class DesktopM4ServicesTest {
    @TempDir lateinit var root: Path

    @Test
    fun `设置和提供商重开保留元数据 密钥不进入 JSON 自定义定价优先聚合`() = runBlocking<Unit> {
        val paths = paths("settings")
        val secrets = MemorySecrets()
        DesktopAppGraph.create(paths, secrets, protocolFactory = { _, _, _ -> FixtureProtocol() }).use { graph ->
            graph.settingsStore.update { it.copy(darkMode = false, textScale = 1.25f, textScaleEnabled = true) }
            configure(graph)
            assertFalse(paths.dataDir.resolve("providers.json").readText().contains(SYNTHETIC_KEY))
            assertTrue(graph.providerStore.state.value.providers.single().hasApiKey)
            assertEquals(SYNTHETIC_KEY, graph.providerStore.readApiKey("fixture"))
            assertTrue(graph.providerStore.testProviderConnection("fixture").success)
            graph.llmRouter.streamCompletion(DesktopCompletionRequest("fixture-model", listOf(DesktopLlmMessage("user", "你好")))).toList()
            val snapshot = graph.usageStore.snapshot.value
            assertEquals(1, snapshot.providerSummaries.size)
            assertEquals(1, snapshot.modelSummaries.size)
            assertEquals(1_500L, snapshot.providerSummaries.single().totalTokens)
            assertEquals(0.25, snapshot.providerSummaries.single().cacheHitRate)
            assertEquals("自定义", snapshot.modelSummaries.single().pricingSource)
            assertEquals(0.00375, requireNotNull(snapshot.modelSummaries.single().estimatedCostUsd), 0.0000001)
            graph.usageStore.filterByProvider("missing")
            assertTrue(graph.usageStore.snapshot.value.records.isEmpty())
        }
        DesktopAppGraph.create(paths, secrets).use { reopened ->
            assertEquals(1.25f, reopened.settingsStore.state.value.textScale)
            assertFalse(reopened.settingsStore.state.value.darkMode)
            assertEquals(SYNTHETIC_KEY, reopened.providerStore.readApiKey("fixture"))
            assertEquals(1, reopened.usageStore.snapshot.value.records.size)
            reopened.providerStore.deleteProvider("fixture")
            assertNull(reopened.providerStore.readApiKey("fixture"))
            reopened.usageStore.clearHistory()
            assertTrue(reopened.usageStore.snapshot.value.records.isEmpty())
        }
    }

    @Test
    fun `真实 Room 会话置顶搜索 流式正文思考落盘 停止和重试`() = runBlocking<Unit> {
        DesktopAppGraph.create(paths("chat"), MemorySecrets(), protocolFactory = { _, _, _ -> FixtureProtocol() }).use { graph ->
            configure(graph)
            val chat = graph.chatService
            val session = chat.createSession("静态服务验收", "测试助手")
            chat.renameSession(session, "重命名会话")
            chat.togglePin(session)
            eventually { chat.sessions.value.any { it.id == session && it.pinned && it.title == "重命名会话" } }
            assertEquals(session, chat.searchSessions("重命名").single().id)
            chat.sendMessage(session, "测试流式消息")
            val messages = withTimeout(10_000) { chat.observeMessages(session).first { rows -> rows.any { it.role == "assistant" && it.status == "completed" } } }
            assertEquals("桌面服务回复", messages.last().content)
            assertEquals("合成思考", messages.last().reasoning)
            assertEquals(2, messages.size)
            eventually { chat.sessions.value.single { it.id == session }.isGenerating.not() }
            chat.regenerateLast(session)
            eventually {
                val rows = graph.database.messageDao().getBySession(session)
                rows.size == 2 && rows.last().role == "assistant" && rows.last().status == "completed" &&
                    chat.sessions.value.none { it.isGenerating }
            }
            assertEquals(2, graph.database.messageDao().countBySession(session))
            val agent = chat.agents.value.first { it.name == "测试助手" }
            chat.upsertAgent(agent.copy(systemPrompt = "合成系统提示"))
            assertEquals("合成系统提示", graph.database.agentDao().getById(agent.id)?.systemPrompt)
            chat.deleteSession(session)
            assertNull(graph.database.sessionDao().getById(session))
            assertTrue(graph.database.messageDao().getBySession(session).isEmpty())
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `审批挂起前绝不执行 批准后真实 Seatbelt 执行 拒绝不产生文件`() = runBlocking<Unit> {
        DesktopAppGraph.create(paths("approval"), MemorySecrets()).use { graph ->
            val workspace = root.resolve("approved-workspace").toFile().also { it.mkdirs() }
            val deniedMarker = workspace.resolve("denied.txt")
            coroutineScope {
                val call = async(Dispatchers.IO) { graph.chatService.executeTool("test", workspace.path, MacSeatbeltTier.WORKSPACE_WRITE,
                    DesktopLlmToolCall("first", "shell_exec", """{"command":"printf approved > approved.txt; cat approved.txt"}""")) }
                val approval = withTimeout(5_000) { graph.chatService.pendingApproval.filterNotNull().first() }
                assertFalse(workspace.resolve("approved.txt").exists())
                graph.chatService.approveOnce(approval.id)
                val output = Json.parseToJsonElement(call.await()).jsonObject
                assertEquals(0, output["exitCode"]?.jsonPrimitive?.int)
                assertEquals("approved", output["stdout"]?.jsonPrimitive?.content)
                assertEquals("approved", workspace.resolve("approved.txt").readText())
                val rejected = async(Dispatchers.IO) { graph.chatService.executeTool("test", workspace.path, MacSeatbeltTier.WORKSPACE_WRITE,
                    DesktopLlmToolCall("second", "shell_exec", """{"command":"printf denied > denied.txt"}""")) }
                val second = withTimeout(5_000) { graph.chatService.pendingApproval.filterNotNull().first() }
                graph.chatService.deny(second.id)
                assertTrue(rejected.await().contains("拒绝"))
                assertFalse(deniedMarker.exists())
            }
            assertFailsWith<IllegalArgumentException> { graph.chatService.readWorkspaceFilePreview(workspace.path, "../outside") }
            val link = workspace.toPath().resolve("escape")
            Files.createSymbolicLink(link, root)
            assertFailsWith<IllegalArgumentException> { graph.chatService.listWorkspaceDirectory(workspace.path, "escape") }
        }
    }

    @Test
    fun `房间角色设定 导演权限 物品暗时钟 骰子存档关系 克隆和草稿重置`() = runBlocking<Unit> {
        DesktopAppGraph.create(paths("theater"), MemorySecrets(), storyLlmGateway = FixtureStoryGateway()).use { graph ->
            val theater = graph.theaterService
            val character = theater.upsertCharacter(DesktopTheaterCharacterCard(name = "向导", description = "认识港湾"))
            val persona = theater.upsertPersona(DesktopTheaterPersona(name = "旅人"))
            val book = theater.upsertLorebook(DesktopTheaterLorebook(name = "港湾设定", entries = listOf(DesktopTheaterLoreEntry("port", "灯塔位于港岸", listOf("灯塔")))))
            val room = theater.createRoom(DesktopTheaterRoomCreateDraft("港湾", listOf(character), persona, listOf(book), "夜色降临。", true))
            theater.selectRoom(room)
            eventually { theater.activeRoomDetail.value?.id == room }
            val initial = requireNotNull(theater.activeRoomDetail.value).timeline.first().id
            val actor = requireNotNull(theater.activeRoomDetail.value).participants.first { it.kind == "CHARACTER" }.id
            theater.upsertStateField(room, "shared", DesktopTheaterStateField(key = "bag", label = "随身物品", type = "inventory",
                value = Json.parseToJsonElement("""[{"name":"钥匙","qty":2}]""")))
            theater.upsertStateField(room, actor, DesktopTheaterStateField(key = "secret_clock", label = "暗时钟", type = "clock", visibility = "GM_ONLY",
                value = Json.parseToJsonElement("""{"current":0,"max":4,"status":"ACTIVE"}""")))
            theater.stepInventoryItem(room, "shared", "bag", 0, -1)
            eventually { theater.activeRoomDetail.value?.stateCards?.first()?.fields?.firstOrNull { it.key == "bag" }?.value?.jsonArray?.first()?.jsonObject?.get("qty")?.jsonPrimitive?.int == 1 }
            val anchor = requireNotNull(graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
            val bookmark = theater.createBookmark(room, anchor, "港岸存档", "保留物品")
            theater.updateRelation(room, "PLAYER", actor, "信任", 30)
            theater.updateRelation(room, actor, "PLAYER", "保护", 40, "ACTOR_SECRET")
            theater.rollDice(room, "1d20", "合成判定", dc = 10)
            theater.rollDice(room, "1d20", "合成暗骰", secret = true)
            eventually { theater.activeRoomDetail.value?.diceLog?.size == 2 }
            theater.setDirectorMode(false)
            eventually { theater.activeRoomDetail.value?.directorMode == false }
            assertTrue(theater.activeRoomDetail.value!!.stateCards.flatMap { it.fields }.none { it.key == "secret_clock" })
            assertEquals(1, theater.activeRoomDetail.value!!.hiddenDiceCount)
            assertEquals(1, theater.activeRoomDetail.value!!.relations.size)
            theater.setDirectorMode(true)
            eventually { theater.activeRoomDetail.value?.directorMode == true }
            assertTrue(theater.activeRoomDetail.value!!.stateCards.flatMap { it.fields }.any { it.key == "secret_clock" && it.visibility == "GM_ONLY" })
            assertEquals(2, theater.activeRoomDetail.value!!.relations.size)
            theater.stepInventoryItem(room, "shared", "bag", 0, 3)
            theater.restoreBookmark(room, bookmark)
            eventually { theater.activeRoomDetail.value?.stateCards?.first()?.fields?.firstOrNull { it.key == "bag" }?.value?.jsonArray?.first()?.jsonObject?.get("qty")?.jsonPrimitive?.int == 1 }
            val clone = theater.cloneRoomAsDraft(room, includePortraitOverrides = false)
            assertNotEquals(room, clone)
            assertEquals(1, graph.database.storyRoomDao().getMessages(clone).size)
            theater.resetRoomToDraft(room)
            assertEquals(initial, graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
            theater.deleteRoom(clone)
            assertNull(graph.database.storyRoomDao().getRoom(clone))
        }
    }

    @Test
    fun `切换分支时同步恢复真实状态板快照`() = runBlocking<Unit> {
        DesktopAppGraph.create(paths("branches"), MemorySecrets(), storyLlmGateway = FixtureStoryGateway()).use { graph ->
            val service = graph.theaterService
            val room = service.createRoom(DesktopTheaterRoomCreateDraft("分支试演", directorMode = true, opening = "开场"))
            val rootMessage = requireNotNull(graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
            suspend fun branch(id: String, value: Int): String {
                graph.database.storyRoomDao().insertMessage(MessageEntity(id, room, "user", id, parentMessageId = rootMessage,
                    createdAt = System.currentTimeMillis(), storyAuthorKind = "PLAYER", status = "completed"))
                graph.storyRunStore.switchHead(room, id)
                service.upsertStateField(room, "shared", DesktopTheaterStateField(key = "progress", label = "进度", type = "number", value = JsonPrimitive(value)))
                return requireNotNull(graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
            }
            val a = branch("branch-a", 1)
            val b = branch("branch-b", 2)
            service.selectRoom(room)
            service.switchBranch(room, "branch-a")
            eventually { service.activeRoomDetail.value?.stateCards?.first()?.fields?.singleOrNull()?.value == JsonPrimitive(1) }
            assertEquals(a, graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
            service.switchBranch(room, "branch-b")
            eventually { service.activeRoomDetail.value?.stateCards?.first()?.fields?.singleOrNull()?.value == JsonPrimitive(2) }
            assertEquals(b, graph.database.storyRoomDao().getRoom(room)?.activeHeadMessageId)
        }
    }

    @Test
    fun `录音 WAV 元数据 热词声纹重开持久化 模型缺失准确回报 导出和删除`() = runBlocking<Unit> {
        val paths = paths("recording")
        DesktopAppGraph.create(paths, MemorySecrets()).use { graph ->
            val store = graph.recordingStore
            val session = store.newSession("合成录音").copy(phase = RecordingPhase.Finished, audioBytes = 32_000,
                segments = listOf(RecordingSegment(0, 1000, "讨论下一步计划")))
            val audio = store.audio(session.id)
            audio.parentFile.mkdirs()
            java.io.RandomAccessFile(audio, "rw").use { file ->
                RecordingStore.updateWavHeader(file, 32_000); file.write(ByteArray(32_000)); RecordingStore.updateWavHeader(file, 32_000)
            }
            store.write(session)
            val voiceFile = paths.recordingsDir.resolve(RecordingVoiceStore.FILE_NAME)
            val person = RecordingVoicePerson(name = "合成说话人", samples = listOf(RecordingVoiceSample(source = "测试", durationMs = 1200, embedding = List(192) { 0.1f })))
            RecordingVoiceStore(voiceFile).write(listOf(person))
            graph.wave4StoryRecording.acquireMaintenanceLease("test-reload").release()
            val state = withTimeout(5_000) { graph.recordingController.state.first { it.ready } }
            assertTrue(state.sessions.any { it.id == session.id })
            assertTrue(graph.recordingController.voicePeople.value.any { it.id == person.id })

            assertFalse(graph.recordingRuntime.asrInstaller.isInstalled())
            assertEquals(RecordingAsrModelState.Missing, graph.recordingController.asrModel.value)
            assertNull(graph.recordingRuntime.refineInstaller.installedDirectory())
            assertNull(graph.recordingRuntime.speakerInstaller.installed())
            graph.recordingController.recognize(session.id, rewriteOrganized = false)
            delay(50)
            assertNull(graph.recordingController.state.value.recognizingId)
            assertEquals(session.segments, graph.recordingController.state.value.sessions.single { it.id == session.id }.segments)

            assertNull(graph.recordingController.saveHotword(RecordingHotword(UUID.randomUUID().toString(), "Infinity Deck")))
            graph.recordingController.renameVoicePerson(person.id, "已命名说话人")
            assertEquals("已命名说话人", RecordingVoiceStore(voiceFile).read().single().name)
            val exported = graph.recordingExporter.export(session, RecordingExportFormat.MARKDOWN, RecordingExportScope.ORGANIZED_AND_RAW)
            assertTrue(exported.files.single().file.readText().contains("讨论下一步计划"))
            val deletion = graph.recordingController.deleteBatch(listOf(session.id)).await()
            assertEquals(setOf(session.id), deletion.deleted)
            assertFalse(audio.exists())
        }
        DesktopAppGraph.create(paths, MemorySecrets()).use { reopened ->
            withTimeout(5_000) { reopened.recordingController.state.first { it.ready } }
            val hotword = reopened.recordingController.hotwords.value.single()
            assertEquals("Infinity Deck", hotword.text)
            val voicePerson = reopened.recordingController.voicePeople.value.single()
            assertEquals("已命名说话人", voicePerson.name)
            reopened.recordingController.deleteHotword(hotword.id)
            withTimeout(5_000) { reopened.recordingController.hotwords.first { it.isEmpty() } }
            reopened.recordingController.deleteVoicePerson(voicePerson.id)
            assertTrue(reopened.recordingController.voicePeople.value.isEmpty())
        }
    }

    @Test
    fun `离线 v3 加密归档恢复设置模型密钥与会话 错误密码不产生写入`() = runBlocking<Unit> {
        val archive = root.resolve("portable.idbk")
        val password = "合成归档口令".toCharArray()
        val sourceSecrets = MemorySecrets()
        val targetSecrets = MemorySecrets()
        try {
            DesktopAppGraph.create(paths("backup-source"), sourceSecrets).use { source ->
                configure(source)
                source.settingsStore.setDarkMode(false)
                source.chatService.createSession("可移植会话")
                source.syncService.exportOfflineIdbk(archive.toString(), password)
                assertFalse(Files.readAllBytes(archive).toString(Charsets.ISO_8859_1).contains(SYNTHETIC_KEY))
            }
            DesktopAppGraph.create(paths("backup-target"), targetSecrets).use { target ->
                assertFails { target.syncService.importOfflineIdbk(archive.toString(), "错误口令".toCharArray(), DesktopSyncImportMode.OVERWRITE_CONFIRMED) }
                assertTrue(target.database.sessionDao().getAll().isEmpty())
                target.syncService.importOfflineIdbk(archive.toString(), password, DesktopSyncImportMode.OVERWRITE_CONFIRMED)
                assertEquals("可移植会话", target.database.sessionDao().getAll().single().title)
                assertFalse(target.settingsStore.state.value.darkMode)
                assertEquals(SYNTHETIC_KEY, target.providerStore.readApiKey("fixture"))
                assertFalse(target.paths.dataDir.resolve("providers.json").readText().contains(SYNTHETIC_KEY))
            }
        } finally { password.fill('\u0000') }
    }

    @Test
    fun `真实回环 TLS 发送接收必须人工确认六位码并校验 SPKI`() = runBlocking<Unit> {
        val loopback = InetAddress.getByName("127.0.0.1")
        val dialer = SyncNetworkDialer { endpoint, timeout, track -> Socket().also { track(it); it.connect(InetSocketAddress(loopback, endpoint.port), timeout) } }
        DesktopAppGraph.create(paths("lan-source"), MemorySecrets()).use { source ->
            DesktopAppGraph.create(paths("lan-target"), MemorySecrets()).use { target ->
                source.chatService.createSession("回环传输会话")
                val sender = DesktopSyncService(source.paths, source.database, source.secretStore, source.settingsStore, source.providerStore, addresses = { listOf(loopback) })
                val receiver = DesktopSyncService(target.paths, target.database, target.secretStore, target.settingsStore, target.providerStore, dialer = dialer)
                try {
                    sender.startLanSendSession()
                    val uri = withTimeout(30_000) { sender.state.first { it.qrPayloadUri != null }.qrPayloadUri!! }
                    receiver.connectAndReceiveFromPeer(uri, DesktopSyncImportMode.OVERWRITE_CONFIRMED)
                    val pending = withTimeout(10_000) { receiver.state.first { it.awaitingSecurityCodeConfirmation } }
                    assertTrue(target.database.sessionDao().getAll().isEmpty())
                    eventually { sender.state.value.securityCode6Digit != null }
                    assertEquals(sender.state.value.securityCode6Digit, pending.securityCode6Digit)
                    receiver.confirmSecurityCode(checkNotNull(pending.securityCode6Digit))
                    withTimeout(30_000) { receiver.state.first { !it.isActive } }
                    assertNull(receiver.state.value.errorMessage)
                    assertEquals("回环传输会话", target.database.sessionDao().getAll().single().title)
                    SyncEphemeralTls.create().use { tls ->
                        val wrong = tls.fingerprint.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
                        tls.createServerSocket(InetSocketAddress(loopback, 0)).use { server -> coroutineScope {
                            val handshake = async(Dispatchers.IO) { runCatching { server.accept().use { (it as javax.net.ssl.SSLSocket).apply { soTimeout = 3000 }.startHandshake() } } }
                            assertFails { Socket(loopback, server.localPort).use { raw -> SyncEphemeralTls.createClientSocket(raw,
                                InetSocketAddress(loopback, server.localPort), wrong).use { it.soTimeout = 3000; it.startHandshake() } } }
                            handshake.await()
                        } }
                    }
                } finally { sender.shutdown(); receiver.shutdown() }
            }
        }
    }

    private fun paths(name: String) = DesktopAppPaths.fromBaseDir(root.resolve(name).toFile()).also { it.ensureCreated() }
    private suspend fun configure(graph: DesktopAppGraph) {
        graph.providerStore.upsertProvider(DesktopProviderDraft("fixture", "本地模拟提供商", baseUrl = "http://127.0.0.1:1",
            models = listOf(DesktopModelEntry("fixture-model", "gpt-4.1", customPricing = DesktopModelPricing(2.0, 4.0, 1.0)))), SYNTHETIC_KEY)
        graph.providerStore.setDefaultModel("fixture-model")
    }
    private suspend fun eventually(predicate: suspend () -> Boolean) = withTimeout(10_000) { while (!predicate()) delay(10) }
    private class FixtureProtocol : LlmProtocol {
        override val protocolType = ProtocolType.Generic_OpenAI_Compat
        override suspend fun sendPrompt(request: PromptRequest): Flow<StreamChunk> = flow {
            emit(StreamChunk.Thinking("合成思考")); emit(StreamChunk.TextDelta("桌面")); emit(StreamChunk.TextDelta("服务回复"))
            emit(StreamChunk.Usage(ProtocolUsage(1000, 500, 1500, cacheReadInput = 250)))
            emit(StreamChunk.Completed(CompletionReason.END_TURN))
        }
        override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("桌面服务回复")
        override suspend fun listModels() = listOf("gpt-4.1")
        override fun cancel() = Unit
    }
    private class FixtureStoryGateway : StoryLlmGateway {
        override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow { emit(StoryLlmEvent.TextDelta("海风吹过港湾。")); emit(StoryLlmEvent.Completed) }
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = request.candidates.firstOrNull()?.participantId
    }
    private class MemorySecrets : SecretStore {
        private val values = ConcurrentHashMap<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { values.put(id, value.copyOf())?.fill(0) }
        override fun get(id: SecretId) = values[id]?.copyOf()
        override fun contains(id: SecretId) = values.containsKey(id)
        override fun remove(id: SecretId) { values.remove(id)?.fill(0) }
        override fun ids() = values.keys.toSet()
    }
    private suspend inline fun assertFails(block: suspend () -> Unit): Throwable {
        val thrown = runCatching { block() }.exceptionOrNull()
        assertNotNull(thrown, "expected failure")
        return thrown!!
    }

    private suspend inline fun <reified T : Throwable> assertFailsWith(block: suspend () -> Unit): T {
        val thrown = assertFails(block)
        assertTrue(thrown is T, "expected ${T::class.java.name} but was ${thrown::class.java.name}: ${thrown.message}")
        return thrown as T
    }

    private companion object { const val SYNTHETIC_KEY = "fixture-only-provider-credential" }
}
