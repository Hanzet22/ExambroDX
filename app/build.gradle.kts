import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val releaseKeystoreFile = System.getenv("EXAMBRODX_KEYSTORE_FILE")
val releaseKeystorePassword = System.getenv("EXAMBRODX_KEYSTORE_PASSWORD")
val releaseKeyAlias = System.getenv("EXAMBRODX_KEY_ALIAS")
val releaseKeyPassword = System.getenv("EXAMBRODX_KEY_PASSWORD")
val releaseSigningConfigured = releaseKeystoreFile != null &&
    releaseKeystorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

android {
    namespace = "org.exambrodx"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Cross the renderer boundary only in CI; shipping devices remain ARM64/WebView.
    flavorDimensions += listOf("abi", "diagnostics")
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
        create("standard") {
            dimension = "diagnostics"
            buildConfigField("boolean", "FLUTTER_TOOLS_ENABLED", "false")
        }
        create("tools") {
            dimension = "diagnostics"
            buildConfigField("boolean", "FLUTTER_TOOLS_ENABLED", "true")
        }
    }

    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("generated/rustJniLibs").get().asFile)

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(releaseKeystoreFile!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug")
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                rootProject.file("proguard-rules.pro")
            )
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

configurations.configureEach {
    // GeckoView's metadata advertises a newer Kotlin stdlib than AGP's built-in compiler.
    // Align compile classpaths only; keep runtimeClasspath on the declared runtime version.
    if (name.lowercase().contains("compileclasspath")) {
        resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib:2.2.0")
    }
}

val rustJniLibsDir = layout.buildDirectory.dir("generated/rustJniLibs")
val buildRustPolicy by tasks.registering(Exec::class) {
    val rustProjectDir = rootProject.file("rust-core")
    inputs.files(rootProject.fileTree("rust-core"))
    outputs.dir(rustJniLibsDir)
    workingDir(rustProjectDir)
    environment(
        "ANDROID_NDK_HOME",
        System.getenv("ANDROID_NDK_HOME")
            ?: "${System.getenv("ANDROID_HOME")}/ndk/27.2.12479018"
    )
    commandLine(
        "cargo", "ndk", "-t", "arm64-v8a", "-t", "x86_64",
        "-o", rustJniLibsDir.get().asFile.absolutePath,
        "build", "--release"
    )
}

tasks.named("preBuild").configure { dependsOn(buildRustPolicy) }
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) {
        dependsOn(buildRustPolicy)
    }
}

dependencies {
    add("ciImplementation", "org.mozilla.geckoview:geckoview:161.0.20261130185826")
    implementation(project(":crash-recovery"))
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core:1.15.0")
    implementation(platform("androidx.compose:compose-bom:2025.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    val cameraXVersion = "1.7.0"
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("androidx.fragment:fragment:1.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    if (providers.gradleProperty("includeFlutterTools").orNull == "true") {
        add("toolsImplementation", project(":flutter"))
    }
    testImplementation("junit:junit:4.13.2")
}
