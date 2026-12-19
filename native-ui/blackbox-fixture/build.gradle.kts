plugins {
    // 插件版本由根项目的版本目录统一管理，夹具保留现有纯 Android 插件声明。
    id("com.android.application")
}

android {
    namespace = "com.promenar.infinity.blackboxfixture"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.promenar.infinity.blackboxfixture"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
