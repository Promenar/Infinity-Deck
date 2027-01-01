package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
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

    private fun zip(files: Map<String, ByteArray>) = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { output ->
            for ((path, bytes) in files) {
                output.putNextEntry(ZipEntry(path))
                output.write(bytes)
                output.closeEntry()
            }
        }
    }.toByteArray()

    private fun apk(
        files: Map<String, ByteArray> = payload,
        manifest: String = descriptor,
        checks: String = files.entries.joinToString(",", "{", "}") {
            """"${it.key}":"${Sha256Utils.hash(it.value)}""""
        },
    ): PluginEntry {
        val bytes = zip(files + mapOf(
            "assets/infinity/plugin.json" to manifest.encodeToByteArray(),
            "assets/infinity/payload.json" to checks.encodeToByteArray(),
        ))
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
