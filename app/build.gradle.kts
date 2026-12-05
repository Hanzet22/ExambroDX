import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
}
android {
    namespace = "org.exambrodx"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }
    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Keep the shipping ABI separate from the emulator-only crash-recovery target.
    flavorDimensions += "abi"
    productFlavors {
        create("device") {
            dimension = "abi"
            ndk { abiFilters += "arm64-v8a" }
        }
        create("ci") {
            dimension = "abi"
            applicationIdSuffix = ".ci"
            ndk { abiFilters += "x86_64" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

configurations.configureEach {\n    // GeckoView 161 metadata advertises Kotlin stdlib 2.4.21; this app is compiled\n    // with AGP built-in Kotlin 2.2.0, so align the app runtime/compile graph explicitly.\n    resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib:2.2.0")\n}\n\ndependencies {
    // GeckoView is packaged only for ARM64 device and x86_64 CI flavors.\n    // ABI filters above exclude the AAR 32-bit native payloads.\n    add("deviceImplementation", "org.mozilla.geckoview:geckoview:161.0.20261130185826")\n    add("ciImplementation", "org.mozilla.geckoview:geckoview:161.0.20261130185826")\n    implementation(project(":crash-recovery"))
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core:1.15.0")
    testImplementation("junit:junit:4.13.2")
}
