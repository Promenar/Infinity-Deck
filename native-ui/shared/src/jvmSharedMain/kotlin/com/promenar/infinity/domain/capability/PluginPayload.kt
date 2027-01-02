package com.promenar.infinity.domain.capability

import com.promenar.infinity.infra.util.Sha256Utils
import java.io.Closeable
import java.io.DataInputStream
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 一次内置命令独占的载荷。只复制 wheel，原生文件始终由 Android 安装目录提供。 */
internal class PluginPayload private constructor(private val cache: Path) : Closeable {
    internal val capabilities = PluginCapabilityIndex()
    private val directories = mutableMapOf<String, Path>()
    private val files = mutableListOf<Path>()
    private val python = mutableListOf<String>()
    private val moduleFiles = mutableListOf<String>()
    private var toolPrefix: String? = null

    fun environment(base: Map<String, String>): Map<String, String> = base.toMutableMap().apply {
        fun append(key: String, paths: List<String>, create: Boolean = false) {
            val current = base[key]?.takeIf { it.isNotBlank() }
            if (paths.isNotEmpty() && (create || current != null)) {
                put(key, (listOfNotNull(current) + paths).joinToString(File.pathSeparator))
            }
        }
        append("PATH", listOfNotNull(directories["bin"]?.toString()))
        // 只有对应工具的启动器使用这些目录，避免其它命令加载插件的同名库。
        toolPrefix?.let { prefix ->
            directories["tool-deps"]?.let { put("${prefix}_LIB", it.toString()) }
            directories["wheel"]?.let { put("${prefix}_DATA", it.toString()) }
        }
        append("PYTHONPATH", python + listOfNotNull(directories["ext"]?.toString()))
        if (!base["PYTHONPATH"].isNullOrBlank()) {
            // 只向直接运行的解释器追加库目录。普通 shell 由 python3 函数按需添加。
            append("INFINITY_PYMOD_FILES", moduleFiles, create = true)
            directories["deps"]?.let {
                append("INFINITY_PYMOD_LD", listOf(it.toString()), create = true)
                append("LD_LIBRARY_PATH", listOf(it.toString()))
            }
        }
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
        moduleFiles.clear()
        toolPrefix = null
    }

    private fun load(entry: PluginEntry, zip: ZipFile, libraries: File?, reserved: Set<String>, verified: Boolean) {
        val resources = mutableSetOf<String>()
        val seen = mutableSetOf<String>()
        for (item in zip.entries().asSequence()) {
            val name = item.name
            require(seen.add(name) && '\\' !in name && !DEX.matches(name))
            require(name.removeSuffix("/").split('/').none { it.isEmpty() || it == "." || it == ".." })
            if (!item.isDirectory && (name.startsWith("assets/") || name.startsWith("lib/")) &&
                name != DESCRIPTOR && name != PAYLOAD) resources.add(name)
        }
        val split = entry.minHostProtocol == 2
        require(zip.manifest(DESCRIPTOR, 4096) == buildJsonObject {
            put("id", entry.id)
            put("minHostProtocol", entry.minHostProtocol)
            put("maxHostProtocol", entry.maxHostProtocol)
        })
        // 协议二的清单由实际路径、每项 64 位十六进制摘要和 JSON 标点组成。
        // 路径限定为 ASCII，按清单生成器的最大序列化长度分配，不用固定大小间接限制文件数。
        val manifestBytes = if (split) {
            Math.toIntExact(2L + resources.sumOf { it.length.toLong() + 64 + 8 })
        } else 65536
        val hashes = zip.manifest(PAYLOAD, manifestBytes)
        require(hashes.isNotEmpty() && hashes.keys == resources)
        if (!split) require(hashes.size <= 16)
        val native = resources.any { it.startsWith("lib/") }
        require(entry.abis == if (native) listOf("arm64-v8a") else emptyList<String>())
        // 协议二只接受直存载荷，累计读取量不超过签名包自身，防止重叠条目放大。
        var remaining = entry.sizeBytes
        val packages = mutableMapOf<String, String>()
        val modules = mutableMapOf<String, String>()
        val commands = mutableSetOf<String>()
        fun exposeCommand(name: String, library: File) {
            require(commands.add(name))
            capabilities.command(name)
            files.add(Files.createSymbolicLink(target("bin", name), library.toPath()))
        }
        val buffer = ByteArray(64 * 1024)
        for ((name, hash) in hashes) {
            val filename = name.substringAfterLast('/')
            require(filename.length <= 255)
            val wheel = WHEEL.matches(name)
            val extension = EXTENSION.matchEntire(name)?.groupValues?.get(1)
            val nested = if (split) NESTED.matchEntire(name)?.groupValues?.get(1) else null
            val dependency = split && DEPENDENCY.matches(name)
            val tool = if (split) TOOL.matchEntire(name) else null
            require(wheel || extension != null || nested != null || dependency || tool != null || COMMAND.matches(name))
            val item = requireNotNull(zip.getEntry(name))
            if (split) {
                require(item.method == ZipEntry.STORED && item.compressedSize == item.size)
                require(item.size in 1..remaining)
                remaining -= item.size
            } else {
                require(item.size in 1..MIB)
            }
            if (wheel) {
                if (split) require(item.size <= cache.toFile().usableSpace)
                val path = target("wheel", filename)
                Files.newOutputStream(path, CREATE_NEW).use { output ->
                    files.add(path)
                    require(hash == zip.digest(item, buffer, output))
                }
                // 宿主的原生扩展使用后置查找器，须显式拦截同名模块和 Python 启动钩子。
                ZipFile(path.toFile()).use { archive ->
                    require(archive.size() > 0)
                    for (member in archive.entries().asSequence()) {
                        val top = member.name.substringBefore('/').removeSuffix(".py").removeSuffix(".pyc")
                        require(top !in reserved)
                        capabilities.wheelMember(member.name)
                        if (split) {
                            require(!member.name.endsWith(".so"))
                            if (member.name.endsWith("/__init__.py") || member.name.endsWith("/__init__.pyc")) {
                                val parent = member.name.substringBeforeLast('/')
                                packages.putIfAbsent(parent, path.toString())
                            }
                        }
                    }
                }
                python.add(path.toString())
            } else {
                if (!verified) require(hash == zip.digest(item, buffer))
                val dir = requireNotNull(libraries)
                require(dir.isAbsolute && File.pathSeparatorChar !in dir.path && Files.isDirectory(dir.toPath(), NOFOLLOW_LINKS))
                val library = dir.resolve(filename)
                require(Files.isRegularFile(library.toPath(), NOFOLLOW_LINKS) && library.length() == item.size)
                if (!verified) require(hash == JsonPrimitive(Sha256Utils.hashFile(library)))
                val link = when {
                    nested != null -> {
                        require(nested.substringBefore('.') !in reserved)
                        modules[nested] = library.path
                        continue
                    }
                    dependency -> target("deps", filename)
                    tool?.groupValues?.get(1) == "dep" -> target("tool-deps", dependencyName(tool.groupValues[2]))
                    extension != null -> {
                        require(extension !in reserved)
                        capabilities.extension(extension)
                        target("ext", "$extension.so")
                    }
                    else -> {
                        require(library.canExecute())
                        if (tool != null) {
                            val shortName = tool.groupValues[2]
                            require(shortName.isNotEmpty())
                            if (tool.groupValues[1] == "priv") continue
                            require(shortName.first() in 'a'..'z')
                            exposeCommand(shortName, library)
                            toolPrefix = "INFINITY_PLUGIN_${entry.id}"
                        }
                        exposeCommand(filename.removePrefix("lib").removeSuffix(".so"), library)
                        continue
                    }
                }
                files.add(Files.createSymbolicLink(link, library.toPath()))
            }
        }
        require("deps" !in directories || modules.isNotEmpty())
        // 清单字段顺序不固定。全包校验后再配对，禁止向其它插件或宿主包注入子模块。
        for ((name, library) in modules) {
            val parent = name.substringBeforeLast('.').replace('.', '/')
            moduleFiles.add(requireNotNull(packages[parent]))
            moduleFiles.add(library)
        }
    }

    companion object {
        private const val MIB = 1024L * 1024
        private const val DESCRIPTOR = "assets/infinity/plugin.json"
        private const val PAYLOAD = "assets/infinity/payload.json"
        private val RESERVED = setOf("sitecustomize", "usercustomize", "infinity_git", "infinity_pip")
        private val DEX = Regex("classes[0-9]*[.]dex")
        private val WHEEL = Regex("assets/infinity/[a-z][a-z0-9_]{0,60}[.]whl")
        private val EXTENSION = Regex("lib/arm64-v8a/libpyext_([a-z][a-z0-9_]{0,60})[.]so")
        private const val IDENTIFIER = "[a-zA-Z_][a-zA-Z0-9_]{0,60}"
        private val NESTED = Regex("lib/arm64-v8a/libpymod_($IDENTIFIER(?:[.]$IDENTIFIER){1,6})[.]so")
        private val DEPENDENCY = Regex("lib/arm64-v8a/lib[a-zA-Z][a-zA-Z0-9_+]{0,60}-[0-9a-f]{8}[.]so")
        private val COMMAND = Regex("lib/arm64-v8a/libdeck[a-z0-9_]{1,60}[.]so")
        // 协议二为这三种前缀保留独立语义，空后缀也须进入校验，不能回落为普通命令。
        private val TOOL = Regex("lib/arm64-v8a/libdeck(cmd|priv|dep)_([a-z0-9_]*)[.]so")
        private val HEX_BYTES = Regex("(?:[0-9a-f]{2})+")
        private val LIBRARY_NAME = Regex("lib[A-Za-z0-9_+.-]+[.]so(?:[.][0-9]+)*")

        private fun dependencyName(hex: String): String {
            // 只接受唯一的小写编码，清单的路径去重也就保证了还原后的库名唯一。
            require(HEX_BYTES.matches(hex))
            val name = buildString {
                for (index in hex.indices step 2) append(hex.substring(index, index + 2).toInt(16).toChar())
            }
            require(".." !in name && LIBRARY_NAME.matches(name))
            return name
        }

        private val active = mutableMapOf<String, Int>()
        fun inUse(id: String): Boolean = synchronized(active) { id in active }

        fun prepare(entry: PluginEntry, apk: File, libraries: File?, cache: File, hostModules: Set<String>,
                    memo: InstalledPayloadMemo? = null, updated: Long = 0): PluginPayload {
            require(cache.isAbsolute && File.pathSeparatorChar !in cache.path && Files.isDirectory(cache.toPath(), NOFOLLOW_LINKS))
            require(Files.isRegularFile(apk.toPath(), NOFOLLOW_LINKS) && apk.length() == entry.sizeBytes)
            requirePluginProtocol(entry.minHostProtocol, entry.maxHostProtocol)
            require(entry.sizeBytes > 0 && (entry.minHostProtocol != 1 || entry.sizeBytes <= 4 * MIB))
            val stamp = memo?.stamp(apk, libraries)
            val verified = stamp != null && memo.contains(entry, stamp, updated)
            if (!verified) require(Sha256Utils.hashFile(apk) == entry.sha256)
            val result = PluginPayload(cache.toPath())
            synchronized(active) {
                active[entry.id] = (active[entry.id] ?: 0) + 1
                result.lease = entry.id
            }
            try {
                ZipFile(apk).use { result.load(entry, it, libraries, hostModules + RESERVED, verified) }
                if (stamp != null) {
                    require(stamp == memo.stamp(apk, libraries))
                    memo.record(entry, stamp, updated)
                }
                return result
            } catch (failure: Throwable) {
                result.close()
                throw failure
            }
        }

        /** 限定实际读取量，流式核对原生库与 wheel，避免在堆内同时保留多份大文件。 */
        private fun ZipFile.digest(item: ZipEntry, buffer: ByteArray, output: OutputStream? = null): JsonPrimitive {
            val digest = MessageDigest.getInstance("SHA-256")
            getInputStream(item).use { input ->
                var remaining = item.size
                while (remaining > 0) {
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    require(count > 0)
                    digest.update(buffer, 0, count)
                    output?.write(buffer, 0, count)
                    remaining -= count
                }
                require(input.read() == -1)
            }
            return JsonPrimitive(digest.digest().joinToString("") { "%02x".format(it) })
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

/** 仅记录最近成功核验的安装实例，任务可写文件和 wheel 每次独立处理。 */
internal class InstalledPayloadMemo(private val fingerprint: (File, File?) -> String?) {
    private val entries = linkedMapOf<String, Triple<PluginEntry, String, Long>>()
    fun stamp(apk: File, libs: File?): String? = try { fingerprint(apk, libs) } catch (_: Exception) { null }
    @Synchronized fun contains(entry: PluginEntry, stamp: String, updated: Long = 0) =
        entries[entry.id] == Triple(entry, stamp, updated)
    @Synchronized fun record(entry: PluginEntry, stamp: String, updated: Long) {
        entries[entry.id] = Triple(entry, stamp, updated)
        if (entries.size > 64) entries.remove(entries.keys.first())
    }
}
