pluginManagement {
    // Settings 插件先于项目版本目录访问器加载，直接读取同一 TOML 中的版本键。
    val catalog = settings.providers.fileContents(settings.layout.settingsDirectory.file("gradle/libs.versions.toml")).asText.get()
    val foojayVersion = Regex("""(?m)^foojay\s*=\s*"([^"]+)"\s*$""")
        .find(catalog)?.groupValues?.get(1)
        ?: error("版本目录缺少 foojay 版本")
    plugins {
        id("org.gradle.toolchains.foojay-resolver-convention") version foojayVersion
    }

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://androidx.dev/storage/compose-compiler/repository/")
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "InfinityDeck"
include(":app")
include(":shared")
include(":desktopApp")
include(":core-platform")
include(":core-design")
include(":core-export-html")
include(":core-local-llm")
include(":core-lan-sync")
include(":core-llm-lite")
include(":core-doc-text-extract")
include(":core-backup-crypto")
include(":core-voice-import")
include(":core-recording")
include(":feature-recording-ui")
include(":voice-shared")
include(":voice-android")
include(":voice-desktop")
include(":mainactivity-e2e")
include(":blackbox-fixture")
