import java.io.File
import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.Task
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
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

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

/** 编译 macOS WebKit 离屏渲染 JNI 库；只读取任务自身属性，兼容配置缓存。 */
abstract class CompileWkBridgeDylib : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFile: RegularFileProperty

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
        // 先在任务临时目录编译并完成临时签名，再发布到桌面资源目录，避免半成品进入 classpath。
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
        ) + frameworks.get().flatMap { listOf("-framework", it) } +
            extraFlags.get() +
            listOf("-o", staging.absolutePath)
        execOperations.exec { commandLine(arguments) }
        execOperations.exec { commandLine("codesign", "-s", "-", "-f", staging.absolutePath) }
        output.parentFile.mkdirs()
        staging.copyTo(output, overwrite = true)
    }
}

/** 测试 JVM 通过系统属性定位刚编译的 libwkbridge.dylib，不经 Project 对象。 */
abstract class WkBridgeNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.wkbridgeNativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

/** 为桌面资源目录写出离线资产索引；只访问 Sync 任务自身输出，避免捕获构建脚本与 Project。 */
class WriteExportAssetIndex : Action<Task> {
    override fun execute(task: Task) {
        val directory = (task as Sync).destinationDir
        val index = directory.resolve("_export_asset_index.txt")
        val entries = directory.walkTopDown().filter { it.isFile && it != index }
            .map { it.relativeTo(directory).invariantSeparatorsPath }.sorted().toList()
        index.writeText(entries.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
    }
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val macNativeResourceRoot = layout.buildDirectory.dir("generated/macosNative")
val macNativeDirectory = macNativeResourceRoot.map { it.dir("native/macos-arm64") }
val nativeJavaHome = providers.systemProperty("java.home")

val buildWkBridgeDylib = tasks.register<CompileWkBridgeDylib>("buildWkBridgeDylib") {
    group = "build"
    description = "构建 macOS WKWebView 离屏渲染与 PDF 合并 JNI 库"
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/wkbridge/WkBridge.m"))
    libraryName.set("wkbridge")
    frameworks.set(listOf("Cocoa", "WebKit", "QuartzCore", "PDFKit"))
    extraFlags.set(listOf("-fobjc-arc"))
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    outputFile.set(macNativeDirectory.map { it.file("libwkbridge.dylib") })
    onlyIf("仅 macOS 主机具备 Apple 系统框架") { (it as CompileWkBridgeDylib).macOsHost.get() }
}

// 离线 KaTeX / Mermaid / ECharts 只在 src/androidMain/assets 保存一份；
// 桌面端构建时同步到生成目录，以 classpath 资源 /assets/{katex,mermaid,echarts} 暴露。
val desktopExportAssetRoot = layout.buildDirectory.dir("generated/desktopExportAssets")
val syncDesktopExportAssets = tasks.register<Sync>("syncDesktopExportAssets") {
    group = "build"
    description = "把离线 KaTeX、Mermaid、ECharts 资产同步为桌面 classpath 资源并生成索引"
    from(layout.projectDirectory.dir("src/androidMain/assets")) {
        include("katex/**", "mermaid/**", "echarts/**")
    }
    into(desktopExportAssetRoot.map { it.dir("assets") })
    doLast(WriteExportAssetIndex())
}

val desktopResourceTasks = setOf("desktopProcessResources", "desktopJar", "desktopSourcesJar")
tasks.matching { it.name in desktopResourceTasks }.configureEach {
    dependsOn(buildWkBridgeDylib, syncDesktopExportAssets)
}

tasks.withType<Test>().matching { it.name == "desktopTest" }.configureEach {
    dependsOn(buildWkBridgeDylib, syncDesktopExportAssets)
    if (isMacOsHost) {
        jvmArgumentProviders.add(
            objects.newInstance<WkBridgeNativeDirArguments>().apply {
                nativeDirectory.set(macNativeDirectory)
            },
        )
    }
}

kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.exporthtml"
        compileSdk = 36
        minSdk = 31
        // 离线脚本与字体作为 Android assets 随 AAR 合并进宿主 APK。
        androidResources { enable = true }
        withHostTest {}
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
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.markdown.parser)
            }
        }

        val jvmSharedTest by getting {
            dependencies {
                implementation(libs.junit.jupiter)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.truth)
            }
        }

        val androidMain by getting {
            dependencies {
                implementation(libs.kotlinx.coroutines.android)
            }
        }

        val desktopMain by getting {
            resources.srcDir(macNativeResourceRoot)
            resources.srcDir(desktopExportAssetRoot)
        }

        val desktopTest by getting {
            dependencies {
                runtimeOnly(libs.junit.platform.launcher)
            }
        }

        getByName("androidHostTest").dependencies {
            runtimeOnly(libs.junit.platform.launcher)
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
}
