import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// 零 Room 的备份加密流与独立录音备份编解码模块。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        // 与 :shared 保持同一语言版本，避免消费方读取更高版本元数据失败。
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
    }

    android {
        namespace = "com.promenar.infinity.core.backupcrypto"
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
            // 公开的 @Serializable 清单类型会暴露序列化器，消费方编译期需要同一序列化库。
            api(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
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
