import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
    testImplementation("com.google.truth:truth:1.2.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}

abstract class AppMacNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments() = listOf("-Dinfinity.macos.nativeDir=${nativeDirectory.get().asFile.absolutePath}")
}

val sharedMacNativeDirectory = project(":shared").layout.buildDirectory.dir("generated/macosNative/native/macos-arm64")
val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true

tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    dependsOn(":shared:buildMacNativeDylibs")
    if (isMacOsHost) {
        jvmArgumentProviders.add(objects.newInstance<AppMacNativeDirArguments>().apply {
            nativeDirectory.set(sharedMacNativeDirectory)
        })
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    if (name == "test") {
        systemProperty("java.awt.headless", "true")
        dependsOn(":shared:buildMacNativeDylibs")
        if (isMacOsHost) {
            jvmArgumentProviders.add(objects.newInstance<AppMacNativeDirArguments>().apply {
                nativeDirectory.set(sharedMacNativeDirectory)
            })
        }
    }
}

compose.desktop.application {
    mainClass = "com.promenar.infinity.desktop.MainKt"
    // 桌面端低内存 JVM 与图形管线参数：
    // 1. 避免 OpenJDK 在大内存 Mac（32–64 GB）上按服务端默认将堆拉到 -Xms768m / -Xmx12g 与 12+ JIT/GC 线程；
    // 2. SerialGC 消除 G1 约 66 MB 常驻元数据，配合空闲堆回收将堆顶压在 512 MB 内；
    // 3. 关闭冗余的 Java2D Metal/OpenGL 管线（全界面由 Skiko Metal 绘制），避免双份 GPU 帧缓冲开销。
    jvmArgs(
        "-Xms64m",
        "-Xmx512m",
        "-XX:+UseSerialGC",
        "-XX:MaxHeapFreeRatio=30",
        "-XX:MinHeapFreeRatio=15",
        "-XX:CICompilerCount=2",
        "-XX:ReservedCodeCacheSize=64m",
        "-XX:SoftRefLRUPolicyMSPerMB=50",
        "-Dsun.java2d.metal=false",
        "-Dsun.java2d.opengl=false",
        "-Djava.net.useSystemProxies=true",
    )
    nativeDistributions {
        targetFormats(TargetFormat.Dmg)
        packageName = "Infinity Deck"
        // Apple jpackage 要求 CFBundleShortVersionString 首段整数 >= 1，采用 1.<次>.<补丁> 对应 v0.<次>.<补丁> 内核线。
        packageVersion = "1.121.0"
        modules("java.logging", "java.naming", "java.net.http", "java.management", "java.security.jgss", "java.sql", "jdk.crypto.ec", "jdk.httpserver", "jdk.unsupported")
        macOS {
            bundleID = "com.promenar.infinity.desktop"
            iconFile.set(rootProject.layout.projectDirectory.file("../assets/branding/infinity-deck-macos.icns"))
            entitlementsFile.set(project.file("entitlements.plist"))
            runtimeEntitlementsFile.set(project.file("entitlements.plist"))
            // CMP 自行写入 LSMinimumSystemVersion，保持生成的 plist 只有一个对应键。
            minimumSystemVersion = "13.0"
            infoPlist {
                extraKeysRawXml = """
                    <key>NSMicrophoneUsageDescription</key>
                    <string>Infinity Deck 需要访问麦克风以进行本地离线录音与语音转写。</string>
                    <key>NSCameraUsageDescription</key>
                    <string>Infinity Deck 需要访问前置摄像头以扫描跨设备同步二维码。</string>
                """.trimIndent()
            }
        }
    }
}

/** 阻止 macOS Spotlight / LaunchServices 将 Gradle 中间构建产物 .app 注册为 Launchpad 重复图标（兼容配置缓存）。 */
class MarkComposeBinariesNoSpotlight(
    private val binariesDir: File,
) : org.gradle.api.Action<org.gradle.api.Task> {
    override fun execute(task: org.gradle.api.Task) {
        if (binariesDir.isDirectory) {
            binariesDir.resolve(".metadata_never_index").writeText("")
        }
    }
}

val composeBinariesDirFile = layout.buildDirectory.dir("compose/binaries").get().asFile
tasks.matching { it.name in setOf("createDistributable", "packageDmg") }.configureEach {
    doLast(MarkComposeBinariesNoSpotlight(composeBinariesDirFile))
}
