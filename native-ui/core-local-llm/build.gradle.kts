import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.LocalState
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.process.ExecOperations
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// 零 Compose、零 Room、零 :shared 反向依赖的端侧 llama.cpp 推理、模型下载与签名推荐目录模块。
// Infinity Deck（:shared / :app）与独立录音应用 Infinity Voice（:voice-shared / :voice-android）共同复用。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 构建 Apple Silicon Metal 加速的 `libinfinity_llama.dylib` JNI 库。
 * 仅访问任务自身声明的输入输出属性，完全兼容 Gradle Configuration Cache。
 */
abstract class BuildMacLlamaDylib : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cmakeListsFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeCppFile: RegularFileProperty

    @get:Input abstract val jdkHome: Property<String>
    @get:Input abstract val macOsHost: Property<Boolean>
    @get:Input abstract val pathEnvironment: Property<String>
    @get:Input abstract val enableMtmd: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val androidSdkDir: Property<String>

    @get:Input abstract val llamaSourceUrl: Property<String>
    @get:Input abstract val llamaSourceSha256: Property<String>
    @get:LocalState abstract val workDir: DirectoryProperty
    @get:OutputFile abstract val outputFile: RegularFileProperty
    @get:Inject abstract val execOperations: ExecOperations

    @TaskAction
    fun build() {
        val headers = File(jdkHome.get(), "include")
        check(headers.resolve("jni.h").isFile && headers.resolve("darwin/jni_md.h").isFile) {
            "构建 libinfinity_llama.dylib 需要包含 Darwin JNI 头文件的 JDK"
        }
        val cmake = findCmake()
        val directory = workDir.get().asFile
        Files.createDirectories(directory.toPath())
        val archive = directory.resolve("llama.cpp.tar.gz")
        val expectedHash = llamaSourceSha256.get().lowercase()
        ensureVerifiedArchive(archive, expectedHash)

        val source = directory.resolve("src")
        val cmakeBuild = directory.resolve("cmake-build")
        val mtmdFlag = if (enableMtmd.get()) "ON" else "OFF"
        val marker = source.resolve(".infinity-llama-source-sha256")
        val optionsMarker = cmakeBuild.resolve(".infinity-llama-mtmd-option")
        val previousMtmd = if (optionsMarker.isFile) optionsMarker.readText().trim() else null
        if (!marker.isFile || marker.readText().trim() != expectedHash || !source.resolve("CMakeLists.txt").isFile) {
            // 源码版本变化或上次解压未完成时，重新建立对应的增量构建状态。
            check(!source.exists() || source.deleteRecursively()) { "无法清理失效的 llama.cpp 源码缓存" }
            check(!cmakeBuild.exists() || cmakeBuild.deleteRecursively()) { "无法清理失效的 llama.cpp 构建缓存" }
            Files.createDirectories(source.toPath())
            execOperations.exec {
                commandLine("/usr/bin/tar", "-xzf", archive.absolutePath, "--strip-components=1", "-C", source.absolutePath)
            }
            check(source.resolve("CMakeLists.txt").isFile) { "解压后的 llama.cpp 缺少 CMakeLists.txt" }
            marker.writeText(expectedHash)
        } else if (previousMtmd != null && previousMtmd != mtmdFlag) {
            check(!cmakeBuild.exists() || cmakeBuild.deleteRecursively()) { "无法清理 MTMD 选项变更后的 CMake 构建缓存" }
        }

        execOperations.exec {
            commandLine(
                cmake.absolutePath,
                "-S", cmakeListsFile.get().asFile.parentFile.absolutePath,
                "-B", cmakeBuild.absolutePath,
                "-DCMAKE_BUILD_TYPE=Release",
                "-DINFINITY_ENABLE_MTMD=$mtmdFlag",
                "-DINFINITY_LLAMA_SOURCE_DIR=${source.absolutePath}",
                "-DINFINITY_NATIVE_LIB_CPP=${nativeCppFile.get().asFile.absolutePath}",
                "-DJAVA_INCLUDE_DIR=${headers.absolutePath}",
                "-DJAVA_INCLUDE_DIR2=${headers.resolve("darwin").absolutePath}",
            )
        }
        optionsMarker.parentFile.mkdirs()
        optionsMarker.writeText(mtmdFlag)
        execOperations.exec {
            commandLine(
                cmake.absolutePath, "--build", cmakeBuild.absolutePath,
                "--target", "infinity_llama", "--parallel", Runtime.getRuntime().availableProcessors().toString(),
            )
        }

        val library = cmakeBuild.resolve("libinfinity_llama.dylib")
        check(library.isFile) { "CMake 未生成 libinfinity_llama.dylib" }
        val output = outputFile.get().asFile.toPath()
        Files.createDirectories(output.parent)
        // 临时文件和最终库位于同一目录，签名成功后原子发布。
        val staging = Files.createTempFile(output.parent, ".libinfinity_llama-", ".dylib")
        try {
            Files.copy(library.toPath(), staging, StandardCopyOption.REPLACE_EXISTING)
            execOperations.exec { commandLine("codesign", "-s", "-", "-f", staging.toString()) }
            Files.move(staging, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(staging)
        }
    }

    private fun findCmake(): File {
        val pathCandidates = pathEnvironment.get().split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { File(it, "cmake") }
        val hostCandidates = pathCandidates + listOf(File("/opt/homebrew/bin/cmake"), File("/usr/local/bin/cmake"))
        hostCandidates.firstOrNull { it.isFile && it.canExecute() }?.let { return it }

        val sdkCandidates = androidSdkDir.orNull?.let { sdk ->
            File(sdk, "cmake").listFiles().orEmpty()
                .filter { it.isDirectory }
                .sortedWith(
                    compareByDescending<File> { it.name.substringBefore('.').toIntOrNull() ?: 0 }
                        .thenByDescending { it.name.split('.').getOrNull(1)?.toIntOrNull() ?: 0 }
                        .thenByDescending { it.name.split('.').getOrNull(2)?.toIntOrNull() ?: 0 }
                        .thenByDescending { it.name },
                )
                .map { it.resolve("bin/cmake") }
        }.orEmpty()
        return sdkCandidates.firstOrNull { it.isFile && it.canExecute() }
            ?: throw GradleException("找不到 CMake，请安装 CMake 3.22.1 或更高版本，或配置 Android SDK 的 CMake")
    }

    private fun ensureVerifiedArchive(archive: File, expectedHash: String) {
        if (archive.isFile && sha256(archive) == expectedHash) return

        val partial = Files.createTempFile(archive.parentFile.toPath(), "llama.cpp-", ".part")
        try {
            val client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()
            val request = HttpRequest.newBuilder(URI.create(llamaSourceUrl.get()))
                .timeout(Duration.ofMinutes(10))
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial))
            check(response.statusCode() == 200) { "下载 llama.cpp 源码失败：HTTP ${response.statusCode()}" }
            check(sha256(partial.toFile()) == expectedHash) { "llama.cpp 源码压缩包 SHA-256 校验失败" }
            Files.move(partial, archive.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(partial)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var count = input.read(buffer)
            while (count != -1) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        return HexFormat.of().formatHex(digest.digest())
    }
}

/** 测试 JVM 通过专属系统属性定位本模块编译的 `libinfinity_llama.dylib`，不捕获 Project 对象。 */
abstract class LlamaNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.llamaNativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val macNativeResourceRoot = layout.buildDirectory.dir("generated/macosNative")
val macNativeDirectory = macNativeResourceRoot.map { it.dir("native/macos-arm64") }
val nativeJavaHome = providers.systemProperty("java.home")
val localPropertiesFile = rootProject.layout.projectDirectory.file("local.properties")

val macLlamaAndroidSdkDir = providers.environmentVariable("ANDROID_HOME").filter { it.isNotBlank() }
    .orElse(providers.environmentVariable("ANDROID_SDK_ROOT").filter { it.isNotBlank() })
    .orElse(
        providers.fileContents(localPropertiesFile).asText
            .map { content -> Properties().apply { load(content.reader()) }.getProperty("sdk.dir", "") }
            .filter { it.isNotBlank() },
    )
    .orElse(providers.systemProperty("user.home").map { File(it, "Library/Android/sdk").absolutePath })

val buildMacLlamaDylib = tasks.register<BuildMacLlamaDylib>("buildMacLlamaDylib") {
    group = "build"
    description = "构建 Apple Silicon Metal 加速的 llama.cpp JNI 库"
    cmakeListsFile.set(layout.projectDirectory.file("src/native/llama/CMakeLists.txt"))
    nativeCppFile.set(layout.projectDirectory.file("src/native/llama/native-lib.cpp"))
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    pathEnvironment.set(providers.environmentVariable("PATH").orElse(""))
    enableMtmd.convention(true)
    androidSdkDir.set(macLlamaAndroidSdkDir)
    llamaSourceUrl.convention("https://codeload.github.com/ggml-org/llama.cpp/tar.gz/36ee3caf7aa2dcb0210bedab1b61ee9f269765d3")
    llamaSourceSha256.convention("f10eaf455fff10745f702a78760ea42c00a482db1ad6be16136de9b744653deb")
    workDir.set(layout.buildDirectory.dir("macLlamaBuild"))
    outputFile.set(macNativeDirectory.map { it.file("libinfinity_llama.dylib") })
    onlyIf("仅 macOS 主机具备 Apple Metal 工具链") { (it as BuildMacLlamaDylib).macOsHost.get() }
}

// 本地推荐目录资产只在 src/androidMain/assets/model-catalog/ 保存唯一物理副本；
// 桌面端与 JVM 宿主测试构建期同步为 classpath 资源 /infinity-local-llm/model-catalog/local-model-recommendations.json。
val desktopLocalLlmAssetRoot = layout.buildDirectory.dir("generated/desktopLocalLlmAssets")
val syncDesktopLocalLlmAssets = tasks.register<Sync>("syncDesktopLocalLlmAssets") {
    group = "build"
    description = "将内置本地推荐模型目录资产同步为桌面与宿主测试 classpath 资源"
    from(layout.projectDirectory.dir("src/androidMain/assets/model-catalog")) {
        include("local-model-recommendations.json")
    }
    into(desktopLocalLlmAssetRoot.map { it.dir("infinity-local-llm/model-catalog") })
}

val desktopResourceTasks = setOf("desktopProcessResources", "desktopJar", "desktopSourcesJar")
tasks.matching { it.name in desktopResourceTasks }.configureEach {
    dependsOn(buildMacLlamaDylib, syncDesktopLocalLlmAssets)
}

tasks.matching {
    it.name.contains("HostTest", ignoreCase = true) &&
        (it.name.contains("Resource", ignoreCase = true) || it.name.contains("JavaRes", ignoreCase = true))
}.configureEach {
    dependsOn(syncDesktopLocalLlmAssets)
}

tasks.withType<Test>().configureEach {
    dependsOn(syncDesktopLocalLlmAssets)
}

tasks.withType<Test>().matching { it.name == "desktopTest" }.configureEach {
    dependsOn(buildMacLlamaDylib)
    if (isMacOsHost) {
        jvmArgumentProviders.add(
            objects.newInstance<LlamaNativeDirArguments>().apply {
                nativeDirectory.set(macNativeDirectory)
            },
        )
    }
}

kotlin {
    compilerOptions {
        // 与 :shared 保持同一语言版本，避免消费方读取更高版本元数据失败。
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.localllm"
        compileSdk = 36
        minSdk = 31
        // 将 src/androidMain/assets/model-catalog/local-model-recommendations.json 随 AAR 合并入宿主 APK。
        androidResources { enable = true }
        withHostTest {}
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    applyDefaultHierarchyTemplate {
        common {
            group("jvmShared") {
                withCompilations { it.target.platformType == KotlinPlatformType.androidJvm }
                withJvm()
            }
        }
    }

    sourceSets {
        val jvmSharedMain by getting {
            dependencies {
                api(project(":core-platform"))
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)
                api(libs.okhttp.core)
            }
        }

        val jvmSharedTest by getting {
            dependencies {
                implementation(libs.junit.jupiter)
                implementation(libs.junit4)
                implementation(libs.truth)
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        val androidMain by getting {
            dependencies {
                implementation(libs.kotlinx.coroutines.android)
            }
        }

        val desktopMain by getting {
            resources.srcDir(macNativeResourceRoot)
            resources.srcDir(desktopLocalLlmAssetRoot)
        }

        val desktopTest by getting {
            dependencies {
                implementation(libs.junit.vintage)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }

        getByName("androidHostTest") {
            resources.srcDir(desktopLocalLlmAssetRoot)
            dependencies {
                implementation(libs.junit.vintage)
                runtimeOnly(libs.junit.platform.launcher)
                implementation(libs.mockk)
                implementation(libs.robolectric)
                implementation(libs.androidx.test.core)
            }
        }
    }
}

val maxDefaultForks = if (providers.environmentVariable("CI").orNull.equals("true", ignoreCase = true)) 8 else 12
val unitTestForks = providers.gradleProperty("infinity.unitTestForks").orNull?.toIntOrNull()
    ?: (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, maxDefaultForks)

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    maxHeapSize = "1g"
    maxParallelForks = unitTestForks
    systemProperty("robolectric.conscryptMode", "OFF")
}
