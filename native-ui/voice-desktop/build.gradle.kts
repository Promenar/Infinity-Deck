import java.io.File
import java.util.Properties
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.JavaVersion
import org.gradle.api.Task
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.specs.Spec
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

val voiceBrandPropertiesFile = rootProject.layout.projectDirectory.file("voice-brand.properties")
val voiceBrandProperties = Properties().apply {
    val content = providers.fileContents(voiceBrandPropertiesFile).asText.orNull
        ?: throw GradleException("未找到品牌配置文件：${voiceBrandPropertiesFile.asFile.absolutePath}")
    content.reader().use(::load)
}

fun requiredVoiceBrandProperty(key: String): String =
    voiceBrandProperties.getProperty(key)?.trim()?.takeIf(String::isNotEmpty)
        ?: throw GradleException("voice-brand.properties 缺少必填字段：$key")

fun escapePlistXml(raw: String): String = raw
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&apos;")

val voiceDisplayName = requiredVoiceBrandProperty("voice.displayName")
val voiceApplicationId = requiredVoiceBrandProperty("voice.applicationId")
val voiceBundleId = requiredVoiceBrandProperty("voice.bundleId")
val voiceDeepLinkScheme = requiredVoiceBrandProperty("voice.deepLinkScheme")
val voiceOpenAction = requiredVoiceBrandProperty("voice.openAction")
val voiceSyncServiceType = requiredVoiceBrandProperty("voice.syncServiceType")
val voiceVersionName = requiredVoiceBrandProperty("voice.versionName")
val voiceVersionCode = requiredVoiceBrandProperty("voice.versionCode")
val voiceDesktopPackageVersion = requiredVoiceBrandProperty("voice.desktopPackageVersion")

dependencies {
    implementation(project(":voice-shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.cmp.material3)
    implementation(libs.cmp.icons)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}

abstract class VoiceMacNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.nativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

class OnlyOnMacOsHostSpec(
    private val macOsHost: Boolean,
) : Spec<Task> {
    override fun isSatisfiedBy(element: Task): Boolean = macOsHost
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val llamaMacNativeDirectory = project(":core-local-llm").layout.buildDirectory.dir("generated/macosNative/native/macos-arm64")
val audioMacNativeDirectory = project(":core-recording").layout.buildDirectory.dir("generated/macosNative/native/macos-arm64")
val wkBridgeMacNativeDirectory = project(":core-export-html").layout.buildDirectory.dir("generated/macosNative/native/macos-arm64")
val importMacNativeDirectory = project(":core-voice-import").layout.buildDirectory.dir("generated/macosNative/native/macos-arm64")
val stagedVoiceMacNativeDirectory = layout.buildDirectory.dir("generated/voiceMacNative/native/macos-arm64")

val stageVoiceMacNativeDylibs = tasks.register<Sync>("stageVoiceMacNativeDylibs") {
    group = "build"
    description = "聚合 Infinity Voice macOS 桌面端 4 个独立原生 JNI 动态库（.dylib）"
    onlyIf("仅在 macOS 宿主上聚合 Apple Silicon 原生 .dylib", OnlyOnMacOsHostSpec(isMacOsHost))
    dependsOn(
        ":core-local-llm:buildMacLlamaDylib",
        ":core-recording:buildMacAudioDylib",
        ":core-export-html:buildWkBridgeDylib",
        ":core-voice-import:buildMacImportDylib",
    )
    from(llamaMacNativeDirectory) { include("*.dylib") }
    from(audioMacNativeDirectory) { include("*.dylib") }
    from(wkBridgeMacNativeDirectory) { include("*.dylib") }
    from(importMacNativeDirectory) { include("*.dylib") }
    into(stagedVoiceMacNativeDirectory)
}

val runDebugProperty = providers.systemProperty("infinity.debug").orElse("true")
val forwardedVoiceLaunchProperties = listOf(
    "infinity.voice.desktop.baseDir",
    "infinity.voice.desktop.ephemeral",
    "infinity.voice.desktop.light",
    "infinity.voice.desktop.dark",
    "infinity.voice.desktop.openSession",
    "infinity.voice.desktop.importFile",
    "infinity.voice.desktop.autoStartRecording",
    "infinity.voice.desktop.noTray",
).associateWith { key -> providers.systemProperty(key).orNull }

tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    systemProperty("infinity.debug", runDebugProperty.get())
    forwardedVoiceLaunchProperties.forEach { (key, value) ->
        if (value != null) {
            systemProperty(key, value)
        }
    }
    if (isMacOsHost) {
        dependsOn(stageVoiceMacNativeDylibs)
        jvmArgumentProviders.add(
            objects.newInstance<VoiceMacNativeDirArguments>().apply {
                nativeDirectory.set(stagedVoiceMacNativeDirectory)
            },
        )
    }
}

val maxDefaultForks = if (providers.environmentVariable("CI").orNull.equals("true", ignoreCase = true)) 8 else 12
val unitTestForks = providers.gradleProperty("infinity.unitTestForks").orNull?.toIntOrNull()
    ?: (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, maxDefaultForks)

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    maxHeapSize = "1g"
    maxParallelForks = unitTestForks
    if (name == "test") {
        systemProperty("java.awt.headless", "true")
        if (isMacOsHost) {
            dependsOn(stageVoiceMacNativeDylibs)
            jvmArgumentProviders.add(
                objects.newInstance<VoiceMacNativeDirArguments>().apply {
                    nativeDirectory.set(stagedVoiceMacNativeDirectory)
                },
            )
        }
    }
}

val resolvedMacIconFile = listOf(
    layout.projectDirectory.file("icons/infinity-voice-macos.icns"),
    rootProject.layout.projectDirectory.file("../assets/branding/infinity-voice-macos.icns"),
    rootProject.layout.projectDirectory.file("../assets/branding/infinity-deck-macos.icns"),
).firstOrNull { it.asFile.isFile }

compose.desktop.application {
    mainClass = "com.promenar.infinity.voice.desktop.VoiceDesktopMainKt"
    // 桌面端低停顿低内存 JVM 与图形管线参数：
    // 1. G1GC + 12ms 停顿目标消除老年代紧缩 STW 抖动，并在空闲期把未使用堆页归还给 macOS；
    // 2. 独立录音工作台堆上限精简为 640MB（原生 ASR/VAD/llama.cpp 权重驻留堆外）；
    // 3. 禁用冗余的 Java2D Metal/OpenGL 管线（全界面由 Skiko Metal 统一渲染）。
    jvmArgs(
        "-Xms128m",
        "-Xmx640m",
        "-XX:+UseG1GC",
        "-XX:MaxGCPauseMillis=12",
        "-XX:G1PeriodicGCInterval=60000",
        "-XX:G1PeriodicGCSystemLoadThreshold=0.5",
        "-XX:+G1PeriodicGCInvokesConcurrent",
        "-XX:CICompilerCount=4",
        "-XX:ReservedCodeCacheSize=128m",
        "-XX:SoftRefLRUPolicyMSPerMB=50",
        "-Dsun.java2d.metal=false",
        "-Dsun.java2d.opengl=false",
        "-Djava.net.useSystemProxies=true",
        "-Dvoice.displayName=$voiceDisplayName",
        "-Dvoice.applicationId=$voiceApplicationId",
        "-Dvoice.bundleId=$voiceBundleId",
        "-Dvoice.deepLinkScheme=$voiceDeepLinkScheme",
        "-Dvoice.openAction=$voiceOpenAction",
        "-Dvoice.syncServiceType=$voiceSyncServiceType",
        "-Dvoice.versionName=$voiceVersionName",
        "-Dvoice.versionCode=$voiceVersionCode",
        "-Dvoice.desktopPackageVersion=$voiceDesktopPackageVersion",
    )
    nativeDistributions {
        targetFormats(TargetFormat.Dmg)
        packageName = voiceDisplayName
        // Apple jpackage 要求 CFBundleShortVersionString 首段整数 >= 1，由 voice-brand.properties 统一驱动。
        packageVersion = voiceDesktopPackageVersion
        modules(
            "java.desktop",
            "java.logging",
            "java.naming",
            "java.net.http",
            "java.management",
            "jdk.management",
            "java.security.jgss",
            "java.sql",
            "jdk.crypto.ec",
            "jdk.httpserver",
            "jdk.unsupported",
        )
        macOS {
            bundleID = voiceBundleId
            if (resolvedMacIconFile != null) {
                iconFile.set(resolvedMacIconFile)
            }
            entitlementsFile.set(project.file("entitlements.plist"))
            runtimeEntitlementsFile.set(project.file("entitlements.plist"))
            minimumSystemVersion = "13.0"
            infoPlist {
                extraKeysRawXml = """
                    <key>NSMicrophoneUsageDescription</key>
                    <string>${escapePlistXml(voiceDisplayName)} 需要访问麦克风以进行本地离线录音与语音转写。</string>
                """.trimIndent()
            }
        }
    }
}

/** 阻止 macOS Spotlight / LaunchServices 将 Gradle 中间构建产物 .app 注册为重复应用图标（兼容配置缓存）。 */
class MarkComposeBinariesNoSpotlight(
    private val binariesDir: File,
) : Action<Task> {
    override fun execute(task: Task) {
        if (binariesDir.isDirectory) {
            binariesDir.resolve(".metadata_never_index").writeText("")
        }
    }
}

val composeBinariesDirFile = layout.buildDirectory.dir("compose/binaries").get().asFile
tasks.matching { it.name == "createDistributable" || it.name == "packageDmg" }.configureEach {
    if (isMacOsHost) {
        dependsOn(stageVoiceMacNativeDylibs)
    }
    doLast(MarkComposeBinariesNoSpotlight(composeBinariesDirFile))
}
