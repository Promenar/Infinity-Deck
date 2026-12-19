plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.promenar.infinity.mainactivitye2e"
    compileSdk = 36
    targetProjectPath = ":app"

    defaultConfig {
        minSdk = 31
        targetSdk = 36
        missingDimensionStrategy("distribution", "sideload")
        testInstrumentationRunner = "com.promenar.infinity.MainActivityE2eRunner"
    }

    buildTypes {
        create("deviceTest") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

androidComponents {
    beforeVariants(selector().all()) { variantBuilder ->
        if (variantBuilder.buildType != "deviceTest") {
            variantBuilder.enable = false
        }
    }
}

dependencies {
    compileOnly(project(":shared"))
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.test.junit4)
    implementation(libs.androidx.test.core)
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.espresso)
    implementation(libs.truth)
    implementation(libs.coil.e2e)
}
