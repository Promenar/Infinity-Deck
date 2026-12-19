import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// 遵循 DESIGN_SYSTEM.md v1.7 的跨端 Compose 设计系统模块：主题令牌、原子 UI 原语、平台 UI 适配与轻量 MarkdownCore。
// Infinity Deck（:shared）与 Infinity Voice（:voice-shared / :feature-recording-ui）共同依赖，零 Room、零 :shared 反向引用。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.promenar.infinity.design.resources"
    generateResClass = always
}

val androidComposeBom = dependencies.platform(libs.androidx.compose.bom)

kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.design"
        compileSdk = 37
        minSdk = 31
        androidResources { enable = true }
        withHostTest { isIncludeAndroidResources = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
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

        val jvmSharedMain by getting
        jvmSharedMain.dependencies {
            api(project(":core-platform"))
            api(libs.cmp.runtime)
            api(libs.cmp.foundation)
            api(libs.cmp.ui)
            api(libs.cmp.animation)
            api(libs.cmp.material3)
            api(libs.cmp.icons)
            api(libs.cmp.backhandler)
            api(libs.cmp.lifecycle.runtime)
            api(libs.cmp.navigation)
            api(libs.markdown.parser)
            api(libs.markdown.renderer.m3)
            implementation(libs.markdown.renderer.code)
            implementation(libs.material.color.utilities)
        }

        androidMain.dependencies {
            implementation(androidComposeBom)
            implementation(libs.androidx.compose.ui)
            implementation(libs.androidx.compose.material3)
            implementation(libs.androidx.compose.icons)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.navigationevent.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.appcompat)
            implementation(libs.kotlinx.coroutines.android)
        }

        val desktopMain by getting
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }

        val desktopTest by getting
        desktopTest.dependencies {
            implementation(libs.junit.jupiter)
            runtimeOnly(libs.junit.platform.launcher)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.truth)
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.junit.jupiter)
            implementation(libs.junit.vintage)
            runtimeOnly(libs.junit.platform.launcher)
            implementation(libs.junit4)
            implementation(libs.truth)
            implementation(libs.mockk)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    maxHeapSize = "1g"
    systemProperty("robolectric.conscryptMode", "OFF")
}
