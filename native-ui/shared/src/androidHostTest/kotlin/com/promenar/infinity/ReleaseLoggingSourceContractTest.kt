package com.promenar.infinity

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.sharedPackageRoots
import java.io.File
import org.junit.jupiter.api.Test

class ReleaseLoggingSourceContractTest {
    private val projectRoot = findNativeUiRoot()
    private val androidLoggerSource = "shared/src/androidMain/kotlin/com/promenar/infinity/utils/DeckInfinityLogBackendAndroid.kt"
    private val platformLoggerSources = setOf(
        androidLoggerSource,
        "shared/src/desktopMain/kotlin/com/promenar/infinity/utils/DeckInfinityLogBackendDesktop.kt",
        "core-platform/src/androidMain/kotlin/com/promenar/infinity/utils/PlatformDefaultLogBackend.kt",
        "core-platform/src/desktopMain/kotlin/com/promenar/infinity/utils/PlatformDefaultLogBackend.kt",
    )

    @Test
    fun `release 可达源码只允许统一日志器直接访问平台日志`() {
        // 仅允许平台日志适配文件直接输出；下一项测试锁定 Android 的 DEBUG 门禁。
        val violations = sharedPackageRoots(projectRoot).asSequence()
            .flatMap { it.walkTopDown() }
            .filter {
                it.isFile &&
                    it.extension in setOf("kt", "java") &&
                    it.relativeTo(projectRoot).invariantSeparatorsPath !in platformLoggerSources
            }
            .flatMap { file ->
                val lines = file.readLines()
                val logNames = listOf("Log") + lines.mapNotNull { line ->
                    Regex("^\\s*import\\s+android\\.util\\.Log\\s+as\\s+(\\w+)").find(line)?.groupValues?.get(1)
                }
                val logCall = Regex("\\b(?:${logNames.joinToString("|") { Regex.escape(it) }})\\s*\\.\\s*\\w+\\s*\\(")
                lines.asSequence().mapIndexedNotNull { index, line ->
                    val directLog = logCall.containsMatchIn(line)
                    val directPrint = Regex("\\bprintStackTrace\\s*\\(").containsMatchIn(line) ||
                        line.contains("System.err.print") ||
                        line.contains("System.out.print") ||
                        Regex("(?<![A-Za-z])println\\s*\\(").containsMatchIn(line)
                    if (directLog || directPrint) "${file.relativeTo(projectRoot)}:${index + 1}" else null
                }
            }
            .toList()

        assertThat(violations).isEmpty()
    }

    @Test
    fun `普通日志输出由DEBUG保护且错误先记录私有诊断`() {
        val logger = projectRoot.resolve(androidLoggerSource).readText()

        assertThat(logger).contains("fun log(message: String) {\n        if (!com.promenar.infinity.BuildConfig.DEBUG) return")
        assertThat(logger).contains("fun logError(tag: String, throwable: Throwable) {\n        AppDiagnostics.recordError(tag, throwable)\n        if (!com.promenar.infinity.BuildConfig.DEBUG) return")
        assertThat(logger).contains("= AppDiagnostics.record(event, fields)")
        assertThat(logger).doesNotContain("fun metro(")
        assertThat(logger).doesNotContain("infinity_logs.txt")
    }

    @Test
    fun `R8 使用 Kotlin object 的实例方法签名并精确剥离平台输出`() {
        val rules = File(projectRoot, "app/proguard-rules.pro").readText()

        assertThat(rules).contains("public void log(java.lang.String);")
        assertThat(rules).doesNotContain("public void logError(java.lang.String, java.lang.Throwable);")
        assertThat(rules).contains("-keeppackagenames com.promenar.infinity,com.promenar.infinity.**")
        assertThat(rules).contains("-keepnames class com.promenar.infinity.** extends java.lang.Throwable")
        assertThat(rules).doesNotContain("public void metro(")
        assertThat(rules).doesNotContain("public static void log(java.lang.String);")
        assertThat(rules).contains("public static int d(java.lang.String, java.lang.String);")
        assertThat(rules).contains("public static int d(java.lang.String, java.lang.String, java.lang.Throwable);")
        assertThat(rules).contains("public static int e(java.lang.String, java.lang.String);")
        assertThat(rules).contains("public static int e(java.lang.String, java.lang.String, java.lang.Throwable);")
        assertThat(rules).contains("public void printStackTrace();")
        assertThat(rules).contains("public void printStackTrace(java.io.PrintStream);")
        assertThat(rules).contains("public void printStackTrace(java.io.PrintWriter);")
    }
}
