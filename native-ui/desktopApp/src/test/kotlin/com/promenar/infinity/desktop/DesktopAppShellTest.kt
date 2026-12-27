package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.desktop.shell.applyDesktopThemeMode
import com.promenar.infinity.desktop.shell.cycleDesktopThemeMode
import com.promenar.infinity.desktop.shell.nextDesktopThemeMode
import com.promenar.infinity.desktop.shell.resolveDesktopDarkTheme
import com.promenar.infinity.desktop.shell.resolveDesktopLocalTargetFile
import com.promenar.infinity.desktop.shell.resolveSafeDesktopDownloadFile
import com.promenar.infinity.desktop.shell.writeDesktopTextAtomically
import com.promenar.infinity.desktop.ui.DesktopWorkspace
import com.promenar.infinity.desktop.ui.buildDesktopDragRegionsSpec
import com.promenar.infinity.desktop.ui.isDesktopRailSettingsActive
import com.promenar.infinity.desktop.ui.shouldShowDesktopOnboarding
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopAppShellTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `启动参数解析正确识别工作区、验证夹具、浅色与临时目录选项`() {
        val defaultOpts = parseDesktopLaunchOptions(emptyArray()) { null }
        assertThat(defaultOpts.initialWorkspace).isEqualTo(DesktopWorkspace.CHAT)
        assertThat(defaultOpts.workspaceExplicit).isFalse()
        assertThat(defaultOpts.verificationFixture).isFalse()
        assertThat(defaultOpts.ephemeral).isFalse()
        assertThat(defaultOpts.forceLight).isFalse()

        val parsed = parseDesktopLaunchOptions(
            arrayOf("--ephemeral", "--verification-fixture", "--workspace", "library", "--light", "--base-dir=/tmp/deck"),
        ) { null }
        assertThat(parsed.ephemeral).isTrue()
        assertThat(parsed.verificationFixture).isTrue()
        assertThat(parsed.initialWorkspace).isEqualTo(DesktopWorkspace.LIBRARY)
        assertThat(parsed.workspaceExplicit).isTrue()
        assertThat(parsed.forceLight).isTrue()
        assertThat(parsed.baseDir?.path).isEqualTo("/tmp/deck")

        assertThrows<IllegalArgumentException> {
            parseDesktopLaunchOptions(arrayOf("--workspace", "unknown")) { null }
        }
    }

    @Test
    fun `标题栏拖动热区严格保护红绿灯并在命令面板或全屏覆盖层打开时彻底禁用`() {
        fun parseDragRects(spec: String): List<List<Float>> =
            spec.substringBefore('|').split(';').filter(String::isNotBlank).map { r -> r.split(',').map(String::toFloat) }

        fun pointBlocked(spec: String, x: Float, y: Float): Boolean =
            parseDragRects(spec).any { (rx, ry, rw, rh) -> x in rx..(rx + rw) && y in ry..(ry + rh) }

        val chatSpec = buildDesktopDragRegionsSpec(
            windowWidthDp = 1440f,
            workspace = DesktopWorkspace.CHAT,
            commandPaletteOpen = false,
        )
        assertThat(chatSpec).contains("|0.0,0.0,77.0,56.0")
        assertThat(parseDragRects(chatSpec)).isNotEmpty()
        // 对话/资料/剧场列表顶栏（含搜索按钮、展开态搜索框与新建按钮，y=26pt）完全不被拖动热区覆盖。
        assertThat(pointBlocked(chatSpec, 290f, 26f)).isFalse()
        assertThat(pointBlocked(chatSpec, 340f, 26f)).isFalse()
        assertThat(pointBlocked(chatSpec, 740f, 7f)).isTrue()
        assertThat(pointBlocked(chatSpec, 740f, 26f)).isFalse()
        assertThat(pointBlocked(chatSpec, 414f, 7f)).isFalse()
        assertThat(pointBlocked(chatSpec, 1420f, 7f)).isFalse()

        val librarySpec = buildDesktopDragRegionsSpec(1440f, DesktopWorkspace.LIBRARY, commandPaletteOpen = false)
        assertThat(pointBlocked(librarySpec, 290f, 26f)).isFalse()
        assertThat(pointBlocked(librarySpec, 340f, 26f)).isFalse()

        // 跨设备同步统一跳转至「设置 → 跨设备同步」双栏，因此沿用设置页双栏拖动热区。
        val settingsSpec = buildDesktopDragRegionsSpec(1440f, DesktopWorkspace.SETTINGS, commandPaletteOpen = false)
        val syncSpec = buildDesktopDragRegionsSpec(1440f, DesktopWorkspace.SYNC, commandPaletteOpen = false)
        assertThat(syncSpec).isEqualTo(settingsSpec)
        assertThat(pointBlocked(syncSpec, 110f, 26f)).isFalse()
        assertThat(pointBlocked(syncSpec, 1340f, 26f)).isFalse()

        // 录音工作台主从双栏：左侧目录顶栏（搜索/选项 x≈310..350）、右栏折叠按钮（x≈404）、标题区（x≈520）及右侧动作区（x≈1340..1410）不被拖动热区覆盖；中间留白区可拖动。
        val recSpec = buildDesktopDragRegionsSpec(1440f, DesktopWorkspace.RECORDING, commandPaletteOpen = false)
        assertThat(pointBlocked(recSpec, 110f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 330f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 404f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 520f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 1340f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 1410f, 26f)).isFalse()
        assertThat(pointBlocked(recSpec, 900f, 26f)).isTrue()

        val onboardingSpec = buildDesktopDragRegionsSpec(
            windowWidthDp = 1440f,
            workspace = DesktopWorkspace.CHAT,
            commandPaletteOpen = false,
            onboardingOpen = true,
        )
        assertThat(onboardingSpec).contains("|0.0,0.0,77.0,56.0")
        assertThat(onboardingSpec.substringBefore('|')).contains("160.0,0.0,")

        assertThat(
            buildDesktopDragRegionsSpec(
                windowWidthDp = 1440f,
                workspace = DesktopWorkspace.SETTINGS,
                commandPaletteOpen = true,
            ),
        ).isEqualTo("|")

        assertThat(
            buildDesktopDragRegionsSpec(
                windowWidthDp = 1440f,
                workspace = DesktopWorkspace.LIBRARY,
                commandPaletteOpen = false,
                fullPaneOverlayOpen = true,
            ),
        ).isEqualTo("|")
    }

    @Test
    fun `冷启动初始化向导门控与主导航工作区结构对齐 Android`() {
        assertThat(
            shouldShowDesktopOnboarding(
                step = OnboardingStep.LANGUAGE,
                bypassOnboarding = false,
                forceOnboarding = false,
                enteredFirstChat = false,
            ),
        ).isTrue()
        assertThat(
            shouldShowDesktopOnboarding(
                step = OnboardingStep.COMPLETED,
                bypassOnboarding = false,
                forceOnboarding = false,
                enteredFirstChat = false,
            ),
        ).isFalse()
        assertThat(
            shouldShowDesktopOnboarding(
                step = OnboardingStep.LANGUAGE,
                bypassOnboarding = true,
                forceOnboarding = false,
                enteredFirstChat = false,
            ),
        ).isFalse()
        assertThat(
            shouldShowDesktopOnboarding(
                step = OnboardingStep.COMPLETED,
                bypassOnboarding = true,
                forceOnboarding = true,
                enteredFirstChat = false,
            ),
        ).isTrue()
        assertThat(
            shouldShowDesktopOnboarding(
                step = OnboardingStep.FIRST_CHAT,
                bypassOnboarding = false,
                forceOnboarding = false,
                enteredFirstChat = true,
            ),
        ).isFalse()

        assertThat(DesktopWorkspace.entries.filter { it.isPrimaryNav }).containsExactly(
            DesktopWorkspace.CHAT,
            DesktopWorkspace.THEATER,
            DesktopWorkspace.LIBRARY,
            DesktopWorkspace.RECORDING,
        ).inOrder()
        assertThat(DesktopWorkspace.CHAT.shortcut).isEqualTo("⌘1")
        assertThat(DesktopWorkspace.THEATER.shortcut).isEqualTo("⌘2")
        assertThat(DesktopWorkspace.LIBRARY.shortcut).isEqualTo("⌘3")
        assertThat(DesktopWorkspace.RECORDING.shortcut).isEqualTo("⌘4")
        assertThat(DesktopWorkspace.SETTINGS.shortcut).isEqualTo("⌘,")

        assertThat(isDesktopRailSettingsActive(DesktopWorkspace.SETTINGS, viewingCrossDeviceSyncInSettings = false)).isTrue()
        assertThat(isDesktopRailSettingsActive(DesktopWorkspace.SETTINGS, viewingCrossDeviceSyncInSettings = true)).isFalse()
        assertThat(isDesktopRailSettingsActive(DesktopWorkspace.RECORDING, viewingCrossDeviceSyncInSettings = false)).isFalse()
        assertThat(isDesktopRailSettingsActive(DesktopWorkspace.SYNC, viewingCrossDeviceSyncInSettings = true)).isFalse()
    }

    @Test
    fun `桌面端左下角外观按钮三态循环覆盖跟随系统与深浅模式`() {
        assertThat(nextDesktopThemeMode(InfinityThemeMode.SYSTEM)).isEqualTo(InfinityThemeMode.LIGHT)
        assertThat(nextDesktopThemeMode(InfinityThemeMode.LIGHT)).isEqualTo(InfinityThemeMode.DARK)
        assertThat(nextDesktopThemeMode(InfinityThemeMode.DARK)).isEqualTo(InfinityThemeMode.SYSTEM)

        assertThat(resolveDesktopDarkTheme(InfinityThemePreferences(mode = InfinityThemeMode.SYSTEM), systemDark = true)).isTrue()
        assertThat(resolveDesktopDarkTheme(InfinityThemePreferences(mode = InfinityThemeMode.SYSTEM), systemDark = false)).isFalse()
        assertThat(resolveDesktopDarkTheme(InfinityThemePreferences(mode = InfinityThemeMode.LIGHT), systemDark = true)).isFalse()
        assertThat(resolveDesktopDarkTheme(InfinityThemePreferences(mode = InfinityThemeMode.DARK), systemDark = false)).isTrue()

        val paths = DesktopAppPaths.fromBaseDir(temp.toFile())
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val store = ThemePreferenceStore(graph.preferences.open("infinity_theme_test"))
            store.setMode(InfinityThemeMode.SYSTEM)
            assertThat(cycleDesktopThemeMode(store)).isEqualTo(InfinityThemeMode.LIGHT)
            assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.LIGHT)
            assertThat(cycleDesktopThemeMode(store)).isEqualTo(InfinityThemeMode.DARK)
            assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.DARK)
            assertThat(cycleDesktopThemeMode(store)).isEqualTo(InfinityThemeMode.SYSTEM)
            assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.SYSTEM)
        }
    }

    @Test
    fun `桌面端应用版本信息与 versionCode 及桌面端 packageVersion 保持同步`() {
        val appGradle = listOf("../app/build.gradle.kts", "app/build.gradle.kts", "native-ui/app/build.gradle.kts")
            .map(Path::of)
            .first(Files::exists)
        val desktopGradle = appGradle.toAbsolutePath().normalize().parent.parent.resolve("desktopApp/build.gradle.kts")
        assertThat(Files.exists(desktopGradle)).isTrue()
        val appContent = Files.readString(appGradle)
        val desktopContent = Files.readString(desktopGradle)
        val expectedCode = Regex("""versionCode\s*=\s*(\d+)""").find(appContent)?.groupValues?.get(1)?.toInt()
        val expectedName = Regex("""(?m)^\s*packageVersion\s*=\s*"([^"]+)"""").find(desktopContent)?.groupValues?.get(1)
        assertThat(expectedCode).isNotNull()
        assertThat(expectedName).isNotNull()
        assertThat(com.promenar.infinity.distribution.AppBuildInfo.versionCode).isEqualTo(expectedCode)
        assertThat(com.promenar.infinity.distribution.AppBuildInfo.versionName).isEqualTo(expectedName)
    }

    @Test
    fun `无头生产验收入口导出八张完整 Retina 2x 共享界面帧`() {
        val output = temp.resolve("production-frames").toFile()
        renderDesktopPrototypes(output)
        assertThat(output.list().orEmpty().asList()).containsExactly(
            "onboarding-dark.png",
            "chat-dark.png",
            "chat-light.png",
            "theater-dark.png",
            "library-dark.png",
            "recording-dark.png",
            "sync-dark.png",
            "settings-dark.png",
        )
        for (file in checkNotNull(output.listFiles())) {
            val signature = file.inputStream().use { it.readNBytes(8).map { byte -> byte.toInt() and 255 } }
            assertThat(signature).containsExactly(137, 80, 78, 71, 13, 10, 26, 10).inOrder()
            val image = checkNotNull(ImageIO.read(file))
            assertThat(image.width).isEqualTo(2880)
            assertThat(image.height).isEqualTo(1800)
            val colors = (0 until image.height step 12).flatMap { y ->
                (0 until image.width step 12).map { x -> image.getRGB(x, y) }
            }.toSet()
            assertThat(colors.size).isGreaterThan(30)
        }
    }

    @Test
    fun `关闭桌面图后可重新打开临时数据库并保留共享主题与种子数据`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(temp.toFile())
        val seedResult = DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertThat(graph.paths).isEqualTo(paths)
            applyDesktopThemeMode(graph, dark = false)
            val seeded = DesktopVerificationSeeder.seed(graph)
            assertThat(seeded.primarySessionId).isNotEmpty()
            assertThat(seeded.primaryTheaterRoomId).isNotEmpty()
            assertThat(Files.isRegularFile(paths.databaseFile.toPath())).isTrue()
            seeded
        }
        DesktopAppGraph.createEphemeral(paths).use { reopened ->
            val themeStore = ThemePreferenceStore(reopened.preferences.open("infinity_settings"))
            assertThat(resolveDesktopDarkTheme(themeStore.state.value, systemDark = true)).isFalse()
            assertThat(reopened.sessionRepository.getById(seedResult.primarySessionId)).isNotNull()
            assertThat(reopened.listCredentialsSummary()).isEmpty()
        }
    }

    @Test
    fun `远端下载路径校验拒绝路径穿越、非法文件名与符号链接逃逸`() {
        val root = temp.resolve("workspace").toFile().apply { mkdirs() }
        val outside = temp.resolve("outside").toFile().apply { mkdirs() }

        val safe = resolveSafeDesktopDownloadFile(root, "sub/dir", "report.md")
        assertThat(safe.toPath().startsWith(root.canonicalFile.toPath())).isTrue()
        assertThat(safe.name).isEqualTo("report.md")

        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "../outside", "secret.txt")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub/../../outside", "secret.txt")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub\u0000dir", "a.txt")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub", "..")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub", ".")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub", "dir/evil.txt")
        }
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "sub", "bad\nname.txt")
        }

        val link = root.toPath().resolve("escape-link")
        Files.createSymbolicLink(link, outside.toPath())
        assertThrows<IllegalArgumentException> {
            resolveSafeDesktopDownloadFile(root, "escape-link", "pwn.txt")
        }
    }

    @Test
    fun `诊断日志导出支持 file URI、自动建目录并原子替换落盘`() {
        val nested = temp.resolve("nested/logs/diag.ndjson").toFile()
        val uriFile = resolveDesktopLocalTargetFile(nested.toURI().toString())
        assertThat(uriFile?.canonicalPath).isEqualTo(nested.canonicalPath)
        assertThat(resolveDesktopLocalTargetFile("   ")).isNull()

        writeDesktopTextAtomically(checkNotNull(uriFile), "{\"event\":\"first\"}\n")
        assertThat(nested.readText(Charsets.UTF_8)).isEqualTo("{\"event\":\"first\"}\n")

        writeDesktopTextAtomically(nested, "{\"event\":\"second\"}\n")
        assertThat(nested.readText(Charsets.UTF_8)).isEqualTo("{\"event\":\"second\"}\n")
        val leftovers = nested.parentFile.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertThat(leftovers).isEmpty()
    }
}
