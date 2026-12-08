plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.encondata.harbormaster"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.encondata.harbormaster"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        // Where the sign-in screen starts. Debug builds point at a local stack: run
        // `adb reverse tcp:8090 tcp:8090` so the phone's localhost:8090 is the Mac's.
        buildConfigField("String", "DEFAULT_SERVER", "\"\"")
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEFAULT_SERVER", "\"http://localhost:8090\"")
        }
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.browser)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.markwon.core)
    implementation(libs.markwon.tables)
    implementation(libs.markwon.strikethrough)
    implementation(libs.markwon.tasklist)
    implementation(libs.markwon.linkify)
    implementation(libs.markwon.image)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
}
