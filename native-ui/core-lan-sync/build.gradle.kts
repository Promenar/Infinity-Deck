import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// 零 Compose、零 InfinityDatabase 耦合的局域网实时同步引擎与点对点传输底座模块。
// 同时服务 Infinity Deck（全域同步）与 Infinity Voice（单域录音同步）。
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        // 与 :shared 保持同一语言版本，避免消费方读取更高版本元数据失败。
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity.core.lansync"
        compileSdk = 36
        minSdk = 31
        // 本模块不含 Android 资源；Robolectric 只使用框架资源与默认清单。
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
            api(project(":core-platform"))
            api(project(":core-backup-crypto"))
            api(libs.androidx.room.runtime)
            api(libs.androidx.sqlite.core)
            implementation(libs.jmdns)
            implementation(libs.bouncycastle.provider)
            implementation(libs.bouncycastle.pkix)
            implementation(libs.bouncycastle.util)
            implementation(libs.zxing)
        }

        androidMain.dependencies {
            implementation(libs.androidx.room.ktx)
        }

        val desktopTest by getting
        desktopTest.dependencies {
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

        getByName("androidHostTest").dependencies {
            // 让宿主测试先加载与产品一致的 Bouncy Castle，避免 Robolectric 的旧版抢占类路径。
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
