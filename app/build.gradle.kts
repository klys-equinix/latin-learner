plugins {
    id("com.android.application")
    // org.jetbrains.kotlin.android is intentionally NOT applied: AGP 9.5
    // provides built-in Kotlin support.
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.example.latinlearner"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.latinlearner"
        minSdk = 24
        targetSdk = 35
        // CI overrides these with -PversionCode/-PversionName when cutting a release.
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 4
        versionName = project.findProperty("versionName") as String? ?: "1.3"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    kotlin {
        jvmToolchain(17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")

    val room = "2.7.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    testImplementation("junit:junit:4.13.2")
}
