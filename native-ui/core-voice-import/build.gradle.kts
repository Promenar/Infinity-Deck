import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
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

abstract class CompileMacImportDylib : DefaultTask() {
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
        // 先编译并完成临时签名，再发布到桌面资源目录。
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

abstract class MacImportNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.importNativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val macNativeResourceRoot = layout.buildDirectory.dir("generated/macosNative")
val macNativeDirectory = macNativeResourceRoot.map { it.dir("native/macos-arm64") }
val nativeJavaHome = providers.systemProperty("java.home")

val buildMacImportDylib = tasks.register<CompileMacImportDylib>("buildMacImportDylib") {
    group = "build"
    description = "构建 macOS AVFoundation 外部音视频离线解码 JNI 库"
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/macimport/MacAudioImport.m"))
    libraryName.set("macimport")
    frameworks.set(listOf("AVFoundation", "CoreMedia", "AudioToolbox", "Foundation"))
    extraFlags.set(listOf("-fobjc-arc"))
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    outputFile.set(macNativeDirectory.map { it.file("libmacimport.dylib") })
    onlyIf("仅 macOS 主机具备 Apple 系统框架") { (it as CompileMacImportDylib).macOsHost.get() }
}

tasks.matching { it.name == "desktopProcessResources" || it.name == "desktopJar" }.configureEach {
    dependsOn(buildMacImportDylib)
}

tasks.withType<Test>().matching { it.name == "desktopTest" }.configureEach {
    dependsOn(buildMacImportDylib)
    if (isMacOsHost) {
        jvmArgumentProviders.add(
            objects.newInstance<MacImportNativeDirArguments>().apply {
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
        namespace = "com.promenar.infinity.core.voiceimport"
        compileSdk = 36
        minSdk = 31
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
            }
        }

        val jvmSharedTest by getting {
            dependencies {
                implementation(libs.junit.jupiter)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.truth)
            }
        }

        val desktopMain by getting {
            resources.srcDir(macNativeResourceRoot)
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
