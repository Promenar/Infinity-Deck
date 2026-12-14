package com.promenar.infinity.data.remote.mcp

import java.net.URI

/** MCP 的传输与凭据边界。 */
object McpEndpointPolicy {
    enum class Kind { HTTPS, HTTP, LOOPBACK_HTTP }

    fun kind(url: String): Kind? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null || uri.rawFragment != null ||
            uri.port < -1 || uri.port == 0 || uri.port > 65535) return null
        return when {
            uri.scheme.equals("https", ignoreCase = true) -> Kind.HTTPS
            uri.scheme.equals("http", ignoreCase = true) ->
                if (uri.host in setOf("127.0.0.1", "localhost", "::1", "[::1]")) Kind.LOOPBACK_HTTP else Kind.HTTP
            else -> null
        }
    }

    fun isAllowed(type: String, url: String): Boolean = type.equals("http", ignoreCase = true) && kind(url) != null

    /** 支持平台能力显式开启桌面端本地 `stdio` MCP；移动端保持仅允许 HTTP。 */
    fun isAllowed(type: String, url: String, allowStdio: Boolean): Boolean = when {
        type.equals("http", ignoreCase = true) -> kind(url) != null
        allowStdio && type.equals("stdio", ignoreCase = true) -> isValidStdioCommand(url)
        else -> false
    }

    fun isValidStdioCommand(commandLine: String): Boolean {
        if (commandLine.isBlank()) return false
        if (commandLine.any { it == '\u0000' || it == '\r' || it == '\n' }) return false
        return parseStdioCommandLine(commandLine).isNotEmpty()
    }

    /** 将 `stdio` 命令行安全拆分为参数列表，支持单/双引号与反斜杠转义，绝不经由 `/bin/sh -c` 拼接执行。 */
    fun parseStdioCommandLine(commandLine: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaping = false
        var hasToken = false
        for (ch in commandLine.trim()) {
            when {
                escaping -> {
                    current.append(ch)
                    escaping = false
                    hasToken = true
                }
                ch == '\\' && quote != '\'' -> {
                    escaping = true
                }
                quote != null -> {
                    if (ch == quote) {
                        quote = null
                    } else {
                        current.append(ch)
                        hasToken = true
                    }
                }
                ch == '\'' || ch == '"' -> {
                    quote = ch
                    hasToken = true
                }
                ch.isWhitespace() -> {
                    if (hasToken) {
                        tokens += current.toString()
                        current.setLength(0)
                        hasToken = false
                    }
                }
                else -> {
                    current.append(ch)
                    hasToken = true
                }
            }
        }
        if (escaping || quote != null) return emptyList()
        if (hasToken) tokens += current.toString()
        return tokens
    }

    fun isValidBearerToken(token: String): Boolean = BEARER_TOKEN.matches(token)

    private val BEARER_TOKEN = Regex("[A-Za-z0-9._~+/-]+=*")
}
