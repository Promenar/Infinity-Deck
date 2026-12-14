package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.remote.mcp.DesktopChromeMcpPreset
import com.promenar.infinity.data.remote.mcp.DesktopStdioMcpClient
import com.promenar.infinity.data.remote.mcp.DesktopStdioMcpPool
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.sync.protocol.DesktopSyncQrCodec
import com.promenar.infinity.desktop.nativebridge.MacQrCameraBridge
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformLocaleController
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.platform.resolveDesktopLocale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_settings
import com.promenar.infinity.ui.chat.ChatPage
import com.promenar.infinity.ui.chat.ChatPanelHubSignals
import com.promenar.infinity.ui.chat.chatPanelHubEntries
import com.promenar.infinity.ui.sync.DesktopQrDecodeOutcome
import com.promenar.infinity.ui.sync.DesktopSyncQrDecoder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Path
import java.util.Locale
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.getString
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopLocaleAndMcpTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `桌面语言归一化正确映射 zh 与 macOS zh-Hans-US 至 zh-CN 并支持中英文实时切换`() = runBlocking {
        val original = Locale.getDefault()
        try {
            assertThat(resolveDesktopLocale("zh", Locale.US)).isEqualTo(Locale.SIMPLIFIED_CHINESE)
            assertThat(resolveDesktopLocale("system", Locale.forLanguageTag("zh-Hans-US")))
                .isEqualTo(Locale.SIMPLIFIED_CHINESE)
            assertThat(resolveDesktopLocale("en", Locale.SIMPLIFIED_CHINESE)).isEqualTo(Locale.US)

            val store = DesktopKeyValueStoreFactory(tempDir.resolve("prefs").toFile()).open("infinity_settings")
            val controller = DesktopPlatformLocaleController(store, systemLocale = Locale.US)

            controller.applyLanguage("zh")
            assertThat(controller.languageTag.value).isEqualTo("zh")
            assertThat(controller.currentLocale()).isEqualTo(Locale.SIMPLIFIED_CHINESE)
            assertThat(getString(Res.string.desktop_chat)).isEqualTo("对话")
            assertThat(getString(Res.string.desktop_settings)).isEqualTo("设置")

            controller.applyLanguage("en")
            assertThat(controller.languageTag.value).isEqualTo("en")
            assertThat(controller.currentLocale()).isEqualTo(Locale.US)
            assertThat(getString(Res.string.desktop_chat)).isEqualTo("Chat")
            assertThat(getString(Res.string.desktop_settings)).isEqualTo("Settings")

            controller.applyLanguage("zh")
            assertThat(getString(Res.string.desktop_chat)).isEqualTo("对话")
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `桌面能力关闭内置浏览器并开启本地 stdio MCP 与摄像头扫码，检视器同步隐藏浏览器页签`() {
        val caps = defaultPlatformCapabilities()
        assertThat(caps.supportsBuiltInBrowser).isFalse()
        assertThat(caps.supportsWkWebViewBrowser).isFalse()
        assertThat(caps.supportsLocalStdioMcp).isTrue()
        assertThat(caps.supportsCameraCapture).isTrue()

        val desktopEntries = chatPanelHubEntries(
            signals = ChatPanelHubSignals(),
            summary = { null },
            onOpen = {},
            includeBrowser = caps.supportsBuiltInBrowser,
        )
        assertThat(desktopEntries.map { it.page }).doesNotContain(ChatPage.Browser)

        val mobileEntries = chatPanelHubEntries(
            signals = ChatPanelHubSignals(),
            summary = { null },
            onOpen = {},
            includeBrowser = true,
        )
        assertThat(mobileEntries.map { it.page }).contains(ChatPage.Browser)
    }

    @Test
    fun `stdio 策略仅在显式允许时放行有效命令，且正确解析引号参数与拒绝控制字符`() {
        assertThat(McpEndpointPolicy.isAllowed("stdio", DesktopChromeMcpPreset.DEFAULT_COMMAND)).isFalse()
        assertThat(
            McpEndpointPolicy.isAllowed("stdio", DesktopChromeMcpPreset.DEFAULT_COMMAND, allowStdio = true),
        ).isTrue()
        assertThat(
            McpEndpointPolicy.isAllowed("stdio", "npx \"my arg\" --flag='x y'", allowStdio = true),
        ).isTrue()
        assertThat(McpEndpointPolicy.parseStdioCommandLine("npx \"my arg\" --flag='x y'"))
            .containsExactly("npx", "my arg", "--flag=x y").inOrder()
        assertThat(McpEndpointPolicy.isAllowed("stdio", "npx \"unclosed", allowStdio = true)).isFalse()
        assertThat(McpEndpointPolicy.isAllowed("stdio", "npx\nid", allowStdio = true)).isFalse()
    }

    @Test
    fun `桌面应用图首次启动软预置默认关闭的 Chrome DevTools MCP，删除后不重复写入`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(tempDir.resolve("app").toFile())
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val preset = graph.skillRepository.getMcpServer(DesktopChromeMcpPreset.SERVER_ID)
            assertThat(preset).isNotNull()
            assertThat(preset!!.type).isEqualTo("stdio")
            assertThat(preset.enabled).isFalse()
            assertThat(preset.url).contains("chrome-devtools-mcp")
            assertThat(preset.url).contains("--autoConnect")
            assertThat(graph.mcpConnectionSettings.isAllowed(preset.id, preset.type, preset.url)).isTrue()

            // 删除后再次调用 ensureSeeded 不会强制写回。
            graph.skillRepository.deleteMcpServer(preset)
            DesktopChromeMcpPreset.ensureSeeded(
                preferences = graph.preferences.open("infinity_settings"),
                skillRepository = graph.skillRepository,
            )
            assertThat(graph.skillRepository.getMcpServer(DesktopChromeMcpPreset.SERVER_ID)).isNull()
        }
    }

    @Test
    fun `本地 stdio MCP 客户端完成 JSON-RPC 握手、Schema 净化与工具调用`() = runBlocking {
        val script = tempDir.resolve("fake_mcp.py").toFile()
        script.writeText(
            """
            import json, sys
            for line in sys.stdin:
                line = line.strip()
                if not line:
                    continue
                msg = json.loads(line)
                method = msg.get("method")
                req_id = msg.get("id")
                if method == "initialize":
                    resp = {"jsonrpc": "2.0", "id": req_id, "result": {"protocolVersion": "2025-03-26", "capabilities": {}, "serverInfo": {"name": "fake", "version": "1.0"}}}
                    print(json.dumps(resp), flush=True)
                elif method == "tools/list":
                    resp = {
                        "jsonrpc": "2.0",
                        "id": req_id,
                        "result": {
                            "tools": [{
                                "name": "echo_page",
                                "description": "Echo test tool",
                                "inputSchema": {
                                    "${'$'}schema": "https://json-schema.org/draft/2020-12/schema",
                                    "type": "object",
                                    "properties": {
                                        "url": {"type": "string", "minLength": 1, "description": "Target URL"},
                                        "timeout": {"type": "number", "exclusiveMinimum": 0, "maximum": 30000}
                                    },
                                    "required": ["url"],
                                    "additionalProperties": False
                                }
                            }]
                        }
                    }
                    print(json.dumps(resp), flush=True)
                elif method == "tools/call":
                    args = msg.get("params", {}).get("arguments", {})
                    resp = {
                        "jsonrpc": "2.0",
                        "id": req_id,
                        "result": {"content": [{"type": "text", "text": "ok:" + str(args.get("url", ""))}]}
                    }
                    print(json.dumps(resp), flush=True)
            """.trimIndent(),
        )
        DesktopStdioMcpPool().use { pool ->
            val client = pool.clientFor("python3 \"${script.absolutePath}\"", "srv_fake") { true }
            val tools = client.listTools()
            assertThat(tools).hasSize(1)
            assertThat(tools[0].name).isEqualTo("echo_page")
            assertThat(tools[0].inputSchema).doesNotContain("exclusiveMinimum")
            assertThat(tools[0].inputSchema).doesNotContain("minLength")

            val result = client.callTool(
                name = "echo_page",
                arguments = JsonObject(mapOf("url" to JsonPrimitive("https://example.invalid"))),
                headerParameters = emptySet(),
            )
            val text = result.jsonObject["content"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
            assertThat(text).isEqualTo("ok:https://example.invalid")
        }
    }

    @Test
    fun `桌面二维码图片解码器支持 ZXing 往返解码且空白图安全返回未找到`() = runBlocking {
        val payload = "infinitydeck://sync/v1#token=test_token_123&fp=abcdef0123456789&ep=192.168.1.8:44321"
        val qrImage = renderQrBufferedImage(payload, modulePx = 6, marginModules = 4)
        val qrFile = tempDir.resolve("sync-qr.png").toFile()
        ImageIO.write(qrImage, "png", qrFile)

        assertThat(DesktopSyncQrDecoder.decodeFromBufferedImage(qrImage))
            .isEqualTo(DesktopQrDecodeOutcome.Decoded(payload))
        assertThat(DesktopSyncQrDecoder.decodeFromFile(qrFile))
            .isEqualTo(DesktopQrDecodeOutcome.Decoded(payload))

        val blank = BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB).apply {
            createGraphics().apply {
                color = Color.WHITE
                fillRect(0, 0, 120, 120)
                dispose()
            }
        }
        assertThat(DesktopSyncQrDecoder.decodeFromBufferedImage(blank))
            .isEqualTo(DesktopQrDecodeOutcome.NotFound)
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `macOS 原生 Vision 二维码桥接可独立加载并从本地图片与字节流识别二维码`() {
        assertThat(MacQrCameraBridge.load()).isTrue()
        val payload = "infinitydeck://sync/v1#token=vision_ok&fp=0123456789abcdef&ep=10.0.0.2:41000"
        val qrImage = renderQrBufferedImage(payload, modulePx = 8, marginModules = 4)
        val qrFile = tempDir.resolve("vision-qr.png").toFile()
        ImageIO.write(qrImage, "png", qrFile)

        assertThat(MacQrCameraBridge.decodeQrFromImageFile(qrFile.absolutePath)).isEqualTo(payload)
        assertThat(MacQrCameraBridge.decodeQrFromImageBytes(qrFile.readBytes())).isEqualTo(payload)
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `本机已缓存 chrome-devtools-mcp 时可直接经桌面 stdio 传输完成全部工具同步`() = runBlocking {
        val userHome = System.getProperty("user.home").orEmpty()
        assumeTrue(DesktopChromeMcpPreset.findCachedChromeDevToolsEntrypoint(userHome) != null)
        DesktopStdioMcpPool().use { pool ->
            val client = pool.clientFor(
                commandLine = DesktopChromeMcpPreset.DEFAULT_COMMAND,
                serverId = DesktopChromeMcpPreset.SERVER_ID,
                isCurrent = { true },
            )
            val tools = client.listTools()
            assertThat(tools.size).isAtLeast(20)
            assertThat(tools.map { it.name }).containsAtLeast("list_pages", "navigate_page", "take_snapshot", "click")
        }
    }

    private fun renderQrBufferedImage(payload: String, modulePx: Int, marginModules: Int): BufferedImage {
        val matrix = DesktopSyncQrCodec.encodeQrMatrix(payload, sizePx = 256)
        val rows = matrix.size
        val cols = matrix.first().size
        val width = cols + marginModules * 2 * modulePx
        val height = rows + marginModules * 2 * modulePx
        val offset = marginModules * modulePx
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, width, height)
        g.color = Color.BLACK
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                if (matrix[y][x]) {
                    image.setRGB(x + offset, y + offset, Color.BLACK.rgb)
                }
            }
        }
        g.dispose()
        return image
    }
}
