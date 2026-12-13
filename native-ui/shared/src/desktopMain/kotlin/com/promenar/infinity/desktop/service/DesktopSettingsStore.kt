package com.promenar.infinity.desktop.service

import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.utils.AtomicFileOps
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
) {
    fun toThemePreferences(): InfinityThemePreferences = InfinityThemePreferences(
        mode = if (followSystemTheme) InfinityThemeMode.SYSTEM else if (darkMode) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        primaryColor = (primarySeedArgb and 0xFFFFFFFFL) shl 32,
        schemeStyle = schemeStyle, pureBlack = pureBlack,
        textScaleEnabled = textScaleEnabled, textScale = textScale,
    )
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
            require(java.io.File(next.workspaceRootPath).isAbsolute && java.io.File(next.defaultShell).isAbsolute) { "目录和终端应使用绝对路径" }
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
}
