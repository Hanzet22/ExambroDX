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
            buildConfigField("boolean", "ENABLE_GECKOVIEW_RENDERER", "false")
            ndk { abiFilters += "arm64-v8a" }
        }
        create("ci") {
            dimension = "abi"
            applicationIdSuffix = ".ci"
            buildConfigField("boolean", "ENABLE_GECKOVIEW_RENDERER", "true")
            ndk { abiFilters += "x86_64" }
        }
    }
    buildFeatures {
        buildConfig = true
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

configurations.configureEach { configuration ->
    // GeckoView 161 metadata advertises Kotlin stdlib 2.4.21, while AGP's
    // built-in Kotlin compiler is 2.2.0. Align compile classpaths only;
    // keep runtimeClasspath on the dependency's declared stdlib version.
    if (configuration.name.lowercase().contains("compileclasspath")) {
        configuration.resolutionStrategy.force(
            "org.jetbrains.kotlin:kotlin-stdlib:2.2.0"
        )
    }
}

dependencies {
    // GeckoView is packaged only for ARM64 device and x86_64 CI flavors.
    // ABI filters above exclude the AAR 32-bit native payloads.
    add("deviceImplementation", "org.mozilla.geckoview:geckoview:161.0.20261130185826")
    add("ciImplementation", "org.mozilla.geckoview:geckoview:161.0.20261130185826")
    implementation(project(":crash-recovery"))
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core:1.15.0")
    testImplementation("junit:junit:4.13.2")
}
