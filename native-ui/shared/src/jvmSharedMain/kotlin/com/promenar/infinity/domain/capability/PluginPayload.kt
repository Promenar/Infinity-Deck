package com.promenar.infinity.domain.capability

import com.promenar.infinity.infra.util.Sha256Utils
import java.io.Closeable
import java.io.DataInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 一次内置命令独占的载荷。只复制 wheel，原生文件始终由 Android 安装目录提供。 */
internal class PluginPayload private constructor(private val cache: Path) : Closeable {
    private val directories = mutableMapOf<String, Path>()
    private val files = mutableListOf<Path>()
    private val python = mutableListOf<String>()

    fun environment(base: Map<String, String>): Map<String, String> = base.toMutableMap().apply {
        fun append(key: String, paths: List<String>) {
            val current = base[key]?.takeIf { it.isNotBlank() } ?: return
            if (paths.isNotEmpty()) put(key, (listOf(current) + paths).joinToString(File.pathSeparator))
        }
        append("PATH", listOfNotNull(directories["bin"]?.toString()))
        append("PYTHONPATH", python + listOfNotNull(directories["ext"]?.toString()))
    }

    private fun target(kind: String, name: String): Path {
        val parent = directories.getOrPut(kind) { Files.createTempDirectory(cache, "plugin-$kind-") }
        require(Files.isDirectory(parent, NOFOLLOW_LINKS))
        return parent.resolve(name)
    }

    private var lease: String? = null

    @Synchronized override fun close() {
        lease?.let { id ->
            synchronized(active) {
                val remaining = active.getValue(id) - 1
                if (remaining > 0) active[id] = remaining else active.remove(id)
            }
            lease = null
        }
        // 只回收自己创建的文件。命令可能改写目录，禁止递归清理或顺着链接删除。
        for (file in files) runCatching {
            if (Files.isDirectory(file.parent, NOFOLLOW_LINKS)) Files.deleteIfExists(file)
        }
        for (directory in directories.values) runCatching { Files.deleteIfExists(directory) }
        files.clear()
        directories.clear()
        python.clear()
    }

    private fun load(entry: PluginEntry, zip: ZipFile, libraries: File?, reserved: Set<String>) {
        val resources = mutableSetOf<String>()
        val seen = mutableSetOf<String>()
        for (item in zip.entries().asSequence()) {
            val name = item.name
            require(seen.add(name) && '\\' !in name && !DEX.matches(name))
            require(name.removeSuffix("/").split('/').none { it.isEmpty() || it == "." || it == ".." })
            if (!item.isDirectory && (name.startsWith("assets/") || name.startsWith("lib/")) &&
                name != DESCRIPTOR && name != PAYLOAD) resources.add(name)
        }
        require(1 in entry.minHostProtocol..entry.maxHostProtocol)
        require(zip.manifest(DESCRIPTOR, 4096) == buildJsonObject {
            put("id", entry.id)
            put("minHostProtocol", entry.minHostProtocol)
            put("maxHostProtocol", entry.maxHostProtocol)
        })
        val hashes = zip.manifest(PAYLOAD, 65536)
        require(hashes.size in 1..16 && hashes.keys == resources)
        val native = resources.any { it.startsWith("lib/") }
        require(entry.abis == if (native) listOf("arm64-v8a") else emptyList<String>())
        for ((name, hash) in hashes) {
            val wheel = WHEEL.matches(name)
            val extension = EXTENSION.matchEntire(name)
            require(wheel || extension != null || COMMAND.matches(name))
            val data = zip.bytes(name, 1048576)
            require(hash == JsonPrimitive(Sha256Utils.hash(data)))
            val filename = name.substringAfterLast('/')
            if (wheel) {
                val path = target("wheel", filename)
                Files.newOutputStream(path, CREATE_NEW).use { output ->
                    files.add(path)
                    output.write(data)
                }
                // 宿主的原生扩展使用后置查找器，须显式拦截同名模块和 Python 启动钩子。
                ZipFile(path.toFile()).use { archive ->
                    require(archive.size() > 0)
                    for (item in archive.entries().asSequence()) {
                        val top = item.name.substringBefore('/').removeSuffix(".py").removeSuffix(".pyc")
                        require(top !in reserved)
                    }
                }
                python.add(path.toString())
            } else {
                val dir = requireNotNull(libraries)
                require(dir.isAbsolute && Files.isDirectory(dir.toPath(), NOFOLLOW_LINKS))
                val library = dir.resolve(filename)
                require(Files.isRegularFile(library.toPath(), NOFOLLOW_LINKS) && library.length() == data.size.toLong())
                require(hash == JsonPrimitive(Sha256Utils.hashFile(library)))
                val link = if (extension != null) {
                    val module = extension.groupValues[1]
                    require(module !in reserved)
                    target("ext", "$module.so")
                } else {
                    require(library.canExecute())
                    target("bin", filename.removePrefix("lib").removeSuffix(".so"))
                }
                files.add(Files.createSymbolicLink(link, library.toPath()))
            }
        }
    }

    companion object {
        private const val DESCRIPTOR = "assets/infinity/plugin.json"
        private const val PAYLOAD = "assets/infinity/payload.json"
        private val RESERVED = setOf("sitecustomize", "usercustomize", "infinity_git", "infinity_pip")
        private val DEX = Regex("classes[0-9]*[.]dex")
        private val WHEEL = Regex("assets/infinity/[a-z][a-z0-9_]{0,60}[.]whl")
        private val EXTENSION = Regex("lib/arm64-v8a/libpyext_([a-z][a-z0-9_]{0,60})[.]so")
        private val COMMAND = Regex("lib/arm64-v8a/libdeck[a-z0-9_]{1,60}[.]so")

        private val active = mutableMapOf<String, Int>()
        fun inUse(id: String): Boolean = synchronized(active) { id in active }

        fun prepare(entry: PluginEntry, apk: File, libraries: File?, cache: File, hostModules: Set<String>): PluginPayload {
            require(cache.isAbsolute && File.pathSeparatorChar !in cache.path && Files.isDirectory(cache.toPath(), NOFOLLOW_LINKS))
            require(Files.isRegularFile(apk.toPath(), NOFOLLOW_LINKS) && apk.length() == entry.sizeBytes)
            require(entry.sizeBytes in 1..4194304L && Sha256Utils.hashFile(apk) == entry.sha256)
            val result = PluginPayload(cache.toPath())
            synchronized(active) {
                active[entry.id] = (active[entry.id] ?: 0) + 1
                result.lease = entry.id
            }
            try {
                ZipFile(apk).use { result.load(entry, it, libraries, hostModules + RESERVED) }
                return result
            } catch (failure: Throwable) {
                result.close()
                throw failure
            }
        }

        private fun ZipFile.bytes(path: String, maximum: Int): ByteArray {
            val item = requireNotNull(getEntry(path))
            require(item.size in 1..maximum.toLong())
            return DataInputStream(getInputStream(item)).use { input ->
                ByteArray(item.size.toInt()).also {
                    input.readFully(it)
                    require(input.read() == -1)
                }
            }
        }

        private fun ZipFile.manifest(path: String, maximum: Int): JsonObject {
            val text = bytes(path, maximum).decodeToString(throwOnInvalidSequence = true)
            // 两种清单均为扁平对象，允许的字段和值都不含冒号。解析之前限制嵌套，解析后拒绝重名。
            require(text.count { it == '{' } == 1 && '[' !in text)
            val fields = Json.parseToJsonElement(text) as? JsonObject ?: error("插件清单格式错误")
            require(text.count { it == ':' } == fields.size)
            return fields
        }
    }
}
