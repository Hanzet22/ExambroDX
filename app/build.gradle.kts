plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "org.exambrodx"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // GeckoView dependency is intentionally restricted to the project's
        // documented arm64-v8a distribution target.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(project(":crash-recovery"))
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core:1.15.0")

    // Stable GeckoView build pinned for reproducible engine integration.
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:161.0.20261130185826")

    testImplementation("junit:junit:4.13.2")
}
