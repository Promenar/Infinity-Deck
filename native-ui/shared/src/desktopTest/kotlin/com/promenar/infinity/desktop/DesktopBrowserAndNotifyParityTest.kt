package com.promenar.infinity.desktop

import com.promenar.infinity.data.browser.BROWSER_UNTRUSTED_NOTICE
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserAvailability
import com.promenar.infinity.data.browser.BrowserConsoleEntry
import com.promenar.infinity.data.browser.BrowserControl
import com.promenar.infinity.data.browser.BrowserDisplayMode
import com.promenar.infinity.data.browser.BrowserElement
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserNetworkEntry
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserScreenshotMode
import com.promenar.infinity.data.browser.BrowserSnapshot
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.trigger.SystemTurnKind
import com.promenar.infinity.domain.trigger.SystemTurnOutcome
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import com.promenar.infinity.domain.trigger.SystemTurnSkipReason
import com.promenar.infinity.ui.browser.PlatformBrowserTab
import com.promenar.infinity.ui.browser.PlatformBrowserTabFactory
import com.promenar.infinity.ui.browser.createDesktopAgentBrowserHost
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.resolveDesktopChatBrowserHost
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopBrowserAndNotifyParityTest {
    @TempDir
    lateinit var temporary: Path

    @Test
    fun `默认关闭内置浏览器时 agentBrowser 保持懒加载且聊天宿主解析不触发初始化`() {
        val factoryCalls = AtomicInteger(0)
        DesktopAppGraph.createEphemeral(
            paths("lazy-default"),
            router = null,
            agentBrowserHostFactory = { assets ->
                factoryCalls.incrementAndGet()
                createDesktopAgentBrowserHost(
                    assets = assets,
                    availabilityProvider = { BrowserAvailability.Supported },
                    tabFactory = FakeBrowserTabFactory(testPngBytes()),
                    mainDispatcher = Dispatchers.Unconfined,
                )
            },
        ).use { graph ->
            assertFalse(graph.isAgentBrowserInitialized)
            assertEquals(0, factoryCalls.get())
            assertNull(graph.skillRegistry.getSkillByRuntimeToolId("browser_open"))
            assertNull(resolveDesktopChatBrowserHost(graph, overrideHost = null, supportsBuiltInBrowser = false))
            assertFalse(graph.isAgentBrowserInitialized)
            assertEquals(0, factoryCalls.get())
        }
        assertEquals(0, factoryCalls.get())
    }

    @Test
    fun `启用浏览器工具后与 graph agentBrowser 同源合龙并打通截图 mediaViewer 链路`() = runBlocking<Unit> {
        val png = testPngBytes()
        val fakeTabs = FakeBrowserTabFactory(png, screenshotMode = BrowserScreenshotMode.WINDOW)
        val visionModelId = "desktop-vision-model"
        val textOnlyModelId = "desktop-text-only-model"
        val router = fixtureRouter(visionModelId, textOnlyModelId)

        DesktopAppGraph.createEphemeral(
            paths("browser-unified"),
            router = router,
            agentBrowserHostFactory = { assets ->
                createDesktopAgentBrowserHost(
                    assets = assets,
                    availabilityProvider = { BrowserAvailability.Supported },
                    tabFactory = fakeTabs,
                    mainDispatcher = Dispatchers.Unconfined,
                )
            },
            enableBrowserTools = true,
        ).use { graph ->
            assertTrue(graph.isAgentBrowserInitialized)
            assertSame(
                graph.agentBrowser,
                resolveDesktopChatBrowserHost(graph, overrideHost = null, supportsBuiltInBrowser = true),
            )

            graph.providerManager.addModel(
                ModelInfo(
                    name = "Desktop Vision",
                    id = visionModelId,
                    description = "视觉测试模型",
                    enabled = true,
                    capabilities = listOf("vision"),
                ),
            )
            graph.providerManager.addModel(
                ModelInfo(
                    name = "Desktop Text Only",
                    id = textOnlyModelId,
                    description = "纯文本测试模型",
                    enabled = true,
                    capabilities = emptyList(),
                ),
            )

            graph.agentRepository.create(Agent("browser-agent", "浏览器助手"))
            val visionSessionId = "browser-vision-session"
            graph.sessionRepository.create(Session(visionSessionId, "browser-agent", modelId = visionModelId))
            val visionSession = graph.wave2S2.prepareSession(visionSessionId)
            val visionContext = executionContext(visionSession)

            val targetUrl = "http://127.0.0.1:18080/dashboard"
            val openResult = requireSkill(graph, "browser_open").execute(
                buildJsonObject { put("url", targetUrl) },
                visionContext,
            )
            assertEquals("success", openResult.status)
            assertTrue(openResult.content.contains("桌面控制台"))
            assertTrue(openResult.content.contains("e1"))

            // 工具层与 UI 层共用同一个 graph.agentBrowser：sessionIds 与 state 实时同步更新。
            assertTrue(visionSessionId in graph.agentBrowser.sessionIds.value)
            val uiState = graph.agentBrowser.state(visionSessionId)?.value
            assertNotNull(uiState)
            assertEquals(targetUrl, uiState?.url)
            assertEquals("桌面控制台", uiState?.title)

            val snapshotResult = requireSkill(graph, "browser_snapshot").execute(
                buildJsonObject { put("include_text", true) },
                visionContext,
            )
            assertEquals("success", snapshotResult.status)
            assertTrue(snapshotResult.content.contains("实时指标面板正文"))

            val evalResult = requireSkill(graph, "browser_eval").execute(
                buildJsonObject { put("code", "document.title") },
                visionContext,
            )
            assertEquals("success", evalResult.status)
            assertTrue(evalResult.content.contains(BROWSER_UNTRUSTED_NOTICE))
            assertTrue(evalResult.content.contains("eval:document.title"))

            val tabsResult = requireSkill(graph, "browser_tabs").execute(JsonObject(emptyMap()), visionContext)
            assertEquals("success", tabsResult.status)
            assertTrue(tabsResult.content.contains(BROWSER_UNTRUSTED_NOTICE))
            val tabsJson = Json.parseToJsonElement(
                tabsResult.content.removePrefix("$BROWSER_UNTRUSTED_NOTICE\n"),
            ).jsonObject
            assertEquals(uiState?.currentTabId, tabsJson["current_tab_id"]?.jsonPrimitive?.content)

            val shotResult = requireSkill(graph, "browser_screenshot").execute(JsonObject(emptyMap()), visionContext)
            assertEquals("browser_screenshot", shotResult.id)
            assertEquals("success", shotResult.status)
            assertTrue(shotResult.content.contains(BROWSER_UNTRUSTED_NOTICE))
            assertTrue(shotResult.content.contains("截图来自在屏浏览器窗口。"))
            val mediaRef = shotResult.media?.singleOrNull()
            assertNotNull(mediaRef)
            assertEquals("image/png", mediaRef?.mimeType)
            assertTrue(shotResult.content.contains("PNG: ${mediaRef!!.path}"))
            assertEquals(1, shotResult.viewedMedia?.size)
            val resolved = graph.s2WorkspaceFiles.resolve(visionSessionId, mediaRef.path)
            assertTrue(resolved is MediaResolution.Available)

            // 非视觉模型截图仍落盘并保留媒体引用、不可信提示、软件截图说明与清晰错误状态。
            fakeTabs.screenshotMode = BrowserScreenshotMode.SOFTWARE
            val textSessionId = "browser-text-session"
            graph.sessionRepository.create(Session(textSessionId, "browser-agent", modelId = textOnlyModelId))
            val textSession = graph.wave2S2.prepareSession(textSessionId)
            val textContext = executionContext(textSession)
            assertEquals(
                "success",
                requireSkill(graph, "browser_open").execute(buildJsonObject { put("url", targetUrl) }, textContext).status,
            )
            val textShot = requireSkill(graph, "browser_screenshot").execute(JsonObject(emptyMap()), textContext)
            assertEquals("browser_screenshot", textShot.id)
            assertEquals("error", textShot.status)
            assertTrue(textShot.content.contains(BROWSER_UNTRUSTED_NOTICE))
            assertTrue(textShot.content.contains("不支持"))
            assertTrue(textShot.content.contains("请展开浏览器页签后重试"))
            assertNotNull(textShot.media?.singleOrNull())
            assertNull(textShot.viewedMedia)
        }
    }

    @Test
    fun `graph close 触发 agentBrowser shutdown 销毁全部会话且重复调用幂等`() = runBlocking<Unit> {
        val fakeTabs = FakeBrowserTabFactory(testPngBytes())
        val graph = DesktopAppGraph.createEphemeral(
            paths("browser-shutdown"),
            router = null,
            agentBrowserHostFactory = { assets ->
                createDesktopAgentBrowserHost(
                    assets = assets,
                    availabilityProvider = { BrowserAvailability.Supported },
                    tabFactory = fakeTabs,
                    mainDispatcher = Dispatchers.Unconfined,
                )
            },
            enableBrowserTools = true,
        )
        val browserHost = graph.agentBrowser
        try {
            browserHost.open("sess-a", "http://127.0.0.1:18081/a")
            browserHost.open("sess-b", "http://127.0.0.1:18081/b")
            assertEquals(setOf("sess-a", "sess-b"), browserHost.sessionIds.value)
            assertEquals(2, fakeTabs.createdCount.get())
            assertEquals(0, fakeTabs.destroyedCount.get())
        } finally {
            graph.close()
        }

        assertTrue(browserHost.sessionIds.value.isEmpty())
        assertNull(browserHost.session("sess-a"))
        assertNull(browserHost.session("sess-b"))
        assertEquals(2, fakeTabs.destroyedCount.get())

        // 重复 shutdown 与 graph.close 均幂等，关闭后再访问 graph.agentBrowser 拒绝新建且不泄漏标签页。
        browserHost.shutdown()
        graph.close()
        assertEquals(2, fakeTabs.destroyedCount.get())
        assertThrows(IllegalStateException::class.java) {
            graph.agentBrowser
        }
        val afterClose = assertThrows(BrowserActionException::class.java) {
            runBlocking { browserHost.open("sess-c", "http://127.0.0.1:18081/c") }
        }
        assertEquals("NO_PAGE", afterClose.code)
        assertEquals(2, fakeTabs.createdCount.get())
    }

    @Test
    fun `系统回合通知按开关、语言与结果状态准确分发并隔离原生异常`() = runBlocking<Unit> {
        val originalLocale = Locale.getDefault()
        val posted = CopyOnWriteArrayList<DesktopSystemTurnNotification>()
        val failOnPost = AtomicBoolean(false)
        val notifier = DesktopSystemTurnNotifier { identifier, title, body, sessionId ->
            if (failOnPost.get()) throw UnsatisfiedLinkError("simulated native bridge missing")
            posted += DesktopSystemTurnNotification(identifier, title, body, sessionId)
        }
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions
            override suspend fun sendPrompt(request: PromptRequest) = flow {
                emit(StreamChunk.TextDelta("晨间简报已生成，共 3 条重点更新。"))
                emit(StreamChunk.Completed(CompletionReason.END_TURN))
            }
            override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("ok")
            override fun cancel() = Unit
        }
        val router = fixtureRouter("notify-model", protocol = protocol)

        try {
            DesktopAppGraph.createEphemeral(
                paths("system-turn-notify"),
                router = router,
                systemTurnNotifier = notifier,
            ).use { graph ->
                graph.platformServices.preferences.open("infinity_settings").edit(commit = true) {
                    putInt("model_info_notify-model_context", 128_000)
                }
                graph.platformServices.localeController.applyLanguage("zh")
                graph.settingsStore.setDesktopNotificationsEnabled(true)

                val scheduleReq = SystemTurnRequest(
                    sessionId = "sess-sched",
                    kind = SystemTurnKind.SCHEDULE,
                    sourceId = "sched-1",
                    title = "每日简报",
                    body = "生成今日摘要",
                    sequence = 2,
                )
                val jobReq = SystemTurnRequest(
                    sessionId = "sess-job",
                    kind = SystemTurnKind.JOB_EXIT,
                    sourceId = "job-9",
                    title = "构建测试套件",
                    body = "exit=1",
                )
                val subagentReq = SystemTurnRequest(
                    sessionId = "sess-sub",
                    kind = SystemTurnKind.SUBAGENT_DONE,
                    sourceId = "sa_42",
                    title = "核查配置差异",
                    body = "等待审批",
                    sequence = 1,
                )

                graph.wave2S2.dispatchSystemTurnNotification(
                    scheduleReq,
                    SystemTurnOutcome.Completed,
                    "\n  摘要第一行内容  \n第二行详情",
                )
                graph.wave2S2.dispatchSystemTurnNotification(
                    jobReq,
                    SystemTurnOutcome.Failed("执行超时，请检查日志"),
                    null,
                )
                graph.wave2S2.dispatchSystemTurnNotification(
                    subagentReq,
                    SystemTurnOutcome.NeedsUser,
                    null,
                )
                graph.wave2S2.dispatchSystemTurnNotification(
                    scheduleReq,
                    SystemTurnOutcome.Skipped(SystemTurnSkipReason.BUSY_TIMEOUT),
                    null,
                )

                assertEquals(3, posted.size)
                assertEquals("agent-session-sess-sched", posted[0].identifier)
                assertEquals("已完成 · 定时任务 · 每日简报", posted[0].title)
                assertEquals("摘要第一行内容", posted[0].body)
                assertEquals("sess-sched", posted[0].sessionId)

                assertEquals("agent-session-sess-job", posted[1].identifier)
                assertEquals("执行失败 · 后台任务 · 构建测试套件", posted[1].title)
                assertEquals("执行超时，请检查日志", posted[1].body)
                assertEquals("sess-job", posted[1].sessionId)

                assertEquals("agent-session-sess-sub", posted[2].identifier)
                assertEquals("需要确认 · 子代理 · 核查配置差异", posted[2].title)
                assertTrue(posted[2].body.contains("确认"))
                assertEquals("sess-sub", posted[2].sessionId)

                // 前台正在查看该会话时抑制普通完成横幅；切后台或待确认/失败仍提醒。
                posted.clear()
                graph.chatService.selectSession(scheduleReq.sessionId)
                graph.desktopWindowHidden.set(false)
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.Completed, "前台已可见")
                assertTrue(posted.isEmpty())
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.NeedsUser, null)
                assertEquals(1, posted.size)
                graph.desktopWindowHidden.set(true)
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.Completed, "后台恢复提醒")
                assertEquals(2, posted.size)
                assertTrue(graph.isSystemTurnSuppressingGenericNotice(scheduleReq.sessionId))
                graph.chatService.selectSession(null)
                graph.desktopWindowHidden.set(false)

                // 切换英文后通知标题与正文切换为英文。
                posted.clear()
                graph.platformServices.localeController.applyLanguage("en")
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.Completed, null)
                graph.wave2S2.dispatchSystemTurnNotification(subagentReq, SystemTurnOutcome.NeedsUser, null)
                assertEquals(2, posted.size)
                assertEquals("Completed · Scheduled Task · 每日简报", posted[0].title)
                assertTrue(posted[0].body.contains("complete", ignoreCase = true))
                assertEquals("Action Needed · Subagent · 核查配置差异", posted[1].title)
                assertTrue(posted[1].body.contains("approval", ignoreCase = true))

                // 通知开关关闭时一律跳过发送。
                posted.clear()
                graph.settingsStore.setDesktopNotificationsEnabled(false)
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.Completed, "不会发送")
                graph.wave2S2.dispatchSystemTurnNotification(jobReq, SystemTurnOutcome.Failed("错误"), null)
                graph.wave2S2.dispatchSystemTurnNotification(subagentReq, SystemTurnOutcome.NeedsUser, null)
                assertTrue(posted.isEmpty())

                // 原生桥抛出 LinkageError/Exception 时被安全捕获，不中断状态机。
                graph.settingsStore.setDesktopNotificationsEnabled(true)
                failOnPost.set(true)
                graph.wave2S2.dispatchSystemTurnNotification(scheduleReq, SystemTurnOutcome.Completed, "安全降级")
                failOnPost.set(false)

                // 端到端通过真实 systemTurnDispatcher 跑完一轮定时系统回合，验证回复触发原生通知。
                graph.platformServices.localeController.applyLanguage("zh")
                graph.agentRepository.create(Agent("notify-agent", "通知助手"))
                val e2eSessionId = "sess-e2e-notify"
                graph.sessionRepository.create(Session(e2eSessionId, "notify-agent", modelId = "notify-model"))
                val outcome = withTimeout(10_000L) {
                    graph.wave2S2.systemTurnDispatcher.request(
                        SystemTurnRequest(
                            sessionId = e2eSessionId,
                            kind = SystemTurnKind.SCHEDULE,
                            sourceId = "sched-e2e",
                            title = "晨间汇总",
                            body = "请汇报最新进展",
                            sequence = 1,
                        ),
                    )
                }
                assertEquals(SystemTurnOutcome.Completed, outcome)
                val e2eNotice = posted.lastOrNull()
                assertNotNull(e2eNotice)
                assertEquals("agent-session-$e2eSessionId", e2eNotice?.identifier)
                assertEquals("已完成 · 定时任务 · 晨间汇总", e2eNotice?.title)
                assertEquals("晨间简报已生成，共 3 条重点更新。", e2eNotice?.body)
                assertEquals(e2eSessionId, e2eNotice?.sessionId)
                assertTrue(graph.isSystemTurnSuppressingGenericNotice(e2eSessionId))
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    private fun paths(name: String): DesktopAppPaths =
        DesktopAppPaths.fromBaseDir(temporary.toRealPath().resolve(name).toFile())

    private fun requireSkill(graph: DesktopAppGraph, name: String) =
        requireNotNull(graph.skillRegistry.getSkillByRuntimeToolId(name)) { "未注册工具：$name" }

    private fun executionContext(session: Session): SkillExecutionContext = object : SkillExecutionContext {
        override val sessionId: String = session.id
        override val agentId: String = session.agentId
        override val workspacePath: String? = session.workspacePath
        override val workspaceRootUuid: String = requireNotNull(session.workspaceRootUuid)
    }

    private fun fixtureRouter(vararg allowedModels: String, protocol: LlmProtocol? = null): ProviderRequestRouter {
        val allowed = allowedModels.toSet()
        return object : ProviderRequestRouter {
            override fun resolve(modelId: String): ProviderResolution {
                if (modelId !in allowed) {
                    return ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, modelId)
                }
                val config = UnifiedProviderConfig(
                    ProtocolType.OpenAI_ChatCompletions,
                    "https://example.test/v1",
                    "",
                    modelId,
                )
                return ProviderResolution.Success(
                    ResolvedProviderModel(modelId, modelId, "fake", "测试提供商", config),
                )
            }

            override fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient =
                if (protocol != null) UnifiedLlmClient({ resolved.config }, protocolFactory = { protocol })
                else UnifiedLlmClient({ resolved.config })
        }
    }

    private fun testPngBytes(): ByteArray {
        val image = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.color = Color(0x3D, 0x9B, 0xE9)
            g.fillRect(0, 0, 4, 4)
        } finally {
            g.dispose()
        }
        val out = ByteArrayOutputStream()
        check(ImageIO.write(image, "png", out))
        return out.toByteArray()
    }

    private class FakeBrowserTabFactory(
        private val png: ByteArray,
        @Volatile var screenshotMode: BrowserScreenshotMode = BrowserScreenshotMode.WINDOW,
    ) : PlatformBrowserTabFactory {
        val createdCount = AtomicInteger(0)
        val destroyedCount = AtomicInteger(0)

        override fun create(
            script: String,
            control: BrowserControl,
            developerScript: String,
            onPageChanged: (BrowserUiState) -> Unit,
            assertCurrent: () -> Unit,
            onNewWindow: (Any?) -> Boolean,
            onRenderGone: () -> Unit,
        ): PlatformBrowserTab {
            createdCount.incrementAndGet()
            return FakeBrowserTab(
                png = png,
                modeProvider = { screenshotMode },
                onPageChanged = onPageChanged,
                onDestroy = { destroyedCount.incrementAndGet() },
            )
        }
    }

    private class FakeBrowserTab(
        private val png: ByteArray,
        private val modeProvider: () -> BrowserScreenshotMode,
        private val onPageChanged: (BrowserUiState) -> Unit,
        private val onDestroy: () -> Unit,
    ) : PlatformBrowserTab {
        private val destroyed = AtomicBoolean(false)
        override var pageState: BrowserUiState = BrowserUiState()
            private set
        override val busy: Boolean = false
        override val isAttached: Boolean = false

        override fun restore(url: String) {
            pageState = pageState.copy(url = url, title = "已恢复页面", loading = false, progress = 100)
            onPageChanged(pageState)
        }

        override suspend fun awaitRestored() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun reload() = Unit

        override fun userOpen(url: String) {
            pageState = pageState.copy(url = url, title = "桌面控制台", loading = false, progress = 100)
            onPageChanged(pageState)
        }

        override fun applyDisplayMode(mode: BrowserDisplayMode, reload: Boolean) {
            pageState = pageState.copy(displayMode = mode)
        }

        override suspend fun open(url: String): BrowserSnapshot {
            pageState = pageState.copy(url = url, title = "桌面控制台", loading = false, progress = 100)
            onPageChanged(pageState)
            return currentSnapshot(includeText = false)
        }

        override suspend fun snapshot(includeText: Boolean, textOffset: Int): BrowserSnapshot =
            currentSnapshot(includeText = includeText)

        override suspend fun describe(ref: String): BrowserElement? =
            currentSnapshot(includeText = false).elements.firstOrNull { it.ref == ref }

        override suspend fun click(element: BrowserElement): BrowserSnapshot = currentSnapshot(includeText = false)

        override suspend fun type(element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot =
            currentSnapshot(includeText = false)

        override suspend fun handOff(element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot =
            currentSnapshot(includeText = false)

        override suspend fun evaluate(code: String): String = """{"ok":true,"value":"eval:$code"}"""

        override suspend fun readConsole(levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry> = emptyList()

        override suspend fun dom(selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String =
            """{"ok":true,"nodes":[]}"""

        override suspend fun readNetwork(): List<BrowserNetworkEntry> = emptyList()

        override suspend fun screenshot(): BrowserScreenshot = BrowserScreenshot(png, modeProvider())

        override fun detach() = Unit

        override fun destroy() {
            if (destroyed.compareAndSet(false, true)) {
                onDestroy()
            }
        }

        private fun currentSnapshot(includeText: Boolean): BrowserSnapshot = BrowserSnapshot(
            url = pageState.url.ifBlank { "about:blank" },
            title = pageState.title.ifBlank { "桌面控制台" },
            elements = listOf(
                BrowserElement(ref = "e1", role = "button", name = "刷新数据", tag = "button"),
            ),
            text = if (includeText) "实时指标面板正文" else null,
            textOffset = 0,
            textTotal = if (includeText) 8 else 0,
            loading = false,
        )
    }
}
