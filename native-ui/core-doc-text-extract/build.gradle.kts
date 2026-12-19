import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// 零 Room、零 Apache POI 的文档抽字模块：纯文本 / HTML / PDF / DOCX。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    compilerOptions {
        // 与 :shared 保持同一语言版本，避免消费方读取更高版本元数据失败。
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.doctext"
        compileSdk = 36
        minSdk = 31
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
        val jvmSharedMain by getting
        jvmSharedMain.dependencies {
            implementation(libs.jsoup)
            implementation(libs.kotlinx.coroutines.core)
        }

        androidMain.dependencies {
            implementation(libs.pdfbox.android)
        }

        val desktopMain by getting
        desktopMain.dependencies {
            implementation(libs.pdfbox.desktop)
        }

        val desktopTest by getting
        desktopTest.dependencies {
            implementation(libs.junit.jupiter)
            runtimeOnly(libs.junit.platform.launcher)
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
