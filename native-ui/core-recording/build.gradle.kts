import com.promenar.infinity.buildlogic.FetchVerifiedFile
import java.io.File
import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.Task
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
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

// 零 Compose UI、零 Room 数据库、零 :shared 反向引用的跨端录音与语音转写核心模块。
// 同时服务 Infinity Deck（:shared / :app / :desktopApp）与独立录音应用 Infinity Voice。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

/** 编译 macOS 原生音频采集、M4A 归档与播放 JNI 库（libmacaudio.dylib）；只读取任务自身属性，兼容配置缓存。 */
abstract class CompileMacAudioDylib : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFile: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val additionalSourceFiles: ConfigurableFileCollection

    @get:Input
    abstract val libraryName: Property<String>

    @get:Input
    abstract val frameworks: ListProperty<String>

    @get:Input
    abstract val extraFlags: ListProperty<String>

    @get:Input
    abstract val jdkHome: Property<String>

    @get:Input
    abstract val macOsHost: Property<Boolean>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun compile() {
        val source = sourceFile.get().asFile
        val output = outputFile.get().asFile
        val headers = File(jdkHome.get(), "include")
        check(headers.resolve("jni.h").isFile && headers.resolve("darwin/jni_md.h").isFile) {
            "构建 ${libraryName.get()} 需要包含 Darwin JNI 头文件的 JDK"
        }
        // 先在任务临时目录完成编译与临时签名，再发布到桌面资源目录。
        val staging = File(temporaryDir, output.name)
        val arguments = listOf(
            "xcrun",
            "clang",
            "-arch",
            "arm64",
            "-mmacosx-version-min=13.0",
            "-O2",
            "-dynamiclib",
            "-I${headers.absolutePath}",
            "-I${headers.resolve("darwin").absolutePath}",
            "-Wl,-install_name,@rpath/${output.name}",
            source.absolutePath,
        ) + additionalSourceFiles.files.sortedBy { it.name }.map { it.absolutePath } +
            frameworks.get().flatMap { listOf("-framework", it) } +
            extraFlags.get() +
            listOf("-o", staging.absolutePath)
        execOperations.exec { commandLine(arguments) }
        execOperations.exec { commandLine("codesign", "-s", "-", "-f", staging.absolutePath) }
        output.parentFile.mkdirs()
        staging.copyTo(output, overwrite = true)
    }
}

/** 测试 JVM 通过系统属性定位本模块编译的 libmacaudio.dylib，不捕获 Project 对象。 */
abstract class MacAudioNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.nativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

/** 为桌面录音资源目录生成资产索引；只访问 Sync 任务自身输出，避免捕获构建脚本与 Project。 */
class WriteRecordingAssetIndex : Action<Task> {
    override fun execute(task: Task) {
        val directory = (task as Sync).destinationDir
        val index = directory.resolve("_recording_asset_index.txt")
        val entries = directory.walkTopDown().filter { it.isFile && it != index }
            .map { it.relativeTo(directory).invariantSeparatorsPath }.sorted().toList()
        index.writeText(entries.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
    }
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val macNativeResourceRoot = layout.buildDirectory.dir("generated/macosNative")
val macNativeDirectory = macNativeResourceRoot.map { it.dir("native/macos-arm64") }
val nativeJavaHome = providers.systemProperty("java.home")

val buildMacAudioDylib = tasks.register<CompileMacAudioDylib>("buildMacAudioDylib") {
    group = "build"
    description = "构建 macOS 原生音频采集、归档与播放 JNI 库（libmacaudio.dylib）"
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioCapture.m"))
    additionalSourceFiles.from(
        layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioArchive.m"),
        layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioPlayback.m"),
    )
    libraryName.set("macaudio")
    frameworks.set(listOf("AVFoundation", "CoreMedia", "CoreAudio", "AudioToolbox", "AppKit", "Foundation"))
    extraFlags.set(listOf("-fobjc-arc"))
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    outputFile.set(macNativeDirectory.map { it.file("libmacaudio.dylib") })
    onlyIf("仅 macOS 主机具备 Apple 系统框架") { (it as CompileMacAudioDylib).macOsHost.get() }
}

// 录音 ASR 词表、Silero VAD 与开源许可声明只在 src/androidMain/assets 保存单源物理副本；
// 桌面端构建期同步至 recording-assets/ 并生成 _recording_asset_index.txt 供 DesktopPlatformAssets 自动合并。
val desktopRecordingAssetRoot = layout.buildDirectory.dir("generated/desktopRecordingAssets")
val syncDesktopRecordingAssets = tasks.register<Sync>("syncDesktopRecordingAssets") {
    group = "build"
    description = "将内置录音 ASR/VAD 模型资产与许可文件同步为桌面 classpath 资源并生成索引"
    from(layout.projectDirectory.dir("src/androidMain/assets"))
    into(desktopRecordingAssetRoot.map { it.dir("recording-assets") })
    doLast(WriteRecordingAssetIndex())
}

val desktopResourceTasks = setOf("desktopProcessResources", "desktopJar", "desktopSourcesJar")
tasks.matching { it.name in desktopResourceTasks }.configureEach {
    dependsOn(buildMacAudioDylib, syncDesktopRecordingAssets)
}

tasks.withType<Test>().matching { it.name == "desktopTest" }.configureEach {
    dependsOn(buildMacAudioDylib, syncDesktopRecordingAssets)
    if (isMacOsHost) {
        jvmArgumentProviders.add(
            objects.newInstance<MacAudioNativeDirArguments>().apply {
                nativeDirectory.set(macNativeDirectory)
            },
        )
    }
}

val gradleUserHomeDir = gradle.gradleUserHomeDir
val recordingInputsDir = providers.gradleProperty("infinity.recordingCacheDir")
    .map { File(it) }
    .orElse(File(gradleUserHomeDir, "caches/infinity-recording"))

val sherpaAndroidAar = tasks.register<FetchVerifiedFile>("fetchSherpaAndroidAar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-2.0.4.aar")
    sha256.set("1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc")
    outputFile.set(layout.file(recordingInputsDir.map { File(it, "sherpa-onnx-2.0.4.aar") }))
}
val sherpaAndroidFiles = files(sherpaAndroidAar.flatMap { it.outputFile }).builtBy(sherpaAndroidAar)

val sherpaJvmJar = tasks.register<FetchVerifiedFile>("fetchSherpaJvmJar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-jvm-2.0.4.jar")
    sha256.set("fcafcfc2f038d3b6837f6169fb1a1ff58fa67d75dc1461b0045a9f40669df899")
    outputFile.set(layout.file(recordingInputsDir.map { File(it, "sherpa-onnx-jvm-2.0.4.jar") }))
}
val sherpaMacosArm64NativeJar = tasks.register<FetchVerifiedFile>("fetchSherpaMacosArm64NativeJar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-native-lib-osx-aarch64-2.0.4.jar")
    sha256.set("6c5236d7304ccbd48440b415e5da5e8e9f38b0f1be46a297e703ed2399202b92")
    outputFile.set(layout.file(recordingInputsDir.map { File(it, "sherpa-onnx-native-lib-osx-aarch64-2.0.4.jar") }))
}
val sherpaDesktopFiles = files(
    sherpaJvmJar.flatMap { it.outputFile },
    sherpaMacosArm64NativeJar.flatMap { it.outputFile },
).builtBy(sherpaJvmJar, sherpaMacosArm64NativeJar)

kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.recording"
        compileSdk = 36
        minSdk = 31
        androidResources { enable = true }
        withHostTest { isIncludeAndroidResources = true }
        optimization {
            consumerKeepRules.publish = true
            consumerKeepRules.file("consumer-rules.pro")
        }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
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
                api(project(":core-local-llm"))
                api(project(":core-export-html"))
                api(project(":core-doc-text-extract"))
                api(project(":core-backup-crypto"))
                api(project(":core-lan-sync"))
                api(libs.kotlinx.serialization.json)
                api(libs.kotlinx.coroutines.core)
                implementation(libs.commons.compress)
            }
        }

        val androidMain by getting {
            dependencies {
                api(sherpaAndroidFiles)
                implementation(libs.androidx.core.ktx)
            }
        }

        val desktopMain by getting {
            resources.srcDir(macNativeResourceRoot)
            resources.srcDir(desktopRecordingAssetRoot)
            dependencies {
                api(sherpaDesktopFiles)
            }
        }

        val desktopTest by getting {
            dependencies {
                implementation(libs.junit.jupiter)
                implementation(libs.junit.vintage)
                runtimeOnly(libs.junit.platform.launcher)
                implementation(libs.junit4)
                implementation(libs.truth)
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.bouncycastle.provider)
            implementation(libs.bouncycastle.pkix)
            implementation(libs.bouncycastle.util)
            implementation(libs.junit.jupiter)
            implementation(libs.junit.vintage)
            runtimeOnly(libs.junit.platform.launcher)
            implementation(libs.junit4)
            implementation(libs.truth)
            implementation(libs.mockk)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.junit)
            implementation(libs.androidx.test.core)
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
