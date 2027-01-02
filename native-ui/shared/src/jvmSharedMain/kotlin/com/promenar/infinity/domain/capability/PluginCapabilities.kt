package com.promenar.infinity.domain.capability

import java.util.concurrent.CancellationException

/** 只传递经过校验的标识符。目录文案、安装路径及载荷内容均不进入模型请求。 */
class PluginCapabilities internal constructor(
    val id: String,
    val version: String,
    val commands: List<String>,
    val modules: List<String>,
)

/** 沿用载荷校验时实际公开的入口，避免再次读取归档或运行插件代码。 */
internal class PluginCapabilityIndex {
    private val commands = mutableSetOf<String>()
    private val modules = mutableSetOf<String>()

    fun command(name: String) {
        if (COMMAND.matches(name)) commands.add(name)
    }

    fun extension(name: String) {
        if (name != "__main__" && name != "__init__" && MODULE.matches(name)) modules.add(name)
    }

    fun wheelMember(path: String) {
        val name = when {
            path.endsWith("/__init__.py") || path.endsWith("/__init__.pyc") -> path.substringBeforeLast('/')
            '/' !in path && (path.endsWith(".py") || path.endsWith(".pyc")) -> path.substringBeforeLast('.')
            else -> return
        }
        extension(name)
    }

    fun snapshot(entry: PluginEntry) = PluginCapabilities(
        entry.id, entry.versionName,
        commands.filterNot { it.startsWith("deckcmd_") && it.removePrefix("deckcmd_") in commands }.sorted(),
        modules.sorted(),
    )

    private companion object {
        val COMMAND = Regex("[a-z][a-z0-9_]{0,63}")
        val MODULE = Regex("[a-zA-Z_][a-zA-Z0-9_]{0,63}")
    }
}

/** 进程内只缓存同一安装实例的能力。调用方串行读取，授权、换包和卸载状态每轮重查。 */
internal class PluginCapabilityCache {
    private val entries = mutableMapOf<PluginBinding, PluginCapabilities>()

    fun snapshot(
        enabled: () -> List<PluginBinding>,
        inspect: (PluginEntry) -> PluginCapabilities,
    ): List<PluginCapabilities> {
        val current = enabled().toSet()
        entries.keys.retainAll(current)
        val missing = current - entries.keys
        for (binding in missing) {
            try {
                entries[binding] = inspect(binding.entry)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 单个插件加载失败时继续提供其余插件，不缓存失败。
            }
        }
        // 冷读可能跨过用户撤销、系统卸载或目录撤回，返回前再核对一次。
        if (missing.isNotEmpty()) entries.keys.retainAll(enabled().toSet())
        return entries.values.sortedBy { it.id }
    }
}
