package com.promenar.infinity.desktop.nativebridge

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MacLlamaBuildContractTest {
    private val nativeUiRoot = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .flatMap { sequenceOf(it, it.resolve("native-ui")) }
        .first { it.resolve("app/src/main/cpp/native-lib.cpp").isFile }

    @Test
    fun `原生桥接保护 Android 日志并在初始化后查询 GPU 卸载能力`() {
        val source = nativeUiRoot.resolve("app/src/main/cpp/native-lib.cpp").readText()
        val androidLogging = Regex("""(?s)#ifdef __ANDROID__\s+#include <android/log\.h>.*?#else.*?#endif""")
        assertTrue(androidLogging.containsMatchIn(source))
        assertTrue(
            Regex(
                """Java_com_promenar_infinity_data_local_inference_LlamaContext_00024Companion_nativeSupportsGpuOffload""" +
                    """\s*\([^)]*\)\s*\{\s*std::call_once\(backend_once, llama_backend_init\);\s*""" +
                    """return llama_supports_gpu_offload\(\) \? JNI_TRUE : JNI_FALSE;\s*\}""",
            ).containsMatchIn(source),
        )
    }

    @Test
    fun `macOS 使用内嵌 Metal 并与 Android 共用固定 llama 源码版本`() {
        val macCmake = nativeUiRoot.resolve("shared/src/desktopMain/native/macllama/CMakeLists.txt").readText()
        val androidCmake = nativeUiRoot.resolve("app/src/main/cpp/CMakeLists.txt").readText()

        for (option in listOf("GGML_METAL", "GGML_METAL_EMBED_LIBRARY")) {
            assertTrue(Regex("""set\(\s*$option\s+ON\b""").containsMatchIn(macCmake), "$option 必须启用")
        }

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
}
