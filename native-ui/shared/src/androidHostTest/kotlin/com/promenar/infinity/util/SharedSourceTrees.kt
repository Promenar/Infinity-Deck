package com.promenar.infinity.util

import java.io.File

val sharedSourceSetNames = listOf("commonMain", "jvmSharedMain", "androidMain", "desktopMain")

private const val packagePath = "com/promenar/infinity"
private const val androidPackagePath = "shared/src/androidMain/kotlin/$packagePath"
private val sharedKotlinPrefix = Regex("^native-ui/(?:shared|core-platform|core-design|core-local-llm|core-lan-sync|core-recording|feature-recording-ui)/src/(?:${sharedSourceSetNames.joinToString("|")})/kotlin/")

fun findNativeUiRoot(startDir: File = currentWorkingDirectory()): File =
    generateSequence(startDir.absoluteFile.normalize()) { it.parentFile }
        .firstOrNull { it.resolve(androidPackagePath).isDirectory }
        ?: error("从 ${startDir.absolutePath} 向上未找到 native-ui 源码根目录。")

fun findRepositoryRoot(startDir: File = currentWorkingDirectory()): File =
    generateSequence(startDir.absoluteFile.normalize()) { it.parentFile }
        .firstOrNull { it.resolve("native-ui/$androidPackagePath").isDirectory }
        ?: error("从 ${startDir.absolutePath} 向上未找到 Infinity Deck 仓库根目录。")

fun sharedKotlinRoots(nativeUiRoot: File): List<File> = listOf("shared", "core-platform", "core-design", "core-local-llm", "core-lan-sync", "core-recording", "feature-recording-ui")
    .flatMap { module -> sharedSourceSetNames.map { nativeUiRoot.resolve("$module/src/$it/kotlin") } }
    .filter(File::isDirectory)

fun sharedPackageRoots(nativeUiRoot: File, subPath: String = ""): List<File> = sharedKotlinRoots(nativeUiRoot)
    .map { it.resolve(packagePath).resolve(subPath) }
    .filter(File::isDirectory)

fun resolveSharedSource(nativeUiRoot: File, packageRelativePath: String): File {
    val matches = sharedPackageRoots(nativeUiRoot)
        .map { it.resolve(packageRelativePath) }
        .filter(File::isFile)
    check(matches.isNotEmpty()) { "在 :shared 生产源集中找不到源码文件：$packageRelativePath" }
    check(matches.size == 1) {
        "源码文件 $packageRelativePath 在多个 :shared 生产源集中存在：${matches.joinToString()}"
    }
    return matches.single()
}

fun normalizeSharedSourceRelativePath(repoRelativePath: String): String =
    sharedKotlinPrefix.replaceFirst(repoRelativePath.replace('\\', '/'), "")

private fun currentWorkingDirectory(): File = File(
    requireNotNull(System.getProperty("user.dir")) { "JVM 未提供当前工作目录 user.dir。" },
)
