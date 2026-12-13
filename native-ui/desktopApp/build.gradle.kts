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
    nativeDistributions {
        targetFormats(TargetFormat.Dmg)
        packageName = "Infinity Deck"
        // Apple jpackage 要求 CFBundleShortVersionString 首段整数 >= 1，因此 macOS 首版采用 1.0.117 对应 v0.117 内核线。
        packageVersion = "1.0.117"
        modules("java.logging", "java.naming", "java.net.http", "java.management", "java.security.jgss", "java.sql", "jdk.crypto.ec", "jdk.httpserver", "jdk.unsupported")
        macOS {
            bundleID = "com.promenar.infinity.desktop"
            // CMP 自行写入 LSMinimumSystemVersion，保持生成的 plist 只有一个对应键。
            minimumSystemVersion = "13.0"
            infoPlist {
                extraKeysRawXml = """
                    <key>NSMicrophoneUsageDescription</key>
                    <string>Infinity Deck 需要访问麦克风以进行本地离线录音与语音转写。</string>
                """.trimIndent()
            }
        }
    }
}
