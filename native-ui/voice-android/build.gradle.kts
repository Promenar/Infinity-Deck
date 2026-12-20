import java.io.StringReader
import java.util.Properties
import org.gradle.api.GradleException
import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin.compilerOptions {
    languageVersion.set(KotlinVersion.KOTLIN_2_2)
    jvmTarget.set(JvmTarget.JVM_17)
}

val voiceBrandFile = rootProject.layout.projectDirectory.file("voice-brand.properties")
val voiceBrandProperties = Properties().apply {
    StringReader(providers.fileContents(voiceBrandFile).asText.get()).use(::load)
}

fun requireVoiceBrandProperty(key: String): String =
    voiceBrandProperties.getProperty(key)?.trim()?.takeIf(String::isNotEmpty)
        ?: throw GradleException("voice-brand.properties 缺少必填字段：$key")

fun quoteBuildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val voiceDisplayName = requireVoiceBrandProperty("voice.displayName")
val voiceApplicationId = requireVoiceBrandProperty("voice.applicationId")
val voiceBundleId = voiceBrandProperties.getProperty("voice.bundleId")?.trim()?.takeIf(String::isNotEmpty)
    ?: voiceApplicationId
val voiceDeepLinkScheme = requireVoiceBrandProperty("voice.deepLinkScheme")
val voiceOpenAction = requireVoiceBrandProperty("voice.openAction")
val voiceSyncServiceType = requireVoiceBrandProperty("voice.syncServiceType")
val voiceVersionName = requireVoiceBrandProperty("voice.versionName")
val voiceVersionCode = requireVoiceBrandProperty("voice.versionCode").toIntOrNull()?.takeIf { it > 0 }
    ?: throw GradleException("voice-brand.properties 中的 voice.versionCode 必须为正整数")
val voiceDesktopPackageVersion = voiceBrandProperties.getProperty("voice.desktopPackageVersion")
    ?.trim()
    ?.takeIf(String::isNotEmpty)
    ?: "1.0.1"

val llamaSourceDirOverride = providers.gradleProperty("infinity.llamaSourceDir")
    .orNull
    ?.trim()
    ?.takeIf(String::isNotEmpty)

val releaseSigningEnvironment = mapOf(
    "INFINITY_KEYSTORE_PATH" to providers.environmentVariable("INFINITY_KEYSTORE_PATH").orNull?.trim(),
    "INFINITY_STORE_PASSWORD" to providers.environmentVariable("INFINITY_STORE_PASSWORD").orNull,
    "INFINITY_KEY_ALIAS" to providers.environmentVariable("INFINITY_KEY_ALIAS").orNull?.trim(),
    "INFINITY_KEY_PASSWORD" to providers.environmentVariable("INFINITY_KEY_PASSWORD").orNull,
)
val missingReleaseSigningEnvironment = releaseSigningEnvironment
    .filterValues { it.isNullOrBlank() }
    .keys
    .sorted()

val finalReleaseArtifactTasks = setOf(
    "assemblerelease",
    "bundlerelease",
    "packagerelease",
    "packagereleasebundle",
    "packagereleaseuniversalapk",
    "signreleasebundle",
    "installrelease",
)

fun isReleaseArtifactTask(taskName: String): Boolean {
    val normalized = taskName.lowercase()
    return normalized in finalReleaseArtifactTasks || normalized.startsWith("publishrelease")
}

android {
    namespace = "com.promenar.infinity.voice.app"
    compileSdk = 37

    defaultConfig {
        applicationId = voiceApplicationId
        minSdk = 31
        targetSdk = 36
        versionCode = voiceVersionCode
        versionName = voiceVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        manifestPlaceholders += mapOf(
            "voiceDisplayName" to voiceDisplayName,
            "voiceDeepLinkScheme" to voiceDeepLinkScheme,
            "voiceOpenAction" to voiceOpenAction,
        )

        buildConfigField("String", "VOICE_DISPLAY_NAME", quoteBuildConfigString(voiceDisplayName))
        buildConfigField("String", "VOICE_BRAND_APPLICATION_ID", quoteBuildConfigString(voiceApplicationId))
        buildConfigField("String", "VOICE_BUNDLE_ID", quoteBuildConfigString(voiceBundleId))
        buildConfigField("String", "VOICE_DEEP_LINK_SCHEME", quoteBuildConfigString(voiceDeepLinkScheme))
        buildConfigField("String", "VOICE_OPEN_ACTION", quoteBuildConfigString(voiceOpenAction))
        buildConfigField("String", "VOICE_SYNC_SERVICE_TYPE", quoteBuildConfigString(voiceSyncServiceType))
        buildConfigField("String", "VOICE_VERSION_NAME", quoteBuildConfigString(voiceVersionName))
        buildConfigField("int", "VOICE_VERSION_CODE", voiceVersionCode.toString())
        buildConfigField(
            "String",
            "VOICE_DESKTOP_PACKAGE_VERSION",
            quoteBuildConfigString(voiceDesktopPackageVersion),
        )
        buildConfigField("boolean", "LOCAL_INFERENCE_AVAILABLE", "true")

        androidResources {
            localeFilters += listOf("en", "zh-rCN")
        }

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DINFINITY_ENABLE_LOCAL_INFERENCE=ON",
                    "-DINFINITY_ENABLE_MTMD=OFF",
                )
                if (llamaSourceDirOverride != null) {
                    arguments += "-DINFINITY_LLAMA_SOURCE_DIR=$llamaSourceDirOverride"
                }
            }
        }
    }

    signingConfigs {
        create("release") {
            if (missingReleaseSigningEnvironment.isEmpty()) {
                storeFile = file(requireNotNull(releaseSigningEnvironment["INFINITY_KEYSTORE_PATH"]))
                storePassword = requireNotNull(releaseSigningEnvironment["INFINITY_STORE_PASSWORD"])
                keyAlias = requireNotNull(releaseSigningEnvironment["INFINITY_KEY_ALIAS"])
                keyPassword = requireNotNull(releaseSigningEnvironment["INFINITY_KEY_PASSWORD"])
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            resValue("string", "app_name", "$voiceDisplayName (Dev)")
            resValue("string", "voice_target_package", "$voiceApplicationId.debug")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            resValue("string", "app_name", voiceDisplayName)
            resValue("string", "voice_target_package", voiceApplicationId)
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        resValues = true
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        // 纯原生 JNI 库直接按 16KB 页对齐未压缩封装入 APK，不含任何可执行脚本解释器载荷。
        jniLibs.useLegacyPackaging = false
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        ignoreTestSources = true
    }
}

val currentProjectPath = project.path
gradle.taskGraph.whenReady {
    val needsReleaseSigning = allTasks.any { task ->
        task.project.path == currentProjectPath && isReleaseArtifactTask(task.name)
    }
    if (needsReleaseSigning && missingReleaseSigningEnvironment.isNotEmpty()) {
        throw GradleException(
            "Release signing environment is incomplete. Missing: " +
                missingReleaseSigningEnvironment.joinToString(", "),
        )
    }
}

dependencies {
    implementation(project(":voice-shared"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.tooling)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.truth)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
