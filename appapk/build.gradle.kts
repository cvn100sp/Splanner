
plugins {
    alias(libs.plugins.android.application)
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.0"
}

android {
    namespace = "com.windows.splanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.windows.splanner"
        minSdk = 24 // android 7
        targetSdk = 36
        versionCode = 13
        versionName = "1.5.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.12.2")
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.animation:animation-core")
    implementation(libs.ads.mobile.sdk)
    implementation(libs.places)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

tasks.register<Copy>("buildRelease"){
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/apk/debug/appapk-debug.apk"))
    into(layout.buildDirectory.dir("release"))
    rename{"splanner.apk"}
}