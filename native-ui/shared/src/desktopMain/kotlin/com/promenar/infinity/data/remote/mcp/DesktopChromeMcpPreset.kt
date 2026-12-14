package com.promenar.infinity.data.remote.mcp

import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.repository.SkillRepository
import com.promenar.infinity.platform.KeyValueStore
import java.io.File

/**
 * macOS 桌面端软预置的 Chrome DevTools MCP 配置：
 * - 默认关闭（`enabled = false`），不未经授权自动拉起子进程；
 * - 优先复用本机已缓存/安装的 `chrome-devtools-mcp` 与 Homebrew Node/NPX，无本地缓存时透明回退 `npx -y`。
 */
object DesktopChromeMcpPreset {
    const val SERVER_ID = "preset_desktop_chrome_devtools"
    const val SERVER_NAME = "Chrome DevTools"
    const val SERVER_TYPE = "stdio"
    const val DEFAULT_COMMAND =
        "npx -y chrome-devtools-mcp@latest --autoConnect --backgroundNewPages --idleTimeout 15m"
    const val REMOTE_DEBUGGING_URL = "chrome://inspect/#remote-debugging"
    private const val SEEDED_PREF_KEY = "desktop_chrome_mcp_preset_seeded_v1"

    /** 首次在桌面端启动时软预置一条默认关闭的 Chrome DevTools MCP 记录；用户删除后不再强制复写。 */
    suspend fun ensureSeeded(
        preferences: KeyValueStore,
        skillRepository: SkillRepository,
        now: () -> Long = System::currentTimeMillis,
    ) {
        if (preferences.getBoolean(SEEDED_PREF_KEY, false)) return
        val existing = skillRepository.getMcpServer(SERVER_ID)
        if (existing == null) {
            skillRepository.insertMcpServer(
                McpServerEntity(
                    id = SERVER_ID,
                    name = SERVER_NAME,
                    url = DEFAULT_COMMAND,
                    type = SERVER_TYPE,
                    enabled = false,
                    isDefault = true,
                    createdAt = now(),
                ),
            )
        }
        preferences.edit(commit = true) { putBoolean(SEEDED_PREF_KEY, true) }
    }

    /** 构造包含 Homebrew 与常见用户工具目录的 macOS PATH，解决从 Launchpad 启动时 PATH 仅含 `/usr/bin` 的问题。 */
    fun augmentedMacPath(
        existingPath: String? = System.getenv("PATH"),
        userHome: String = System.getProperty("user.home").orEmpty(),
    ): String {
        val candidates = buildList {
            add("/opt/homebrew/bin")
            add("/opt/homebrew/sbin")
            add("/usr/local/bin")
            if (userHome.isNotBlank()) {
                add("$userHome/.local/bin")
                add("$userHome/.nvm/current/bin")
                add("$userHome/.volta/bin")
            }
            existingPath.orEmpty()
                .split(File.pathSeparatorChar)
                .map(String::trim)
                .filter(String::isNotEmpty)
                .forEach(::add)
            add("/usr/bin")
            add("/bin")
            add("/usr/sbin")
            add("/sbin")
        }
        return candidates.distinct().joinToString(File.pathSeparator)
    }

    /**
     * 解析可执行命令列表：
     * 1. 若为 `npx ... chrome-devtools-mcp...` 且本机 `~/.npm/_npx` 已缓存可执行脚本且存在 `node`，直接用 `node <cached.js>` 零联网秒启；
     * 2. 若首段为裸命令名（如 `npx`/`node`/`uvx`），优先在增强 PATH 中解析绝对路径，避免 GUI 进程找不到 Homebrew 工具。
     */
    fun resolveCommand(
        rawTokens: List<String>,
        pathEnv: String = augmentedMacPath(),
        userHome: String = System.getProperty("user.home").orEmpty(),
    ): List<String> {
        if (rawTokens.isEmpty()) return emptyList()
        val head = rawTokens.first()
        if (head == "npx" || head.endsWith("/npx")) {
            val cached = tryResolveCachedChromeDevTools(rawTokens, pathEnv, userHome)
            if (cached != null) return cached
        }
        if ('/' in head) return rawTokens
        val resolvedExecutable = findExecutableInPath(head, pathEnv)
        return if (resolvedExecutable != null) {
            listOf(resolvedExecutable.absolutePath) + rawTokens.drop(1)
        } else {
            rawTokens
        }
    }

    internal fun findCachedChromeDevToolsEntrypoint(userHome: String): File? {
        if (userHome.isBlank()) return null
        val npxCacheDir = File(userHome, ".npm/_npx")
        if (!npxCacheDir.isDirectory) return null
        val entries = npxCacheDir.listFiles().orEmpty()
            .filter(File::isDirectory)
            .sortedByDescending(File::lastModified)
        for (dir in entries) {
            val candidates = listOf(
                File(dir, "node_modules/chrome-devtools-mcp/out/Default/gen/src/bin/chrome-devtools-mcp.js"),
                File(dir, "node_modules/chrome-devtools-mcp/build/src/index.js"),
                File(dir, "node_modules/.bin/chrome-devtools-mcp"),
            )
            val hit = candidates.firstOrNull { it.isFile }
            if (hit != null) return hit
        }
        return null
    }

    private fun tryResolveCachedChromeDevTools(
        rawTokens: List<String>,
        pathEnv: String,
        userHome: String,
    ): List<String>? {
        val pkgIndex = rawTokens.indexOfFirst { token ->
            token == "chrome-devtools-mcp" || token.startsWith("chrome-devtools-mcp@")
        }
        if (pkgIndex <= 0) return null
        val entrypoint = findCachedChromeDevToolsEntrypoint(userHome) ?: return null
        val extraArgs = rawTokens.drop(pkgIndex + 1)
        return if (entrypoint.name.endsWith(".js")) {
            val node = findExecutableInPath("node", pathEnv) ?: return null
            listOf(node.absolutePath, entrypoint.absolutePath) + extraArgs
        } else if (entrypoint.canExecute()) {
            listOf(entrypoint.absolutePath) + extraArgs
        } else {
            null
        }
    }

    internal fun findExecutableInPath(command: String, pathEnv: String): File? {
        for (dir in pathEnv.split(File.pathSeparatorChar)) {
            if (dir.isBlank()) continue
            val candidate = File(dir, command)
            if (candidate.isFile && candidate.canExecute()) return candidate
        }
        return null
    }
}
