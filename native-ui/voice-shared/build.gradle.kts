import com.android.build.gradle.tasks.GenerateTestConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Properties
import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// Infinity Voice 独立跨端应用的共享业务内核与 Compose Multiplatform P0 界面模块：
// 聚合品牌与引导配置、独立云端 BYOK / 本地 GGUF 文本整理网关、无 POI 热词文档解析、
// 11 表轻量 Room 单域录音局域网同步、.ivb 加密备份与 .iwb 单向导入、外部音视频导入管线、
// 统一离线模型中心 4 卡控制器、双端运行时装配图及复用 :core-design / :feature-recording-ui 的正式跨端 UI。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.promenar.infinity.voice.resources"
    generateResClass = always
}

val androidComposeBom = dependencies.platform(libs.androidx.compose.bom)
val schemaDirectory = layout.projectDirectory.dir("schemas")

kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.voice.shared"
        compileSdk = 37
        minSdk = 31
        androidResources { enable = true }
        withHostTest {
            isIncludeAndroidResources = true
        }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            optIn.add("androidx.compose.ui.ExperimentalComposeUiApi")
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
        commonMain.dependencies {
            api(libs.cmp.resources)
        }

        val jvmSharedMain by getting {
            dependencies {
                api(project(":core-platform"))
                api(project(":core-design"))
                api(project(":feature-recording-ui"))
                api(project(":core-llm-lite"))
                api(project(":core-doc-text-extract"))
                api(project(":core-backup-crypto"))
                api(project(":core-voice-import"))
                api(project(":core-export-html"))
                api(project(":core-local-llm"))
                api(project(":core-lan-sync"))
                api(project(":core-recording"))
                api(libs.androidx.room.runtime)
                api(libs.androidx.sqlite.core)
                implementation(libs.cmp.runtime)
                implementation(libs.cmp.foundation)
                implementation(libs.cmp.ui)
                implementation(libs.cmp.animation)
                implementation(libs.cmp.material3)
                implementation(libs.cmp.icons)
                implementation(libs.cmp.resources)
                implementation(libs.cmp.backhandler)
                implementation(libs.cmp.lifecycle.runtime)
                implementation(libs.cmp.lifecycle.viewmodel)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
            }
        }

        val androidMain by getting {
            dependencies {
                implementation(androidComposeBom)
                implementation(libs.androidx.compose.ui)
                implementation(libs.androidx.compose.material3)
                implementation(libs.androidx.compose.icons)
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.room.ktx)
                implementation(libs.androidx.core.ktx)
                implementation(libs.kotlinx.coroutines.android)
            }
        }

        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.androidx.sqlite.bundled)
            }
        }

        val desktopTest by getting {
            resources.srcDir(schemaDirectory)
            dependencies {
                implementation(libs.bouncycastle.provider)
                implementation(libs.bouncycastle.pkix)
                implementation(libs.bouncycastle.util)
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.junit.jupiter)
                implementation(libs.junit.vintage)
                runtimeOnly(libs.junit.platform.launcher)
                implementation(libs.junit4)
                implementation(libs.truth)
                implementation(libs.mockk)
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        getByName("androidHostTest").dependencies {
            // 让宿主测试优先加载与产品一致的 Bouncy Castle，避免 Robolectric 内置旧版抢占类路径。
            implementation(libs.bouncycastle.provider)
            implementation(libs.bouncycastle.pkix)
            implementation(libs.bouncycastle.util)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.room.testing)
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

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

ksp {
    arg("room.schemaLocation", schemaDirectory.asFile.path)
}

tasks.matching { it.name == "extractAndroidMainAnnotations" }.configureEach {
    dependsOn("kspAndroidMain")
}

tasks.withType<GenerateTestConfig>().matching { it.name == "generateAndroidHostTestConfig" }.configureEach {
    val moduleDir = layout.projectDirectory.asFile
    inputs.property("infinity.testConfigModulePath", moduleDir.absolutePath)
    doLast {
        val configTask = this as GenerateTestConfig
        configTask.workerExecutor.await()
        val config = configTask.outputDirectory.file("com/android/tools/test_config.properties").get().asFile
        val properties = Properties().apply { config.reader().use { load(it) } }
        properties.stringPropertyNames()
            .filter { it.startsWith("android_") && it != "android_custom_package" }
            .forEach { key ->
                val path = File(properties.getProperty(key))
                if (!path.isAbsolute) properties.setProperty(key, moduleDir.resolve(path).normalize().path)
            }
        val output = ByteArrayOutputStream().also { properties.store(it, null) }
        config.writeText(output.toString(Charsets.ISO_8859_1).substringAfter('\n'), Charsets.ISO_8859_1)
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
