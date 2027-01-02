package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class PluginPayloadTest {
    @TempDir lateinit var root: File
    private val wheel = "assets/infinity/sample.whl"
    private val extension = "lib/arm64-v8a/libpyext_sample_native.so"
    private val tool = "lib/arm64-v8a/libdeckcalc.so"
    private val descriptor = """{"id":"sample","minHostProtocol":1,"maxHostProtocol":1}"""
    private val library = "test".encodeToByteArray()
    private val payload = mapOf(
        wheel to zip(mapOf("sample/__init__.py" to library)),
        extension to library,
        tool to library,
    )

    private fun zip(files: Map<String, ByteArray>, stored: Boolean = false) = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { output ->
            for ((path, bytes) in files) {
                val item = ZipEntry(path)
                if (stored) {
                    item.method = ZipEntry.STORED
                    item.size = bytes.size.toLong()
                    item.crc = CRC32().apply { update(bytes) }.value
                }
                output.putNextEntry(item)
                output.write(bytes)
                output.closeEntry()
            }
        }
    }.toByteArray()

    private fun apk(
        files: Map<String, ByteArray> = payload,
        manifest: String = descriptor,
        stored: Boolean = false,
        checks: String = files.entries.joinToString(",", "{", "}") {
            """"${it.key}":"${Sha256Utils.hash(it.value)}""""
        },
    ): PluginEntry {
        val bytes = zip(files + mapOf(
            "assets/infinity/plugin.json" to manifest.encodeToByteArray(),
            "assets/infinity/payload.json" to checks.encodeToByteArray(),
        ), stored)
        root.resolve("base.apk").writeBytes(bytes)
        for (file in listOf(extension, tool)) {
            root.resolve(file.substringAfterLast('/')).apply {
                writeBytes(library)
                check(setExecutable(true))
            }
        }
        return PluginEntry(
            "sample", "com.promenar.infinity.pluginlab.sample", 1, "1.0.0", 31, listOf("arm64-v8a"),
            1, 1, "0".repeat(64), Sha256Utils.hash(bytes), bytes.size.toLong(), "base.apk", null,
        )
    }

    private fun prepare(entry: PluginEntry, cache: File = root) =
        PluginPayload.prepare(entry, root.resolve("base.apk"), root, cache, setOf("host_module"))

    @Test fun reuseOnlyForStableReadOnlyInstallations() {
        val entry = apk()
        var stamp: String? = "one"
        val memo = InstalledPayloadMemo { _, _ -> stamp }
        fun open() = PluginPayload.prepare(entry, root.resolve("base.apk"), root, root, emptySet(), memo)
        open().use { active ->
            val view = active.capabilities.snapshot(entry)
            assertThat(view.modules).containsAtLeast("sample", "sample_native")
            assertThat(view.commands).contains("deckcalc")
        }
        assertThat(memo.contains(entry, "one")).isTrue()
        val lib = root.resolve(tool.substringAfterLast('/'))
        lib.writeText("fail")
        stamp = "two"
        assertThrows<IllegalArgumentException> { open() }
        assertThat(memo.contains(entry, "two")).isFalse()
        stamp = null
        assertThrows<IllegalArgumentException> { open() }
    }

    private val nested = "lib/arm64-v8a/libpymod_numpy._core._multiarray_umath.so"
    private val blas = "lib/arm64-v8a/libscipy_openblas64_-43b7a4ce.so"
    private val cpp = "lib/arm64-v8a/libc++_shared-d523468d.so"
    private val split = mapOf(
        nested to library,
        blas to library,
        cpp to library,
        wheel to zip(mapOf("numpy/__init__.py" to library, "numpy/_core/__init__.py" to library)),
    )

    private fun splitApk(files: Map<String, ByteArray> = split, stored: Boolean = true, id: String = "sample"): PluginEntry {
        val entry = apk(files, descriptor.replace(":1", ":2").replace("sample", id), stored)
        for ((path, bytes) in files) {
            if (path.startsWith("lib/")) root.resolve(path.substringAfterLast('/')).apply {
                writeBytes(bytes)
                if (name.startsWith("libdeck") && !name.startsWith("libdeckdep_")) check(setExecutable(true))
            }
        }
        return entry.copy(id = id, packageName = "com.promenar.infinity.pluginlab.$id", minHostProtocol = 2, maxHostProtocol = 2)
    }

    private val node = "lib/arm64-v8a/libdeckcmd_node.so"
    private val helper = "lib/arm64-v8a/libdeckpriv_node.so"
    private fun toolDependency(name: String): String {
        val hex = name.encodeToByteArray().joinToString("") { "%02x".format(it) }
        return "lib/arm64-v8a/libdeckdep_$hex.so"
    }

    @Test fun `协议二命令保留原名并追加短名且私有程序不进入路径`() {
        val names = listOf("node", "npm", "npx", "cc", "tcc", "ccrun", "test_2")
        val commands = names.associate { "lib/arm64-v8a/libdeckcmd_$it.so" to library }
        val entry = splitApk(commands + (helper to library))
        prepare(entry).use { active ->
            val env = active.environment(mapOf("PATH" to "/system/bin:/host"))
            assertThat(env.keys).containsExactly("PATH")
            val bin = File(env.getValue("PATH").substringAfterLast(':'))
            assertThat(env["PATH"]).isEqualTo("/system/bin:/host:$bin")
            val exported = names + names.map { "deckcmd_$it" }
            assertThat(bin.list().orEmpty().toList()).containsExactlyElementsIn(exported)
            for (name in names) {
                val original = root.resolve("libdeckcmd_$name.so").canonicalFile
                assertThat(bin.resolve(name).canonicalFile).isEqualTo(original)
                assertThat(bin.resolve("deckcmd_$name").canonicalFile).isEqualTo(original)
            }
        }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `不同插件同名工具依赖和数据目录互相隔离且不改解释器库路径`() {
        val soname = "libTool++_runtime_component-3.0.so.1.2"
        val dep = toolDependency(soname)
        val files = mapOf(dep to library, wheel to payload.getValue(wheel), node to library)
        val base = mapOf("PATH" to "/system/bin", "LD_LIBRARY_PATH" to "host", "INFINITY_PYMOD_LD" to "python")
        prepare(splitApk(files, id = "nodejs")).use { first ->
            val env = first.environment(base)
            val libs = File(env.getValue("INFINITY_PLUGIN_nodejs_LIB"))
            val data = File(env.getValue("INFINITY_PLUGIN_nodejs_DATA"))
            assertThat(libs.list().orEmpty().toList()).containsExactly(soname)
            val link = libs.resolve(soname)
            assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
            assertThat(link.canonicalFile).isEqualTo(root.resolve(dep.substringAfterLast('/')).canonicalFile)
            assertThat(data.resolve("sample.whl").readBytes()).isEqualTo(payload.getValue(wheel))
            prepare(splitApk(files - wheel)).use { second ->
                val both = second.environment(env + ("PYTHONPATH" to "stdlib"))
                assertThat(both["INFINITY_PLUGIN_nodejs_LIB"]).isEqualTo(libs.path)
                assertThat(both["INFINITY_PLUGIN_sample_LIB"]).isNotEqualTo(libs.path)
                assertThat(File(both.getValue("INFINITY_PLUGIN_sample_LIB"), soname).isFile).isTrue()
                assertThat(both).doesNotContainKey("INFINITY_PLUGIN_sample_DATA")
                assertThat(both["LD_LIBRARY_PATH"]).isEqualTo("host")
                assertThat(both["INFINITY_PYMOD_LD"]).isEqualTo("python")
            }
            assertThat(link.isFile).isTrue()
        }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `协议二没有公开工具时不导出私有目录或修改命令路径`() {
        val files = mapOf(helper to library, toolDependency("libz.so") to library, wheel to payload.getValue(wheel))
        val base = mapOf("PATH" to "host", "LD_LIBRARY_PATH" to "system")
        prepare(splitApk(files)).use { active ->
            assertThat(active.environment(base)).isEqualTo(base)
        }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `工具数据与解释器依赖共存且不混用目录`() {
        val entry = splitApk(split + (node to library))
        prepare(entry).use { active ->
            val env = active.environment(mapOf("PATH" to "host", "PYTHONPATH" to "stdlib", "LD_LIBRARY_PATH" to "host"))
            assertThat(env).doesNotContainKey("INFINITY_PLUGIN_sample_LIB")
            val archive = File(env.getValue("PYTHONPATH").substringAfterLast(':'))
            assertThat(env["INFINITY_PLUGIN_sample_DATA"]).isEqualTo(archive.parent)
            assertThat(env["LD_LIBRARY_PATH"]).isEqualTo("host:${env.getValue("INFINITY_PYMOD_LD")}")
        }
    }

    @Test fun `拒绝工具依赖非法编码越界原名与非法版本号并回收已创建的链接`() {
        val malformed = listOf("", "0", "zz", "6C6962412E736F", "ff").map { "lib/arm64-v8a/libdeckdep_$it.so" }
        val invalid = listOf("lib../libx.so", "lib..x.so", "libé.so", "libx.so.a", "libx.so.1.", "lib.so", "bin")
        for (bad in malformed + invalid.map(::toolDependency)) {
            val files = mapOf(node to library, toolDependency("libz.so") to library, bad to library)
            assertThrows<IllegalArgumentException> { prepare(splitApk(files)) }
            assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
        }
    }

    @Test fun `拒绝无效短名重名以及安装后改写或不可执行的私有程序`() {
        for (name in listOf("", "9node", "_node", "deckcalc")) {
            val files = mapOf(tool to library, "lib/arm64-v8a/libdeckcmd_$name.so" to library)
            assertThrows<IllegalArgumentException> { prepare(splitApk(files)) }
        }
        val entry = splitApk(mapOf(node to library, helper to library))
        val executable = root.resolve(helper.substringAfterLast('/'))
        executable.writeText("fake")
        assertThrows<IllegalArgumentException> { prepare(entry) }
        executable.writeBytes(library)
        check(executable.setExecutable(false, false))
        assertThrows<IllegalArgumentException> { prepare(entry) }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `协议一保留原命令命名且不导出工具变量`() {
        val files = mapOf(node to library, helper to library, wheel to payload.getValue(wheel))
        for (path in listOf(node, helper)) root.resolve(path.substringAfterLast('/')).apply {
            writeBytes(library)
            check(setExecutable(true))
        }
        prepare(apk(files)).use { active ->
            val env = active.environment(mapOf("PATH" to "host"))
            assertThat(env.keys).containsExactly("PATH")
            val bin = File(env.getValue("PATH").substringAfterLast(':'))
            assertThat(bin.list().orEmpty().toList()).containsExactly("deckcmd_node", "deckpriv_node")
        }
    }

    @Test fun `协议二嵌套扩展绑定同包父路径且只有哈希依赖进入解释器库目录`() {
        val entry = splitApk(split + (blas to ByteArray(1048577)))
        val shell = mapOf("PYTHONPATH" to "stdlib:site", "PATH" to "/system/bin")
        prepare(entry).use { active ->
            val env = active.environment(shell + ("LD_LIBRARY_PATH" to "host"))
            val archive = env.getValue("PYTHONPATH").substringAfterLast(':')
            assertThat(File(archive).readBytes()).isEqualTo(split.getValue(wheel))
            val module = root.resolve(nested.substringAfterLast('/'))
            assertThat(env["INFINITY_PYMOD_FILES"]).isEqualTo("$archive:${module.path}")
            val libs = File(env.getValue("INFINITY_PYMOD_LD"))
            assertThat(env["LD_LIBRARY_PATH"]).isEqualTo("host:${libs.path}")
            assertThat(env["PATH"]).isEqualTo(shell["PATH"])
            val indirect = active.environment(shell)
            assertThat(indirect).doesNotContainKey("LD_LIBRARY_PATH")
            assertThat(indirect["INFINITY_PYMOD_LD"]).isEqualTo(libs.path)
            val names = listOf(blas, cpp).map { it.substringAfterLast('/') }
            assertThat(libs.list().orEmpty().toList()).containsExactlyElementsIn(names)
            for (name in names) {
                val link = libs.resolve(name)
                assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
                assertThat(link.canonicalFile).isEqualTo(root.resolve(name).canonicalFile)
            }
        }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
        assertThat(root.resolve(blas.substringAfterLast('/')).length()).isEqualTo(1048577L)
    }

    @Test fun `拒绝协议降级非哈希依赖跨包模块与安装库替换`() {
        assertThrows<IllegalArgumentException> { prepare(apk(split)) }
        for (bad in listOf("libc.so", "libpython3.14.so", "libbad-1234abcd0.so",
            "libpymod_host_module.x.so", "libpymod_other.x.so", "libpymod_numpy..bad.so")) {
            assertThrows<IllegalArgumentException> { prepare(splitApk(split + ("lib/arm64-v8a/$bad" to library))) }
        }
        assertThrows<IllegalArgumentException> { prepare(splitApk(split - nested)) }
        val entry = splitApk()
        root.resolve(cpp.substringAfterLast('/')).writeText("fake")
        assertThrows<IllegalArgumentException> { prepare(entry) }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
        assertThat(PluginPayload.inUse(entry.id)).isFalse()
    }

    @Test fun `协议二按签名长度校验直存资源并拒绝压缩膨胀`() {
        val many = (1..640).associate { "lib/arm64-v8a/libpymod_numpy._core.m$it.so" to library }
        val entry = splitApk(split + many + (blas to ByteArray(4 * 1024 * 1024)))
        prepare(entry).close()
        assertThrows<IllegalArgumentException> { prepare(entry.copy(sizeBytes = entry.sizeBytes - 1)) }
        assertThrows<IllegalArgumentException> { prepare(splitApk(stored = false)) }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `并行任务释放最后一份引用后才允许管理插件`() {
        val entry = apk()
        val first = prepare(entry)
        prepare(entry).use {
            assertThat(PluginPayload.inUse(entry.id)).isTrue()
            first.close()
            first.close()
            assertThat(PluginPayload.inUse(entry.id)).isTrue()
        }
        assertThat(PluginPayload.inUse(entry.id)).isFalse()
    }

    @Test fun `并行任务独立且宿主路径优先并在关闭后回收`() {
        val entry = apk()
        val base = mapOf("PATH" to "/system/bin", "PYTHONPATH" to "stdlib:site", "LD_LIBRARY_PATH" to "host")
        val first = prepare(entry)
        prepare(entry).use { second ->
            val one = first.environment(base)
            val two = second.environment(base)
            assertThat(one).isNotEqualTo(two)
            assertThat(two["PATH"]).startsWith("/system/bin:")
            assertThat(two["PYTHONPATH"]).startsWith("stdlib:site:")
            assertThat(two["LD_LIBRARY_PATH"]).isEqualTo("host")
            first.close()
            assertThat(File(one.getValue("PATH").substringAfterLast(':')).exists()).isFalse()
            val command = File(two.getValue("PATH").substringAfterLast(':'), "deckcalc")
            assertThat(command.canonicalFile).isEqualTo(root.resolve("libdeckcalc.so").canonicalFile)
            val paths = two.getValue("PYTHONPATH").split(':').drop(2).map(::File)
            assertThat(paths.single { it.extension == "whl" }.readBytes()).isEqualTo(payload.getValue(wheel))
            val module = paths.single { it.isDirectory }.resolve("sample_native.so")
            assertThat(module.canonicalFile).isEqualTo(root.resolve("libpyext_sample_native.so").canonicalFile)
        }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
        assertThat(root.resolve("libdeckcalc.so").readBytes()).isEqualTo(library)
    }

    @Test fun `拒绝身份摘要不符越界路径未声明项和重复字段`() {
        val entry = apk()
        for (bad in listOf(
            entry.copy(sha256 = "f".repeat(64)), entry.copy(sizeBytes = 1),
            entry.copy(id = "another"), entry.copy(minHostProtocol = 2), entry.copy(abis = emptyList()),
        )) assertThrows<IllegalArgumentException> { prepare(bad) }
        assertThrows<IllegalArgumentException> { prepare(apk(payload + ("assets/../escape.whl" to library))) }
        assertThrows<IllegalArgumentException> { prepare(apk(payload + ("classes.dex" to library))) }
        assertThrows<IllegalArgumentException> { prepare(apk(checks = "{}")) }
        assertThrows<IllegalArgumentException> { prepare(apk(manifest = """{"id":"sample",${descriptor.drop(1)}""")) }
        val repeated = """"$wheel":"${Sha256Utils.hash(payload.getValue(wheel))}""""
        assertThrows<IllegalArgumentException> { prepare(apk(checks = "{$repeated,$repeated}")) }
        assertThat(root.listFiles().orEmpty().any { it.isDirectory }).isFalse()
    }

    @Test fun `纯模块不改命令路径且新任务拒绝旧版本和已卸载插件`() {
        val entry = apk(mapOf(wheel to payload.getValue(wheel))).copy(abis = emptyList())
        val base = mapOf("PATH" to "/system/bin", "PYTHONPATH" to "stdlib")
        prepare(entry).use { active ->
            val env = active.environment(base)
            assertThat(env["PATH"]).isEqualTo(base["PATH"])
            val leased = File(env.getValue("PYTHONPATH").substringAfterLast(':'))
            apk()
            assertThrows<IllegalArgumentException> { prepare(entry) }
            Files.delete(root.resolve("base.apk").toPath())
            assertThrows<IllegalArgumentException> { prepare(entry) }
            assertThat(leased.readBytes()).isEqualTo(payload.getValue(wheel))
        }
    }

    @Test fun `清理遇到任务改写的目录链接不删除链接目标`() {
        val active = prepare(apk())
        val bin = File(active.environment(mapOf("PATH" to "host")).getValue("PATH").substringAfterLast(':'))
        Files.delete(bin.resolve("deckcalc").toPath())
        Files.delete(bin.toPath())
        root.resolve("deckcalc").writeText("keep")
        Files.createSymbolicLink(bin.toPath(), root.toPath())
        active.close()
        assertThat(root.resolve("deckcalc").readText()).isEqualTo("keep")
    }

    @Test fun `拒绝已替换的库和目录链接`() {
        val entry = apk()
        root.resolve("libdeckcalc.so").writeText("changed")
        assertThrows<IllegalArgumentException> { prepare(entry) }
        val link = Files.createSymbolicLink(root.resolve("cache").toPath(), root.toPath())
        assertThrows<IllegalArgumentException> { prepare(apk(), link.toFile()) }
        assertThat(root.resolve("base.apk").exists()).isTrue()
    }

    @Test fun `拒绝覆盖宿主原生模块和解释器自动加载入口`() {
        for (module in listOf("host_module", "sitecustomize", "usercustomize")) {
            val bad = zip(mapOf("$module.py" to library))
            assertThrows<IllegalArgumentException> { prepare(apk(payload + (wheel to bad))) }
        }
    }
}
