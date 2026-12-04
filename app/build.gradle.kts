plugins {
    id("com.android.application")
}

android {
    namespace = "org.exambrodx"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // GeckoView artifact and app distribution currently target arm64-v8a.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(project(":crash-recovery"))
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core:1.15.0")

    // Mozilla Stable; this artifact declares minCompileSdk 37.
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:161.0.20261130185826")

    testImplementation("junit:junit:4.13.2")
}
