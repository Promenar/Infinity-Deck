package com.promenar.infinity.desktop.service

import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.nio.file.InvalidPathException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class MacSeatbeltTier { READ_ONLY, WORKSPACE_WRITE, UNRESTRICTED_HOST }

data class DesktopCacheGroupSpec(val id: String, val relativePath: String, val label: String)

val DESKTOP_CACHE_GROUPS = listOf(
    DesktopCacheGroupSpec("xdg_cache", ".cache", "通用工具缓存"),
    DesktopCacheGroupSpec("npm", ".npm", "npm 缓存"),
    DesktopCacheGroupSpec("pnpm", ".pnpm-store", "pnpm 存储"),
    DesktopCacheGroupSpec("gradle", ".gradle", "Gradle 缓存"),
    DesktopCacheGroupSpec("maven", ".m2", "Maven 仓库"),
    DesktopCacheGroupSpec("cargo", ".cargo", "Cargo 缓存"),
    DesktopCacheGroupSpec("go_pkg", "go/pkg", "Go 模块缓存"),
    DesktopCacheGroupSpec("bun", ".bun", "Bun 缓存"),
    DesktopCacheGroupSpec("homebrew", "Library/Caches/Homebrew", "Homebrew 缓存"),
    DesktopCacheGroupSpec("pip", "Library/Caches/pip", "pip 缓存"),
    DesktopCacheGroupSpec("uv", "Library/Caches/uv", "uv 缓存"),
)

val DEFAULT_DESKTOP_CACHE_GROUP_IDS: Set<String> = DESKTOP_CACHE_GROUPS.mapTo(linkedSetOf()) { it.id }

@Serializable
data class DesktopSettingsState(
    val darkMode: Boolean = true,
    val followSystemTheme: Boolean = false,
    val pureBlack: Boolean = true,
    val primarySeedArgb: Long = 0xFF3D9BE9L,
    val schemeStyle: InfinitySchemeStyle = InfinitySchemeStyle.TONAL_SPOT,
    val frostedSidebar: Boolean = true,
    val textScaleEnabled: Boolean = false,
    val textScale: Float = 1f,
    val defaultSeatbeltTier: MacSeatbeltTier = MacSeatbeltTier.WORKSPACE_WRITE,
    val defaultShell: String = "/bin/zsh",
    val workspaceRootPath: String = "",
    val theaterDefaultChatModelId: String? = null,
    val theaterDefaultHostModelId: String? = null,
    val theaterExpandTargetChars: Int = 120,
    val theaterExpandPerspective: String = "THIRD_PERSON",
    val keepRunningInBackground: Boolean = true,
    val desktopNotificationsEnabled: Boolean = true,
    val launchAtLogin: Boolean = false,
    val enabledCacheGroups: Set<String> = DEFAULT_DESKTOP_CACHE_GROUP_IDS,
    val customWritablePaths: List<String> = emptyList(),
    val inspectorWidthDp: Int? = null,
) {
    fun resolveWritableCachePaths(userHome: File): List<File> = DESKTOP_CACHE_GROUPS
        .filter { it.id in enabledCacheGroups }
        .map { userHome.resolve(it.relativePath) }

    fun resolveCustomAuthorizedPaths(): List<File> = customWritablePaths.mapNotNull(::normalizedAuthorizedPath).distinct()

    fun toThemePreferences(): InfinityThemePreferences = InfinityThemePreferences(
        mode = if (followSystemTheme) InfinityThemeMode.SYSTEM else if (darkMode) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        primaryColor = (primarySeedArgb and 0xFFFFFFFFL) shl 32,
        schemeStyle = schemeStyle, pureBlack = pureBlack,
        textScaleEnabled = textScaleEnabled, textScale = textScale,
    )
}

private fun normalizedAuthorizedPath(value: String): File? {
    if (value.isBlank() || value.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) return null
    return try {
        File(value).takeIf(File::isAbsolute)?.toPath()?.normalize()?.toFile()
    } catch (_: InvalidPathException) {
        null
    }
}

internal val desktopJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

class DesktopSettingsStore internal constructor(paths: DesktopAppPaths) {
    private val file = paths.dataDir.resolve("desktop-settings.json")
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(if (file.isFile) desktopJson.decodeFromString<DesktopSettingsState>(file.readText())
        else DesktopSettingsState(workspaceRootPath = paths.workspacesDir.absolutePath))
    val state: StateFlow<DesktopSettingsState> = mutable.asStateFlow()

    suspend fun update(transform: (DesktopSettingsState) -> DesktopSettingsState) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(mutable.value)
            require(next.textScale.isFinite() && next.textScale in 0.5f..3f) { "文字缩放应在 0.5 到 3 之间" }
            require(next.theaterExpandTargetChars in 1..10_000) { "扩写字数无效" }
            require(File(next.workspaceRootPath).isAbsolute && File(next.defaultShell).isAbsolute) { "目录和终端应使用绝对路径" }
            require(next.customWritablePaths.all { normalizedAuthorizedPath(it) != null }) { "自定义授权目录必须是合法的绝对路径" }
            require(next.inspectorWidthDp == null || next.inspectorWidthDp in 320..720) { "检视器宽度应在 320 到 720 dp 之间" }
            AtomicFileOps.writeTextAtomically(file, desktopJson.encodeToString(next))
            mutable.value = next
        }
    }

    suspend fun setDarkMode(value: Boolean) = update { it.copy(darkMode = value, followSystemTheme = false) }
    suspend fun setFollowSystemTheme(value: Boolean) = update { it.copy(followSystemTheme = value) }
    suspend fun setPureBlack(value: Boolean) = update { it.copy(pureBlack = value) }
    suspend fun setPrimarySeedArgb(value: Long) = update { it.copy(primarySeedArgb = value) }
    suspend fun setFrostedSidebar(value: Boolean) = update { it.copy(frostedSidebar = value) }
    suspend fun setTextScale(value: Float, enabled: Boolean = true) = update { it.copy(textScale = value, textScaleEnabled = enabled) }
    suspend fun setWorkspaceRootPath(value: String) = update { it.copy(workspaceRootPath = value) }
    suspend fun setDefaultShell(value: String) = update { it.copy(defaultShell = value) }
    suspend fun setDefaultSeatbeltTier(value: MacSeatbeltTier) = update { it.copy(defaultSeatbeltTier = value) }
    suspend fun setKeepRunningInBackground(value: Boolean) = update { it.copy(keepRunningInBackground = value) }
    suspend fun setDesktopNotificationsEnabled(value: Boolean) = update { it.copy(desktopNotificationsEnabled = value) }
    suspend fun setLaunchAtLogin(value: Boolean) = update { it.copy(launchAtLogin = value) }
    suspend fun setInspectorWidthDp(value: Int?) = update { it.copy(inspectorWidthDp = value?.coerceIn(320, 720)) }

    suspend fun setCacheGroupEnabled(id: String, enabled: Boolean) = update {
        require(id in DEFAULT_DESKTOP_CACHE_GROUP_IDS) { "未知的开发缓存分组" }
        it.copy(enabledCacheGroups = if (enabled) it.enabledCacheGroups + id else it.enabledCacheGroups - id)
    }

    suspend fun addCustomWritablePath(value: String) = update {
        val path = requireNotNull(normalizedAuthorizedPath(value)) { "自定义授权目录必须是合法的绝对路径" }
        it.copy(customWritablePaths = (it.resolveCustomAuthorizedPaths() + path).distinct().map { directory -> directory.path })
    }

    suspend fun removeCustomWritablePath(value: String) = update {
        val path = requireNotNull(normalizedAuthorizedPath(value)) { "自定义授权目录必须是合法的绝对路径" }
        it.copy(customWritablePaths = it.resolveCustomAuthorizedPaths().filterNot { saved -> saved == path }.map { directory -> directory.path })
    }
}
