package com.promenar.infinity.desktop.nativebridge

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class MacLlamaBuildContractTest {
    private val nativeUiRoot = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .flatMap { sequenceOf(it, it.resolve("native-ui")) }
        .first { it.resolve("core-local-llm/src/native/llama/native-lib.cpp").isFile }

    @Test
    fun `原生桥接保护 Android 日志并在初始化后查询 GPU 卸载能力`() {
        val source = nativeUiRoot.resolve("core-local-llm/src/native/llama/native-lib.cpp").readText()
        val androidLogging = Regex("""(?s)#ifdef __ANDROID__\s+#include <android/log\.h>.*?#else.*?#endif""")
        assertTrue(androidLogging.containsMatchIn(source))
        assertTrue(source.contains("static void init_llama_backend()"))
        assertTrue(source.contains("llama_backend_init();"))
        assertTrue(
            Regex(
                """Java_com_promenar_infinity_data_local_inference_LlamaContext_00024Companion_nativeSupportsGpuOffload""" +
                    """\s*\([^)]*\)\s*\{\s*std::call_once\(backend_once, init_llama_backend\);\s*""" +
                    """return llama_supports_gpu_offload\(\) \? JNI_TRUE : JNI_FALSE;\s*\}""",
            ).containsMatchIn(source),
        )
    }

    @Test
    fun `macOS 使用内嵌 Metal 并与 Android 共用固定 llama 源码版本`() {
        val macCmake = nativeUiRoot.resolve("core-local-llm/src/native/llama/CMakeLists.txt").readText()
        val androidCmake = nativeUiRoot.resolve("app/src/main/cpp/CMakeLists.txt").readText()

        for (option in listOf("GGML_METAL", "GGML_METAL_EMBED_LIBRARY")) {
            assertTrue(Regex("""set\(\s*$option\s+ON\b""").containsMatchIn(macCmake), "$option 必须启用")
        }
        assertTrue(Regex("""option\(\s*INFINITY_ENABLE_MTMD\s+"[^"]*"\s+ON\s*\)""").containsMatchIn(macCmake))
        assertTrue(Regex("""set\(\s*LLAMA_BUILD_MTMD\s+\$\{INFINITY_ENABLE_MTMD\}(?=\s|\))""").containsMatchIn(macCmake))
        assertTrue(Regex("""set\(\s*MTMD_VIDEO\s+OFF\b""").containsMatchIn(macCmake))
        assertTrue(Regex("""target_link_libraries\(infinity_llama\b[^)]*\$<\$<BOOL:\$\{INFINITY_ENABLE_MTMD\}>:mtmd>""").containsMatchIn(macCmake))

        val sourcePatterns = listOf(
            Regex("""(?m)^\s*URL\s+(https://\S+)\s*$"""),
            Regex("""URL_HASH\s+SHA256=([a-f0-9]{64})"""),
        )
        for (pattern in sourcePatterns) {
            val androidValue = requireNotNull(pattern.find(androidCmake)) { "Android 缺少固定源码配置：$pattern" }
            val macValue = requireNotNull(pattern.find(macCmake)) { "macOS 缺少固定源码配置：$pattern" }
            assertEquals(androidValue.groupValues[1], macValue.groupValues[1])
        }
    }

    @Test
    fun `macOS 原生库存在时导出多模态实例 JNI 符号`() {
        val library = LlamaDylibLoader.locateOverride()?.toFile()
            ?: nativeUiRoot.resolve("core-local-llm/build/generated/macosNative/native/macos-arm64/libinfinity_llama.dylib")
        assumeTrue(library.isFile, "尚未生成 macOS 原生库")

        val process = ProcessBuilder("/usr/bin/nm", "-gU", library.absolutePath)
            .redirectErrorStream(true)
            .start()
        val symbols = process.inputStream.bufferedReader().use { it.readText() }
        assertEquals(0, process.waitFor(), symbols)
        for (method in listOf("nativeLoadProjector", "nativeUnloadProjector", "nativeSupportsVision", "nativeIngestMultimodalPrompt")) {
            val symbol = "_Java_com_promenar_infinity_data_local_inference_LlamaContext_$method"
            assertTrue(symbols.lineSequence().any { it.trimEnd().endsWith(" $symbol") }, "缺少导出符号 $symbol")
        }
    }
}
